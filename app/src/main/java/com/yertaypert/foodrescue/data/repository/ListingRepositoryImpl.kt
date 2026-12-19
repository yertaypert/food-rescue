package com.yertaypert.foodrescue.data.repository

import com.google.firebase.Timestamp
import com.google.firebase.firestore.Blob
import com.yertaypert.foodrescue.domain.repository.MAX_PHOTO_BYTES
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.MetadataChanges
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.Source
import com.google.firebase.firestore.snapshots
import com.yertaypert.foodrescue.domain.location.PILOT_CITY
import com.yertaypert.foodrescue.domain.location.SavedAddress
import com.yertaypert.foodrescue.domain.model.Category
import com.yertaypert.foodrescue.domain.model.Listing
import com.yertaypert.foodrescue.domain.model.ListingDraft
import com.yertaypert.foodrescue.domain.model.ListingDetails
import com.yertaypert.foodrescue.domain.model.ListingStatus
import com.yertaypert.foodrescue.domain.model.LocationData
import com.yertaypert.foodrescue.domain.model.PickupAddress
import com.yertaypert.foodrescue.domain.model.Reservation
import com.yertaypert.foodrescue.domain.model.ReservationStatus
import com.yertaypert.foodrescue.domain.model.pickupWindowLabel
import com.yertaypert.foodrescue.domain.repository.InvalidPickupAddressException
import com.yertaypert.foodrescue.domain.repository.ListingRepository
import com.yertaypert.foodrescue.domain.repository.ListingUnavailableException
import com.yertaypert.foodrescue.domain.repository.PickupAddressBookAccessDeniedException
import com.yertaypert.foodrescue.domain.repository.PickupAddressBookSnapshot
import com.yertaypert.foodrescue.domain.repository.PickupConfirmation
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.security.SecureRandom
import java.util.Date
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.roundToInt

// Keep Firestore's full timestamp precision when copying the window into a reservation.
internal class PickupTimestamps(start: Timestamp?, end: Timestamp?) {
    val start = start ?: throw ListingUnavailableException()
    val end = end ?: throw ListingUnavailableException()
}

