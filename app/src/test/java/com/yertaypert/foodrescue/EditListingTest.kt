package com.yertaypert.foodrescue

import com.yertaypert.foodrescue.domain.model.*
import com.yertaypert.foodrescue.presentation.components.PickupWindowSelection
import com.yertaypert.foodrescue.presentation.screens.EditListingUiState.Form
import com.yertaypert.foodrescue.presentation.screens.foodDetailsError
import org.junit.Assert.*
import org.junit.Test
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneOffset

class EditListingTest {
    private val listing = Listing("id", "Bread", "Shop", null, Category.Bakery, 10, "One loaf",
        pickupStartMillis = 100, pickupEndMillis = 10000)
    private val zone = ZoneOffset.UTC
    private fun local(time: Long) = LocalDateTime.ofInstant(Instant.ofEpochMilli(time), zone)

    @Test fun onlyUnreservedAvailableListingsBeforeTheDeadlineAreEditable() {
        for (status in ListingStatus.entries) {
            assertEquals(status == ListingStatus.Available, listing.copy(status = status).canEdit(9999))
        }
        assertFalse(listing.copy(activeReservationId = "pending").canEdit(101))
        assertFalse(listing.canEdit(10000))
    }

    @Test fun textOnlyEditsPreserveTimesAndTrimValues() {
        val form = Form(listing, 200)
        assertFalse(form.changed)
        val edit = form.copy(title = " Soup ", description = " Bowl ", category = Category.Meals)
        assertEquals(ListingDetails("Soup", "Bowl", Category.Meals, 100, 10000), edit.changes(300, zone))
        assertNull(edit.changes(10000, zone))
    }

    @Test fun changingDeadlineKeepsOpenStartAndCannotReviveExpiredListing() {
        val form = Form(listing, 200, replacement = PickupWindowSelection(local(20000)))
        assertEquals(100L, form.changes(300, zone)?.pickupStartMillis)
        assertNull(form.changes(10000, zone))
        val scheduled = form.copy(replacement = PickupWindowSelection(local(5000), local(4000)))
        assertEquals(ListingDetails("Bread", "One loaf", Category.Bakery, 4000, 5000), scheduled.changes(300, zone))
        assertNull(scheduled.changes(5000, zone))
    }

    @Test fun foodDetailsFollowPublishingLimits() {
        assertNotNull(foodDetailsError(" ", "One loaf"))
        assertNotNull(foodDetailsError("Bread", " "))
        assertNotNull(foodDetailsError("x".repeat(101), "One loaf"))
        assertNotNull(foodDetailsError("Bread", "x".repeat(1001)))
        assertNull(foodDetailsError("x".repeat(100), "x".repeat(1000)))
    }
}
