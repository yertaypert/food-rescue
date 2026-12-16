package com.yertaypert.foodrescue.presentation.components

import com.yertaypert.foodrescue.presentation.util.pickupDurationLabel
import org.junit.Assert.assertEquals
import org.junit.Test

class EndingSoonCountdownTest {
    @Test
    fun showsOnlyMinutesBelowAnHour() {
        assertEquals("0 min", pickupDurationLabel(0))
        assertEquals("9 min", pickupDurationLabel(9))
        assertEquals("59 min", pickupDurationLabel(59))
    }

    @Test
    fun showsHoursAndRemainingMinutesFromOneHour() {
        assertEquals("1 h 0 min", pickupDurationLabel(60))
        assertEquals("1 h 1 min", pickupDurationLabel(61))
        assertEquals("2 h 0 min", pickupDurationLabel(120))
        assertEquals("7 h 28 min", pickupDurationLabel(448))
    }
}
