package com.yertaypert.foodrescue.presentation.screens

import com.yertaypert.foodrescue.domain.model.Reservation
import com.yertaypert.foodrescue.domain.model.ReservationStatus
import com.yertaypert.foodrescue.presentation.util.activityCountdownLabel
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

    @Test
    fun countsDownToTheDeadlineBeforeAndDuringTheWindow() {
        assertEquals("Ends in 1 h 15 min", reservation.activityCountdownLabel(75 * MINUTE))
        assertEquals("Ends in 30 min", reservation.activityCountdownLabel(120 * MINUTE))
        assertEquals("Ends in 29 min", reservation.activityCountdownLabel(121 * MINUTE))
    }

    @Test
    fun roundsUpToTheNextWholeMinute() {
        val oneHourBefore = reservation.pickupEndMillis - 60 * MINUTE
        assertEquals("Ends in 1 h 1 min", reservation.activityCountdownLabel(oneHourBefore - 1))
        assertEquals("Ends in 1 h 0 min", reservation.activityCountdownLabel(oneHourBefore))
        assertEquals("Ends in 59 min", reservation.activityCountdownLabel(oneHourBefore + MINUTE))
        assertEquals("Ends in 1 min", reservation.activityCountdownLabel(reservation.pickupEndMillis - 1))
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
