package com.yertaypert.foodrescue.data.notifications

import android.app.NotificationManager
import android.content.Context
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.MetadataChanges
import com.google.firebase.firestore.QuerySnapshot
import com.google.firebase.firestore.Source
import com.google.firebase.firestore.snapshots
import com.yertaypert.foodrescue.domain.model.ListingStatus
import com.yertaypert.foodrescue.domain.notifications.GiverAlerts
import com.yertaypert.foodrescue.domain.notifications.GiverChange
import com.yertaypert.foodrescue.domain.notifications.GiverListing
import com.yertaypert.foodrescue.domain.notifications.change
import com.yertaypert.foodrescue.domain.repository.AuthRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.util.concurrent.TimeUnit
import javax.inject.Inject

private const val ACCOUNT = "account"
private const val INITIALIZED = "initialized"
private const val PREFIX = "giver-alert:"

class FirestoreGiverAlerts @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val firestore: FirebaseFirestore,
    private val auth: AuthRepository
) : GiverAlerts {
    private val prefs = context.getSharedPreferences("giver_alerts", Context.MODE_PRIVATE)
    private val work = WorkManager.getInstance(context)
    private val notifications = context.getSystemService(NotificationManager::class.java)
    private val lock = Mutex()
    private var listening: String? = null

    override suspend fun setAccount(uid: String?) = withContext(Dispatchers.IO) {
        lock.withLock {
            val previous = prefs.getString(ACCOUNT, null)
            if (previous != uid) {
                if (previous != null) work.cancelUniqueWork(PREFIX + previous).result.get()
                notifications.activeNotifications.forEach {
                    if (it.tag?.startsWith(PREFIX) == true) notifications.cancel(it.tag, it.id)
                }
                check(prefs.edit().clear().putString(ACCOUNT, uid).commit())
            }
            if (uid != null) {
                val request = PeriodicWorkRequestBuilder<GiverAlertWorker>(15, TimeUnit.MINUTES)
                    .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                    .setInputData(workDataOf("uid" to uid))
                    .build()
                work.enqueueUniquePeriodicWork(PREFIX + uid, ExistingPeriodicWorkPolicy.KEEP, request).result.get()
            }
        }
    }

    private fun reserved(uid: String) = firestore.collection("listings")
        .whereEqualTo("ownerId", uid)
        .whereEqualTo("status", ListingStatus.Reserved.name)

    override suspend fun listen(uid: String) = withContext(Dispatchers.IO) {
        lock.withLock { listening = uid }
        try {
            reserved(uid).snapshots(MetadataChanges.INCLUDE).collect { snapshot ->
                if (!snapshot.metadata.isFromCache) {
                    lock.withLock { reconcile(uid, snapshot) }
                }
            }
        } finally {
            withContext(NonCancellable) {
                lock.withLock { listening = null }
            }
        }
    }

    override suspend fun poll(uid: String) = withContext(Dispatchers.IO) {
        if (auth.observeUserId().first() != uid) return@withContext
        lock.withLock {
            if (listening == uid || !isCurrent(uid)) return@withLock
            reconcile(uid, reserved(uid).get(Source.SERVER).await())
        }
    }

    private fun isCurrent(uid: String) = auth.currentUserId == uid && prefs.getString(ACCOUNT, null) == uid

    private suspend fun reconcile(uid: String, snapshot: QuerySnapshot) {
        if (!isCurrent(uid) || snapshot.metadata.hasPendingWrites()) return
        val previous = prefs.all.filterKeys { it.startsWith(PREFIX) }
        val current = snapshot.documents.associateBy { PREFIX + it.id }.toMutableMap()
        // Leaving Reserved can mean cancellation or handoff. Only an available listing has reopened.
        for (key in previous.keys - current.keys) {
            current[key] = firestore.collection("listings").document(key.removePrefix(PREFIX))
                .get(Source.SERVER).await()
        }
        val initialized = prefs.getBoolean(INITIALIZED, false)
        val next = prefs.edit().putBoolean(INITIALIZED, true)
        for ((key, doc) in current) {
            if (!isCurrent(uid)) return
            val listing = doc.asGiverListing(uid)
            val change = listing?.change(previous[key] as? String, System.currentTimeMillis(), initialized)
                ?: GiverChange.Clear
            when (change) {
                GiverChange.Unchanged -> continue
                GiverChange.Baseline -> next.putString(key, checkNotNull(listing).reservationId)
                GiverChange.Clear -> {
                    if (key !in previous) continue
                    next.remove(key)
                    notifications.cancel(key, REMINDER_ID)
                }
                GiverChange.Reserved, GiverChange.Cancelled -> {
                    checkNotNull(listing)
                    if (change == GiverChange.Reserved) next.putString(key, listing.reservationId)
                    else next.remove(key)
                    NotificationHelper.showGiverChange(context, uid, key, listing, change)
                }
            }
        }
        if (isCurrent(uid)) check(next.commit())
    }

    private fun DocumentSnapshot.asGiverListing(uid: String): GiverListing? {
        if (getString("ownerId") != uid) return null
        return GiverListing(
            getString("title") ?: return null,
            getTimestamp("pickupEnd")?.toDate()?.time ?: return null,
            ListingStatus.valueOf(getString("status") ?: return null),
            getString("activeReservationId").orEmpty()
        )
    }
}
