package com.yertaypert.foodrescue.data.repository

import com.google.firebase.Timestamp
import com.yertaypert.foodrescue.domain.repository.ListingUnavailableException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class PickupTimestampsTest {
    private val start = Timestamp(1_800_000_000L, 123_456_789)
    private val end = Timestamp(1_800_003_600L, 987_654_321)

    @Test fun missingStartMakesListingUnavailable() {
        assertThrows(ListingUnavailableException::class.java) { PickupTimestamps(null, end) }
    }

    @Test fun missingEndMakesListingUnavailable() {
        assertThrows(ListingUnavailableException::class.java) { PickupTimestamps(start, null) }
    }

    @Test fun reservationKeepsOriginalTimestampPrecision() {
        val window = PickupTimestamps(start, end)
        assertEquals(start, window.start)
        assertEquals(end, window.end)
    }
}
