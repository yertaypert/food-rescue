package com.yertaypert.foodrescue.domain.usecase

import com.yertaypert.foodrescue.domain.model.ListingDraft
import com.yertaypert.foodrescue.domain.model.MAX_LISTING_DESCRIPTION_LENGTH
import com.yertaypert.foodrescue.domain.model.MAX_LISTING_TITLE_LENGTH
import com.yertaypert.foodrescue.domain.model.MAX_PICKUP_INSTRUCTIONS_LENGTH
import com.yertaypert.foodrescue.domain.repository.ListingRepository
import com.yertaypert.foodrescue.domain.repository.MAX_PHOTO_BYTES
import javax.inject.Inject

enum class ListingValidationError {
    Title, Description, Address, Instructions, PickupWindow, DeadlineExpired, Photo
}

internal fun validateFoodDetails(title: String, description: String): ListingValidationError? = when {
    title.trim().length !in 1..MAX_LISTING_TITLE_LENGTH -> ListingValidationError.Title
    description.trim().length !in 1..MAX_LISTING_DESCRIPTION_LENGTH -> ListingValidationError.Description
    else -> null
}

internal fun ListingDraft.validationError(now: Long): ListingValidationError? =
    validateFoodDetails(title, description) ?: when {
        addressId.isBlank() -> ListingValidationError.Address
        (pickupInstructions?.trim()?.length ?: 0) > MAX_PICKUP_INSTRUCTIONS_LENGTH ->
            ListingValidationError.Instructions
        pickupEndMillis <= now -> ListingValidationError.DeadlineExpired
        pickupStartMillis >= pickupEndMillis -> ListingValidationError.PickupWindow
        photoJpeg != null && photoJpeg.size !in 1..MAX_PHOTO_BYTES -> ListingValidationError.Photo
        else -> null
    }

class PublishListingUseCase @Inject constructor(private val listings: ListingRepository) {
    /** Returns a validation error before writing, or null after a successful publish. */
    suspend operator fun invoke(
        draft: ListingDraft,
        now: Long = System.currentTimeMillis()
    ): ListingValidationError? {
        draft.validationError(now)?.let { return it }
        listings.publish(
            draft.copy(
                title = draft.title.trim(),
                description = draft.description.trim(),
                pickupInstructions = draft.pickupInstructions?.trim()?.takeIf(String::isNotEmpty)
            )
        )
        return null
    }
}
