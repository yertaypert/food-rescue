package com.yertaypert.foodrescue

import androidx.activity.ComponentActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.Density
import com.yertaypert.foodrescue.domain.model.*
import com.yertaypert.foodrescue.presentation.screens.*
import com.yertaypert.foodrescue.presentation.theme.FoodRescueTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class MyListingsScreenTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private val bread = Listing("1", "Bread", "Shop", null, Category.Bakery, 10, "",
        pickupStartMillis = 10, pickupEndMillis = 20)
    private val reserved = bread.copy(status = ListingStatus.Reserved, activeReservationId = "r")
    private var state by mutableStateOf(MyListingsUiState(loading = false, approved = true,
        listings = listOf(bread), now = 10))
    private var code = ""
    private var withdrawn: Listing? = null
    private var newListings = 0

    private fun show(large: Boolean = false): StateRestorationTester {
        val restoration = StateRestorationTester(compose)
        restoration.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides if (large) Density(density.density, 1.6f) else density) {
                FoodRescueTheme(darkTheme = large) {
                    MyListingsScreen(state, {}, { newListings++ }, {}, { withdrawn = it },
                        { _, input ->
                            code = input
                            state = state.copy(pickupConfirmation = PickupConfirmationFeedback("r", "Wrong code"))
                        }, {}, {}, { _, _ -> }, targetId = null)
                }
            }
        }
        return restoration
    }

    @Test fun restoresTabsAndScrollAndReturnsToActiveAfterPublish() {
        state = state.copy(listings = (1..25).map { bread.copy(id = "$it", title = "Bread $it") } +
            bread.copy(id = "past", title = "Old bread", status = ListingStatus.PickedUp))
        val restoration = show()
        compose.onNode(hasScrollToIndexAction()).performScrollToIndex(18)
        compose.onNodeWithText("Bread 18").assertIsDisplayed()
        compose.onNodeWithText("Past").performClick()
        restoration.emulateSavedInstanceStateRestore()
        compose.onNodeWithText("Old bread").assertIsDisplayed()
        compose.onNodeWithText("Withdraw listing").assertDoesNotExist()
        compose.onNodeWithText("Active (25)").performClick()
        compose.onNodeWithText("Bread 18").assertIsDisplayed()
        compose.onNodeWithText("Past").performClick()
        compose.onNodeWithText("New listing").performClick()
        compose.runOnIdle { assertEquals(1, newListings); state = state.copy(returnToActive = true) }
        compose.onNodeWithText("Bread 1").assertIsDisplayed()
    }

    @Test fun lastActionClearsFloatingButton() {
        state = state.copy(listings = (1..8).map { bread.copy(id = "$it", title = "Bread $it") })
        show(large = true)
        compose.onNode(hasScrollToIndexAction()).performScrollToIndex(8)
        val action = compose.onAllNodesWithText("Withdraw listing").onLast().assertIsDisplayed()
        val fab = compose.onNodeWithText("New listing").assertIsDisplayed()
        assertTrue(action.getUnclippedBoundsInRoot().bottom <= fab.getUnclippedBoundsInRoot().top)
        action.performClick()
        compose.onNodeWithText("Bread 8 will be removed from the feed.").assertIsDisplayed()
    }

    @Test fun approvalAndWithdrawal() {
        state = state.copy(approved = false, listings = emptyList(), hasExistingPickups = true)
        show()
        compose.onNodeWithText("New listing").assertDoesNotExist()
        compose.onNodeWithContentDescription("Pickup addresses").assertDoesNotExist()
        compose.onNodeWithText("Existing pickups").assertIsDisplayed()
        compose.runOnIdle { state = state.copy(approved = true, listings = listOf(bread)) }
        compose.onNodeWithContentDescription("Pickup addresses").assertIsDisplayed()
        compose.onNodeWithText("Available").assertIsDisplayed()
        compose.onNodeWithText("Withdraw listing").performScrollTo().performClick()
        compose.onNodeWithText("Withdraw").performClick()
        compose.runOnIdle { assertEquals(bread, withdrawn) }
    }

    @Test fun codePreservesZerosAndResetsAfterErrorAndExpiry() {
        state = state.copy(listings = listOf(reserved))
        show(large = true)
        compose.onNodeWithText("Confirm pickup").performScrollTo().performClick()
        val input = compose.onNode(hasSetTextAction())
        input.performClick()
        compose.waitUntil(5000) {
            compose.runOnUiThread {
                ViewCompat.getRootWindowInsets(compose.activity.window.decorView)
                    ?.isVisible(WindowInsetsCompat.Type.ime()) == true
            }
        }
        input.assertIsDisplayed()
        input.performTextInput("0a123")
        compose.onNodeWithText("Confirm").assertIsNotEnabled()
        input.performTextInput("4567")
        compose.onNodeWithText("Confirm").performClick()
        compose.runOnIdle { assertEquals("012345", code) }
        compose.onNodeWithText("Wrong code").assertExists()
        compose.onNodeWithText("Confirm").assertIsNotEnabled()
        input.assertIsFocused()
        compose.runOnIdle { state = state.copy(now = 20) }
        input.assertDoesNotExist()
        compose.onNodeWithText("No active listings").assertIsDisplayed()
        compose.onNodeWithText("Past").performClick()
        compose.onNodeWithText("Expired").assertIsDisplayed()
    }

    @Test fun formSectionsAndRequiredAddress() {
        compose.setContent {
            FoodRescueTheme {
                ListingForm(state, null, PhotoDraft(), {}, {}, {},
                    { _, _, _, _, _, _, _, _ -> PickupPublishResult.Handled }, {})
            }
        }
        compose.onNodeWithText("Food details").assertIsDisplayed()
        val form = compose.onNode(hasScrollToIndexAction())
        for (label in listOf("Pickup location", "Pickup time", "Publish free listing")) {
            form.performScrollToNode(hasText(label))
            compose.onNodeWithText(label).assertIsDisplayed()
        }
        compose.onNodeWithText("Publish free listing").assertIsNotEnabled()
    }
}
