package com.yertaypert.foodrescue

import android.content.pm.ActivityInfo
import android.content.res.Configuration
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.*
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.viewmodel.compose.viewModel
import com.yertaypert.foodrescue.data.local.SampleData
import com.yertaypert.foodrescue.domain.location.*
import com.yertaypert.foodrescue.domain.model.*
import com.yertaypert.foodrescue.domain.repository.ListingRepository
import com.yertaypert.foodrescue.presentation.screens.*
import com.yertaypert.foodrescue.presentation.theme.FoodRescueTheme
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Rule
import org.junit.Test

class FeedSearchScreenTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private val pastries = SampleData.listings[0].copy(area = "Almaty")
    private val lunch = SampleData.listings[1].copy(area = "Almaty")
    private val listings = MutableStateFlow(listOf(pastries, lunch))
    private lateinit var model: FeedViewModel

    private fun show(dark: Boolean = false): StateRestorationTester {
        val restoration = StateRestorationTester(compose)
        restoration.setContent { TestFeed(dark) }
        return restoration
    }

    @Composable
    private fun TestFeed(dark: Boolean) {
        val feed = viewModel<FeedViewModel> { FeedViewModel(repository, location, preferences) }
        model = feed
        val state by feed.uiState.collectAsState()
        val query by feed.searchQuery.collectAsState()
        var detail by remember { mutableStateOf(false) }
        FoodRescueTheme(darkTheme = dark) {
            if (detail) {
                DetailScreen(
                    uiState = DetailUiState.Success(pastries), onBack = { detail = false },
                    onClaimClick = {}, onDismissAuthDialog = {}, onRetry = {},
                    onOpenInMaps = {}, onRetryPickupInstructions = {}
                )
            } else {
                FeedScreen(
                    uiState = state, onCategorySelected = feed::onCategorySelected,
                    onRetry = {}, onListingClick = { detail = true }, onProfileClick = {},
                    unreadCount = null, searchQuery = query,
                    onSearchQueryChange = feed::onSearchQueryChange, onClearFilters = feed::clearFilters
                )
            }
        }
    }

    @Test fun typingAndImeSearchSurviveDetailAndStateRestoration() {
        val restoration = show()
        compose.onNodeWithText("Ending soon").assertIsDisplayed()
        val field = compose.onNode(hasSetTextAction())
        field.performTextInput("gold")
        compose.onNodeWithText("Ending soon").assertDoesNotExist()
        compose.onNodeWithText("Search results (1)").assertIsDisplayed()
        field.performImeAction()
        field.assertIsNotFocused()
        compose.onNodeWithText(pastries.title).performClick()
        compose.onNodeWithContentDescription("Back").performClick()
        field.assertTextContains("gold")
        restoration.emulateSavedInstanceStateRestore()
        field.assertTextContains("gold")
        compose.onNodeWithText("Search results (1)").assertIsDisplayed()
        compose.runOnIdle { listings.value = listOf(lunch) }
        compose.onNodeWithText("No results found").assertIsDisplayed()
        compose.onNodeWithText("Clear search").performClick()
        compose.onNodeWithText("Ending soon").assertIsDisplayed()
    }

    @Test fun rotationRetainsSearchAndCategory() {
        show()
        compose.onNodeWithText("Bakery").performClick()
        compose.onNode(hasSetTextAction()).performTextInput("lunch")
        compose.onNode(hasSetTextAction()).performImeAction()
        val original = compose.activity
        val portrait = original.resources.configuration.orientation == Configuration.ORIENTATION_PORTRAIT
        compose.runOnIdle {
            original.requestedOrientation = if (portrait) ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
                else ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        }
        compose.waitUntil(10000) { original.isDestroyed }
        // The test host is a bare ComponentActivity. Reattach the UI to its retained ViewModel.
        compose.activityRule.scenario.onActivity { activity ->
            activity.setContent { TestFeed(dark = false) }
        }
        compose.onNode(hasSetTextAction()).assertTextContains("lunch")
        compose.onNodeWithText("Clear filters").performScrollTo().assertIsDisplayed()
    }

    @Test fun clearButtonKeepsCategoryAndClearFiltersResetsBothInDarkTheme() {
        show(dark = true)
        val field = compose.onNode(hasSetTextAction())
        compose.onNodeWithText("Bakery").performClick()
        field.performTextInput("lunch")
        field.performImeAction()
        compose.onNodeWithText("No results found").assertIsDisplayed()
        compose.onNodeWithContentDescription("Clear search").performClick()
        field.performTextInput("lunch")
        field.performImeAction()
        compose.onNodeWithText("Clear filters").performClick()
        field.performTextInput("lunch")
        compose.onNodeWithText("Search results (1)").assertIsDisplayed()
        compose.runOnIdle { model.onAccountChanged("another-user") }
        compose.onNodeWithContentDescription("Clear search").assertDoesNotExist()
        compose.onNodeWithText("Ending soon").assertIsDisplayed()
    }

    private val location = object : LocationProvider {
        override suspend fun getCurrentLocation() = LocationOutcome.NoFix
    }
    private val preferences = object : FeedLocationPreferences {
        override fun read() = FeedLocationPreference()
        override fun save(preference: FeedLocationPreference) = error("Unexpected location write")
    }
    private val repository = object : ListingRepository {
        override fun observeListings() = listings
        override fun observeListing(id: String) = unused()
        override fun observeMyListings() = unused()
        override fun observeOwnedReservations() = unused()
        override fun observeReservations() = unused()
        override suspend fun getReservationForReminder(uid: String, id: String) = unused()
        override fun observePublishingApproval(userId: String?) = unused()
        override fun observePickupLocations(userId: String) = unused()
        override suspend fun savePickupLocation(id: String?, location: LocationData, label: String) = unused()
        override suspend fun removePickupLocation(id: String) = unused()
        override suspend fun publish(draft: ListingDraft) = unused()
        override suspend fun reserve(listingId: String) = unused()
        override suspend fun cancel(reservation: Reservation) = unused()
        override suspend fun getPickupCode(reservation: Reservation) = unused()
        override suspend fun confirmPickup(listing: Listing, code: String) = unused()
        override suspend fun withdraw(listingId: String) = unused()
        override suspend fun getPickupAddress(listingId: String) = unused()
        override suspend fun getPickupInstructions(listingId: String) = unused()
        private fun unused(): Nothing = error("Only the existing Feed subscription should be used")
    }
}
