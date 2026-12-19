package com.yertaypert.foodrescue.presentation.screens

import com.yertaypert.foodrescue.domain.model.Category
import com.yertaypert.foodrescue.domain.model.Listing
import java.time.LocalDateTime
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Test

class DetailPickupWindowTest {
    private val zone = ZoneId.of("Asia/Almaty")
    private val now = millis("2026-12-16T12:00")
    private val listing = Listing(
        id = "1",
        title = "Bread",
        giverName = "Bakery",
        distanceKm = null,
        category = Category.Bakery,
        minutesLeft = 0,
        description = "One portion",
        pickupWindow = "18:00 – 19:30"
    )

    @Test
    fun showsTheDayOnceForTodayAndTomorrow() {
        assertEquals("Today, 18:00–19:30", label("2026-12-16T18:00", "2026-12-16T19:30"))
        assertEquals("Tomorrow, 18:00–19:30", label("2026-12-17T18:00", "2026-12-17T19:30"))
    }

    @Test
    fun labelsBothDaysWhenTheWindowSpansMidnight() {
        assertEquals(
            "Today 23:30 – Tomorrow 00:30",
            label("2026-12-16T23:30", "2026-12-17T00:30")
        )
    }

    @Test
    fun usesShortDatesForLaterDays() {
        assertEquals("18 Dec, 18:00–19:30", label("2026-12-18T18:00", "2026-12-18T19:30"))
    }

    @Test
    fun updatesTheDayLabelsAfterMidnight() {
        val overnight = listing.copy(
            pickupStartMillis = millis("2026-12-16T23:30"),
            pickupEndMillis = millis("2026-12-17T00:30")
        )
        assertEquals(
            "16 Dec 23:30 – Today 00:30",
            overnight.detailPickupWindowLabel(millis("2026-12-17T00:05"), "Today", "Tomorrow", zone)
        )
    }

    @Test
    fun retainsTheSampleWindowWhenTimestampsAreMissing() {
        assertEquals(listing.pickupWindow, listing.detailPickupWindowLabel(now, "Today", "Tomorrow", zone))
    }

    private fun label(start: String, end: String) =
        listing.copy(pickupStartMillis = millis(start), pickupEndMillis = millis(end))
            .detailPickupWindowLabel(now, "Today", "Tomorrow", zone)

    private fun millis(localDateTime: String) =
        LocalDateTime.parse(localDateTime).atZone(zone).toInstant().toEpochMilli()
}
