package com.yertaypert.foodrescue.presentation.screens

import android.util.Log
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.yertaypert.foodrescue.R
import com.yertaypert.foodrescue.domain.analytics.AnalyticsLogger
import com.yertaypert.foodrescue.domain.model.Listing
import com.yertaypert.foodrescue.domain.model.Reservation
import com.yertaypert.foodrescue.domain.model.ListingStatus
import com.yertaypert.foodrescue.domain.model.ReservationStatus
import com.yertaypert.foodrescue.domain.repository.AuthRepository
import com.yertaypert.foodrescue.domain.repository.ListingRepository
import com.yertaypert.foodrescue.domain.repository.ListingUnavailableException
import com.yertaypert.foodrescue.domain.usecase.ReserveListingUseCase
import com.yertaypert.foodrescue.presentation.util.UiText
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
    private val authRepository: AuthRepository,
    private val reserveListing: ReserveListingUseCase,
    private val analyticsLogger: AnalyticsLogger
) : ViewModel() {
    private val listingId: String = checkNotNull(savedStateHandle["listingId"])
    private val _uiState = MutableStateFlow<DetailUiState>(DetailUiState.Loading)
    val uiState = _uiState.asStateFlow()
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

    fun loadPickupInstructions(userId: String?) {
        pickupInstructionsRequest?.cancel()
        if (_uiState.value !is DetailUiState.Success) return
        val seeker = userId?.takeIf { it == authRepository.currentUserId }
        updateSuccess { it.copy(pickupInstructions = seeker?.let { uid -> PickupInstructionsUiState(uid) }) }
        if (seeker == null) return
        pickupInstructionsRequest = viewModelScope.launch {
            val result = try {
                PickupInstructionsUiState(seeker, listingRepository.getPickupInstructions(listingId))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Could not load pickup instructions for $listingId", e)
                PickupInstructionsUiState(seeker, loadFailed = true)
            }
            if (seeker == authRepository.currentUserId) {
                updateSuccess { state ->
                    if (state.pickupInstructions?.userId == seeker) state.copy(pickupInstructions = result)
                    else state
                }
            }
        }
    }

    fun onClaimClick() {
        val state = _uiState.value as? DetailUiState.Success ?: return
        if (!state.canReserve || state.isClaiming || state.isClaimed) return
        val uid = authRepository.currentUserId
        if (uid == null) {
            _uiState.value = state.copy(isAuthDialogVisible = true)
            return
        }
        _uiState.value = state.copy(isClaiming = true, claimError = null)
        viewModelScope.launch {
            val id = try {
                reserveListing(state.listing)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (uid != authRepository.currentUserId) return@launch
                Log.w(TAG, "Reservation failed for $listingId", e)
                updateSuccess {
                    val unavailable = e is ListingUnavailableException || !it.canReserve
                    it.copy(
                        isClaiming = false,
                        canReserve = !unavailable,
                        claimError = if (unavailable) UiText.res(R.string.detail_claim_unavailable)
                        else UiText.res(R.string.detail_claim_error)
                    )
                }
                return@launch
            }
            if (uid == authRepository.currentUserId) {
                updateSuccess { it.copy(reservationId = id, isClaiming = false, canReserve = false) }
            }
            analyticsLogger.logClaimCreated(state.listing)
        }
    }

    fun onAuthDialogDismiss() = updateSuccess { it.copy(isAuthDialogVisible = false) }

    private fun updateSuccess(transform: (DetailUiState.Success) -> DetailUiState.Success) {
        val current = _uiState.value as? DetailUiState.Success ?: return
        _uiState.value = transform(current)
    }

    private fun observeListing() {
        subscription?.cancel()
        pickupInstructionsRequest?.cancel()
        observedUser = authRepository.currentUserId
        val uid = observedUser
        subscription = viewModelScope.launch {
            _uiState.value = DetailUiState.Loading
            try {
                val reservations = if (uid == null) flowOf(emptyList()) else listingRepository.observeReservations()
                combine(
                    listingRepository.observeListing(listingId),
                    reservations, pickupClock()
                ) { listing, mine, now ->
                    if (listing == null) {
                        DetailUiState.NotFound
                    } else {
                        val current = _uiState.value as? DetailUiState.Success ?: DetailUiState.Success(listing)
                        // The transaction and the two listeners can arrive in any order.
                        val reservationId = current.activePickupId(listing, mine, now)
                        current.copy(
                            listing = listing.atTime(now),
                            now = now,
                            reservationId = reservationId,
                            claimError = current.claimError.takeIf { reservationId == null },
                            canReserve = reservationId == null && if (uid == null) {
                                listing.isAvailable(now)
                            } else listing.canReserve(uid, now)
                        )
                    }
                }.collect { _uiState.value = it }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Could not load listing $listingId", e)
                _uiState.value = DetailUiState.Error(UiText.res(R.string.detail_load_error))
            }
        }
    }
}

private fun DetailUiState.Success.activePickupId(
    latest: Listing,
    mine: List<Reservation>,
    now: Long
): String? {
    if (now >= latest.pickupEndMillis) return null
    val id = when (latest.status) {
        ListingStatus.Reserved -> latest.activeReservationId
        // An available snapshot predating our commit can persist until the listing listener catches up.
        ListingStatus.Available -> reservationId?.takeUnless { listing.activeReservationId == it }
        else -> null
    } ?: return null
    val pickup = mine.firstOrNull { it.id == id && it.listingId == latest.id }
    return when {
        pickup != null -> id.takeIf { pickup.statusAt(now) == ReservationStatus.Reserved }
        id == reservationId -> id
        else -> null
    }
}
