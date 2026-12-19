package com.yertaypert.foodrescue

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.yertaypert.foodrescue.data.local.SampleData
import com.yertaypert.foodrescue.domain.analytics.AnalyticsLogger
import com.yertaypert.foodrescue.domain.model.*
import com.yertaypert.foodrescue.domain.repository.AuthRepository
import com.yertaypert.foodrescue.domain.repository.ListingRepository
import com.yertaypert.foodrescue.domain.repository.ListingUnavailableException
import com.yertaypert.foodrescue.domain.usecase.ReserveListingUseCase
import com.yertaypert.foodrescue.presentation.screens.DetailUiState
import com.yertaypert.foodrescue.presentation.screens.DetailViewModel
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.runBlocking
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
    private var instructions = CompletableDeferred<String?>()
    private var writes = 0
    private var events = 0
    private lateinit var model: DetailViewModel
    private val state get() = model.uiState.value as DetailUiState.Success

    private val repository = object : ListingRepository by UnusedListingRepository {
        override suspend fun getPickupInstructions(listingId: String) = instructions.await()
        override fun observeListing(id: String) = listing
        override fun observeReservations() = reservations
        override suspend fun reserve(listingId: String): String {
            writes++
            return result.await()
        }
    }
    private val auth = object : AuthRepository {
        override var currentUserId: String? = "seeker"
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
                DetailViewModel(
                    SavedStateHandle(mapOf("listingId" to original.id)), repository, auth,
                    ReserveListingUseCase(repository, auth), analytics
                )
            }
        }
        compose.waitUntil(5000) { model.uiState.value is DetailUiState.Success }
    }

    @Test fun reservationRejectsGuestsOwnersAndUnavailableListingsBeforeWriting() = runBlocking {
        val reserve = ReserveListingUseCase(repository, auth)
        result.complete("unexpected")
        suspend fun rejected(candidate: Listing) {
            try {
                reserve(candidate)
                fail("Expected an unavailable listing")
            } catch (_: ListingUnavailableException) {
                assertEquals(0, writes)
            }
        }
        rejected(original.copy(ownerId = "seeker"))
        rejected(original.copy(pickupEndMillis = 1))
        rejected(original.copy(status = ListingStatus.Reserved))
        auth.currentUserId = null
        rejected(original)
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

    @Test fun instructionRetryPreservesReservationAndIsolatesAccounts() {
        start()
        compose.runOnIdle {
            model.loadPickupInstructions("seeker")
            instructions.completeExceptionally(IllegalStateException("offline"))
        }
        compose.waitUntil(5000) { state.pickupInstructions?.loadFailed == true }
        compose.runOnIdle {
            instructions = CompletableDeferred()
            model.loadPickupInstructions("seeker")
            model.onClaimClick()
            result.complete("new")
        }
        compose.waitUntil(5000) { state.reservationId == "new" }
        instructions.complete("Side door")
        compose.waitUntil(5000) { state.pickupInstructions?.text == "Side door" }
        listing.value = original.copy(title = "Updated")
        compose.waitUntil(5000) { state.listing.title == "Updated" }
        compose.runOnIdle {
            assertEquals("new", state.reservationId)
            assertEquals("Side door", state.pickupInstructions?.text)
            instructions = CompletableDeferred()
            model.loadPickupInstructions("seeker")
            auth.currentUserId = "another"
            instructions.complete("Old account")
        }
        compose.runOnIdle {
            assertNull(state.pickupInstructions?.text)
            instructions = CompletableDeferred("Front desk")
            model.loadPickupInstructions("another")
        }
        compose.waitUntil(5000) { state.pickupInstructions?.text == "Front desk" }
        compose.runOnIdle {
            assertEquals("another", state.pickupInstructions?.userId)
            model.loadPickupInstructions(null)
            assertNull(state.pickupInstructions)
        }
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
