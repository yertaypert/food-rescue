package com.yertaypert.foodrescue.data.notifications

import android.util.Log
import com.yertaypert.foodrescue.BuildConfig
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage

private const val TAG = "PushService"
private const val USERS_COLLECTION = "users"
private const val FIELD_FCM_TOKEN = "fcmToken"

class PushService : FirebaseMessagingService() {

    @Suppress("DEPRECATION")
    override fun onNewToken(token: String) {
        super.onNewToken(token)
        if (BuildConfig.USE_FIREBASE_EMULATOR) return
        Log.d(TAG, "New FCM token: $token")

        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return
        FirebaseFirestore.getInstance()
            .collection(USERS_COLLECTION)
            .document(uid)
            .set(mapOf(FIELD_FCM_TOKEN to token), SetOptions.merge())
            .addOnSuccessListener { Log.d(TAG, "Saved FCM token for $uid") }
            .addOnFailureListener { e -> Log.w(TAG, "Could not save FCM token for $uid", e) }
    }

    override fun onMessageReceived(message: RemoteMessage) {
        super.onMessageReceived(message)
        Log.d(TAG, "Message received: ${message.messageId}")

        val title = message.notification?.title ?: message.data["title"] ?: return
        val body = message.notification?.body ?: message.data["body"].orEmpty()
        NotificationHelper.show(this, title, body)
    }
}
