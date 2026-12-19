package com.yertaypert.foodrescue.presentation.screens

import com.yertaypert.foodrescue.presentation.util.UiText
data class SignUpUiState(
    val name: String = "",
    val email: String = "",
    val password: String = "",
    val nameError: UiText? = null,
    val emailError: UiText? = null,
    val passwordError: UiText? = null,
    val submitError: UiText? = null,
    val isSubmitting: Boolean = false,
    val profileSavePending: Boolean = false,
    val isAccountCreated: Boolean = false
)
