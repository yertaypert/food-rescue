package com.yertaypert.foodrescue.presentation.screens

import com.yertaypert.foodrescue.domain.model.Listing
import com.yertaypert.foodrescue.presentation.util.dayLabelString
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val timeFormat = DateTimeFormatter.ofPattern("HH:mm", Locale.ROOT)

internal fun Listing.detailPickupWindowLabel(
    now: Long,
    todayLabel: String,
    tomorrowLabel: String,
    zone: ZoneId = ZoneId.systemDefault()
): String {
    if (pickupEndMillis == Long.MAX_VALUE) return pickupWindow

    val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
    val start = Instant.ofEpochMilli(pickupStartMillis).atZone(zone)
    val end = Instant.ofEpochMilli(pickupEndMillis).atZone(zone)
    val startDate = start.toLocalDate()
    val endDate = end.toLocalDate()
    val startTime = timeFormat.format(start)
    val endTime = timeFormat.format(end)
    val startDay = dayLabelString(startDate, today, todayLabel, tomorrowLabel)
    return if (startDate == endDate) {
        "$startDay, $startTime–$endTime"
    } else {
        "$startDay $startTime – ${dayLabelString(endDate, today, todayLabel, tomorrowLabel)} $endTime"
    }
}
