package com.yertaypert.foodrescue.presentation.components

import com.yertaypert.foodrescue.presentation.screens.PickupPublishTimes
import com.yertaypert.foodrescue.presentation.screens.pickupPublishTimes
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PickupWindowSelectionTest {
    private val date = LocalDate.of(2026, 12, 16)
    private val zone = ZoneId.of("Asia/Almaty")
    private val publishedAt = epochMillis("2026-12-16T08:05:19.123Z")

    @Test
    fun deadlinesRoundUpAndDefaultToSecondChip() {
        val now = date.atTime(13, 5)
        val expected = listOf(14, 15, 18, 21).map { date.atTime(it, 0) }

        assertEquals(expected, pickupDeadlineOptions(now))
        assertEquals(PickupWindowSelection(expected[1]), defaultPickupWindow(now))
        assertEquals(date.atTime(14, 0), pickupDeadlineOptions(date.atTime(13, 30)).first())
        assertEquals(date.atTime(15, 0), pickupDeadlineOptions(date.atTime(13, 30, 1)).first())
    }

    @Test
    fun deadlinesDeduplicateAndDropEarlierPresets() {
        assertEquals(listOf(18, 19, 21).map { date.atTime(it, 0) }, pickupDeadlineOptions(date.atTime(17, 5)))
        assertEquals(listOf(20, 21).map { date.atTime(it, 0) }, pickupDeadlineOptions(date.atTime(19, 5)))
    }

    @Test
    fun closingTimeIsInclusiveAndFallsBackToTomorrowAfterCutoff() {
        val last = date.atTime(21, 0)
        val cutoff = date.atTime(20, 30)
        val tomorrow = date.plusDays(1)
        assertEquals(listOf(last), pickupDeadlineOptions(cutoff))
        assertEquals(PickupWindowSelection(last), defaultPickupWindow(cutoff))
        assertEquals(listOf(10, 14).map { tomorrow.atTime(it, 0) }, pickupDeadlineOptions(cutoff.plusSeconds(1)))
        assertEquals(PickupWindowSelection(tomorrow.atTime(14, 0)), defaultPickupWindow(date.atTime(23, 50)))
    }

    @Test
    fun todayNeedsAtLeastOneFullHalfHourAndTomorrowStartsAtSeven() {
        assertEquals(7 * 60, firstScheduleMinute(date, date.atTime(6, 45)))
        assertEquals(14 * 60, firstScheduleMinute(date, date.atTime(13, 30, 1)))
        assertEquals(22 * 60 + 30, firstScheduleMinute(date, date.atTime(22, 30)))
        assertNull(firstScheduleMinute(date, date.atTime(22, 30, 1)))
        assertEquals(7 * 60, firstScheduleMinute(date.plusDays(1), date.atTime(23, 0)))
        assertNull(firstScheduleMinute(date.minusDays(1), date.atTime(7, 0)))
    }

    @Test
    fun immediateWindowUsesTheTimeOfSubmissionAndKeepsItsDeadline() {
        val end = date.atTime(15, 0)
        val expectedEnd = epochMillis("2026-12-16T10:00:00Z")

        assertEquals(PickupPublishTimes.Valid(publishedAt, expectedEnd), pickupPublishTimes(null, end, zone, publishedAt))
    }

    @Test
    fun publishingClampsPastCustomStartAndPreservesFutureCustomStart() {
        val end = date.atTime(15, 0)
        val expectedEnd = epochMillis("2026-12-16T10:00:00Z")
        val expectedFutureStart = epochMillis("2026-12-16T09:00:00Z")

        assertEquals(
            PickupPublishTimes.Valid(publishedAt, expectedEnd),
            pickupPublishTimes(date.atTime(13, 0), end, zone, publishedAt)
        )
        assertEquals(
            PickupPublishTimes.Valid(expectedFutureStart, expectedEnd),
            pickupPublishTimes(date.atTime(14, 0), end, zone, publishedAt)
        )
    }

    @Test
    fun expiredDeadlineIsRejectedForBothSelectionTypes() {
        val end = date.atTime(15, 0)
        val atDeadline = epochMillis("2026-12-16T10:00:00Z")

        assertEquals(PickupPublishTimes.Expired, pickupPublishTimes(null, end, zone, atDeadline))
        assertEquals(
            PickupPublishTimes.Expired,
            pickupPublishTimes(date.atTime(14, 0), end, zone, atDeadline + 1)
        )
    }

    @Test
    fun ambiguousAndMissingLocalTimesAreRejected() {
        val dstZone = ZoneId.of("America/New_York")
        val ambiguous = LocalDateTime.of(2026, 11, 1, 1, 30)
        val missing = LocalDateTime.of(2026, 3, 8, 2, 30)

        assertEquals(PickupPublishTimes.InvalidLocalTime, pickupPublishTimes(null, ambiguous, dstZone, 0))
        assertEquals(PickupPublishTimes.InvalidLocalTime, pickupPublishTimes(missing, missing.plusHours(2), dstZone, 0))
    }

    private fun epochMillis(utc: String): Long = Instant.parse(utc).toEpochMilli()
}
