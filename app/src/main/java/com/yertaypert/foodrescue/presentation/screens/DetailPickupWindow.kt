package com.yertaypert.foodrescue.presentation.screens

import com.yertaypert.foodrescue.domain.model.Listing
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val timeFormat = DateTimeFormatter.ofPattern("HH:mm", Locale.ROOT)
private val dateFormat = DateTimeFormatter.ofPattern("d MMM", Locale.ENGLISH)

internal fun Listing.detailPickupWindowLabel(now: Long, zone: ZoneId = ZoneId.systemDefault()): String {
    if (pickupEndMillis == Long.MAX_VALUE) return pickupWindow

    val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
    val start = Instant.ofEpochMilli(pickupStartMillis).atZone(zone)
    val end = Instant.ofEpochMilli(pickupEndMillis).atZone(zone)
    val startDate = start.toLocalDate()
    val endDate = end.toLocalDate()
    val startTime = timeFormat.format(start)
    val endTime = timeFormat.format(end)
    val startDay = startDate.dayLabel(today)
    return if (startDate == endDate) {
        "$startDay, $startTime–$endTime"
    } else {
        "$startDay $startTime – ${endDate.dayLabel(today)} $endTime"
    }
}

private fun LocalDate.dayLabel(today: LocalDate): String = when (this) {
    today -> "Today"
    today.plusDays(1) -> "Tomorrow"
    else -> dateFormat.format(this)
}
