package com.yertaypert.foodrescue

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.yertaypert.foodrescue.data.local.SampleData
import com.yertaypert.foodrescue.domain.analytics.AnalyticsLogger
import com.yertaypert.foodrescue.domain.model.*
import com.yertaypert.foodrescue.domain.repository.AuthRepository
import com.yertaypert.foodrescue.domain.repository.ListingRepository
import com.yertaypert.foodrescue.presentation.screens.DetailUiState
import com.yertaypert.foodrescue.presentation.screens.DetailViewModel
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

class DetailReservationTest {
    @get:Rule val compose = createComposeRule()
    private val original = SampleData.listings.first()
    private val listing = MutableStateFlow(original)
    private val reservations = MutableStateFlow(emptyList<Reservation>())
    private var result = CompletableDeferred<String>()
    private var writes = 0
    private var events = 0
    private lateinit var model: DetailViewModel
    private val state get() = model.uiState.value as DetailUiState.Success

    private val repository = object : ListingRepository by UnusedListingRepository {
        override fun observeListing(id: String) = listing
        override fun observeReservations() = reservations
        override suspend fun reserve(listingId: String): String {
            writes++
            return result.await()
        }
    }
    private val auth = object : AuthRepository {
        override val currentUserId = "seeker"
        override val currentUserEmail = null
        override fun observeUserId() = flowOf(currentUserId)
        override suspend fun signUp(email: String, password: String, displayName: String) = error("unused")
        override suspend fun signIn(email: String, password: String) = error("unused")
        override suspend fun sendPasswordResetEmail(email: String) = error("unused")
        override suspend fun updateDisplayName(uid: String, name: String) = error("unused")
        override fun signOut() = error("unused")
    }
    private val analytics = object : AnalyticsLogger {
        override fun logScreenView(screenName: String) {}
        override fun logClaimCreated(listing: Listing) { events++ }
    }
    private fun start() {
        compose.setContent {
            model = viewModel<DetailViewModel> {
                DetailViewModel(SavedStateHandle(mapOf("listingId" to original.id)), repository, auth, analytics)
            }
        }
        compose.waitUntil(5000) { model.uiState.value is DetailUiState.Success }
    }

    @Test fun retryCommitsOnceAndSurvivesDelayedSnapshotsUntilCancelled() {
        start()
        compose.runOnIdle {
            model.onClaimClick()
            model.onClaimClick()
            assertEquals(1, writes)
            result.completeExceptionally(IllegalStateException("offline"))
        }
        compose.waitUntil(5000) { state.claimError != null }
        compose.runOnIdle {
            assertEquals(0, events)
            result = CompletableDeferred("new")
            model.onClaimClick()
        }
        compose.waitUntil(5000) { state.reservationId == "new" }
        listing.value = original.copy(title = "Delayed snapshot")
        compose.waitUntil(5000) { state.listing.title == "Delayed snapshot" }
        compose.runOnIdle {
            assertEquals("new", state.reservationId)
            assertFalse(state.canReserve)
            assertNull(state.claimError)
            model.onClaimClick()
            assertEquals(2, writes)
            assertEquals(1, events)
        }
        listing.value = original.copy(status = ListingStatus.Reserved, activeReservationId = "new")
        compose.waitUntil(5000) { state.listing.activeReservationId == "new" }
        assertEquals("new", state.reservationId)
        listing.value = original
        compose.waitUntil(5000) { state.canReserve && !state.isClaimed }
    }

    @Test fun onlyMatchingActiveReservationRestoresConfirmation() {
        listing.value = original.copy(status = ListingStatus.Reserved, activeReservationId = "new")
        val mine = Reservation("new", original.id, original.title, original.giverName, 0,
            Long.MAX_VALUE, ReservationStatus.Reserved, 0)
        reservations.value = listOf(mine.copy(id = "old"))
        start()
        assertFalse(state.isClaimed)
        reservations.value = listOf(mine)
        compose.waitUntil(5000) { state.reservationId == "new" }
        reservations.value = listOf(mine.copy(pickupEndMillis = 1))
        compose.waitUntil(5000) { !state.isClaimed }
        assertEquals(0, events)
    }
}
