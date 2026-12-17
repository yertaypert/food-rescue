package com.yertaypert.foodrescue.data.notifications

import android.app.NotificationManager
import android.content.Context
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import com.yertaypert.foodrescue.domain.model.Reservation
import com.yertaypert.foodrescue.domain.notifications.PickupReminderScheduler
import com.yertaypert.foodrescue.domain.notifications.ReminderAction
import com.yertaypert.foodrescue.domain.notifications.reminderAction
import com.yertaypert.foodrescue.domain.notifications.reminderAt
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.TimeUnit
import javax.inject.Inject

private const val PREFIX = "pickup-reminder:"
internal fun reminderKey(uid: String, id: String) = "$PREFIX$uid:$id"

class WorkPickupReminderScheduler @Inject constructor(
    @ApplicationContext context: Context
) : PickupReminderScheduler {
    private val work = WorkManager.getInstance(context)
    private val notifications = context.getSystemService(NotificationManager::class.java)

    override suspend fun onAccountChanged(uid: String?) = withContext(Dispatchers.IO) {
        val current = uid?.let { reminderKey(it, "") }
        pendingKeys().filter { current == null || !it.startsWith(current) }.forEach(::cancel)
    }

    override suspend fun reconcile(uid: String, reservations: List<Reservation>) = withContext(Dispatchers.IO) {
        val pending = pendingKeys()
        val now = System.currentTimeMillis()
        for (reservation in reservations) {
            val key = reminderKey(uid, reservation.id)
            when (reservation.reminderAction(now)) {
                ReminderAction.Cancel -> if (key in pending) cancel(key)
                ReminderAction.KeepPending -> Unit
                ReminderAction.Schedule -> if (key !in pending) {
                    val request = OneTimeWorkRequestBuilder<PickupReminderWorker>()
                        .addTag(PREFIX)
                        .addTag(key)
                        .setInputData(workDataOf("uid" to uid, "id" to reservation.id,
                            "deadline" to reservation.pickupEndMillis))
                        .setInitialDelay(reservation.reminderAt - now, TimeUnit.MILLISECONDS)
                        .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                        .build()
                    work.enqueueUniqueWork(key, ExistingWorkPolicy.KEEP, request).result.get()
                }
            }
        }
    }

    private fun pendingKeys(): Set<String> = buildSet {
        for (info in work.getWorkInfosByTag(PREFIX).get()) {
            if (!info.state.isFinished) addAll(info.tags.filter { it != PREFIX && it.startsWith(PREFIX) })
        }
        for (notification in notifications.activeNotifications) {
            notification.tag?.takeIf { it.startsWith(PREFIX) }?.let(::add)
        }
    }

    private fun cancel(key: String) {
        work.cancelUniqueWork(key).result.get()
        notifications.cancel(key, REMINDER_ID)
    }
}
