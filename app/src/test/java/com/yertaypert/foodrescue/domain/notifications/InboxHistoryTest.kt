package com.yertaypert.foodrescue.domain.notifications

import com.yertaypert.foodrescue.domain.model.Category
import com.yertaypert.foodrescue.domain.model.Listing
import com.yertaypert.foodrescue.domain.model.ListingStatus
import com.yertaypert.foodrescue.domain.model.Reservation
import com.yertaypert.foodrescue.domain.model.ReservationStatus
import com.yertaypert.foodrescue.domain.notifications.NotificationType.*
import com.yertaypert.foodrescue.presentation.screens.NotificationsUiState
import org.junit.Assert.*
import org.junit.Test

class InboxHistoryTest {
    private val booking = Reservation("one", "bread", "Loaf", "Bakery", 1000, 5000,
        ReservationStatus.Reserved, 100, 100)
    private val history = InboxHistory(listOf(booking), emptyList(), emptySet())

    @Test fun rebookingKeepsBothBookingsAndCancellationWithIndependentReadState() {
        val cancelled = booking.copy(status = ReservationStatus.Cancelled, updatedAtMillis = 200)
        val next = booking.copy(id = "two", createdAtMillis = 300, updatedAtMillis = 300)
        val source = history.copy(reservations = listOf(next, cancelled, next))
        val items = source.events(true, 400)
        assertEquals(listOf(NewReservation, Cancelled, NewReservation), items.map { it.type })
        assertTrue(items.all { it.targetId == "bread" })
        val seen = source.copy(readIds = setOf(items.first().id)).events(true, 401)
        assertEquals(listOf(true, false, false), seen.map { it.isRead })
        val unread = NotificationsUiState(items = seen).unreadIds
        assertEquals(2, unread.size)
        val read = source.copy(readIds = unread + items.first().id).events(true, 402)
        assertTrue(NotificationsUiState(items = read).unreadIds.isEmpty())
    }

    @Test fun missedAndReminderFollowDeadlineAndTargetReservation() {
        assertEquals(listOf(Confirmed), history.events(false, 999).map { it.type })
        assertEquals(listOf(Reminder, Confirmed), history.events(false, 1000).map { it.type })
        val ended = history.events(false, 5000)
        assertEquals(listOf(Missed, Reminder, Confirmed), ended.map { it.type })
        assertTrue(ended.all { it.targetId == "one" })
        assertEquals(listOf(Missed, NewReservation), history.events(true, 5000).map { it.type })
    }

    @Test fun longWindowSuppressesEarlyCompletionAndLateBookingReminders() {
        val long = booking.copy(pickupEndMillis = 1_800_000)
        fun types(r: Reservation) = history.copy(reservations = listOf(r)).events(false, 1_000_000).map { it.type }
        assertEquals(listOf(Completed, Confirmed), types(long.copy(status = ReservationStatus.PickedUp, updatedAtMillis = 2000)))
        assertEquals(listOf(Cancelled, Confirmed), types(long.copy(status = ReservationStatus.Cancelled, updatedAtMillis = 500)))
        assertEquals(listOf(Confirmed), types(long.copy(createdAtMillis = 910_000, updatedAtMillis = 910_000)))
        assertEquals(listOf(Completed, Reminder, Confirmed), types(long.copy(status = ReservationStatus.PickedUp, updatedAtMillis = 920_000)))
    }

    @Test fun legacyRecordsUseOnlyKnownTimes() {
        val old = booking.copy(createdAtMillis = null)
        val finished = old.copy(status = ReservationStatus.PickedUp, updatedAtMillis = 1300)
        assertEquals(listOf(Completed), history.copy(reservations = listOf(finished)).events(false, 5000).map { it.type })
        assertEquals(100L, history.copy(reservations = listOf(old)).events(true, 500).single().time)
    }

    @Test fun onlyAvailableExpiredListingsGenerateListingEvents() {
        val listing = Listing("bread", "Loaf", "Bakery", null, Category.Bakery, 0, "", pickupEndMillis = 5000)
        val source = InboxHistory(emptyList(), ListingStatus.entries.map {
            listing.copy(id = it.name, status = it)
        }, emptySet())
        assertTrue(source.events(true, 4999).isEmpty())
        assertTrue(source.events(false, 5000).isEmpty())
        assertEquals(ListingExpired, source.events(true, 5000).single().type)
    }
}
