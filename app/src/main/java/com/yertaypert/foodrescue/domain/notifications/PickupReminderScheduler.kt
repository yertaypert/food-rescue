package com.yertaypert.foodrescue.domain.notifications

import com.yertaypert.foodrescue.domain.model.Reservation
import com.yertaypert.foodrescue.domain.model.ReservationStatus

interface PickupReminderScheduler {
    suspend fun onAccountChanged(uid: String?)
    suspend fun reconcile(uid: String, reservations: List<Reservation>)
}

internal val Reservation.reminderAt: Long
    get() = maxOf(pickupStartMillis, pickupEndMillis - 15 * 60_000L)

internal enum class ReminderAction { Schedule, KeepPending, Cancel }

internal fun Reservation.reminderAction(now: Long): ReminderAction = when {
    statusAt(now) != ReservationStatus.Reserved || updatedAtMillis > reminderAt -> ReminderAction.Cancel
    now < reminderAt -> ReminderAction.Schedule
    // Work may still be waiting for connectivity. Never enqueue a second reminder.
    else -> ReminderAction.KeepPending
}
