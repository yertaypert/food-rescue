package com.yertaypert.foodrescue.presentation.screens

import com.yertaypert.foodrescue.domain.model.Reservation
import com.yertaypert.foodrescue.domain.model.ReservationStatus
import com.yertaypert.foodrescue.domain.model.remainingPickupMinutes
import com.yertaypert.foodrescue.presentation.util.PickupDuration
import com.yertaypert.foodrescue.presentation.util.pickupDurationParts
import org.junit.Assert.assertEquals
import org.junit.Test

class ActivityCountdownTest {
    private val reservation = Reservation(
        id = "reservation",
        listingId = "listing",
        title = "Bread",
        giverName = "Bakery",
        pickupStartMillis = 120 * MINUTE,
        pickupEndMillis = 150 * MINUTE,
        status = ReservationStatus.Reserved,
        updatedAtMillis = 0
    )

    private fun duration(now: Long) = pickupDurationParts(
        remainingPickupMinutes(reservation.pickupEndMillis, now)
    )

    @Test
    fun countsDownToTheDeadlineBeforeAndDuringTheWindow() {
        assertEquals(PickupDuration(1, 15), duration(75 * MINUTE))
        assertEquals(PickupDuration(0, 30), duration(120 * MINUTE))
        assertEquals(PickupDuration(0, 29), duration(121 * MINUTE))
    }

    @Test
    fun roundsUpToTheNextWholeMinute() {
        val oneHourBefore = reservation.pickupEndMillis - 60 * MINUTE
        assertEquals(PickupDuration(1, 1), duration(oneHourBefore - 1))
        assertEquals(PickupDuration(1, 0), duration(oneHourBefore))
        assertEquals(PickupDuration(0, 59), duration(oneHourBefore + MINUTE))
        assertEquals(PickupDuration(0, 1), duration(reservation.pickupEndMillis - 1))
    }

    @Test
    fun reservationExpiresAtTheSameDeadline() {
        assertEquals(ReservationStatus.Reserved, reservation.statusAt(reservation.pickupEndMillis - 1))
        assertEquals(ReservationStatus.Expired, reservation.statusAt(reservation.pickupEndMillis))
    }

    private companion object {
        const val MINUTE = 60_000L
    }
}
