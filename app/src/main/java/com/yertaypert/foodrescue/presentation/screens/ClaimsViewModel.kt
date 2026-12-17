package com.yertaypert.foodrescue.presentation.screens

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.yertaypert.foodrescue.domain.model.Reservation
import com.yertaypert.foodrescue.domain.model.PickupAddress
import com.yertaypert.foodrescue.domain.model.ReservationStatus
import com.yertaypert.foodrescue.domain.repository.ListingRepository
import com.yertaypert.foodrescue.presentation.util.pickupClock
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class ActivityUiState(
    val loading: Boolean = true,
    val loadError: Boolean = false,
    val upcoming: List<Reservation> = emptyList(),
    val past: List<Reservation> = emptyList(),
    val addresses: Map<String, PickupAddress> = emptyMap(),
    val addressErrors: Set<String> = emptySet(),
    val pickupCodes: Map<String, PickupCodeState> = emptyMap(),
    val cancellingId: String? = null,
    val cancellationErrorId: String? = null,
    val now: Long = System.currentTimeMillis()
)

sealed interface PickupCodeState {
    data object Loading : PickupCodeState
    data class Ready(val code: String) : PickupCodeState
    data object Error : PickupCodeState
}

@HiltViewModel
class ClaimsViewModel @Inject constructor(private val repository: ListingRepository) : ViewModel() {
    private val _uiState = MutableStateFlow(ActivityUiState())
    val uiState = _uiState.asStateFlow()
    private var observation: Job? = null
    private val addressRequests = mutableMapOf<String, Job>()
    private val codeRequests = mutableMapOf<String, Job>()

    init {
        retry()
    }

    fun retry() {
        observation?.cancel()
        observation = viewModelScope.launch {
            _uiState.update { it.copy(loading = true, loadError = false) }
            try {
                combine(repository.observeReservations(), pickupClock()) { reservations, now ->
                    val (upcoming, past) = reservations.map { it.copy(status = it.statusAt(now)) }
                        .partition { it.status == ReservationStatus.Reserved }
                    Triple(upcoming, past, now)
                }.collect { (upcoming, past, now) ->
                    val activeIds = upcoming.mapTo(mutableSetOf()) { it.id }
                    (addressRequests.keys - activeIds).forEach { addressRequests.remove(it)?.cancel() }
                    (codeRequests.keys - activeIds).forEach { codeRequests.remove(it)?.cancel() }
                    _uiState.update {
                        it.copy(
                            loading = false,
                            now = now,
                            upcoming = upcoming.sortedBy(Reservation::pickupStartMillis),
                            past = past.sortedByDescending { reservation ->
                                if (reservation.status == ReservationStatus.Expired) reservation.pickupEndMillis
                                else reservation.updatedAtMillis
                            },
                            addresses = it.addresses.filterKeys(activeIds::contains),
                            addressErrors = it.addressErrors.intersect(activeIds),
                            pickupCodes = it.pickupCodes.filterKeys(activeIds::contains)
                        )
                    }
                    upcoming.forEach { reservation ->
                        val state = _uiState.value
                        if (reservation.id !in state.addresses && reservation.id !in state.addressErrors) {
                            loadAddress(reservation)
                        }
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w("ActivityViewModel", "Could not load reservations", e)
                _uiState.value = ActivityUiState(loading = false, loadError = true)
            }
        }
    }

    fun loadAddress(reservation: Reservation) {
        val id = reservation.id
        if (addressRequests[id]?.isActive == true) return
        addressRequests[id] = viewModelScope.launch {
            _uiState.update { it.copy(addressErrors = it.addressErrors - id) }
            try {
                val address = repository.getPickupAddress(reservation.listingId)
                _uiState.update { it.copy(addresses = it.addresses + (id to address)) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w("ActivityViewModel", "Could not load pickup address", e)
                _uiState.update { it.copy(addressErrors = it.addressErrors + id) }
            }
        }
    }

    fun cancel(reservation: Reservation) {
        if (_uiState.value.cancellingId != null) return
        _uiState.update { it.copy(cancellingId = reservation.id, cancellationErrorId = null) }
        viewModelScope.launch {
            try {
                repository.cancel(reservation)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w("ActivityViewModel", "Could not cancel reservation", e)
                _uiState.update { it.copy(cancellationErrorId = reservation.id) }
            } finally {
                _uiState.update { it.copy(cancellingId = null) }
            }
        }
    }

    fun loadPickupCode(reservation: Reservation, retry: Boolean) {
        val id = reservation.id
        if (_uiState.value.upcoming.none { it.id == id } || codeRequests[id]?.isActive == true) return
        val current = _uiState.value.pickupCodes[id]
        if (current != null && !(retry && current == PickupCodeState.Error)) return
        _uiState.update { it.copy(pickupCodes = it.pickupCodes + (id to PickupCodeState.Loading)) }
        codeRequests[id] = viewModelScope.launch {
            val result = try {
                PickupCodeState.Ready(repository.getPickupCode(reservation))
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                PickupCodeState.Error
            }
            _uiState.update {
                if (it.upcoming.any { pickup -> pickup.id == id }) {
                    it.copy(pickupCodes = it.pickupCodes + (id to result))
                } else it
            }
        }
    }
}
