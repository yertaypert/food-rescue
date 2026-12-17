package com.yertaypert.foodrescue.presentation.screens

import com.yertaypert.foodrescue.domain.model.UserProfile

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
        ?: email.substringBefore('@').ifBlank { "Account" }
    val initials get() = name.split(Regex("\\s+")).take(2)
        .joinToString("") { it.substring(0, it.offsetByCodePoints(0, 1)) }.uppercase()
    val approvalLabel get() = if (approved) "Approved" else "Pending approval"
    val showAddresses get() = !business || approved
}
