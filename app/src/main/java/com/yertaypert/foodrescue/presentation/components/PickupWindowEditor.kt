package com.yertaypert.foodrescue.presentation.components

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import com.yertaypert.foodrescue.presentation.theme.Spacing
import java.io.Serializable
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlin.math.roundToInt

internal data class PickupWindowSelection(
    val end: LocalDateTime,
    val start: LocalDateTime? = null
) : Serializable

internal fun pickupDeadlineOptions(now: LocalDateTime): List<LocalDateTime> {
    val afterLeadTime = now.plusMinutes(30)
    val fullHour = afterLeadTime.truncatedTo(ChronoUnit.HOURS)
    val first = if (afterLeadTime == fullHour) fullHour else fullHour.plusHours(1)
    val today = now.toLocalDate()
    val last = today.atTime(21, 0)
    if (first > last) {
        val tomorrow = today.plusDays(1)
        return listOf(tomorrow.atTime(10, 0), tomorrow.atTime(14, 0))
    }
    return listOf(first, first.plusHours(1), today.atTime(18, 0), last)
        .filter { it in first..last }
        .distinct()
        .sorted()
}

internal fun defaultPickupWindow(now: LocalDateTime): PickupWindowSelection {
    val deadlines = pickupDeadlineOptions(now)
    return PickupWindowSelection(deadlines.getOrElse(1) { deadlines.first() })
}

private const val FIRST_MINUTE = 7 * 60
private const val LAST_MINUTE = 23 * 60
private const val HALF_HOUR = 30

internal fun firstScheduleMinute(date: LocalDate, now: LocalDateTime): Int? {
    val today = now.toLocalDate()
    if (date == today.plusDays(1)) return FIRST_MINUTE
    if (date != today) return null

    val time = now.toLocalTime()
    val floor = time.toSecondOfDay() / (HALF_HOUR * 60) * HALF_HOUR
    val next = if (time == scheduleTime(floor)) floor else floor + HALF_HOUR
    return maxOf(FIRST_MINUTE, next).takeIf { it <= LAST_MINUTE - HALF_HOUR }
}

private fun scheduleTime(minute: Int): LocalTime = LocalTime.of(minute / 60, minute % 60)

private val timeLabel = DateTimeFormatter.ofPattern("HH:mm", Locale.ROOT)
private val dateLabel = DateTimeFormatter.ofPattern("d MMM", Locale.ENGLISH)

private fun LocalDate.dayLabel(today: LocalDate): String = when (this) {
    today -> "Today"
    today.plusDays(1) -> "Tomorrow"
    else -> format(dateLabel)
}

private fun PickupWindowSelection.summary(today: LocalDate): String {
    val day = end.toLocalDate().dayLabel(today)
    val time = end.format(timeLabel)
    return when {
        start != null -> "$day, ${start.format(timeLabel)}–$time"
        end.toLocalDate() == today -> "Today, now until $time"
        else -> "Now until ${day.lowercase(Locale.ENGLISH)} $time"
    }
}

