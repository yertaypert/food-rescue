package com.yertaypert.foodrescue.presentation.screens

import com.yertaypert.foodrescue.presentation.util.UiText
val BUSINESS_TYPES = listOf(
    "Restaurant",
    "Café",
    "Bakery",
    "Grocery store",
    "Convenience store",
    "Other"
)

data class BusinessSignUpUiState(
    val businessName: String = "",
    val businessType: String = BUSINESS_TYPES.first(),
    val address: String = "",
    val email: String = "",
    val password: String = "",
    val businessNameError: UiText? = null,
    val addressError: UiText? = null,
    val emailError: UiText? = null,
    val passwordError: UiText? = null,
    val submitError: UiText? = null,
    val isSubmitting: Boolean = false,
    val profileSavePending: Boolean = false,
    val isAccountCreated: Boolean = false
)