@Singleton
class ListingRepositoryImpl @Inject constructor(
    private val firestore: FirebaseFirestore,
    private val auth: FirebaseAuth
) : ListingRepository {
    private val listings = firestore.collection("listings")
    private val pickups = firestore.collection("pickupAddresses")
    private val pickupInstructions = firestore.collection("listingPickupInstructions")
    private val reservations = firestore.collection("reservations")
    private val pickupCodes = firestore.collection("pickupCodes")
    private val pickupAttempts = firestore.collection("pickupAttempts")
    private val approvals = firestore.collection("pilotBusinesses")
    private val pickupCodeRandom = SecureRandom()

    override fun observeListings() =
        listings.whereEqualTo("status", ListingStatus.Available.name)
            .whereGreaterThan("pickupEnd", Timestamp.now())
            .observeListingQuery()

    override fun observeListing(id: String) = listings.document(id).snapshots()
        .map { it.takeIf(DocumentSnapshot::exists)?.toListing() }

    override fun observeMyListings() = listings.whereEqualTo("ownerId", userId()).observeListingQuery()

    override fun observeOwnedReservations() = reservations.whereEqualTo("ownerId", userId()).snapshots()
        .map { snapshot -> snapshot.documents.map { it.toReservation() } }

    override fun observeReservations() = reservations.whereEqualTo("claimantId", userId()).snapshots()
        .map { snapshot -> snapshot.documents.map { it.toReservation() } }

    override suspend fun getReservationForReminder(uid: String, id: String): Reservation? {
        val snapshot = reservations.document(id).get(Source.SERVER).await()
        return snapshot.takeIf { it.getString("claimantId") == uid }?.toReservation()
    }

    override fun observePublishingApproval(userId: String?) = (userId ?: auth.currentUser?.uid)?.let { uid ->
        approvals.document(uid).snapshots().map { it.exists() }
    } ?: flowOf(false)

    private fun pickupLocations(uid: String) = firestore.collection("businessAddressBooks")
        .document(uid).collection("addresses")

    override fun observePickupLocations(userId: String) = callbackFlow {
        // Firestore's snapshots() wraps listener failures in a CancellationException.
        val listener = pickupLocations(userId).addSnapshotListener(MetadataChanges.INCLUDE) { snapshot, error ->
            if (error != null) close(error) else if (snapshot != null) trySend(snapshot)
        }
        awaitClose { listener.remove() }
    }
        .map { snapshot ->
            if (snapshot.metadata.isFromCache) {
                PickupAddressBookSnapshot.Cached
            } else {
                val addresses = snapshot.documents.mapNotNull { document ->
                    document.toPickupAddress()?.pin?.let { SavedAddress(document.id, it, document.getString("label").orEmpty()) }
                }.sortedBy { it.title.lowercase() }
                PickupAddressBookSnapshot.Current(addresses)
            }
        }.catch { error ->
            when ((error as? FirebaseFirestoreException)?.code) {
                FirebaseFirestoreException.Code.PERMISSION_DENIED,
                FirebaseFirestoreException.Code.UNAUTHENTICATED -> throw PickupAddressBookAccessDeniedException()
                else -> throw error
            }
        }

    override suspend fun savePickupLocation(id: String?, location: LocationData, label: String): SavedAddress {
        val addresses = pickupLocations(userId())
        val document = if (id == null) addresses.document() else addresses.document(id)
        val data = location.toAddressFields() + ("label" to label)
        if (id == null) document.set(data).await() else document.update(data).await()
        return SavedAddress(document.id, location, label)
    }

    override suspend fun removePickupLocation(id: String) {
        pickupLocations(userId()).document(id).delete().await()
    }

    override suspend fun publish(draft: ListingDraft) {
        val uid = userId()
        val giverName = approvals.document(uid).get(Source.SERVER).await().requiredString("businessName")
        val listing = listings.document()
        firestore.runTransaction { transaction ->
            val location = transaction.get(pickupLocations(uid).document(draft.addressId)).toPickupAddress()?.pin
                ?: throw InvalidPickupAddressException()
            val fields = mutableMapOf<String, Any>(
                "ownerId" to uid,
                "giverName" to giverName,
                "title" to draft.title,
                "description" to draft.description,
                "category" to draft.category.name,
                "area" to PILOT_CITY,
                "publicPickupAddress" to location.displayName,
                "latitudeCell" to (location.latitude * 100).roundToInt(),
                "longitudeCell" to (location.longitude * 100).roundToInt(),
                "pickupStart" to Timestamp(Date(draft.pickupStartMillis)),
                "pickupEnd" to Timestamp(Date(draft.pickupEndMillis)),
                "status" to ListingStatus.Available.name,
                "activeReservationId" to ""
            )
            if (draft.photoJpeg != null) fields["hasPhoto"] = true
            transaction.set(listing, fields)
            draft.photoJpeg?.let { jpeg ->
                require(jpeg.size in 1..MAX_PHOTO_BYTES)
                transaction.set(firestore.collection("listingPhotos").document(listing.id),
                    mapOf("jpeg" to Blob.fromBytes(jpeg)))
            }
            transaction.set(pickups.document(listing.id), location.toAddressFields())
            draft.pickupInstructions?.let { instructions ->
                transaction.set(pickupInstructions.document(listing.id), mapOf("text" to instructions))
            }
        }.await()
    }

    override suspend fun editListing(original: Listing, changes: ListingDetails) {
        val uid = userId()
        val ref = listings.document(original.id)
        firestore.runTransaction { transaction ->
            val snapshot = transaction.get(ref)
            if (!snapshot.exists()) throw ListingUnavailableException()
            val current = snapshot.toListing()
            val now = System.currentTimeMillis()
            if (current.ownerId != uid || !current.canEdit(now) ||
                current.editableDetails() != original.editableDetails() ||
                !transaction.get(approvals.document(uid)).exists()
            ) throw ListingUnavailableException()
            require(changes.pickupStartMillis < changes.pickupEndMillis && now < changes.pickupEndMillis)
            val fields = mutableMapOf<String, Any>(
                "title" to changes.title,
                "description" to changes.description,
                "category" to changes.category.name
            )
            // Keep the original Firestore precision for unchanged times.
            if (current.pickupStartMillis != changes.pickupStartMillis) {
                fields["pickupStart"] = Timestamp(Date(changes.pickupStartMillis))
            }
            if (current.pickupEndMillis != changes.pickupEndMillis) {
                fields["pickupEnd"] = Timestamp(Date(changes.pickupEndMillis))
            }
            transaction.update(ref, fields)
        }.await()
    }

    override suspend fun reserve(listingId: String): String {
        val uid = userId()
        val listing = listings.document(listingId)
        val reservation = reservations.document()
        firestore.runTransaction { transaction ->
            val snapshot = transaction.get(listing)
            if (!snapshot.exists()) throw ListingUnavailableException()
            val window = snapshot.pickupTimestamps()
            val current = snapshot.toListing(window)
            if (!current.isAvailable(System.currentTimeMillis()) || current.ownerId == uid) {
                throw ListingUnavailableException()
            }
            transaction.update(listing, mapOf(
                "status" to ListingStatus.Reserved.name,
                "activeReservationId" to reservation.id
            ))
            transaction.set(reservation, mapOf(
                "listingId" to listingId,
                "claimantId" to uid,
                "ownerId" to current.ownerId,
                "title" to current.title,
                "giverName" to current.giverName,
                "pickupStart" to window.start,
                "pickupEnd" to window.end,
                "status" to ReservationStatus.Reserved.name,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ))
        }.await()
        return reservation.id
    }

    override suspend fun cancel(reservation: Reservation) {
        finishReservation(reservation.listingId, reservation.id, ReservationStatus.Cancelled)
    }

    override suspend fun getPickupCode(reservation: Reservation): String {
        val ref = pickupCodes.document(reservation.id)
        val candidate = pickupCodeRandom.nextInt(1_000_000).toString().padStart(6, '0')
        return firestore.runTransaction { transaction ->
            val stored = transaction.get(ref)
            if (stored.exists()) return@runTransaction stored.requiredString("code")
            transaction.set(ref, mapOf("code" to candidate))
            candidate
        }.await()
    }

    override suspend fun confirmPickup(listing: Listing, code: String): PickupConfirmation {
        require(code.length == 6 && code.all { it in '0'..'9' })
        val reservationId = listing.activeReservationId ?: return PickupConfirmation.ReservationChanged
        val attemptRef = pickupAttempts.document(reservationId)
        try {
            firestore.runTransaction { transaction ->
                val previous = transaction.get(attemptRef)
                if (previous.exists()) {
                    val slot = (previous.requiredString("slot").toInt() + 1) % 5
                    transaction.update(attemptRef, mapOf(
                        "code" to code,
                        "slot" to slot.toString(),
                        "submittedAt.$slot" to FieldValue.serverTimestamp()
                    ))
                } else {
                    transaction.set(attemptRef, mapOf(
                        "code" to code,
                        "slot" to "0",
                        "submittedAt" to mapOf("0" to FieldValue.serverTimestamp())
                    ))
                }
            }.await()
        } catch (e: FirebaseFirestoreException) {
            if (e.code != FirebaseFirestoreException.Code.PERMISSION_DENIED) throw e
            return if (listingStillAcceptsPickup(listing.id, reservationId)) PickupConfirmation.AttemptLimit
            else PickupConfirmation.ReservationChanged
        }

        return try {
            finishReservation(listing.id, reservationId, ReservationStatus.PickedUp, code)
            PickupConfirmation.Confirmed
        } catch (_: ListingUnavailableException) {
            PickupConfirmation.ReservationChanged
        } catch (e: FirebaseFirestoreException) {
            if (e.code != FirebaseFirestoreException.Code.PERMISSION_DENIED) throw e
            if (listingStillAcceptsPickup(listing.id, reservationId)) PickupConfirmation.IncorrectCode
            else PickupConfirmation.ReservationChanged
        }
    }

    private suspend fun listingStillAcceptsPickup(listingId: String, reservationId: String): Boolean {
        val snapshot = listings.document(listingId).get(Source.SERVER).await()
        if (!snapshot.exists()) return false
        val listing = snapshot.toListing()
        return listing.ownerId == auth.currentUser?.uid && listing.status == ListingStatus.Reserved &&
            listing.activeReservationId == reservationId &&
            System.currentTimeMillis() in listing.pickupStartMillis until listing.pickupEndMillis
    }

    private suspend fun finishReservation(
        listingId: String,
        reservationId: String,
        result: ReservationStatus,
        submittedCode: String? = null
    ) {
        val listing = listings.document(listingId)
        val reservation = reservations.document(reservationId)
        firestore.runTransaction { transaction ->
            val current = transaction.get(listing).toListing()
            val previousResult = transaction.get(reservation).requiredString("status")
            if (previousResult == result.name) return@runTransaction
            if (current.status != ListingStatus.Reserved || current.activeReservationId != reservationId) {
                throw ListingUnavailableException()
            }
            if (submittedCode != null &&
                transaction.get(pickupAttempts.document(reservationId)).getString("code") != submittedCode
            ) {
                throw ListingUnavailableException()
            }
            val nextStatus = if (result == ReservationStatus.Cancelled) ListingStatus.Available else ListingStatus.PickedUp
            transaction.update(listing, mapOf("status" to nextStatus.name, "activeReservationId" to ""))
            transaction.update(reservation, mapOf(
                "status" to result.name,
                "updatedAt" to FieldValue.serverTimestamp()
            ))
        }.await()
    }

    override suspend fun withdraw(listingId: String) {
        firestore.runTransaction { transaction ->
            val ref = listings.document(listingId)
            when (transaction.get(ref).toListing().status) {
                ListingStatus.Available -> transaction.update(ref, "status", ListingStatus.Withdrawn.name)
                ListingStatus.Withdrawn -> Unit
                else -> throw ListingUnavailableException()
            }
        }.await()
    }

    override suspend fun getPickupAddress(listingId: String): PickupAddress =
        checkNotNull(pickups.document(listingId).get(Source.SERVER).await().toPickupAddress())

    override suspend fun getPickupInstructions(listingId: String): String? =
        pickupInstructions.document(listingId).get(Source.SERVER).await().getString("text")

    private fun LocationData.toAddressFields() = mapOf(
        "address" to displayName, "latitude" to latitude, "longitude" to longitude
    )

    private fun DocumentSnapshot.toPickupAddress(): PickupAddress? {
        val address = getString("address")?.takeIf(String::isNotBlank) ?: return null
        val latitude = getDouble("latitude")?.takeIf { it in -90.0..90.0 }
        val longitude = getDouble("longitude")?.takeIf { it in -180.0..180.0 }
        return PickupAddress(address, if (latitude != null && longitude != null) LocationData(latitude, longitude, address) else null)
    }

    private fun userId() = checkNotNull(auth.currentUser).uid

    private fun Query.observeListingQuery() = snapshots()
        .map { snapshot -> snapshot.documents.map { it.toListing() } }

    private fun DocumentSnapshot.pickupTimestamps() =
        PickupTimestamps(get("pickupStart") as? Timestamp, get("pickupEnd") as? Timestamp)

    private fun DocumentSnapshot.toListing(window: PickupTimestamps = pickupTimestamps()): Listing {
        val start = window.start.toDate().time
        val end = window.end.toDate().time
        return Listing(
            id = id,
            title = requiredString("title"),
            giverName = requiredString("giverName"),
            distanceKm = null,
            category = Category.valueOf(requiredString("category")),
            minutesLeft = 0,
            description = requiredString("description"),
            pickupWindow = pickupWindowLabel(start, end),
            area = requiredString("area"),
            ownerId = requiredString("ownerId"),
            latitude = getLong("latitudeCell")?.div(100.0),
            longitude = getLong("longitudeCell")?.div(100.0),
            pickupStartMillis = start,
            pickupEndMillis = end,
            status = ListingStatus.valueOf(requiredString("status")),
            activeReservationId = getString("activeReservationId")?.takeIf(String::isNotEmpty),
            publicPickupAddress = getString("publicPickupAddress"),
            hasPhoto = get("hasPhoto") == true
        ).atTime(System.currentTimeMillis())
    }

    private fun DocumentSnapshot.toReservation() = Reservation(
        id = id,
        listingId = requiredString("listingId"),
        title = requiredString("title"),
        giverName = requiredString("giverName"),
        pickupStartMillis = requiredMillis("pickupStart"),
        pickupEndMillis = requiredMillis("pickupEnd"),
        status = ReservationStatus.valueOf(requiredString("status")),
        createdAtMillis = getTimestamp("createdAt")?.toDate()?.time,
        updatedAtMillis = getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            ?.toDate()?.time ?: 0
    )

    private fun DocumentSnapshot.requiredString(field: String) = checkNotNull(getString(field))
    private fun DocumentSnapshot.requiredMillis(field: String) = checkNotNull(getTimestamp(field)).toDate().time
}
