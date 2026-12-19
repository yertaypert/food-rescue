package com.yertaypert.foodrescue

import androidx.compose.runtime.*
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import com.yertaypert.foodrescue.data.repository.LocalAppearanceRepository
import com.yertaypert.foodrescue.domain.model.AccountType
import com.yertaypert.foodrescue.domain.model.UserProfile
import com.yertaypert.foodrescue.domain.repository.Appearance
import com.yertaypert.foodrescue.domain.repository.AuthRepository
import com.yertaypert.foodrescue.domain.repository.UserProfileRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf

import com.yertaypert.foodrescue.presentation.screens.*
import com.yertaypert.foodrescue.presentation.theme.FoodRescueTheme
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

class ProfileScreenTest {
    @get:Rule val compose = createComposeRule()
    private val user = UserProfile("uid", "aida@example.com", "Aida Karim", AccountType.USER)
    private val profile = ProfileUiState(user.email, user, loading = false, unreadCount = 102)
    private val shop = profile.copy(business = true, profile = user.copy(displayName = "Golden Crumb",
        accountType = AccountType.BUSINESS, businessType = "Bakery", address = "Abay 12"))

    @Test fun menuUsesRoleAndConfirmsLogout() {
        val state = mutableStateOf(profile)
        val taps = mutableListOf<String>()
        compose.setContent {
            FoodRescueTheme {
                key(state.value.profile?.displayName) {
                    ProfileScreen(state.value, {}, {}, { taps += "edit" }, { taps += "pickups" },
                        { taps += "inbox" }, { taps += "addresses" }, { taps += "settings" }, { taps += "logout" })
                }
            }
        }
        compose.onNodeWithText("99+").assertIsDisplayed()
        compose.onNodeWithContentDescription("Edit profile").performClick()
        for (label in listOf("My pickups", "Notifications", "My addresses", "Settings", "Log out")) {
            compose.onNodeWithText(label).performScrollTo().performClick()
        }
        compose.onNodeWithText("Cancel").performClick()
        assertEquals(listOf("edit", "pickups", "inbox", "addresses", "settings"), taps)
        compose.runOnIdle { state.value = shop }
        compose.onNodeWithText("Aida Karim").assertDoesNotExist()
        compose.onNodeWithText("Bakery · Pending approval").assertExists()
        compose.onNodeWithText("Pickup addresses").assertDoesNotExist()
        compose.runOnIdle { state.value = shop.copy(approved = true) }
        compose.onNodeWithText("Bakery · Approved").assertExists()
        compose.onNodeWithText("Pickup addresses").performScrollTo().performClick()
        compose.onNodeWithText("My listings").performScrollTo().performClick()
        compose.onNodeWithText("Log out").performScrollTo().performClick()
        compose.onNode(hasText("Log out") and hasAnyAncestor(isDialog())).performClick()
        assertEquals(listOf("addresses", "pickups", "logout"), taps.takeLast(3))
    }

    @Test fun logoutDialogShowsAccountAndCancelKeepsSession() {
        var signedOut = 0
        compose.setContent {
            FoodRescueTheme(darkTheme = true) {
                ProfileScreen(profile, {}, {}, {}, {}, {}, {}, {}, { signedOut++ })
            }
        }
        compose.onNodeWithText("Log out").performScrollTo().performClick()
        compose.onNodeWithText("Log out?").assertIsDisplayed()
        compose.onNodeWithText("You’ll be signed out of ${user.email} on this device.").assertIsDisplayed()
        val logOutBounds = compose.onNode(hasText("Log out") and hasAnyAncestor(isDialog()))
            .getUnclippedBoundsInRoot()
        val cancelBounds = compose.onNodeWithText("Cancel").getUnclippedBoundsInRoot()
        val dialogBounds = compose.onNode(isDialog()).getUnclippedBoundsInRoot()
        val rootWidth = dialogBounds.right - dialogBounds.left
        assertTrue("Cancel sits below Log out", cancelBounds.top > logOutBounds.bottom)
        assertTrue("Log out is full width", logOutBounds.right - logOutBounds.left > rootWidth * 0.5f)
        assertTrue("Cancel is full width", cancelBounds.right - cancelBounds.left > rootWidth * 0.5f)
        compose.onNodeWithText("Cancel").performClick()
        compose.onNodeWithText("Log out?").assertDoesNotExist()
        assertEquals(0, signedOut)
        compose.onNodeWithText("Log out").performScrollTo().performClick()
        compose.onNode(hasText("Log out") and hasAnyAncestor(isDialog())).performClick()
        assertEquals(1, signedOut)
    }

    @Test fun regularEditValidatesName() {
        val form = mutableStateOf(EditProfileUiState(profile))
        compose.setContent {
            FoodRescueTheme { EditProfileScreen(form.value, { form.value = it }, {}, {}) }
        }
        compose.onNodeWithText("Save changes").assertIsNotEnabled()
        compose.onNode(hasSetTextAction()).performTextClearance()
        compose.onNodeWithText("Enter your name").assertExists()
        compose.onNode(hasSetTextAction()).performTextInput("Aida")
        compose.onNodeWithText("Save changes").assertIsEnabled()
    }

