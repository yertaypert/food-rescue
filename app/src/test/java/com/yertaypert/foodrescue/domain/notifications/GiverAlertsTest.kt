package com.yertaypert.foodrescue.domain.notifications

import com.yertaypert.foodrescue.domain.model.ListingStatus
import org.junit.Assert.assertEquals
import org.junit.Test

class GiverAlertsTest {
    private val reserved = GiverListing("Bread", 100, ListingStatus.Reserved, "first")
    private val available = reserved.copy(status = ListingStatus.Available, reservationId = "")

    @Test fun initialSyncAndRestartsAreSilent() {
        assertEquals(GiverChange.Baseline, reserved.change(null, 10, false))
        assertEquals(GiverChange.Unchanged, reserved.change("first", 20, true))
    }

    @Test fun bookingAndCancellationNotifyOnce() {
        assertEquals(GiverChange.Reserved, reserved.change(null, 10, true))
        assertEquals(GiverChange.Unchanged, reserved.change("first", 20, true))
        assertEquals(GiverChange.Cancelled, available.change("first", 30, true))
        assertEquals(GiverChange.Clear, available.change(null, 40, true))
    }

    @Test fun rebookingBetweenChecksOnlyReportsTheLatestReservation() {
        val next = reserved.copy(reservationId = "second")
        assertEquals(GiverChange.Reserved, next.change("first", 20, true))
        assertEquals(GiverChange.Unchanged, next.change("second", 30, true))
    }

    @Test fun terminalStatusesDoNotIndicateCancellation() {
        for (status in listOf(ListingStatus.PickedUp, ListingStatus.Withdrawn)) {
            assertEquals(GiverChange.Clear, available.copy(status = status).change("first", 50, true))
        }
    }

    @Test fun expiredOrInvalidReservationsNeverNotify() {
        assertEquals(GiverChange.Clear, reserved.change(null, 100, true))
        assertEquals(GiverChange.Clear, available.change("first", 101, true))
        assertEquals(GiverChange.Clear, reserved.copy(reservationId = "").change(null, 10, true))
    }
}
