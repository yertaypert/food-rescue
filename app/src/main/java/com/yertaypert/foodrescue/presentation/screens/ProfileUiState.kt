package com.yertaypert.foodrescue.presentation.screens

import com.yertaypert.foodrescue.R
import com.yertaypert.foodrescue.domain.model.UserProfile
import com.yertaypert.foodrescue.presentation.util.UiText

data class ProfileUiState(
    val email: String,
    val profile: UserProfile? = null,
    val loading: Boolean = true,
    val business: Boolean = false,
    val approved: Boolean = false,
    val unreadCount: Int = 0,
    val hasAccountRole: Boolean = true
) {
    val canEdit get() = profile != null && hasAccountRole
    val name get() = profile?.displayName?.trim()?.takeIf { it.isNotEmpty() }
        ?: email.substringBefore('@').takeIf { it.isNotBlank() }.orEmpty()
    val initials get() = name.takeIf { it.isNotBlank() }?.split(Regex("\\s+"))?.take(2)
        ?.joinToString("") { it.substring(0, it.offsetByCodePoints(0, 1)) }?.uppercase().orEmpty()
    val approvalLabel: UiText get() = UiText.res(
        if (approved) R.string.profile_approved else R.string.profile_pending_approval
    )
    val showAddresses get() = !business || approved
}
