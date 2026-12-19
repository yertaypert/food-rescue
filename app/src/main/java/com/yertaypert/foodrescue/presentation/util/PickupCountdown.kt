package com.yertaypert.foodrescue.presentation.util

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.yertaypert.foodrescue.R
import com.yertaypert.foodrescue.domain.model.Reservation
import com.yertaypert.foodrescue.domain.model.remainingPickupMinutes

internal data class PickupDuration(val hours: Int, val minutes: Int)

internal fun pickupDurationParts(minutesLeft: Int): PickupDuration =
    PickupDuration(hours = minutesLeft / 60, minutes = minutesLeft % 60)

@Composable
internal fun pickupDurationLabel(minutesLeft: Int): String {
    val duration = pickupDurationParts(minutesLeft)
    return if (duration.hours == 0) stringResource(R.string.duration_minutes, duration.minutes)
    else stringResource(R.string.duration_hours_minutes, duration.hours, duration.minutes)
}

@Composable
internal fun Reservation.activityCountdownLabel(now: Long): String =
    stringResource(R.string.feed_ends_in,
        pickupDurationLabel(remainingPickupMinutes(pickupEndMillis, now)))
