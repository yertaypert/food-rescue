package com.yertaypert.foodrescue.domain.usecase

import com.yertaypert.foodrescue.domain.model.Category
import com.yertaypert.foodrescue.domain.model.Listing
import com.yertaypert.foodrescue.domain.model.ListingDraft
import com.yertaypert.foodrescue.domain.model.ListingStatus
import com.yertaypert.foodrescue.domain.repository.MAX_PHOTO_BYTES
import org.junit.Assert.*
import org.junit.Test

class ListingRulesTest {
    private val listing = Listing("id", "Bread", "Shop", null, Category.Bakery, 1, "One loaf",
        ownerId = "shop", pickupStartMillis = 50, pickupEndMillis = 100)
    private val draft = ListingDraft("Bread", "One loaf", Category.Bakery, "store", 50, 100)

    @Test fun reservationAllowedBeforePickupOpensButNeverAtTheDeadline() {
        assertTrue(listing.canReserve("seeker", 40))
        assertTrue(listing.canReserve("seeker", 99))
        assertFalse(listing.canReserve("seeker", 100))
        assertFalse(listing.canReserve("shop", 40))
        assertFalse(listing.canReserve("", 40))
        assertFalse(listing.copy(activeReservationId = "taken").canReserve("seeker", 40))
        for (status in ListingStatus.entries) {
            assertEquals(status == ListingStatus.Available, listing.copy(status = status).canReserve("seeker", 40))
        }
    }

    @Test fun publishingRequiresFoodDetailsAndStorefront() {
        assertEquals(ListingValidationError.Title, draft.copy(title = " ").validationError(40))
        assertEquals(ListingValidationError.Description, draft.copy(description = "a".repeat(1001)).validationError(40))
        assertEquals(ListingValidationError.Address, draft.copy(addressId = " ").validationError(40))
    }

    @Test fun publishingRequiresOrderedTimesAndFutureEnd() {
        assertNull(draft.validationError(99))
        assertEquals(ListingValidationError.DeadlineExpired, draft.validationError(100))
        for (start in listOf(100L, 101L)) {
            assertEquals(ListingValidationError.PickupWindow, draft.copy(pickupStartMillis = start).validationError(40))
        }
    }

    @Test fun optionalInstructionsAndPhotoRespectTheirLimits() {
        val valid = draft.copy(pickupInstructions = " " + "a".repeat(300), photoJpeg = ByteArray(MAX_PHOTO_BYTES))
        assertNull(valid.validationError(40))
        assertEquals(ListingValidationError.Instructions,
            draft.copy(pickupInstructions = "a".repeat(301)).validationError(40))
        for (size in listOf(0, MAX_PHOTO_BYTES + 1)) {
            assertEquals(ListingValidationError.Photo, draft.copy(photoJpeg = ByteArray(size)).validationError(40))
        }
    }
}
