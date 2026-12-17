package com.yertaypert.foodrescue.domain.notifications

import com.yertaypert.foodrescue.domain.model.Listing
import com.yertaypert.foodrescue.domain.model.ListingStatus
import com.yertaypert.foodrescue.domain.model.Reservation
import com.yertaypert.foodrescue.domain.model.ReservationStatus

enum class NotificationType {
    NewReservation, Confirmed, Cancelled, Completed, Reminder, Missed, ListingExpired
}

data class InboxNotification(
    val id: String,
    val type: NotificationType,
    val title: String,
    val time: Long,
    val targetId: String,
    val isRead: Boolean
)

data class InboxHistory(
    val reservations: List<Reservation>,
    val listings: List<Listing>,
    val readIds: Set<String>
) {
    fun events(business: Boolean, now: Long): List<InboxNotification> {
        val events = mutableMapOf<String, InboxNotification>()
        fun add(sourceId: String, type: NotificationType, title: String, time: Long, target: String) {
            if (time <= 0 || time > now) return
            val id = "${type.name}_$sourceId"
            events[id] = InboxNotification(id, type, title, time, target, id in readIds)
        }

        for (reservation in reservations) with(reservation) {
            val target = if (business) listingId else id
            // Legacy active records have only the original write time. Finishing overwrites it.
            val booked = createdAtMillis ?: updatedAtMillis.takeIf { status == ReservationStatus.Reserved }
            if (booked != null && booked > 0) {
                val type = if (business) NotificationType.NewReservation else NotificationType.Confirmed
                add(id, type, title, booked, target)
                if (!business && booked <= reminderAt &&
                    (status == ReservationStatus.Reserved || updatedAtMillis > reminderAt)
                ) {
                    add(id, NotificationType.Reminder, title, reminderAt, target)
                }
            }
            when (statusAt(now)) {
                ReservationStatus.Cancelled -> add(id, NotificationType.Cancelled, title, updatedAtMillis, target)
                ReservationStatus.PickedUp -> add(id, NotificationType.Completed, title, updatedAtMillis, target)
                ReservationStatus.Expired -> add(id, NotificationType.Missed, title, pickupEndMillis, target)
                ReservationStatus.Reserved -> Unit
            }
        }
        if (business) for (listing in listings) {
            if (listing.status == ListingStatus.Available) {
                add(listing.id, NotificationType.ListingExpired, listing.title, listing.pickupEndMillis, listing.id)
            }
        }
        return events.values.sortedWith(compareByDescending<InboxNotification> { it.time }.thenBy { it.id })
    }
}
