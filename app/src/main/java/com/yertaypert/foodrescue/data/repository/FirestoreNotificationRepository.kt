package com.yertaypert.foodrescue.data.repository

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.snapshots
import com.yertaypert.foodrescue.domain.notifications.InboxHistory
import com.yertaypert.foodrescue.domain.repository.ListingRepository
import com.yertaypert.foodrescue.domain.repository.NotificationRepository
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

@Singleton
class FirestoreNotificationRepository @Inject constructor(
    private val firestore: FirebaseFirestore,
    private val auth: FirebaseAuth,
    private val listings: ListingRepository
) : NotificationRepository {
    private fun reads(uid: String) = firestore.collection("users").document(uid).collection("notificationReads")

    override fun observeHistory(uid: String, business: Boolean) = flow {
        check(auth.currentUser?.uid == uid)
        val reservations = if (business) listings.observeOwnedReservations() else listings.observeReservations()
        val owned = if (business) listings.observeMyListings() else flowOf(emptyList())
        val markers = reads(uid).snapshots().map { snapshot -> snapshot.documents.mapTo(mutableSetOf()) { it.id } }
        combine(reservations, owned, markers, ::InboxHistory).collect {
            if (auth.currentUser?.uid == uid) emit(it)
        }
    }

    override suspend fun markRead(uid: String, ids: Set<String>) {
        for (chunk in ids.chunked(400)) {
            if (auth.currentUser?.uid != uid) return
            val batch = firestore.batch()
            chunk.forEach { id ->
                batch.set(reads(uid).document(id), mapOf("readAt" to FieldValue.serverTimestamp()))
            }
            batch.commit().await()
        }
    }
}
