package com.yertaypert.foodrescue.presentation.screens

import com.yertaypert.foodrescue.domain.location.FeedLocationMode
import com.yertaypert.foodrescue.domain.location.FeedLocationPreference
import com.yertaypert.foodrescue.domain.location.SavedAddress
import com.yertaypert.foodrescue.domain.location.isAlmatyCity
import com.yertaypert.foodrescue.domain.model.Category
import com.yertaypert.foodrescue.domain.model.Listing
import com.yertaypert.foodrescue.domain.model.LocationData
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FeedLocationTest {
    private val savedAddress = LocationData(43.24, 76.94, "Saved address")
    private val preference = FeedLocationPreference(addresses = listOf(SavedAddress("saved", savedAddress)), selectedId = "saved")
    private val deviceFix = LocationData(43.25, 76.95, "Current location")

    @Test
    fun allAlmatyIgnoresSavedOrigin() {
        val state = FeedLocationUiState(preference)

        assertEquals(FeedLocationMode.AllAlmaty, state.activeMode)
        assertNull(state.activeLocation)
    }

    @Test
    fun currentLocationFallsBackToSavedAddressWhenThereIsNoFix() {
        val state = FeedLocationUiState(
            preference = preference.copy(mode = FeedLocationMode.Current),
            deviceStatus = DeviceLocationStatus.NoFix
        )

        assertEquals(FeedLocationMode.SavedAddress, state.activeMode)
        assertEquals(savedAddress, state.activeLocation)
        assertEquals(deviceFix, state.copy(
            deviceStatus = DeviceLocationStatus.Ready,
            deviceFix = deviceFix
        ).activeLocation)
    }

    @Test
    fun unsuccessfulRefreshCannotKeepAnOldFixActive() {
        for (status in listOf(DeviceLocationStatus.Denied, DeviceLocationStatus.ServicesOff, DeviceLocationStatus.NoFix)) {
            val state = FeedLocationUiState(preference.copy(mode = FeedLocationMode.Current), status, deviceFix)
            assertEquals(FeedLocationMode.SavedAddress, state.activeMode)
            assertEquals(savedAddress, state.activeLocation)
        }
    }

    @Test
    fun currentLocationStaysSelectedWhileFirstFixIsPending() {
        val state = FeedLocationUiState(
            preference = preference.copy(mode = FeedLocationMode.Current),
            deviceStatus = DeviceLocationStatus.Pending
        )

        assertEquals(FeedLocationMode.Current, state.activeMode)
        assertNull(state.activeLocation)
    }

    @Test
    fun currentLocationFallsBackToCityWhenThereIsNoSavedAddress() {
        val state = FeedLocationUiState(
            preference = FeedLocationPreference(FeedLocationMode.Current),
            deviceStatus = DeviceLocationStatus.Denied
        )

        assertEquals(FeedLocationMode.AllAlmaty, state.activeMode)
        assertNull(state.activeLocation)
    }

    @Test
    fun cityRecognitionSupportsExistingLabelsAndExcludesRegionAndOtherCities() {
        listOf("Almaty", " almaty CITY ", "Алматы", "Алма-Ата").forEach {
            assertTrue(it, isAlmatyCity(it))
        }
        listOf("Almaty Region", "Алматинская область", "Astana").forEach {
            assertFalse(it, isAlmatyCity(it))
        }
    }

    @Test
    fun feedOrdersByDistanceThenDeadlineAndKeepsEndingSoonInDeadlineOrder() {
        fun listing(id: String, deadline: Long, area: String = "Almaty") = Listing(
            id = id,
            title = id,
            giverName = "Donor",
            distanceKm = null,
            category = Category.Bakery,
            minutesLeft = 0,
            description = "Description",
            area = area,
            pickupEndMillis = deadline
        )
        val listings = listOf(
            listing("near-later", 500),
            listing("unknown", 200),
            listing("farther", 300),
            listing("near-sooner", 400, "Алматы"),
            listing("outside", 250, "Astana"),
            listing("expired", 99)
        )
        val distances = mapOf("near-later" to 1.0, "near-sooner" to 1.0, "farther" to 6.0)
        val sorted = availableAlmatyFeed(listings, 100, null) { distances[it.id] }
        val byDeadline = availableAlmatyFeed(listings, 100, null) { null }
        val deadlineOrder = listOf("unknown", "farther", "near-sooner", "near-later")

        assertEquals(listOf("near-sooner", "near-later", "farther", "unknown"), sorted.listings.map(Listing::id))
        assertEquals(deadlineOrder, sorted.endingSoon.map(Listing::id))
        assertEquals(deadlineOrder, byDeadline.listings.map(Listing::id))
    }
}
