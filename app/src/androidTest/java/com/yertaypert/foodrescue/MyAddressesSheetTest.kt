package com.yertaypert.foodrescue

import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.yertaypert.foodrescue.domain.location.FeedLocationMode
import com.yertaypert.foodrescue.domain.location.FeedLocationPreference
import com.yertaypert.foodrescue.domain.location.SavedAddress
import com.yertaypert.foodrescue.domain.model.LocationData
import com.yertaypert.foodrescue.presentation.screens.MyAddressesContent
import com.yertaypert.foodrescue.presentation.theme.FoodRescueTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class MyAddressesSheetTest {
    @get:Rule val compose = createComposeRule()

    private val home = SavedAddress("a", LocationData(43.25, 76.92, "82 Abay Avenue"), "Home")
    private val work = SavedAddress("b", LocationData(43.24, 76.95, "12 Dostyk Street"), "Work")
    private val events = mutableListOf<String>()

    @OptIn(ExperimentalMaterial3Api::class)
    private fun show(
        preference: FeedLocationPreference,
        activeMode: FeedLocationMode = FeedLocationMode.SavedAddress,
        dark: Boolean = false
    ) {
        val visible = mutableStateOf(true)
        compose.setContent {
            FoodRescueTheme(darkTheme = dark) {
                if (visible.value) ModalBottomSheet(
                    onDismissRequest = { visible.value = false },
                    sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
                ) {
                    MyAddressesContent(
                        preference = preference,
                        activeMode = activeMode,
                        onSelect = { events.add("select $it") },
                        onAdd = { events.add("add") },
                        onEdit = { events.add("edit:$it") },
                        onRemove = { events.add("remove $it") },
                        onDismiss = { events.add("dismiss") }
                    )
                }
            }
        }
        compose.waitForIdle()
    }

    @Test fun rowsTapSelectsAndCloseButtonDismisses() {
        show(FeedLocationPreference(FeedLocationMode.SavedAddress, listOf(home, work), home.id))
        compose.onNodeWithText("My addresses").assertIsDisplayed()
        compose.onNodeWithText("Saved on this device and shared by everyone who uses it.")
            .assertIsDisplayed()
        compose.onNodeWithText("Home").assertIsSelected()
        compose.onNodeWithText("Selected").assertIsDisplayed()
        compose.onNodeWithText("82 Abay Avenue").assertIsDisplayed()
        compose.onNodeWithText("Work").assertIsNotSelected().performClick()
        compose.onNodeWithContentDescription("Close saved addresses").performClick()
        compose.runOnIdle {
            assertEquals(listOf("select b", "dismiss"), events)
        }
    }

    @Test fun overflowEditsAndConfirmsRemoval() {
        show(FeedLocationPreference(FeedLocationMode.AllAlmaty, listOf(home, work), home.id),
            activeMode = FeedLocationMode.AllAlmaty)
        compose.onNodeWithText("Home").assertIsNotSelected()
        compose.onNodeWithContentDescription("Manage Home").performClick()
        compose.onNodeWithText("Edit").performClick()
        compose.onNodeWithContentDescription("Manage Home").performClick()
        compose.onNodeWithText("Remove").performClick()
        compose.onNodeWithText("Remove this saved address?").assertIsDisplayed()
        compose.onNodeWithText("Cancel").performClick()
        compose.onNodeWithContentDescription("Manage Home").performClick()
        compose.onNodeWithText("Remove").performClick()
        compose.onNodeWithText("Remove this saved address?").assertIsDisplayed()
        compose.onNodeWithText("Remove").performClick()
        compose.runOnIdle {
            assertEquals(listOf("edit:a", "remove a"), events)
        }
    }

    @Test fun emptyStateOffersAddAddress() {
        show(FeedLocationPreference())
        compose.onNodeWithText("No saved addresses yet").assertIsDisplayed()
        compose.onNodeWithText("Add address").performClick()
        compose.runOnIdle { assertEquals(listOf("add"), events) }
    }

    @Test fun longListScrollsAboveAddButtonInDarkTheme() {
        val addresses = (1..20).map { home.copy(id = "$it", label = "Address $it") }
        show(FeedLocationPreference(FeedLocationMode.SavedAddress, addresses, "20"), dark = true)
        compose.onNodeWithText("Add address").assertIsDisplayed()
        compose.onNodeWithText("Address 20").performScrollTo().assertIsDisplayed().assertIsSelected()
        compose.onNodeWithText("Add address").assertIsDisplayed()
    }

    @Test fun swipeDownDismissesWithoutSelecting() {
        show(FeedLocationPreference(FeedLocationMode.SavedAddress, listOf(home), home.id))
        compose.onNode(hasScrollAction()).performTouchInput { swipeDown() }
        compose.waitForIdle()
        compose.onNodeWithText("My addresses").assertDoesNotExist()
        compose.runOnIdle { assertEquals(emptyList<String>(), events) }
    }
}
