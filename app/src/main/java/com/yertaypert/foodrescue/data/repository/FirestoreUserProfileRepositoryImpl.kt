package com.yertaypert.foodrescue.data.repository

import android.util.Log
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import com.yertaypert.foodrescue.domain.model.AccountType
import com.yertaypert.foodrescue.domain.model.UserProfile
import com.yertaypert.foodrescue.domain.repository.UserProfileRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import javax.inject.Inject
import javax.inject.Singleton

private const val TAG = "FirestoreProfileRepository"
private const val USERS_COLLECTION = "users"
private const val FIELD_EMAIL = "email"
private const val FIELD_DISPLAY_NAME = "displayName"
private const val FIELD_ACCOUNT_TYPE = "accountType"
private const val FIELD_BUSINESS_TYPE = "businessType"
private const val FIELD_ADDRESS = "address"
private const val FIELD_CREATED_AT = "createdAt"

@Singleton
class FirestoreUserProfileRepositoryImpl @Inject constructor(
    private val firestore: FirebaseFirestore
) : UserProfileRepository {

    override fun observeAccountType(uid: String) = observeProfile(uid)
        .map { it?.accountType }.distinctUntilChanged()

    override fun observeProfile(uid: String) = callbackFlow<UserProfile?> {
        val listener = firestore.collection(USERS_COLLECTION).document(uid).addSnapshotListener { doc, error ->
            if (error != null) {
                close(error)
                return@addSnapshotListener
            }
            val role = when (doc?.get(FIELD_ACCOUNT_TYPE)) {
                "user" -> AccountType.USER
                "business" -> AccountType.BUSINESS
                else -> null
            }
            trySend(if (role == null || doc == null) null else UserProfile(
                uid = uid,
                email = (doc[FIELD_EMAIL] as? String).orEmpty(),
                displayName = (doc[FIELD_DISPLAY_NAME] as? String).orEmpty(),
                accountType = role,
                businessType = doc[FIELD_BUSINESS_TYPE] as? String,
                address = doc[FIELD_ADDRESS] as? String
            ))
        }
        awaitClose { listener.remove() }
    }.distinctUntilChanged()

    override suspend fun updateName(uid: String, name: String) {
        firestore.collection(USERS_COLLECTION).document(uid).update(FIELD_DISPLAY_NAME, name).await()
    }

    override suspend fun updateBusiness(uid: String, type: String, address: String) {
        firestore.collection(USERS_COLLECTION).document(uid)
            .update(mapOf(FIELD_BUSINESS_TYPE to type, FIELD_ADDRESS to address)).await()
    }

    override suspend fun saveProfile(profile: UserProfile): Boolean {
        return try {
            val ref = firestore.collection(USERS_COLLECTION).document(profile.uid)
            val data = profile.toDocument()
            firestore.runTransaction { transaction ->
                val existing = transaction.get(ref)
                if (existing.exists()) {
                    existing.getString(FIELD_ACCOUNT_TYPE) == data[FIELD_ACCOUNT_TYPE]
                } else {
                    transaction.set(ref, data)
                    true
                }
            }.await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Could not save profile for ${profile.uid}", e)
            false
        }
    }

    private fun UserProfile.toDocument(): Map<String, Any?> = mapOf(
        FIELD_EMAIL to email,
        FIELD_DISPLAY_NAME to displayName,
        FIELD_ACCOUNT_TYPE to when (accountType) {
            AccountType.USER -> "user"
            AccountType.BUSINESS -> "business"
        },
        FIELD_BUSINESS_TYPE to businessType,
        FIELD_ADDRESS to address,
        FIELD_CREATED_AT to FieldValue.serverTimestamp()
    )
}
