package com.yertaypert.foodrescue.data.repository

import android.util.Log
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import com.yertaypert.foodrescue.data.firestore.ClaimDocument
import com.yertaypert.foodrescue.data.firestore.toClaimDocument
import com.yertaypert.foodrescue.data.firestore.toDomain
import com.yertaypert.foodrescue.domain.model.Claim
import com.yertaypert.foodrescue.domain.model.Listing
import com.yertaypert.foodrescue.domain.repository.ClaimsRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import javax.inject.Inject
import javax.inject.Singleton

private const val TAG = "FirestoreClaimsRepository"
private const val USERS_COLLECTION = "users"
private const val CLAIMS_COLLECTION = "claims"
private const val FIELD_CLAIMED_AT = "claimedAt"
private const val FIELD_PICKED_UP = "pickedUp"

@Singleton
class FirestoreClaimsRepositoryImpl @Inject constructor(
    private val firestore: FirebaseFirestore,
    private val auth: FirebaseAuth
) : ClaimsRepository {

    override fun observeClaims(): Flow<List<Claim>> {
        val uid = auth.currentUser?.uid ?: return flowOf(emptyList())
        return claims(uid)
            .orderBy(FIELD_CLAIMED_AT, Query.Direction.DESCENDING)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(ClaimDocument::class.java).map { it.toDomain() }
            }
    }

    override suspend fun isClaimed(listingId: Int): Boolean {
        val uid = auth.currentUser?.uid ?: return false
        return try {
            claims(uid).document(listingId.toString()).get().await().exists()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Could not check claim for listing $listingId", e)
            false
        }
    }

    override suspend fun claim(listing: Listing) {
        val uid = requireUserId()
        claims(uid).document(listing.id.toString())
            .set(listing.toClaimDocument())
            .await()
    }

    override suspend fun setPickedUp(id: String, pickedUp: Boolean) {
        val uid = requireUserId()
        claims(uid).document(id)
            .update(FIELD_PICKED_UP, pickedUp)
            .await()
    }

    override suspend fun delete(id: String) {
        val uid = requireUserId()
        claims(uid).document(id).delete().await()
    }

    private fun claims(uid: String) =
        firestore.collection(USERS_COLLECTION)
            .document(uid)
            .collection(CLAIMS_COLLECTION)

    private fun requireUserId(): String =
        checkNotNull(auth.currentUser) { "Claims require a signed-in user" }.uid
}
