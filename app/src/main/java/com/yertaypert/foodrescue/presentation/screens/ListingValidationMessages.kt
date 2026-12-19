package com.yertaypert.foodrescue.presentation.screens

import com.yertaypert.foodrescue.domain.model.MAX_PICKUP_INSTRUCTIONS_LENGTH
import com.yertaypert.foodrescue.domain.usecase.ListingValidationError
import com.yertaypert.foodrescue.domain.usecase.validateFoodDetails

internal const val EXPIRED_PICKUP_MESSAGE = "That pickup end time has passed. Pick a new time."

internal fun foodDetailsError(title: String, description: String): String? =
    validateFoodDetails(title, description)?.message()

internal fun ListingValidationError.message(): String = when (this) {
    ListingValidationError.Title -> "Enter a food name between 1 and 100 characters."
    ListingValidationError.Description -> "Enter a description between 1 and 1,000 characters."
    ListingValidationError.Address -> "Choose a pickup address."
    ListingValidationError.Instructions ->
        "Keep pickup instructions to $MAX_PICKUP_INSTRUCTIONS_LENGTH characters or fewer."
    ListingValidationError.PickupWindow -> "Pickup must end after it starts."
    ListingValidationError.DeadlineExpired -> EXPIRED_PICKUP_MESSAGE
    ListingValidationError.Photo -> "Choose a smaller photo or remove it."
}
