package com.yertaypert.foodrescue

import android.graphics.Bitmap
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.Density
import com.yertaypert.foodrescue.domain.location.SavedAddress
import com.yertaypert.foodrescue.domain.model.*
import com.yertaypert.foodrescue.presentation.screens.*
import com.yertaypert.foodrescue.presentation.theme.FoodRescueTheme
import com.yertaypert.foodrescue.presentation.util.UiText
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
    private var editing: Listing? = null
    private var withdrawn: Listing? = null
    private var newListings = 0
    private var retries = 0

    private fun show(large: Boolean = false): StateRestorationTester {
        val restoration = StateRestorationTester(compose)
        restoration.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides if (large) Density(density.density, 1.6f) else density) {
                FoodRescueTheme(darkTheme = large) {
                    MyListingsScreen(state, { retries++ }, { newListings++ }, { editing = it }, {}, { withdrawn = it },
                        { _, input ->
                            code = input
                            state = state.copy(pickupConfirmation = PickupConfirmationFeedback("r", UiText.Plain("Wrong code")))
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

    @Test fun editRequiresApprovalAndAnUnreservedActiveListing() {
        show()
        compose.onNodeWithText("Edit listing").performClick()
        compose.runOnIdle { assertEquals(bread, editing); state = state.copy(approved = false) }
        compose.onNodeWithText("Edit listing").assertDoesNotExist()
        compose.runOnIdle { state = state.copy(approved = true, listings = listOf(reserved)) }
        compose.onNodeWithText("Edit listing").assertDoesNotExist()
        compose.runOnIdle { state = state.copy(listings = listOf(bread.copy(activeReservationId = "r"))) }
        compose.onNodeWithText("Edit listing").assertDoesNotExist()
        compose.runOnIdle { state = state.copy(listings = listOf(bread), now = 20) }
        compose.onNodeWithText("Past").performClick()
        compose.onNodeWithText("Expired").assertIsDisplayed()
        compose.onNodeWithText("Edit listing").assertDoesNotExist()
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
        val withdraw = compose.onNodeWithText("Withdraw").assertIsDisplayed().getUnclippedBoundsInRoot()
        val cancel = compose.onNodeWithText("Cancel").assertIsDisplayed().getUnclippedBoundsInRoot()
        val dialog = compose.onNode(isDialog()).getUnclippedBoundsInRoot()
        assertTrue(cancel.top > withdraw.bottom)
        assertTrue(withdraw.right - withdraw.left > (dialog.right - dialog.left) * 0.5f)
        assertEquals(withdraw.left, cancel.left)
        assertEquals(withdraw.right, cancel.right)
        compose.onNodeWithText("Cancel").performClick()
        compose.onNodeWithText("Withdraw listing?").assertDoesNotExist()
        compose.runOnIdle { assertEquals(null, withdrawn) }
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

    @Test fun formMarksRequiredFieldsAndValidatesBeforePublishing() {
        var published = false
        compose.setContent {
            FoodRescueTheme {
                ListingForm(state, null, PhotoDraft(), {}, {}, {},
                    { _, _, _, _, _, _, _, _ ->
                        published = true
                        PickupPublishResult.Handled
                    }, {})
            }
        }
        compose.onNodeWithText("Fields marked * are required.").assertIsDisplayed()
        compose.onNodeWithText("Food photo (optional)").assertExists()
        compose.onNodeWithText("Visible to everyone.").assertExists()
        compose.onNodeWithText("Food name *").assertExists()
        val form = compose.onNode(hasScrollToIndexAction())
        for (label in listOf("Description *", "Pickup address *", "Pickup time *", "Publish free listing")) {
            form.performScrollToNode(hasText(label))
            compose.onNodeWithText(label).assertIsDisplayed()
        }
        compose.onNodeWithText("Signed-in seekers can read this before reserving.").assertDoesNotExist()
        compose.onNodeWithText("Publish free listing").performClick()
        compose.onNodeWithText("Enter a food name between 1 and 100 characters.").assertExists()
        form.performScrollToNode(hasText("Choose a pickup address."))
        compose.onNodeWithText("Choose a pickup address.").assertIsDisplayed()
        compose.runOnIdle { assertFalse(published) }
    }

    @Test fun addressBookStatesSelectionAndActions() {
        val addresses = listOf(
            SavedAddress("a1", LocationData(43.24, 76.89, "82 Abay Avenue, Almaty"), "Golden Crumb"),
            SavedAddress("a2", LocationData(43.25, 76.93, "15 Dostyk Avenue, Almaty"), "")
        )
        val addressState = mutableStateOf(MyListingsUiState(approved = true, addresses = addresses,
            addressBookStatus = PickupAddressBookStatus.Ready))
        var selected: String? = null
        var added = 0
        var edited: String? = null
        var removed: String? = null
        var retries = 0
        compose.setContent {
            FoodRescueTheme {
                Surface(Modifier.fillMaxSize()) {
                    Column(Modifier.fillMaxSize()) {
                        BusinessAddressBookContent(
                            state = addressState.value,
                            onRetry = { retries++ },
                            onAdd = { added++ },
                            onEdit = { edited = it },
                            onRemove = { removed = it },
                            onDismiss = {},
                            selectedId = "a1",
                            onSelect = { selected = it }
                        )
                    }
                }
            }
        }
        compose.onNodeWithText("Pickup addresses").assertIsDisplayed()
        compose.onNodeWithText("Golden Crumb").assertIsDisplayed()
        compose.onNodeWithText("82 Abay Avenue, Almaty").assertIsDisplayed()
        compose.onNodeWithText("Selected").assertIsDisplayed()
        compose.onNodeWithText("15 Dostyk Avenue, Almaty").performClick()
        compose.runOnIdle { assertEquals("a2", selected) }
        compose.onNodeWithContentDescription("Manage Golden Crumb").performClick()
        compose.onNodeWithText("Edit").performClick()
        compose.runOnIdle { assertEquals("a1", edited) }
        compose.onNodeWithContentDescription("Manage Golden Crumb").performClick()
        compose.onNodeWithText("Remove").performClick()
        compose.onNodeWithText("Remove this saved address?").assertIsDisplayed()
        compose.onNode(hasText("Remove") and hasAnyAncestor(isDialog())).performClick()
        compose.runOnIdle { assertEquals("a1", removed) }
        compose.onNodeWithText("Add pickup address").performClick()
        compose.runOnIdle { assertEquals(1, added) }
        compose.runOnIdle {
            addressState.value = addressState.value.copy(addressBookStatus = PickupAddressBookStatus.Loading)
        }
        compose.onNodeWithText("Loading pickup addresses…").assertIsDisplayed()
        compose.runOnIdle {
            addressState.value = addressState.value.copy(addressBookStatus = PickupAddressBookStatus.Unavailable)
        }
        compose.onNodeWithText("Could not connect to pickup addresses. Check your connection.").assertIsDisplayed()
        compose.onNodeWithText("Try again").performClick()
        compose.runOnIdle { assertEquals(1, retries) }
        compose.runOnIdle {
            addressState.value = addressState.value.copy(addresses = emptyList(),
                addressBookStatus = PickupAddressBookStatus.Ready)
        }
        compose.onNodeWithText("No pickup addresses yet").assertIsDisplayed()
        compose.onNodeWithText("Add pickup address").assertIsDisplayed()
    }

    @Test fun photoSourceSheetOffersBothSources() {
        var camera = 0
        var gallery = 0
        var cancelled = 0
        compose.setContent {
            FoodRescueTheme {
                Surface(Modifier.fillMaxSize()) {
                    PhotoSourceSheetContent({ camera++ }, { gallery++ }, { cancelled++ })
                }
            }
        }
        compose.onNodeWithText("Food photo").assertIsDisplayed()
        compose.onNodeWithText("Take photo").performClick()
        compose.onNodeWithText("Choose from gallery").performClick()
        compose.onNodeWithText("Cancel").performClick()
        compose.runOnIdle {
            assertEquals(1, camera)
            assertEquals(1, gallery)
            assertEquals(1, cancelled)
        }
    }

    @Test fun photoFieldStatesAndActions() {
        val draft = mutableStateOf(PhotoDraft())
        var choose = 0
        var remove = 0
        compose.setContent {
            FoodRescueTheme {
                Surface(Modifier.fillMaxSize()) {
                    Column(Modifier.fillMaxSize()) {
                        PhotoField(draft.value, true, { choose++ }, { remove++ })
                    }
                }
            }
        }
        compose.onNodeWithText("Food photo (optional)").assertIsDisplayed()
        compose.onNodeWithText("Add photo").performClick()
        compose.runOnIdle { assertEquals(1, choose) }
        compose.runOnIdle { draft.value = PhotoDraft(processing = true) }
        compose.onNodeWithText("Preparing photo…").assertIsDisplayed()
        compose.onNodeWithText("Add photo").assertDoesNotExist()
        compose.runOnIdle {
            draft.value = PhotoDraft(preview = Bitmap.createBitmap(64, 36, Bitmap.Config.ARGB_8888))
        }
        compose.onNodeWithContentDescription("Food photo preview").assertIsDisplayed()
        compose.onNodeWithText("Replace photo").performClick()
        compose.onNodeWithContentDescription("Remove photo").performClick()
        compose.runOnIdle {
            assertEquals(2, choose)
            assertEquals(1, remove)
            draft.value = PhotoDraft(error = UiText.res(R.string.photo_read_error))
        }
        compose.onNodeWithText("Could not read this photo. Try a different image.").assertIsDisplayed()
    }

    @Test fun loadingLoadErrorAndEmptyStates() {
        state = MyListingsUiState(loading = true)
        show()
        compose.onNode(hasProgressBarRangeInfo(ProgressBarRangeInfo.Indeterminate)).assertIsDisplayed()
        compose.runOnIdle { state = state.copy(loading = false, loadError = true) }
        compose.onNodeWithText("Could not load your listings.").assertIsDisplayed()
        compose.onNodeWithText("Try again").performClick()
        compose.runOnIdle { assertEquals(1, retries) }
        compose.runOnIdle { state = state.copy(loadError = false, approved = true, listings = emptyList()) }
        compose.onNodeWithText("No active listings").assertIsDisplayed()
        compose.onNodeWithText("Past").performClick()
        compose.onNodeWithText("No past listings").assertIsDisplayed()
    }
}