@Composable
internal fun PickupWindowEditor(
    selection: PickupWindowSelection?,
    now: LocalDateTime,
    enabled: Boolean,
    onChange: (PickupWindowSelection) -> Unit
) {
    var showSchedule by rememberSaveable { mutableStateOf(false) }
    val focusManager = LocalFocusManager.current
    val today = now.toLocalDate()

    Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        Text("Pick up until", style = MaterialTheme.typography.titleSmall)
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()).selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(Spacing.xs)
        ) {
            pickupDeadlineOptions(now).forEach { deadline ->
                val time = deadline.format(timeLabel)
                FilterChip(
                    selected = selection?.start == null && selection?.end == deadline,
                    enabled = enabled,
                    onClick = {
                        focusManager.clearFocus()
                        onChange(PickupWindowSelection(deadline))
                    },
                    label = { Text(if (deadline.toLocalDate() == today) time else "Tomorrow $time") }
                )
            }
        }
        Text(
            selection?.summary(today) ?: "Pick a pickup end time",
            style = MaterialTheme.typography.bodyMedium
        )
        TextButton(enabled = enabled, onClick = {
            focusManager.clearFocus()
            showSchedule = true
        }) { Text("Schedule later") }
    }

    if (showSchedule) {
        PickupScheduleSheet(now, selection, onDismiss = { showSchedule = false }) {
            onChange(it)
            showSchedule = false
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PickupScheduleSheet(
    now: LocalDateTime,
    selection: PickupWindowSelection?,
    onDismiss: () -> Unit,
    onApply: (PickupWindowSelection) -> Unit
) {
    val today = now.toLocalDate()
    val tomorrow = today.plusDays(1)
    val savedStart = selection?.start
    var date by rememberSaveable {
        mutableStateOf(
            savedStart?.toLocalDate()?.takeIf { firstScheduleMinute(it, now) != null }
                ?: if (firstScheduleMinute(today, now) != null) today else tomorrow
        )
    }
    var startMinute by rememberSaveable {
        mutableIntStateOf(
            if (savedStart?.toLocalDate() == date) savedStart.toLocalTime().toSecondOfDay() / 60
            else firstScheduleMinute(date, now) ?: FIRST_MINUTE
        )
    }
    var endMinute by rememberSaveable {
        mutableIntStateOf(
            if (savedStart?.toLocalDate() == date) {
                selection.end.toLocalTime().toSecondOfDay() / 60
            } else {
                minOf(startMinute + 60, LAST_MINUTE)
            }
        )
    }
    val earliest = firstScheduleMinute(date, now)
    val start = startMinute.coerceIn(earliest ?: FIRST_MINUTE, LAST_MINUTE - HALF_HOUR)
    val end = endMinute.coerceIn(start + HALF_HOUR, LAST_MINUTE)

    fun selectDate(day: LocalDate, minimum: Int) {
        if (date == day) return
        date = day
        startMinute = start.coerceAtLeast(minimum)
        endMinute = end.coerceAtLeast(startMinute + HALF_HOUR)
    }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(Spacing.md),
            verticalArrangement = Arrangement.spacedBy(Spacing.sm)
        ) {
            Text("Schedule later", style = MaterialTheme.typography.titleLarge)
            Row(
                modifier = Modifier.selectableGroup(),
                horizontalArrangement = Arrangement.spacedBy(Spacing.sm)
            ) {
                val todayMinimum = firstScheduleMinute(today, now)
                FilterChip(
                    selected = date == today, enabled = todayMinimum != null,
                    onClick = { todayMinimum?.let { selectDate(today, it) } },
                    label = { Text("Today") }
                )
                FilterChip(
                    selected = date == tomorrow,
                    onClick = { selectDate(tomorrow, FIRST_MINUTE) },
                    label = { Text("Tomorrow") }
                )
            }
            if (earliest != null) {
                val startText = scheduleTime(start).format(timeLabel)
                val endText = scheduleTime(end).format(timeLabel)
                Text("$startText–$endText", style = MaterialTheme.typography.headlineSmall)
                RangeSlider(
                    value = start.toFloat()..end.toFloat(),
                    valueRange = FIRST_MINUTE.toFloat()..LAST_MINUTE.toFloat(),
                    steps = (LAST_MINUTE - FIRST_MINUTE) / HALF_HOUR - 1,
                    colors = SliderDefaults.colors(
                        inactiveTrackColor = MaterialTheme.colorScheme.outlineVariant,
                        inactiveTickColor = MaterialTheme.colorScheme.onSurfaceVariant
                    ),
                    onValueChange = { range ->
                        val requestedStart = range.start.roundToInt()
                        val requestedEnd = range.endInclusive.roundToInt()
                        if (requestedStart != start) {
                            startMinute = requestedStart.coerceIn(earliest, end - HALF_HOUR)
                            endMinute = end
                        } else {
                            startMinute = start
                            endMinute = requestedEnd.coerceIn(start + HALF_HOUR, LAST_MINUTE)
                        }
                    }
                )
            } else {
                Text("Choose an available day.")
            }
            Button(
                enabled = earliest != null,
                modifier = Modifier.fillMaxWidth(),
                onClick = {
                    val minimum = firstScheduleMinute(date, LocalDateTime.now())
                    if (minimum != null && start >= minimum) {
                        onApply(PickupWindowSelection(date.atTime(scheduleTime(end)), date.atTime(scheduleTime(start))))
                    }
                }
            ) { Text("Done") }
        }
    }
}
