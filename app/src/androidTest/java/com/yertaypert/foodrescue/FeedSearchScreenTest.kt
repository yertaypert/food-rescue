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
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

class FeedSearchScreenTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private val pastries = SampleData.listings[0].copy(area = "Almaty")
    private val lunch = SampleData.listings[1].copy(area = "Almaty")
    private val listings = MutableStateFlow(listOf(pastries, lunch))
    private val home = LocationData(43.24, 76.94, "Abay 82")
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
        var detail by remember { mutableStateOf<Listing?>(null) }
        val selected = detail
        FoodRescueTheme(darkTheme = dark) {
            if (selected != null) {
                DetailScreen(
                    uiState = DetailUiState.Success(selected), onBack = { detail = null },
                    onClaimClick = {}, onDismissAuthDialog = {}, onRetry = {},
                    onOpenInMaps = {}, onRetryPickupInstructions = {}
                )
            } else {
                FeedScreen(
                    uiState = state, onCategorySelected = feed::onCategorySelected,
                    onRetry = {}, onListingClick = { id -> detail = listings.value.first { it.id == id } }, onProfileClick = {},
                    unreadCount = null,
                    onSearchQueryChange = feed::onSearchQueryChange, onClearFilters = feed::clearFilters
                )
            }
        }
    }

    @Test fun typingAndImeSearchSurviveDetailAndStateRestoration() {
        val restoration = show()
        compose.runOnIdle { model.saveAddress(null, home, "Home") }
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
        compose.onNodeWithText("Home").assertIsDisplayed()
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
        compose.runOnIdle { model.saveAddress(null, home, "Home") }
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
        compose.onNodeWithText("Home").assertIsDisplayed()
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

    @Test fun pinnedChipsKeepSelectionAndHorizontalPosition() {
        listings.value = List(12) { pastries.copy(id = "dairy-$it", category = Category.Dairy) }
        show()
        val feed = compose.onNodeWithTag("feed_list")
        val tiles = compose.onNodeWithTag("category_tiles")
        tiles.performScrollToIndex(Category.Dairy.ordinal)
        compose.onNodeWithText("Dairy").performClick()
        feed.performScrollToIndex(9)
        compose.onNode(hasSetTextAction()).assertDoesNotExist()
        compose.onNodeWithTag("category_chips").assertIsDisplayed()
        compose.onNodeWithText("Dairy").assertIsDisplayed().assertIsSelected()
        feed.performScrollToIndex(0)
        tiles.assertIsDisplayed()
        compose.onNodeWithText("Dairy").assertIsDisplayed().assertIsSelected()
        feed.performScrollToIndex(9)
        compose.onNodeWithText("Dairy").performClick()
        compose.onNodeWithText("Dairy").assertIsNotSelected()
        compose.onNodeWithText("Ending soon").assertIsDisplayed()
    }

    @Test fun emptyCategoryCanBeClearedAndCarouselOpensDetail() {
        show(dark = true)
        compose.onNodeWithText("Produce").performClick()
        compose.onNodeWithText("No Produce listings right now").assertIsDisplayed()
        compose.onNodeWithText("Clear category").performClick()
        compose.onNodeWithText("Produce").assertIsNotSelected()
        compose.onNodeWithTag("ending_soon").performScrollToIndex(1)
        compose.onNode(hasText(lunch.title) and hasAnyAncestor(hasTestTag("ending_soon")))
            .assertIsDisplayed().performClick()
        compose.onNodeWithContentDescription("Back").assertIsDisplayed()
        compose.onAllNodesWithText(lunch.title)[0].assertIsDisplayed()
    }

    @Test fun locationRetriesImmediatelyAndClearsStaleDistancesOnFailure() {
        val fix = LocationData(43.25, 76.95, "Device")
        var outcome: LocationOutcome = LocationOutcome.Success(fix)
        val provider = object : LocationProvider {
            override suspend fun getCurrentLocation() = outcome
        }
        compose.setContent {
            model = viewModel<FeedViewModel> { FeedViewModel(repository, provider, preferences) }
        }
        compose.runOnIdle {
            model.saveAddress(null, home, "Home")
            model.selectLocationMode(FeedLocationMode.Current)
            for (failure in listOf(LocationOutcome.NoFix, LocationOutcome.ServicesOff)) {
                outcome = LocationOutcome.Success(fix)
                model.onLocationPermissionGranted()
                assertEquals(fix, model.uiState.value.location.activeLocation)
                outcome = failure
                model.onLocationPermissionGranted()
                assertNull(model.uiState.value.location.deviceFix)
                assertEquals(home, model.uiState.value.location.activeLocation)
            }
        }
    }

    @Test fun filtersAndLocationSurviveFailureAndRetryUntilAccountChanges() {
        val first = CompletableDeferred<Unit>()
        val retry = CompletableDeferred<Unit>()
        var attempts = 0
        val source = object : ListingRepository by UnusedListingRepository {
            override fun observeListings() = flow {
                if (++attempts == 1) first.await() else retry.await()
                emit(listOf(pastries.copy(latitude = home.latitude, longitude = home.longitude), lunch))
            }
        }
        compose.setContent {
            model = viewModel<FeedViewModel> { FeedViewModel(source, location, preferences) }
        }
        compose.runOnIdle {
            model.onCategorySelected(Category.Bakery)
            model.onSearchQueryChange("gold")
            model.saveAddress(null, home, "Home")
            assertEquals(FeedContent.Loading, model.uiState.value.content)
            first.completeExceptionally(IllegalStateException("offline"))
        }
        compose.waitUntil(5000) { model.uiState.value.content is FeedContent.Error }
        compose.runOnIdle {
            model.onRetry()
            val loading = model.uiState.value
            assertEquals(FeedContent.Loading, loading.content)
            assertEquals("gold", loading.searchQuery)
            assertEquals(Category.Bakery, loading.selectedCategory)
            assertEquals(home, loading.location.activeLocation)
            retry.complete(Unit)
        }
        compose.waitUntil(5000) { model.uiState.value.content is FeedContent.Success }
        compose.runOnIdle {
            fun results() = model.uiState.value.content as FeedContent.Success
            assertEquals(0.0, results().listings.single().distanceKm!!, 0.001)
            assertTrue(results().endingSoon.isEmpty())
            model.selectLocationMode(FeedLocationMode.AllAlmaty)
            assertNull(results().listings.single().distanceKm)
            model.selectLocationMode(FeedLocationMode.SavedAddress)
            model.onAccountChanged("another-user")
            assertEquals("", model.uiState.value.searchQuery)
            assertNull(model.uiState.value.selectedCategory)
            assertEquals(home, model.uiState.value.location.activeLocation)
            assertEquals(2, results().listings.size)
        }
    }

    @Test fun skeletonIsReplacedByRefreshAction() {
        var state by mutableStateOf<FeedUiState>(FeedUiState())
        var refreshed = false
        compose.setContent {
            FoodRescueTheme {
                FeedScreen(state, onCategorySelected = {}, onRetry = { refreshed = true },
                    onListingClick = {}, onProfileClick = {}, unreadCount = null,
                    onSearchQueryChange = {}, onClearFilters = {})
            }
        }
        val skeleton = compose.onNodeWithContentDescription("Loading listings")
        skeleton.assertIsDisplayed()
        compose.runOnIdle { state = FeedUiState(FeedContent.Success(emptyList(), emptyList())) }
        skeleton.assertDoesNotExist()
        compose.onNodeWithText("Refresh").performClick()
        compose.runOnIdle { check(refreshed) }
    }

    private val location = object : LocationProvider {
        override suspend fun getCurrentLocation() = LocationOutcome.NoFix
    }
    private val preferences = object : FeedLocationPreferences {
        override fun read() = FeedLocationPreference()
        override fun save(preference: FeedLocationPreference) = Unit
    }
    private val repository = object : ListingRepository by UnusedListingRepository {
        override fun observeListings() = listings
    }
}
