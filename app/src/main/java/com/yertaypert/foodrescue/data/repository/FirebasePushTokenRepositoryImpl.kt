package com.yertaypert.foodrescue.data.repository

import android.util.Log
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import com.google.firebase.messaging.FirebaseMessaging
import com.yertaypert.foodrescue.BuildConfig
import com.yertaypert.foodrescue.domain.repository.PushTokenRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await
import javax.inject.Inject
import javax.inject.Singleton

private const val TAG = "PushTokenRepository"
private const val USERS_COLLECTION = "users"
private const val FIELD_FCM_TOKEN = "fcmToken"

@Singleton
class FirebasePushTokenRepositoryImpl @Inject constructor(
    private val messaging: FirebaseMessaging,
    private val firestore: FirebaseFirestore,
    private val auth: FirebaseAuth
) : PushTokenRepository {

    @Suppress("DEPRECATION")
    override suspend fun syncToken(): Boolean {
        if (BuildConfig.USE_FIREBASE_EMULATOR) return false
        val uid = auth.currentUser?.uid ?: return false
        return try {
            val token = messaging.token.await()
            Log.d(TAG, "FCM token for $uid: $token")
            firestore.collection(USERS_COLLECTION)
                .document(uid)
                .set(mapOf(FIELD_FCM_TOKEN to token), SetOptions.merge())
                .await()
            true
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Could not save FCM token for $uid", e)
            false
        }
    }
}
