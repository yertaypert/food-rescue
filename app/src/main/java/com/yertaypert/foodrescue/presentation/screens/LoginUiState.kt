package com.yertaypert.foodrescue.presentation.screens

import com.yertaypert.foodrescue.presentation.util.UiText
data class LoginUiState(
    val email: String = "",
    val password: String = "",
    val emailError: UiText? = null,
    val passwordError: UiText? = null,
    val submitError: UiText? = null,
    val resetEmailMessage: UiText? = null,
    val isSubmitting: Boolean = false,
    val isSendingReset: Boolean = false,
    val isAuthDialogVisible: Boolean = false,
    val isSignedIn: Boolean = false
)
