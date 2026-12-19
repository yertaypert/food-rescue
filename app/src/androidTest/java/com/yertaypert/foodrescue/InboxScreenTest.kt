package com.yertaypert.foodrescue

import androidx.compose.runtime.*
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.yertaypert.foodrescue.domain.model.*
import com.yertaypert.foodrescue.domain.notifications.InboxHistory
import com.yertaypert.foodrescue.domain.notifications.InboxNotification
import com.yertaypert.foodrescue.domain.notifications.NotificationType
import com.yertaypert.foodrescue.presentation.screens.*
import com.yertaypert.foodrescue.presentation.theme.FoodRescueTheme
import com.yertaypert.foodrescue.domain.repository.NotificationRepository
import com.yertaypert.foodrescue.presentation.AccountAccess
import com.yertaypert.foodrescue.presentation.SessionState
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class InboxScreenTest {
    @get:Rule val compose = createComposeRule()

    @Test fun guestAndSignedInBadge() {
        val count = mutableStateOf<Int?>(null)
        compose.setContent {
            FoodRescueTheme {
                FeedScreen(
                    uiState = FeedUiState(), onCategorySelected = {}, onRetry = {},
                    onListingClick = {}, onProfileClick = {}, unreadCount = count.value,
                    onSearchQueryChange = {}, onClearFilters = {}
                )
            }
        }
        compose.onNodeWithContentDescription("Notifications").assertDoesNotExist()
        compose.runOnIdle { count.value = 123 }
        compose.onNodeWithContentDescription("Notifications").assertIsDisplayed()
        compose.onNodeWithText("99+").assertIsDisplayed()
        compose.runOnIdle { count.value = 0 }
        compose.onNodeWithText("99+").assertDoesNotExist()
    }

    @Test fun switchingAccountsStopsOldHistoryAndIgnoresStaleReadActions() {
        val now = System.currentTimeMillis()
        val booking = Reservation("one", "listing", "Bread", "Bakery", now + 10000, now + 60000,
            ReservationStatus.Reserved, now, now)
        val owner = MutableStateFlow(InboxHistory(listOf(booking), emptyList(), emptySet()))
        val seeker = MutableStateFlow(InboxHistory(emptyList(), emptyList(), emptySet()))
        val writes = mutableListOf<Pair<String, Set<String>>>()
        val vm = NotificationsViewModel(object : NotificationRepository {
            override fun observeHistory(uid: String, business: Boolean) = if (business) owner else seeker
            override suspend fun markRead(uid: String, ids: Set<String>) {
                writes += uid to ids
                owner.value = owner.value.copy(readIds = ids)
            }
        })
        compose.setContent {
            val state by vm.state.collectAsState()
            androidx.compose.material3.Text(state.unreadIds.size.toString())
        }
        compose.runOnIdle { vm.setAccount(SessionState("owner", AccountAccess.Business)) }
        compose.waitUntil(5000) { vm.state.value.unreadIds.size == 1 }
        val old = vm.state.value
        compose.runOnIdle { vm.markRead(old, old.items.single()) }
        compose.waitUntil(5000) { vm.state.value.items.singleOrNull()?.isRead == true }
        compose.runOnIdle { vm.setAccount(SessionState("seeker", AccountAccess.Regular)) }
        compose.waitUntil(5000) {
            owner.subscriptionCount.value == 0 && seeker.subscriptionCount.value == 1 &&
                vm.state.value.session.uid == "seeker" && !vm.state.value.loading
        }
        compose.runOnIdle {
            owner.value = owner.value.copy(readIds = emptySet())
            vm.markRead(old)
            assertEquals(listOf("owner" to old.unreadIds), writes)
        }
        compose.onNodeWithText("0").assertIsDisplayed()
        compose.runOnIdle { vm.setAccount(SessionState(access = AccountAccess.Guest)) }
        compose.waitUntil(5000) { seeker.subscriptionCount.value == 0 && vm.state.value.session.uid == null }
    }

    @Test fun businessOpensListing() = openTarget(true)
    @Test fun seekerOpensPastPickup() = openTarget(false)

    private fun openTarget(business: Boolean) {
        val now = System.currentTimeMillis()
        val rows = (0..25).map {
            Reservation("r$it", "l$it", "Bread $it", "Shop", now - 10000, now + 100000,
                ReservationStatus.PickedUp, now - 1000, now - 5000)
        }
        val listings = rows.map {
            Listing(it.listingId, it.title, "Shop", null, Category.Bakery, 0, "", status = ListingStatus.PickedUp)
        }
        val events = InboxHistory(listOf(rows.last()), emptyList(), emptySet()).events(business, now)
        compose.setContent {
            var target by remember { mutableStateOf<String?>(null) }
            var items by remember { mutableStateOf(events) }
            FoodRescueTheme {
                if (target == null) {
                    NotificationsScreen(NotificationsUiState(loading = false, items = items), true, {}, {}, {},
                        onMarkAll = { items = items.map { it.copy(isRead = true) } },
                        onOpen = { target = it.targetId })
                } else if (business) {
                    MyListingsScreen(MyListingsUiState(loading = false, approved = true, listings = listings),
                        {}, {}, {}, {}, {}, { _, _ -> }, {}, {}, { _, _ -> }, targetId = target)
                } else {
                    ActivityScreen(ActivityUiState(loading = false, past = rows),
                        {}, {}, {}, {}, { _, _ -> }, targetId = target)
                }
            }
        }
        compose.onNodeWithText("Enable notifications").assertIsDisplayed()
        compose.onNodeWithText("Mark all as read").assertIsEnabled().performClick()
        compose.onNodeWithText("Mark all as read").assertIsNotEnabled()
        compose.onNodeWithText("Pickup completed").performClick()
        compose.onNodeWithText("Bread 25").assertIsDisplayed()
    }

    @Test fun notificationsLoadingEmptyErrorAndWriteError() {
        var retries = 0
        val state = mutableStateOf(NotificationsUiState(loading = true))
        compose.setContent {
            FoodRescueTheme {
                NotificationsScreen(state.value, false, {}, { retries++ }, {}, {}, {})
            }
        }
        compose.onNode(hasProgressBarRangeInfo(ProgressBarRangeInfo.Indeterminate)).assertIsDisplayed()
        compose.runOnIdle { state.value = NotificationsUiState(loading = false) }
        compose.onNodeWithText("You're all caught up").assertIsDisplayed()
        compose.runOnIdle { state.value = NotificationsUiState(loading = false, loadError = true) }
        compose.onNodeWithText("Could not load notifications.").assertIsDisplayed()
        compose.onNodeWithText("Try again").performClick()
        compose.runOnIdle { assertEquals(1, retries) }
        val now = System.currentTimeMillis()
        compose.runOnIdle {
            state.value = NotificationsUiState(loading = false, writeError = true, now = now,
                items = listOf(InboxNotification("a", NotificationType.NewReservation, "Bread", now, "1", false)))
        }
        compose.onNodeWithText("Couldn't save read status. Try marking notifications again.").assertIsDisplayed()
        compose.onNodeWithText("Mark all as read").assertIsEnabled()
    }
}
