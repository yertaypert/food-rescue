package com.yertaypert.foodrescue.domain.repository

import com.yertaypert.foodrescue.domain.notifications.InboxHistory
import kotlinx.coroutines.flow.Flow

interface NotificationRepository {
    fun observeHistory(uid: String, business: Boolean): Flow<InboxHistory>
    suspend fun markRead(uid: String, ids: Set<String>)
}
