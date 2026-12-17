package com.yertaypert.foodrescue.presentation.screens

import android.util.Log
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.yertaypert.foodrescue.domain.analytics.AnalyticsLogger
import com.yertaypert.foodrescue.domain.model.ReservationStatus
import com.yertaypert.foodrescue.domain.repository.AuthRepository
import com.yertaypert.foodrescue.domain.repository.FavouritesRepository
import com.yertaypert.foodrescue.domain.repository.ListingRepository
import com.yertaypert.foodrescue.domain.repository.ListingUnavailableException
import com.yertaypert.foodrescue.presentation.util.pickupClock
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import javax.inject.Inject

private const val TAG = "DetailViewModel"

@HiltViewModel
class DetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val listingRepository: ListingRepository,
    private val favouritesRepository: FavouritesRepository,
    private val authRepository: AuthRepository,
    private val analyticsLogger: AnalyticsLogger
) : ViewModel() {
    private val listingId: String = checkNotNull(savedStateHandle["listingId"])
    private val _uiState = MutableStateFlow<DetailUiState>(DetailUiState.Loading)
    val uiState = _uiState.asStateFlow()
    private val _pickupInstructions = MutableStateFlow(PickupInstructionsUiState())
    val pickupInstructions = _pickupInstructions.asStateFlow()
    private var pickupInstructionsRequest: Job? = null
    private var subscription: Job? = null
    private var observedUser: String? = null

    init {
        observeListing()
    }

    fun onResume() {
        if (observedUser != authRepository.currentUserId || _uiState.value is DetailUiState.Error) {
            observeListing()
        }
    }

    fun onRetry() = observeListing()

    fun onFavouriteClick() = favouritesRepository.toggleFavourite(listingId)

    fun loadPickupInstructions(userId: String?) {
        pickupInstructionsRequest?.cancel()
        _pickupInstructions.value = PickupInstructionsUiState(userId)
        if (userId == null || userId != authRepository.currentUserId) return
        pickupInstructionsRequest = viewModelScope.launch {
            val result = try {
                PickupInstructionsUiState(userId, listingRepository.getPickupInstructions(listingId))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Could not load pickup instructions for $listingId", e)
                PickupInstructionsUiState(userId, loadFailed = true)
            }
            if (userId == authRepository.currentUserId) _pickupInstructions.value = result
        }
    }

    fun onClaimClick() {
        val state = _uiState.value as? DetailUiState.Success ?: return
        if (!state.canReserve || state.isClaiming || state.isClaimed) return
        if (authRepository.currentUserId == null) {
            _uiState.value = state.copy(isAuthDialogVisible = true)
            return
        }
        _uiState.value = state.copy(isClaiming = true, claimError = null)
        viewModelScope.launch {
            try {
                listingRepository.reserve(listingId)
                updateSuccess { it.copy(isClaimed = true, isClaiming = false, canReserve = false) }
                analyticsLogger.logClaimCreated(state.listing)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Reservation failed for $listingId", e)
                updateSuccess {
                    val unavailable = e is ListingUnavailableException || !it.canReserve
                    it.copy(
                        isClaiming = false,
                        canReserve = !unavailable,
                        claimError = if (unavailable) "This listing is no longer available."
                        else "Could not reserve this listing. Check your connection and try again."
                    )
                }
            }
        }
    }

    fun onAuthDialogDismiss() = updateSuccess { it.copy(isAuthDialogVisible = false) }

    private fun updateSuccess(transform: (DetailUiState.Success) -> DetailUiState.Success) {
        val current = _uiState.value as? DetailUiState.Success ?: return
        _uiState.value = transform(current)
    }

    private fun observeListing() {
        subscription?.cancel()
        observedUser = authRepository.currentUserId
        val uid = observedUser
        subscription = viewModelScope.launch {
            _uiState.value = DetailUiState.Loading
            try {
                val reservations = if (uid == null) flowOf(emptyList()) else listingRepository.observeReservations()
                combine(
                    listingRepository.observeListing(listingId), favouritesRepository.favouriteIds,
                    reservations, pickupClock()
                ) { listing, favourites, mine, now ->
                    if (listing == null) {
                        DetailUiState.NotFound
                    } else {
                        val current = _uiState.value as? DetailUiState.Success ?: DetailUiState.Success(listing)
                        current.copy(
                            listing = listing.atTime(now),
                            pickupWindowLabel = listing.detailPickupWindowLabel(now),
                            isFavourite = listingId in favourites,
                            isClaimed = mine.any {
                                it.listingId == listingId && it.id == listing.activeReservationId &&
                                    it.statusAt(now) == ReservationStatus.Reserved
                            },
                            canReserve = listing.isAvailable(now) && listing.ownerId != uid
                        )
                    }
                }.collect { _uiState.value = it }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Could not load listing $listingId", e)
                _uiState.value = DetailUiState.Error("Could not load this listing. Try again.")
            }
        }
    }
}
