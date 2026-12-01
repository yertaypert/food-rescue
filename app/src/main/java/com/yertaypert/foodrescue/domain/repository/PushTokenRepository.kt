package com.yertaypert.foodrescue.domain.repository

interface PushTokenRepository {
    /** Fetches the current FCM token and stores it on the signed-in user's document. */
    suspend fun syncToken(): Boolean
}
