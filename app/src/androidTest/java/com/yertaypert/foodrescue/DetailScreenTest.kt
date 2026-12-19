package com.yertaypert.foodrescue

import androidx.compose.runtime.*
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import com.yertaypert.foodrescue.data.local.SampleData
import com.yertaypert.foodrescue.domain.model.*
import com.yertaypert.foodrescue.presentation.AccountAccess
import com.yertaypert.foodrescue.presentation.screens.*
import com.yertaypert.foodrescue.presentation.theme.FoodRescueTheme
import com.yertaypert.foodrescue.presentation.util.UiText
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class DetailScreenTest {
    @get:Rule val compose = createComposeRule()
    private val address = "82 Abay Avenue, Almaty"
    private val listing = SampleData.listings.first().copy(publicPickupAddress = address)

    @Test fun oneTitleStorefrontAndLegacyPickupInformation() {
        var current by mutableStateOf(listing)
        var opened: String? = null
        compose.setContent {
            FoodRescueTheme {
                DetailScreen(DetailUiState.Success(current), {}, {}, {}, {}, { opened = it }, {})
            }
        }
        compose.onNodeWithContentDescription("Back").assertIsDisplayed()
        compose.onNodeWithContentDescription(listing.category.label).assertIsDisplayed()
        compose.onAllNodesWithText(listing.title).assertCountEquals(1)
        compose.onNodeWithText(listing.giverName).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText(listing.pickupWindow).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText(address).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Approx. ${listing.formattedDistance} away").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Open in Maps").performScrollTo().performClick()
        compose.runOnIdle {
            assertEquals(address, opened)
            current = listing.copy(publicPickupAddress = null, distanceKm = null)
        }
        compose.onNodeWithText("Open in Maps").assertDoesNotExist()
        compose.onNodeWithText(listing.area).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Reserve this listing to see the exact pickup address.").assertExists()
    }

    @Test fun guestDialogBusinessRestrictionAndRetry() {
        var access by mutableStateOf(AccountAccess.Guest)
        var state by mutableStateOf(DetailUiState.Success(listing))
        compose.setContent {
            FoodRescueTheme(darkTheme = true) {
                DetailScreen(state, {}, { state = state.copy(isAuthDialogVisible = true) },
                    { state = state.copy(isAuthDialogVisible = false) }, {}, {}, {}, access = access)
            }
        }
        val reserve = compose.onNodeWithText("Reserve free pickup")
        reserve.performClick()
        compose.onNodeWithContentDescription("Close").performClick()
        compose.runOnIdle { access = AccountAccess.Business }
        reserve.assertDoesNotExist()
        compose.runOnIdle {
            access = AccountAccess.Regular
            state = state.copy(isClaiming = true)
        }
        compose.onNodeWithText("Reserving…").assertIsNotEnabled()
        compose.runOnIdle { state = state.copy(isClaiming = false, claimError = UiText.Plain("Try later")) }
        compose.onNodeWithText("Try later").assertIsDisplayed()
        reserve.assertIsEnabled()
        compose.runOnIdle { state = state.copy(canReserve = false) }
        compose.onNodeWithText("Unavailable").assertIsNotEnabled()
    }

    @Test fun viewPickupWaitsForMatchingReservationAndOpensOnce() {
        val now = System.currentTimeMillis()
        val other = Reservation("other", "other", "Lunch", "Cafe", now, now + 3600000,
            ReservationStatus.Reserved, now)
        val mine = other.copy(id = "mine", listingId = listing.id, title = listing.title)
        var activity by mutableStateOf(ActivityUiState(loading = false, upcoming = listOf(other)))
        var target by mutableStateOf<String?>(null)
        val loads = mutableListOf<String>()
        val restoration = StateRestorationTester(compose)
        restoration.setContent {
            FoodRescueTheme {
                if (target == null) {
                    DetailScreen(DetailUiState.Success(listing, reservationId = mine.id, canReserve = false),
                        {}, {}, {}, {}, {}, {}, access = AccountAccess.Regular, onViewPickup = { target = it })
                } else {
                    ActivityScreen(activity, {}, {}, {}, {}, { r, _ -> loads.add(r.id) }, openPickupId = target)
                }
            }
        }
        compose.onNodeWithText("Pickup reserved").assertIsDisplayed()
        compose.onNodeWithText("View pickup").performClick()
        compose.runOnIdle {
            assertEquals(mine.id, target)
            assertEquals(emptyList<String>(), loads)
            activity = activity.copy(upcoming = listOf(other, mine))
        }
        val close = compose.onNodeWithContentDescription("Close pickup details")
        close.assertIsDisplayed()
        compose.runOnIdle { assertEquals(listOf(mine.id), loads) }
        restoration.emulateSavedInstanceStateRestore()
        close.assertIsDisplayed().performClick()
        restoration.emulateSavedInstanceStateRestore()
        close.assertDoesNotExist()
        compose.onNodeWithText("Upcoming (2)").assertIsSelected()
    }

    @Test fun endedPickupGoesToHistoryWithoutCode() {
        val now = System.currentTimeMillis()
        val past = Reservation("past", listing.id, listing.title, listing.giverName, now - 3600000,
            now, ReservationStatus.Expired, now)
        compose.setContent {
            FoodRescueTheme {
                ActivityScreen(ActivityUiState(loading = false, past = listOf(past)),
                    {}, {}, {}, {}, { _, _ -> error("History must not request a code") }, openPickupId = past.id)
            }
        }
        compose.onNodeWithText("History").assertIsSelected()
        compose.onNodeWithText("Expired").assertIsDisplayed()
        compose.onNodeWithContentDescription("Close pickup details").assertDoesNotExist()
    }

    @Test fun loadingErrorAndNotFoundStates() {
        var retries = 0
        val state = mutableStateOf<DetailUiState>(DetailUiState.Loading)
        compose.setContent {
            FoodRescueTheme {
                DetailScreen(state.value, {}, {}, {}, { retries++ }, {}, {})
            }
        }
        compose.onNode(hasProgressBarRangeInfo(ProgressBarRangeInfo.Indeterminate)).assertIsDisplayed()
        compose.runOnIdle { state.value = DetailUiState.Error(UiText.res(R.string.detail_load_error)) }
        compose.onNodeWithText("Could not load this listing. Try again.").assertIsDisplayed()
        compose.onNodeWithText("Try again").performClick()
        compose.runOnIdle { assertEquals(1, retries) }
        compose.runOnIdle { state.value = DetailUiState.NotFound }
        compose.onNodeWithText("Listing not found").assertIsDisplayed()
        compose.onNodeWithText("It may have been claimed or removed.").assertIsDisplayed()
    }
}
