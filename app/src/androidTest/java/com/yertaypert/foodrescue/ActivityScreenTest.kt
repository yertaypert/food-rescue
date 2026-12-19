package com.yertaypert.foodrescue

import android.content.pm.ActivityInfo
import android.content.res.Configuration
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.yertaypert.foodrescue.domain.model.*
import com.yertaypert.foodrescue.presentation.screens.*
import com.yertaypert.foodrescue.presentation.theme.FoodRescueTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class ActivityScreenTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private val now = System.currentTimeMillis()
    private val pickup = Reservation("r", "l", "Bread", "Bakery", now, now + 3600000,
        ReservationStatus.Reserved, now)
    private val address = PickupAddress("82 Abay Avenue, Almaty")
    private var state by mutableStateOf(ActivityUiState(loading = false, upcoming = listOf(pickup),
        now = now, addresses = mapOf("r" to address), pickupCodes = mapOf("r" to PickupCodeState.Ready("042817"))))
    private var cancellations = 0
    private var loads = 0
    private var retries = 0

    @Composable
    private fun TestActivity(large: Boolean = false) {
        val density = LocalDensity.current
        CompositionLocalProvider(LocalDensity provides if (large) Density(density.density, 2f) else density) {
            FoodRescueTheme(darkTheme = large) {
                Box(if (large) Modifier.width(280.dp) else Modifier) {
                    ActivityScreen(state, {}, { retries++ },
                        onRetryAddress = {
                            state = state.copy(addresses = mapOf(it.id to address), addressErrors = emptySet())
                        },
                        onCancel = { cancellations++ },
                        onLoadPickupCode = { reservation, retry ->
                            loads++
                            if (retry) state = state.copy(
                                pickupCodes = mapOf(reservation.id to PickupCodeState.Ready("042817"))
                            )
                        })
                }
            }
        }
    }

    private fun show(large: Boolean = false): StateRestorationTester {
        val restoration = StateRestorationTester(compose)
        restoration.setContent { TestActivity(large) }
        return restoration
    }

    @Test fun rotationRestoresOpenSheet() {
        // Reattach the bare activity at the same composition call site after recreation.
        fun attach() = compose.activityRule.scenario.onActivity { activity ->
            activity.setContent { TestActivity() }
        }
        attach()
        compose.onNodeWithText("Bread").performClick()
        compose.onNodeWithContentDescription("0 4 2 8 1 7").assertIsDisplayed()
        val original = compose.activity
        val portrait = original.resources.configuration.orientation == Configuration.ORIENTATION_PORTRAIT
        compose.runOnIdle {
            original.requestedOrientation = if (portrait) ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
                else ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        }
        compose.waitUntil(10000) { original.isDestroyed }
        attach()
        compose.waitForIdle()
        compose.onNodeWithContentDescription("0 4 2 8 1 7").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Open in Maps").performScrollTo().assertIsEnabled()
    }

    @Test fun tabPositionsSurviveRestoration() {
        val rows = List(20) { pickup.copy(id = "a$it", title = "Bread $it") }
        state = state.copy(upcoming = rows, past = rows.map {
            it.copy(id = "p${it.id}", title = "Past ${it.title}", status = ReservationStatus.PickedUp)
        })
        val restore = show()
        val list = compose.onNode(hasScrollToIndexAction())
        list.performScrollToIndex(8)
        compose.onNodeWithText("History").performClick()
        list.performScrollToIndex(12)
        restore.emulateSavedInstanceStateRestore()
        compose.onNodeWithText("History").assertIsSelected()
        compose.onNodeWithText("Past Bread 12").assertIsDisplayed()
        compose.onNodeWithText("Upcoming (20)").performClick()
        compose.onNodeWithText("Bread 8").assertIsDisplayed()
        compose.onNodeWithText("History").performClick()
        compose.onNodeWithText("Past Bread 12").assertIsDisplayed()
    }

    @Test fun handoffAndCancellationRequireExplicitConfirmation() {
        show()
        compose.onNodeWithText("Reserved").assertIsDisplayed()
        compose.onNodeWithTag("food_placeholder", useUnmergedTree = true).assertIsDisplayed()
        compose.runOnIdle { assertEquals(0, loads) }
        compose.onNodeWithText("Bread").performClick()
        compose.onNodeWithContentDescription("0 4 2 8 1 7").assertIsDisplayed()
        compose.onNodeWithText("Open in Maps").performScrollTo().assertIsEnabled()
        compose.onNodeWithText("Cancel reservation").performScrollTo().performClick()
        compose.onNodeWithText("Keep reservation").performClick()
        compose.runOnIdle { assertEquals(0, cancellations) }
        compose.onNodeWithText("Cancel reservation").performClick()
        val confirm = compose.onNodeWithText("Yes, cancel pickup").getUnclippedBoundsInRoot()
        val keep = compose.onNodeWithText("Keep reservation").getUnclippedBoundsInRoot()
        val dialog = compose.onNode(isDialog() and hasAnyDescendant(hasText("Yes, cancel pickup"))).getUnclippedBoundsInRoot()
        assertTrue("Keep reservation sits below the destructive action", keep.top > confirm.bottom)
        assertTrue("Cancel pickup is full width", confirm.right - confirm.left > (dialog.right - dialog.left) * 0.5f)
        assertTrue("Keep reservation is full width", keep.right - keep.left > (dialog.right - dialog.left) * 0.5f)
        compose.onNodeWithText("Yes, cancel pickup").performClick()
        compose.runOnIdle {
            assertEquals(1, cancellations)
            state = state.copy(upcoming = emptyList(), past = listOf(pickup.copy(status = ReservationStatus.Cancelled)))
        }
        compose.onNodeWithText("Cancel pickup?").assertDoesNotExist()
        compose.onNodeWithContentDescription("0 4 2 8 1 7").assertDoesNotExist()
        compose.onNodeWithText("Browse food").assertIsDisplayed()
        compose.onNodeWithText("History").performClick()
        compose.onNodeWithText("Cancelled").assertIsDisplayed()
        compose.onNodeWithText("Pickup details").assertDoesNotExist()
        compose.onNodeWithText(address.address).assertDoesNotExist()
    }

    @Test fun addressAndCodeRetryIndependently() {
        state = state.copy(addresses = emptyMap(), addressErrors = setOf("r"),
            pickupCodes = mapOf("r" to PickupCodeState.Error))
        show()
        compose.onNodeWithText("Bread").performClick()
        compose.onNodeWithText("Open in Maps").assertIsNotEnabled()
        fun retry(message: String) = compose.onNode(hasText("Try again") and
            hasAnySibling(hasText(message)) and hasAnyAncestor(isDialog()))
        retry("Could not load the address.").performScrollTo().performClick()
        compose.onNodeWithText("Open in Maps").assertIsEnabled()
        retry("Could not load your pickup code.").performScrollTo().performClick()
        compose.onNodeWithContentDescription("0 4 2 8 1 7").performScrollTo().assertIsDisplayed()
    }

    @Test fun largeTextLongAddressAndExpiry() {
        state = state.copy(addresses = mapOf("r" to PickupAddress(address.address.repeat(6))))
        show(large = true)
        compose.onNodeWithText("Bread").performClick()
        compose.onNodeWithContentDescription("0 4 2 8 1 7").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Open in Maps").performScrollTo().assertIsDisplayed()
        compose.runOnIdle {
            state = state.copy(upcoming = emptyList(), past = listOf(pickup.copy(status = ReservationStatus.Expired)))
        }
        compose.onNodeWithText("Open in Maps").assertDoesNotExist()
        compose.onNodeWithText("History").performClick()
        compose.onNodeWithText("Expired").assertIsDisplayed()
    }

    @Test fun mapUsesPinBeforeAddress() {
        val pin = LocationData(43.2, 76.9, "Pin")
        assertEquals("geo:43.2,76.9?q=43.2,76.9", pickupMapUri(address.copy(pin = pin)).toString())
        assertEquals("geo:0,0?q=82%20Abay%20Avenue%2C%20Almaty", pickupMapUri(address).toString())
    }

    @Test fun loadingLoadErrorAndEmptyTabs() {
        state = ActivityUiState(loading = true)
        show()
        compose.onNode(hasProgressBarRangeInfo(ProgressBarRangeInfo.Indeterminate)).assertIsDisplayed()
        compose.runOnIdle { state = ActivityUiState(loading = false, loadError = true, now = now) }
        compose.onNodeWithText("Could not load your pickups.").assertIsDisplayed()
        compose.onNodeWithText("Try again").performClick()
        compose.runOnIdle { assertEquals(1, retries) }
        compose.runOnIdle { state = ActivityUiState(loading = false, now = now) }
        compose.onNodeWithText("No upcoming pickups").assertIsDisplayed()
        compose.onNodeWithText("Browse food").assertIsDisplayed()
        compose.onNodeWithText("History").performClick()
        compose.onNodeWithText("No pickup history").assertIsDisplayed()
    }

    @Test fun cancellingDisablesCancelDialogButtons() {
        show()
        compose.onNodeWithText("Bread").performClick()
        compose.onNodeWithText("Cancel reservation").performScrollTo().performClick()
        compose.runOnIdle { state = state.copy(cancellingId = "r") }
        compose.onNodeWithText("Cancelling…").assertIsNotEnabled()
        compose.onNodeWithText("Keep reservation").assertIsNotEnabled()
    }
}
