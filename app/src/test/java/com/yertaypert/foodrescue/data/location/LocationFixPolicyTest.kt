package com.yertaypert.foodrescue.data.location

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LocationFixPolicyTest {
    private val current = LocationFix(43.24, 76.89, ageMillis = 5_000L)
    private val lastKnown = LocationFix(43.25, 76.90, ageMillis = 120_000L)

    @Test
    fun freshFixWinsOverLastKnown() {
        assertEquals(current, selectLocationFix(current, lastKnown, fallbackMaxAgeMillis = 600_000L))
    }

    @Test
    fun recentLastKnownIsUsedWhenFreshFixIsMissing() {
        assertEquals(lastKnown, selectLocationFix(null, lastKnown, fallbackMaxAgeMillis = 600_000L))
    }

    @Test
    fun staleLastKnownIsRejected() {
        assertNull(selectLocationFix(null, lastKnown.copy(ageMillis = 600_001L), fallbackMaxAgeMillis = 600_000L))
    }

    @Test
    fun negativeAgeIsRejected() {
        assertNull(selectLocationFix(null, lastKnown.copy(ageMillis = -1L), fallbackMaxAgeMillis = 600_000L))
    }

    @Test
    fun noFixReturnsNull() {
        assertNull(selectLocationFix(null, null, fallbackMaxAgeMillis = 600_000L))
    }
}
