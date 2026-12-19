package com.yertaypert.foodrescue.presentation.components

import com.yertaypert.foodrescue.presentation.util.PickupDuration
import com.yertaypert.foodrescue.presentation.util.pickupDurationParts
import org.junit.Assert.assertEquals
import org.junit.Test

class EndingSoonCountdownTest {
    @Test
    fun showsOnlyMinutesBelowAnHour() {
        assertEquals(PickupDuration(0, 0), pickupDurationParts(0))
        assertEquals(PickupDuration(0, 9), pickupDurationParts(9))
        assertEquals(PickupDuration(0, 59), pickupDurationParts(59))
    }

    @Test
    fun showsHoursAndRemainingMinutesFromOneHour() {
        assertEquals(PickupDuration(1, 0), pickupDurationParts(60))
        assertEquals(PickupDuration(1, 1), pickupDurationParts(61))
        assertEquals(PickupDuration(2, 0), pickupDurationParts(120))
        assertEquals(PickupDuration(7, 28), pickupDurationParts(448))
    }
}
