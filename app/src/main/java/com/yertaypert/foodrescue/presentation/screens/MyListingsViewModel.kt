package com.yertaypert.foodrescue.presentation.screens

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.yertaypert.foodrescue.R
import com.yertaypert.foodrescue.domain.location.SavedAddress
import com.yertaypert.foodrescue.domain.model.Category
import com.yertaypert.foodrescue.domain.model.Listing
import com.yertaypert.foodrescue.domain.model.ListingStatus
import com.yertaypert.foodrescue.domain.model.ListingDraft
import com.yertaypert.foodrescue.domain.model.LocationData
import com.yertaypert.foodrescue.domain.repository.InvalidPickupAddressException
import com.yertaypert.foodrescue.domain.repository.ListingRepository
import com.yertaypert.foodrescue.domain.repository.ListingUnavailableException
import com.yertaypert.foodrescue.domain.repository.PickupAddressBookAccessDeniedException
import com.yertaypert.foodrescue.domain.repository.PickupAddressBookSnapshot
import com.yertaypert.foodrescue.domain.repository.PickupConfirmation
import com.yertaypert.foodrescue.domain.usecase.PublishListingUseCase
import com.yertaypert.foodrescue.presentation.util.UiText
import com.yertaypert.foodrescue.presentation.util.pickupClock
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDateTime
import java.time.ZoneId
import javax.inject.Inject

private const val ADDRESS_BOOK_TIMEOUT_MS = 10_000L

internal enum class PickupPublishResult { Handled, DeadlineExpired }

internal sealed interface PickupPublishTimes {
    data class Valid(val startMillis: Long, val endMillis: Long) : PickupPublishTimes
    data object Expired : PickupPublishTimes
    data object InvalidLocalTime : PickupPublishTimes
}

internal fun pickupPublishTimes(
    start: LocalDateTime?,
    end: LocalDateTime,
    zone: ZoneId,
    publishedAt: Long
): PickupPublishTimes {
    val endMillis = end.pickupTimeMillis(zone) ?: return PickupPublishTimes.InvalidLocalTime
    if (endMillis <= publishedAt) return PickupPublishTimes.Expired
    val startMillis = if (start == null) publishedAt else {
        val scheduled = start.pickupTimeMillis(zone) ?: return PickupPublishTimes.InvalidLocalTime
        maxOf(scheduled, publishedAt)
    }
    return PickupPublishTimes.Valid(startMillis, endMillis)
}

private fun LocalDateTime.pickupTimeMillis(zone: ZoneId): Long? {
    val offset = zone.rules.getValidOffsets(this).singleOrNull() ?: return null
    return toInstant(offset).toEpochMilli()
}

enum class PickupAddressBookStatus { Loading, Ready, Unavailable, AccessDenied }

sealed interface ListingPickupAddressState {
    data object Loading : ListingPickupAddressState
    data class Ready(val address: String) : ListingPickupAddressState
    data object Unavailable : ListingPickupAddressState
}

data class PickupConfirmationFeedback(
    val reservationId: String,
    val error: UiText? = null
)

data class MyListingsUiState(
    val loading: Boolean = true,
    val loadError: Boolean = false,
    val approved: Boolean = false,
    val listings: List<Listing> = emptyList(),
    val now: Long = System.currentTimeMillis(),
    val busy: Boolean = false,
    val published: Boolean = false,
    val returnToActive: Boolean = false,
    val hasExistingPickups: Boolean = false,
    val actionError: UiText? = null,
    val pickupConfirmation: PickupConfirmationFeedback? = null,
    val addresses: List<SavedAddress> = emptyList(),
    val addressBookStatus: PickupAddressBookStatus = PickupAddressBookStatus.Loading,
    val addressBusy: Boolean = false,
    val addressError: UiText? = null,
    val savedAddress: SavedAddress? = null,
    val listingPickupAddresses: Map<String, ListingPickupAddressState> = emptyMap()
) {
    private val groups by lazy {
        listings.partition { it.isAvailable(now) || (it.status == ListingStatus.Reserved && now < it.pickupEndMillis) }
    }
    val active get() = groups.first
    val past get() = groups.second
}

