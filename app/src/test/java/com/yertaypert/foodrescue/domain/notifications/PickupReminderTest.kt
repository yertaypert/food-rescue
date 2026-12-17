package com.yertaypert.foodrescue.domain.notifications

import com.yertaypert.foodrescue.domain.model.Reservation
import com.yertaypert.foodrescue.domain.model.ReservationStatus
import org.junit.Assert.assertEquals
import org.junit.Test

class PickupReminderTest {
    private val minute = 60_000L
    private val pickup = Reservation(
        "reservation", "listing", "Pastries", "Bakery", 0, 60 * minute,
        ReservationStatus.Reserved, 0
    )

    @Test fun longWindowSchedulesFifteenMinutesBeforeEnd() {
        assertEquals(45 * minute, pickup.reminderAt)
        assertEquals(ReminderAction.Schedule, pickup.reminderAction(0))
    }

    @Test fun shortWindowSchedulesAtOpening() {
        val short = pickup.copy(pickupStartMillis = 50 * minute)
        assertEquals(50 * minute, short.reminderAt)
        assertEquals(ReminderAction.Schedule, short.reminderAction(49 * minute))
    }

    @Test fun lateBookingNeverAlerts() {
        val late = pickup.copy(updatedAtMillis = 46 * minute)
        assertEquals(ReminderAction.Cancel, late.reminderAction(47 * minute))
    }

    @Test fun delayedWorkCanRunButMustNotBeRescheduled() {
        assertEquals(ReminderAction.KeepPending, pickup.reminderAction(45 * minute))
        assertEquals(ReminderAction.KeepPending, pickup.reminderAction(60 * minute - 1))
        assertEquals(ReminderAction.Cancel, pickup.reminderAction(60 * minute))
    }

    @Test fun finishedPickupsCancelEvenBeforeReminderTime() {
        for (status in listOf(ReservationStatus.PickedUp, ReservationStatus.Cancelled, ReservationStatus.Expired)) {
            assertEquals(ReminderAction.Cancel, pickup.copy(status = status).reminderAction(minute))
        }
    }
}
