package com.yertaypert.foodrescue.presentation.screens

import com.yertaypert.foodrescue.domain.model.AccountType
import com.yertaypert.foodrescue.domain.model.UserProfile
import org.junit.Assert.*
import org.junit.Test

class ProfileStateTest {
    private val user = UserProfile("1", "test@example.com", "Aida Karim", AccountType.USER)
    private val regular = ProfileUiState(user.email, user, loading = false)
    private val business = regular.copy(business = true, profile = user.copy(
        displayName = "Golden Crumb Bakery", accountType = AccountType.BUSINESS,
        businessType = "Bakery", address = "Abay 12"))

    @Test fun initialsHandleMissingNamesAndExtraSpaces() {
        assertEquals("AK", regular.copy(profile = user.copy(displayName = "  Aida   Karim ")).initials)
        assertEquals("GC", business.initials)
        assertEquals("T", ProfileUiState(user.email).initials)
    }

    @Test fun addressBookRequiresApprovalOnlyForBusiness() {
        assertTrue(regular.showAddresses)
        assertFalse(business.showAddresses)
        assertTrue(business.copy(approved = true).showAddresses)
    }

    @Test fun regularEditRequiresMeaningfulNameChange() {
        val form = EditProfileUiState(regular)
        assertFalse(form.canSave)
        assertFalse(form.copy(name = "  Aida Karim ").canSave)
        assertFalse(form.copy(name = "  ").canSave)
        assertFalse(form.copy(address = "Other").canSave)
        assertTrue(form.copy(name = "Aida").canSave)
        assertFalse(form.copy(name = "Aida", saving = true).canSave)
    }

    @Test fun businessOnlyEditsValidTypeAndRegistrationAddress() {
        val form = EditProfileUiState(business)
        assertFalse(form.copy(name = "Renamed").canSave)
        assertFalse(form.copy(type = "Unknown").canSave)
        assertFalse(form.copy(type = "Café", address = " ").canSave)
        assertTrue(form.copy(type = "Café").canSave)
        assertTrue(form.copy(address = "Abay 13").canSave)
    }
}
