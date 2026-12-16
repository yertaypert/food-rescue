package com.yertaypert.foodrescue.presentation.components

import org.junit.Assert.assertEquals
import org.junit.Test

class EndingSoonCountdownTest {
    @Test
    fun showsOnlyMinutesBelowAnHour() {
        assertEquals("0 min", endingSoonCountdownLabel(0))
        assertEquals("9 min", endingSoonCountdownLabel(9))
        assertEquals("59 min", endingSoonCountdownLabel(59))
    }

    @Test
    fun showsHoursAndRemainingMinutesFromOneHour() {
        assertEquals("1 h 0 min", endingSoonCountdownLabel(60))
        assertEquals("1 h 1 min", endingSoonCountdownLabel(61))
        assertEquals("2 h 0 min", endingSoonCountdownLabel(120))
        assertEquals("7 h 28 min", endingSoonCountdownLabel(448))
    }
}