@HiltViewModel
class MyListingsViewModel @Inject constructor(
    private val repository: ListingRepository,
    private val publishListing: PublishListingUseCase
) : ViewModel() {
    private val _state = MutableStateFlow(MyListingsUiState())
    val state = _state.asStateFlow()
    private var observation: Job? = null
    private var addressObservation: Job? = null
    private var observedAddressOwner: String? = null

    init {
        retry()
    }

    fun retry() {
        observation?.cancel()
        observation = viewModelScope.launch {
            _state.update { it.copy(loading = true, loadError = false) }
            try {
                val reservations = repository.observeReservations().catch { error ->
                    Log.w("MyListingsViewModel", "Could not check existing pickups", error)
                    emit(emptyList())
                }
                combine(
                    repository.observeMyListings(), repository.observePublishingApproval(), reservations, pickupClock()
                ) { listings, approved, pickups, now ->
                    _state.update {
                        it.copy(
                            loading = false,
                            listings = listings.sortedByDescending(Listing::pickupStartMillis),
                            approved = approved,
                            hasExistingPickups = pickups.isNotEmpty(),
                            now = now
                        )
                    }
                }.collect {}
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w("MyListingsViewModel", "Could not load listings", e)
                _state.update { it.copy(loading = false, loadError = true) }
            }
        }
    }

    fun resetEditor() = _state.update {
        it.copy(returnToActive = it.published, published = false, actionError = null)
    }

    fun onReturnedToActive() = _state.update { it.copy(returnToActive = false) }

    fun loadListingPickupAddress(listingId: String, retry: Boolean) {
        val current = _state.value
        if (current.listings.none { it.id == listingId }) return
        val addressState = current.listingPickupAddresses[listingId]
        if (addressState != null && !(retry && addressState == ListingPickupAddressState.Unavailable)) return

        _state.update {
            it.copy(
                listingPickupAddresses = it.listingPickupAddresses +
                    (listingId to ListingPickupAddressState.Loading)
            )
        }
        viewModelScope.launch {
            val result = try {
                ListingPickupAddressState.Ready(repository.getPickupAddress(listingId).address)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w("MyListingsViewModel", "Could not load listing pickup address", e)
                ListingPickupAddressState.Unavailable
            }
            _state.update {
                it.copy(listingPickupAddresses = it.listingPickupAddresses + (listingId to result))
            }
        }
    }

    fun observeAddressBook(uid: String, retry: Boolean = false) {
        if (!retry && observedAddressOwner == uid) return
        observedAddressOwner = uid
        addressObservation?.cancel()
        _state.update { it.copy(addresses = emptyList(), addressBookStatus = PickupAddressBookStatus.Loading) }
        addressObservation = viewModelScope.launch {
            val initialResponseTimeout = launch {
                delay(ADDRESS_BOOK_TIMEOUT_MS)
                _state.update { it.copy(addressBookStatus = PickupAddressBookStatus.Unavailable) }
            }
            try {
                repository.observePickupLocations(uid).collect { snapshot ->
                    when (snapshot) {
                        is PickupAddressBookSnapshot.Current -> {
                            initialResponseTimeout.cancel()
                            _state.update {
                                it.copy(addresses = snapshot.addresses, addressBookStatus = PickupAddressBookStatus.Ready)
                            }
                        }
                        PickupAddressBookSnapshot.Cached -> _state.update {
                            if (it.addressBookStatus == PickupAddressBookStatus.Ready) {
                                it.copy(addresses = emptyList(), addressBookStatus = PickupAddressBookStatus.Unavailable)
                            } else it
                        }
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                observedAddressOwner = null
                val status = if (e is PickupAddressBookAccessDeniedException) PickupAddressBookStatus.AccessDenied
                    else PickupAddressBookStatus.Unavailable
                _state.update { it.copy(addresses = emptyList(), addressBookStatus = status) }
            } finally {
                initialResponseTimeout.cancel()
            }
        }
    }

    fun clearAddressResult() = _state.update { it.copy(savedAddress = null, addressError = null) }

    fun savePickupLocation(id: String?, location: LocationData, label: String) = editAddressBook {
        val address = repository.savePickupLocation(id, location, label)
        _state.update { it.copy(savedAddress = address) }
    }

    fun removePickupLocation(id: String) = editAddressBook { repository.removePickupLocation(id) }

    private fun editAddressBook(operation: suspend () -> Unit) {
        if (_state.value.addressBusy || !_state.value.approved) return
        _state.update { it.copy(savedAddress = null, addressError = null, addressBusy = true) }
        viewModelScope.launch {
            try {
                operation()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                _state.update { it.copy(addressError = UiText.res(R.string.mylistings_address_update_error)) }
            } finally {
                _state.update { it.copy(addressBusy = false) }
            }
        }
    }

    internal fun publish(
        title: String,
        description: String,
        category: Category,
        addressId: String,
        start: LocalDateTime?,
        end: LocalDateTime,
        pickupInstructions: String,
        photoJpeg: ByteArray? = null
    ): PickupPublishResult {
        if (_state.value.busy || !_state.value.approved) return PickupPublishResult.Handled
        val publishedAt = System.currentTimeMillis()
        val times = when (val result = pickupPublishTimes(start, end, ZoneId.systemDefault(), publishedAt)) {
            PickupPublishTimes.Expired -> {
                _state.update { it.copy(actionError = EXPIRED_PICKUP_MESSAGE, now = publishedAt) }
                return PickupPublishResult.DeadlineExpired
            }
            PickupPublishTimes.InvalidLocalTime -> {
                _state.update { it.copy(actionError = UiText.res(R.string.mylistings_invalid_local_time)) }
                return PickupPublishResult.Handled
            }
            is PickupPublishTimes.Valid -> result
        }
        val draft = ListingDraft(
            title, description, category, addressId, times.startMillis, times.endMillis,
            pickupInstructions = pickupInstructions, photoJpeg = photoJpeg
        )
        act(UiText.res(R.string.mylistings_publish_error)) {
            val error = publishListing(draft, publishedAt)
            _state.update { it.copy(published = error == null, actionError = error?.message()) }
        }
        return PickupPublishResult.Handled
    }

    internal fun clearExpiredPickupError() {
        _state.update {
            if (it.actionError == EXPIRED_PICKUP_MESSAGE) it.copy(actionError = null) else it
        }
    }

    fun withdraw(listing: Listing) = act(UiText.res(R.string.mylistings_withdraw_error)) {
        repository.withdraw(listing.id)
    }

    fun clearPickupConfirmation() {
        _state.update { it.copy(pickupConfirmation = null) }
    }

    fun confirm(listing: Listing, code: String) {
        val reservationId = listing.activeReservationId ?: return
        if (_state.value.busy || code.length != 6 || code.any { it !in '0'..'9' }) return
        _state.update { it.copy(busy = true, actionError = null, pickupConfirmation = null) }
        viewModelScope.launch {
            try {
                val error = when (repository.confirmPickup(listing, code)) {
                    PickupConfirmation.Confirmed -> null
                    PickupConfirmation.IncorrectCode -> UiText.res(R.string.mylistings_pickup_code_incorrect)
                    PickupConfirmation.AttemptLimit -> UiText.res(R.string.mylistings_pickup_code_attempt_limit)
                    PickupConfirmation.ReservationChanged -> UiText.res(R.string.mylistings_pickup_code_reservation_changed)
                }
                _state.update { it.copy(pickupConfirmation = PickupConfirmationFeedback(reservationId, error)) }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                _state.update {
                    it.copy(pickupConfirmation = PickupConfirmationFeedback(
                        reservationId, UiText.res(R.string.mylistings_pickup_confirm_error)
                    ))
                }
            } finally {
                _state.update { it.copy(busy = false) }
            }
        }
    }

    private fun act(fallbackMessage: UiText, operation: suspend () -> Unit) {
        if (_state.value.busy) return
        _state.update { it.copy(busy = true, actionError = null) }
        viewModelScope.launch {
            try {
                operation()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w("MyListingsViewModel", fallbackMessage.toString(), e)
                val message = when (e) {
                    is InvalidPickupAddressException -> UiText.res(R.string.mylistings_pickup_address_unavailable)
                    is ListingUnavailableException -> UiText.res(R.string.mylistings_listing_changed)
                    else -> fallbackMessage
                }
                _state.update { it.copy(actionError = message) }
            } finally {
                _state.update { it.copy(busy = false) }
            }
        }
    }
}
