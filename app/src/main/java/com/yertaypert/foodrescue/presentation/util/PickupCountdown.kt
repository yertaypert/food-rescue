package com.yertaypert.foodrescue.presentation.util

import com.yertaypert.foodrescue.domain.model.Reservation
import com.yertaypert.foodrescue.domain.model.remainingPickupMinutes

internal fun pickupDurationLabel(minutesLeft: Int): String {
    val hours = minutesLeft / 60
    val minutes = minutesLeft % 60
    return if (hours == 0) "$minutes min" else "$hours h $minutes min"
}

internal fun Reservation.activityCountdownLabel(now: Long): String =
    "Ends in ${pickupDurationLabel(remainingPickupMinutes(pickupEndMillis, now))}"
