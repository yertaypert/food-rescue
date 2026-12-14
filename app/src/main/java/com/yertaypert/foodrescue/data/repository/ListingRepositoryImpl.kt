package com.yertaypert.foodrescue.data.repository

import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.Source
import com.google.firebase.firestore.snapshots
import com.yertaypert.foodrescue.domain.location.AlmatyAddressLookup
import com.yertaypert.foodrescue.domain.location.PILOT_CITY
import com.yertaypert.foodrescue.domain.model.Category
import com.yertaypert.foodrescue.domain.model.Listing
import com.yertaypert.foodrescue.domain.model.ListingDraft
import com.yertaypert.foodrescue.domain.model.ListingStatus
import com.yertaypert.foodrescue.domain.model.Reservation
import com.yertaypert.foodrescue.domain.model.ReservationStatus
import com.yertaypert.foodrescue.domain.model.pickupWindowLabel
import com.yertaypert.foodrescue.domain.repository.InvalidPickupAddressException
import com.yertaypert.foodrescue.domain.repository.ListingRepository
import com.yertaypert.foodrescue.domain.repository.ListingUnavailableException
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.Date
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.roundToInt

@Singleton
class ListingRepositoryImpl @Inject constructor(
    private val firestore: FirebaseFirestore,
    private val auth: FirebaseAuth,
    private val addressLookup: AlmatyAddressLookup
) : ListingRepository {
    private val listings = firestore.collection("listings")
    private val pickups = firestore.collection("pickupAddresses")
    private val reservations = firestore.collection("reservations")
    private val approvals = firestore.collection("pilotBusinesses")

    override fun observeListings() =
        listings.whereEqualTo("status", ListingStatus.Available.name)
            .whereGreaterThan("pickupEnd", Timestamp.now())
            .observeListingQuery()

    override fun observeListing(id: String) = listings.document(id).snapshots()
        .map { it.takeIf(DocumentSnapshot::exists)?.toListing() }

    override fun observeMyListings() = listings.whereEqualTo("ownerId", userId()).observeListingQuery()

    override fun observeReservations() = reservations.whereEqualTo("claimantId", userId()).snapshots()
        .map { snapshot -> snapshot.documents.map { it.toReservation() } }

    override fun observePublishingApproval(userId: String?) = (userId ?: auth.currentUser?.uid)?.let { uid ->
        approvals.document(uid).snapshots().map { it.exists() }
    } ?: flowOf(false)

    override suspend fun publish(draft: ListingDraft) {
        val uid = userId()
        val giverName = approvals.document(uid).get(Source.SERVER).await().requiredString("businessName")
        val location = addressLookup.search(draft.address).singleOrNull()
            ?: throw InvalidPickupAddressException()
        val listing = listings.document()
        firestore.runTransaction { transaction ->
            transaction.set(listing, mapOf(
                "ownerId" to uid,
                "giverName" to giverName,
                "title" to draft.title,
                "description" to draft.description,
                "category" to draft.category.name,
                "area" to PILOT_CITY,
                "latitudeCell" to (location.latitude * 100).roundToInt(),
                "longitudeCell" to (location.longitude * 100).roundToInt(),
                "pickupStart" to Timestamp(Date(draft.pickupStartMillis)),
                "pickupEnd" to Timestamp(Date(draft.pickupEndMillis)),
                "status" to ListingStatus.Available.name,
                "activeReservationId" to ""
            ))
            transaction.set(pickups.document(listing.id), mapOf("address" to draft.address))
        }.await()
    }

    override suspend fun reserve(listingId: String) {
        val uid = userId()
        val listing = listings.document(listingId)
        val reservation = reservations.document()
        firestore.runTransaction { transaction ->
            val snapshot = transaction.get(listing)
            if (!snapshot.exists()) throw ListingUnavailableException()
            val current = snapshot.toListing()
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
                "pickupStart" to snapshot.getTimestamp("pickupStart")!!,
                "pickupEnd" to snapshot.getTimestamp("pickupEnd")!!,
                "status" to ReservationStatus.Reserved.name,
                "updatedAt" to FieldValue.serverTimestamp()
            ))
        }.await()
    }

    override suspend fun cancel(reservation: Reservation) {
        finishReservation(reservation.listingId, reservation.id, ReservationStatus.Cancelled)
    }

    override suspend fun confirmPickup(listing: Listing) {
        val reservationId = listing.activeReservationId ?: throw ListingUnavailableException()
        finishReservation(listing.id, reservationId, ReservationStatus.PickedUp)
    }

    private suspend fun finishReservation(listingId: String, reservationId: String, result: ReservationStatus) {
        val listing = listings.document(listingId)
        val reservation = reservations.document(reservationId)
        firestore.runTransaction { transaction ->
            val current = transaction.get(listing).toListing()
            val previousResult = transaction.get(reservation).requiredString("status")
            if (previousResult == result.name) return@runTransaction
            if (current.status != ListingStatus.Reserved || current.activeReservationId != reservationId) {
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

    override suspend fun getPickupAddress(listingId: String) =
        pickups.document(listingId).get(Source.SERVER).await().requiredString("address")

    private fun userId() = checkNotNull(auth.currentUser).uid

    private fun Query.observeListingQuery() = snapshots()
        .map { snapshot -> snapshot.documents.map { it.toListing() } }

    private fun DocumentSnapshot.toListing(): Listing {
        val start = requiredMillis("pickupStart")
        val end = requiredMillis("pickupEnd")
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
            activeReservationId = getString("activeReservationId")?.takeIf(String::isNotEmpty)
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
        updatedAtMillis = getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            ?.toDate()?.time ?: 0
    )

    private fun DocumentSnapshot.requiredString(field: String) = checkNotNull(getString(field))
    private fun DocumentSnapshot.requiredMillis(field: String) = checkNotNull(getTimestamp(field)).toDate().time
}
