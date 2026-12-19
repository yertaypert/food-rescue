package com.yertaypert.foodrescue.presentation.util

import android.util.Patterns
import androidx.annotation.StringRes
import com.yertaypert.foodrescue.R

object AuthValidation {
    const val MIN_PASSWORD_LENGTH = 6

    @StringRes
    fun nameError(name: String, @StringRes emptyMessage: Int = R.string.auth_validation_enter_name): Int? =
        if (name.isBlank()) emptyMessage else null

    @StringRes
    fun emailError(email: String): Int? = when {
        email.isBlank() -> R.string.auth_validation_enter_email
        !Patterns.EMAIL_ADDRESS.matcher(email).matches() -> R.string.auth_validation_invalid_email
        else -> null
    }

    @StringRes
    fun signUpPasswordError(password: String): Int? = when {
        password.isEmpty() -> R.string.auth_validation_enter_password
        password.length < MIN_PASSWORD_LENGTH -> R.string.auth_validation_password_too_short
        else -> null
    }

    @StringRes
    fun signInPasswordError(password: String): Int? =
        if (password.isEmpty()) R.string.auth_validation_enter_password else null

    @StringRes
    fun registrationAddressError(address: String): Int? =
        if (address.isBlank()) R.string.auth_validation_enter_registration_address else null
}
