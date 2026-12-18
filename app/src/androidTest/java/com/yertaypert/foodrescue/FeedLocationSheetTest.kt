package com.yertaypert.foodrescue

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.yertaypert.foodrescue.domain.location.FeedLocationMode
import com.yertaypert.foodrescue.domain.location.FeedLocationPreference
import com.yertaypert.foodrescue.domain.location.SavedAddress
import com.yertaypert.foodrescue.domain.model.LocationData
import com.yertaypert.foodrescue.presentation.screens.FeedLocationSheet
import com.yertaypert.foodrescue.presentation.screens.FeedLocationUiState
import com.yertaypert.foodrescue.presentation.theme.FoodRescueTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class FeedLocationSheetTest {
    @get:Rule val compose = createComposeRule()

    private val home = SavedAddress("a", LocationData(43.25, 76.92, "82 Abay Avenue"), "Home")
    private val events = mutableListOf<String>()

    private fun show(preference: FeedLocationPreference, dark: Boolean = false) {
        val visible = mutableStateOf(true)
        compose.setContent {
            FoodRescueTheme(darkTheme = dark) {
                if (visible.value) FeedLocationSheet(
                    location = FeedLocationUiState(preference),
                    onDismiss = { visible.value = false },
                    onUseCurrent = { events.add("current") },
                    onUseSaved = { events.add("select $it") },
                    onAllAlmaty = { events.add("city") },
                    onEditAddress = { events.add("edit:$it") },
                    onRemove = { events.add("remove $it") }
                )
            }
        }
        compose.waitForIdle()
    }

    @Test fun emptyListOffersCityDeviceAndNewAddress() {
        show(FeedLocationPreference())
        compose.onNodeWithText("All Almaty").assertIsSelected().performClick()
        compose.onNodeWithText("Use current location").assertIsNotSelected().performClick()
        compose.onNodeWithText("Add new address").performClick()
        compose.onNodeWithContentDescription("Close location picker").performClick()
        compose.onNodeWithText("Choose your location").assertDoesNotExist()
        compose.runOnIdle { assertEquals(listOf("city", "current", "edit:"), events) }
    }

    @Test fun fallbackSelectionAndAddressActionsAreIndependent() {
        show(FeedLocationPreference(FeedLocationMode.Current, listOf(home), home.id))
        compose.onNodeWithText("Home").assertIsSelected().performClick()
        compose.onNodeWithText(home.location.displayName).assertIsDisplayed()
        fun manage() = compose.onNodeWithContentDescription("Manage Home").performClick()
        manage()
        compose.onNodeWithText("Edit").performClick()
        manage()
        compose.onNodeWithText("Remove").performClick()
        compose.onNodeWithText("Cancel").performClick()
        compose.runOnIdle { assertEquals(listOf("select a", "edit:a"), events) }
        manage()
        compose.onNodeWithText("Remove").performClick()
        compose.onNodeWithText("Remove this saved address?").assertIsDisplayed()
        compose.onNodeWithText("Remove").performClick()
        compose.runOnIdle { assertEquals(listOf("select a", "edit:a", "remove a"), events) }
    }

    @Test fun swipeDownDismissesWithoutSelecting() {
        show(FeedLocationPreference())
        compose.onNode(hasScrollAction()).performTouchInput { swipeDown() }
        compose.waitForIdle()
        compose.onNodeWithText("Choose your location").assertDoesNotExist()
        compose.runOnIdle { assertEquals(emptyList<String>(), events) }
    }

    @Test fun longListScrollsAboveAddButtonInDarkTheme() {
        val addresses = (1..20).map { home.copy(id = "$it", label = "Address $it") }
        show(FeedLocationPreference(FeedLocationMode.SavedAddress, addresses, "20"), dark = true)
        compose.onNodeWithText("Add new address").assertIsDisplayed()
        compose.onNodeWithText("Address 20").performScrollTo().assertIsDisplayed().assertIsSelected()
        compose.onNodeWithText("Add new address").assertIsDisplayed()
    }
}
