package com.yertaypert.foodrescue

import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.yertaypert.foodrescue.domain.model.*
import com.yertaypert.foodrescue.domain.repository.AuthRepository
import com.yertaypert.foodrescue.domain.repository.ListingRepository
import com.yertaypert.foodrescue.presentation.screens.EditListingScreen
import com.yertaypert.foodrescue.presentation.screens.EditListingUiState
import com.yertaypert.foodrescue.presentation.screens.EditListingViewModel
import com.yertaypert.foodrescue.presentation.theme.FoodRescueTheme
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

class EditListingScreenTest {
    @get:Rule val compose = createComposeRule()
    private val now = System.currentTimeMillis()
    private val original = Listing("food", "Bread", "Bakery", null, Category.Bakery, 60, "One loaf",
        ownerId = "owner", pickupStartMillis = now - 60000, pickupEndMillis = now + 3600000)
    private val listing = MutableStateFlow(original)
    private val writes = mutableListOf<ListingDetails>()
    private val completion = CompletableDeferred<Unit>()
    private lateinit var model: EditListingViewModel
    private val repository = object : ListingRepository by UnusedListingRepository {
        override fun observeListing(id: String) = listing
        override fun observePublishingApproval(userId: String?) = flowOf(true)
        override suspend fun editListing(original: Listing, changes: ListingDetails) {
            assertEquals(this@EditListingScreenTest.original, original)
            writes.add(changes)
            completion.await()
        }
    }
    private val auth = object : AuthRepository {
        override val currentUserId = "owner"
        override val currentUserEmail = null
        override fun observeUserId() = flowOf(currentUserId)
        override suspend fun signUp(email: String, password: String, displayName: String) = error("unused")
        override suspend fun signIn(email: String, password: String) = error("unused")
        override suspend fun sendPasswordResetEmail(email: String) = error("unused")
        override suspend fun updateDisplayName(uid: String, name: String) = error("unused")
        override fun signOut() = error("unused")
    }

    private fun show() {
        compose.setContent {
            model = viewModel<EditListingViewModel> {
                EditListingViewModel(SavedStateHandle(mapOf("listingId" to original.id)), repository, auth)
            }
            FoodRescueTheme {
                EditListingScreen(model.uiState.collectAsState().value, {}, model::retry, model::title,
                    model::description, model::category, model::pickup, model::save)
            }
        }
        compose.waitUntil(5000) { model.uiState.value is EditListingUiState.Form }
    }

    @Test fun prefillsEditsValidatesAndSavesOnce() {
        show()
        val save = compose.onNodeWithText("Save changes")
        save.assertIsNotEnabled()
        compose.onNodeWithText("Bread").performTextReplacement(" ")
        save.performScrollTo().performClick()
        compose.onNodeWithText("Enter a food name between 1 and 100 characters.").assertExists()
        compose.onNodeWithText("Food name").performScrollTo().performTextReplacement("Soup")
        compose.onNodeWithText("One loaf").performTextReplacement("One bowl")
        compose.onNodeWithText("Meals").performScrollTo().performClick()
        save.performScrollTo().performClick()
        compose.runOnIdle {
            model.save()
            assertEquals(listOf(original.editableDetails().copy(title = "Soup",
                description = "One bowl", category = Category.Meals)), writes)
            completion.complete(Unit)
        }
        compose.waitUntil(5000) { model.uiState.value == EditListingUiState.Saved }
    }

    @Test fun reservationDuringEditingBlocksSave() {
        show()
        compose.onNodeWithText("Bread").performTextReplacement("Soup")
        listing.value = original.copy(status = ListingStatus.Reserved, activeReservationId = "r")
        compose.waitUntil(5000) { model.uiState.value == EditListingUiState.Unavailable }
        compose.onNodeWithText("Save changes").assertDoesNotExist()
        compose.onNodeWithText("Back to My Listings").assertExists()
        compose.runOnIdle { model.save(); assertTrue(writes.isEmpty()) }
    }

    @Test fun anotherEditorsChangesBlockStaleDraft() {
        show()
        compose.runOnIdle { model.title("My draft") }
        listing.value = original.copy(description = "Updated elsewhere")
        compose.waitUntil(5000) { model.uiState.value == EditListingUiState.Unavailable }
        compose.runOnIdle { model.save(); assertTrue(writes.isEmpty()) }
    }

    @Test fun failedSaveRetainsTheDraft() {
        show()
        compose.runOnIdle {
            model.title("New title")
            model.save()
            completion.completeExceptionally(java.io.IOException("Offline"))
        }
        compose.waitUntil(5000) { (model.uiState.value as? EditListingUiState.Form)?.error != null }
        compose.onNodeWithText("New title").assertExists()
        compose.onNodeWithText("Save changes").assertIsEnabled()
    }

    @Test fun loadingErrorAndUnavailableStates() {
        var retries = 0
        val state = mutableStateOf<EditListingUiState>(EditListingUiState.Loading)
        compose.setContent {
            FoodRescueTheme {
                EditListingScreen(state.value, {}, { retries++ }, {}, {}, {}, {}, {})
            }
        }
        compose.onNode(hasProgressBarRangeInfo(ProgressBarRangeInfo.Indeterminate)).assertIsDisplayed()
        compose.runOnIdle { state.value = EditListingUiState.Error }
        compose.onNodeWithText("Could not load this listing.").assertIsDisplayed()
        compose.onNodeWithText("Try again").performClick()
        compose.runOnIdle { assertEquals(1, retries) }
        compose.runOnIdle { state.value = EditListingUiState.Unavailable }
        compose.onNodeWithText("This listing changed or is no longer available to edit.").assertIsDisplayed()
        compose.onNodeWithText("Back to My Listings").assertIsDisplayed()
    }
}