    @Test fun businessEditKeepsNameReadOnly() {
        val form = mutableStateOf(EditProfileUiState(shop))
        compose.setContent {
            FoodRescueTheme(darkTheme = true) { EditProfileScreen(form.value, { form.value = it }, {}, {}) }
        }
        compose.onNodeWithText("Golden Crumb").assertIsDisplayed()
        compose.onNodeWithText("Save changes").assertIsNotEnabled()
        compose.onNodeWithText("Bakery").performClick()
        compose.onNodeWithText("Café").performClick()
        compose.onNodeWithText("Save changes").assertIsEnabled()
        assertEquals("Café", form.value.type)
    }

    @Test fun settingsConfirmResetAndRefreshAlertStatus() {
        val state = mutableStateOf(SettingsUiState(user.email, Appearance.System))
        val enabled = mutableStateOf(false)
        var sent = 0
        compose.setContent {
            FoodRescueTheme(darkTheme = state.value.appearance == Appearance.Dark) {
                SettingsScreen(state.value, enabled.value, {},
                    { state.value = state.value.copy(appearance = it) }, { enabled.value = true }, { sent++ })
            }
        }
        for (mode in listOf("Dark", "Light", "System default")) {
            compose.onNodeWithText("Appearance").performClick()
            compose.onNodeWithText(mode).performClick()
            compose.onNodeWithText(mode.substringBefore(' ')).assertIsDisplayed()
        }
        compose.onNodeWithText("Off").performClick()
        compose.onNodeWithText("On").assertExists()
        compose.onNodeWithText("Reset password").performClick()
        compose.onNodeWithText("Send a password reset link to ${user.email}?").assertIsDisplayed()
        compose.onNodeWithText("Cancel").performClick()
        assertEquals(0, sent)
        compose.onNodeWithText("Reset password").performClick()
        compose.onNodeWithText("Send link").performClick()
        assertEquals(1, sent)
    }

    @Test fun appearanceDialogShowsSelectedModeAndCancelKeepsCurrentTheme() {
        val state = mutableStateOf(SettingsUiState(user.email, Appearance.System))
        val applied = mutableListOf<Appearance>()
        compose.setContent {
            FoodRescueTheme {
                SettingsScreen(state.value, true, {},
                    { applied += it; state.value = state.value.copy(appearance = it) }, {}, {})
            }
        }
        compose.onNodeWithText("Appearance").performClick()
        compose.onNodeWithText("System default").assertIsSelected()
        compose.onNodeWithText("Light").assertIsNotSelected()
        compose.onNodeWithText("Cancel").performClick()
        compose.onNode(isDialog()).assertDoesNotExist()
        assertTrue(applied.isEmpty())
        compose.onNodeWithText("Appearance").performClick()
        compose.onNodeWithText("Dark").performClick()
        compose.onNode(isDialog()).assertDoesNotExist()
        assertEquals(listOf(Appearance.Dark), applied)
    }

    @Test fun resetDialogStacksWideButtonsAndCancelSendsNothing() {
        var sent = 0
        compose.setContent {
            FoodRescueTheme(darkTheme = true) {
                SettingsScreen(SettingsUiState(user.email, Appearance.System), true, {}, {}, {}, { sent++ })
            }
        }
        compose.onNodeWithText("Reset password").performClick()
        compose.onNodeWithText("Send a password reset link to ${user.email}?").assertIsDisplayed()
        val send = compose.onNodeWithText("Send link").getUnclippedBoundsInRoot()
        val cancel = compose.onNodeWithText("Cancel").getUnclippedBoundsInRoot()
        val dialog = compose.onNode(isDialog()).getUnclippedBoundsInRoot()
        val width = dialog.right - dialog.left
        assertTrue("Cancel sits below Send link", cancel.top > send.bottom)
        assertTrue("Send link is full width", send.right - send.left > width * 0.5f)
        assertTrue("Cancel is full width", cancel.right - cancel.left > width * 0.5f)
        compose.onNodeWithText("Cancel").performClick()
        compose.onNode(isDialog()).assertDoesNotExist()
        assertEquals(0, sent)
    }

    @Test fun appearanceSurvivesRepositoryRecreation() {
        val context = InstrumentationRegistry.getInstrumentation().context
        val repository = LocalAppearanceRepository(context)
        val original = repository.appearance.value
        try {
            for (mode in Appearance.entries) {
                repository.select(mode)
                assertEquals(mode, LocalAppearanceRepository(context).appearance.value)
            }
        } finally {
            repository.select(original)
        }
    }

    @Test fun profileLoadingErrorAndRetry() {
        var retries = 0
        val state = mutableStateOf(ProfileUiState(user.email, null, loading = true))
        compose.setContent {
            FoodRescueTheme {
                ProfileScreen(state.value, {}, { retries++ }, {}, {}, {}, {}, {}, {})
            }
        }
        compose.onNode(hasProgressBarRangeInfo(ProgressBarRangeInfo.Indeterminate)).assertIsDisplayed()
        compose.runOnIdle { state.value = state.value.copy(loading = false, profile = null) }
        compose.onNodeWithText("Could not load your profile.").assertIsDisplayed()
        compose.onNodeWithText("Try again").performClick()
        assertEquals(1, retries)
    }
}
