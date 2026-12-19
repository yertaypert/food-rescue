package com.yertaypert.foodrescue.presentation.screens

import com.yertaypert.foodrescue.R
import com.yertaypert.foodrescue.domain.model.MAX_PICKUP_INSTRUCTIONS_LENGTH
import com.yertaypert.foodrescue.domain.usecase.ListingValidationError
import com.yertaypert.foodrescue.domain.usecase.validateFoodDetails
import com.yertaypert.foodrescue.presentation.util.UiText

internal val EXPIRED_PICKUP_MESSAGE = UiText.res(R.string.listing_validation_expired_pickup)

internal fun foodDetailsError(title: String, description: String): UiText? =
    validateFoodDetails(title, description)?.message()

internal fun ListingValidationError.message(): UiText = when (this) {
    ListingValidationError.Title -> UiText.res(R.string.listing_validation_title)
    ListingValidationError.Description -> UiText.res(R.string.listing_validation_description)
    ListingValidationError.Address -> UiText.res(R.string.listing_validation_address)
    ListingValidationError.Instructions ->
        UiText.res(R.string.listing_validation_instructions, MAX_PICKUP_INSTRUCTIONS_LENGTH)
    ListingValidationError.PickupWindow -> UiText.res(R.string.listing_validation_pickup_window)
    ListingValidationError.DeadlineExpired -> EXPIRED_PICKUP_MESSAGE
    ListingValidationError.Photo -> UiText.res(R.string.listing_validation_photo)
}
