package com.yertaypert.foodrescue.presentation.util

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.yertaypert.foodrescue.R
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

private val shortDateFormat = DateTimeFormatter.ofPattern("d MMM", Locale.ENGLISH)

@Composable
internal fun dayLabel(date: LocalDate, today: LocalDate): String = when (date) {
    today -> stringResource(R.string.common_today)
    today.plusDays(1) -> stringResource(R.string.common_tomorrow)
    else -> shortDateFormat.format(date)
}

internal fun dayLabelString(
    date: LocalDate,
    today: LocalDate,
    todayLabel: String,
    tomorrowLabel: String
): String = when (date) {
    today -> todayLabel
    today.plusDays(1) -> tomorrowLabel
    else -> shortDateFormat.format(date)
}
