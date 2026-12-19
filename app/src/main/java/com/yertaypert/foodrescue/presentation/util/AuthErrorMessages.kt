package com.yertaypert.foodrescue.presentation.util

import com.yertaypert.foodrescue.R
import com.yertaypert.foodrescue.domain.repository.AuthError

fun AuthError.toUserMessage(): UiText = when (this) {
    AuthError.EmailInUse -> UiText.res(R.string.auth_error_email_in_use)
    AuthError.WeakPassword -> UiText.res(R.string.auth_error_weak_password)
    AuthError.InvalidEmail -> UiText.res(R.string.auth_error_invalid_email)
    AuthError.ProviderDisabled -> UiText.res(R.string.auth_error_provider_disabled)
    AuthError.InvalidCredentials -> UiText.res(R.string.auth_error_invalid_credentials)
    AuthError.UserNotFound -> UiText.res(R.string.auth_error_user_not_found)
    AuthError.UserDisabled -> UiText.res(R.string.auth_error_user_disabled)
    AuthError.TooManyRequests -> UiText.res(R.string.auth_error_too_many_requests)
    AuthError.Network -> UiText.res(R.string.auth_error_network)
    AuthError.Unknown -> UiText.res(R.string.auth_error_unknown)
}
