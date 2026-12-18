package com.yertaypert.foodrescue.presentation.screens

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.yertaypert.foodrescue.domain.location.SavedAddress
import com.yertaypert.foodrescue.domain.model.Category
import com.yertaypert.foodrescue.domain.model.Listing
import com.yertaypert.foodrescue.domain.model.ListingStatus
import com.yertaypert.foodrescue.domain.model.ListingDraft
import com.yertaypert.foodrescue.domain.model.MAX_PICKUP_INSTRUCTIONS_LENGTH
import com.yertaypert.foodrescue.domain.model.LocationData
import com.yertaypert.foodrescue.domain.repository.InvalidPickupAddressException
import com.yertaypert.foodrescue.domain.repository.ListingRepository
import com.yertaypert.foodrescue.domain.repository.ListingUnavailableException
import com.yertaypert.foodrescue.domain.repository.PickupAddressBookAccessDeniedException
import com.yertaypert.foodrescue.domain.repository.PickupAddressBookSnapshot
import com.yertaypert.foodrescue.domain.repository.PickupConfirmation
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
private const val EXPIRED_PICKUP_MESSAGE = "That pickup end time has passed. Pick a new time."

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
    val error: String? = null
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
    val actionError: String? = null,
    val pickupConfirmation: PickupConfirmationFeedback? = null,
    val addresses: List<SavedAddress> = emptyList(),
    val addressBookStatus: PickupAddressBookStatus = PickupAddressBookStatus.Loading,
    val addressBusy: Boolean = false,
    val addressError: String? = null,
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
class MyListingsViewModel @Inject constructor(private val repository: ListingRepository) : ViewModel() {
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
                _state.update { it.copy(addressError = "Could not update pickup addresses. Try again.") }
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
                _state.update { it.copy(actionError = "Choose pickup times that occur once in your local time zone.") }
                return PickupPublishResult.Handled
            }
            is PickupPublishTimes.Valid -> result
        }
        val draft = ListingDraft(
            title.trim(), description.trim(), category, addressId, times.startMillis, times.endMillis,
            pickupInstructions = pickupInstructions.trim().takeIf(String::isNotEmpty),
            photoJpeg = photoJpeg
        )
        val error = when {
            draft.title.length !in 1..100 -> "Enter a food name between 1 and 100 characters."
            draft.description.length !in 1..1000 -> "Enter a description between 1 and 1,000 characters."
            addressId.isBlank() -> "Choose a pickup address."
            (draft.pickupInstructions?.length ?: 0) > MAX_PICKUP_INSTRUCTIONS_LENGTH ->
                "Keep pickup instructions to $MAX_PICKUP_INSTRUCTIONS_LENGTH characters or fewer."
            draft.pickupStartMillis >= draft.pickupEndMillis -> "Pickup must end after it starts."
            else -> null
        }
        if (error != null) {
            _state.update { it.copy(actionError = error) }
            return PickupPublishResult.Handled
        }
        act("Could not publish the listing. Try again.") {
            repository.publish(draft)
            _state.update { it.copy(published = true) }
        }
        return PickupPublishResult.Handled
    }

    internal fun clearExpiredPickupError() {
        _state.update {
            if (it.actionError == EXPIRED_PICKUP_MESSAGE) it.copy(actionError = null) else it
        }
    }

    fun withdraw(listing: Listing) = act("Could not withdraw the listing. Try again.") {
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
                    PickupConfirmation.IncorrectCode -> "Code didn’t match. Ask the seeker to check Pickup details."
                    PickupConfirmation.AttemptLimit -> "Too many attempts. Wait up to two minutes and try again."
                    PickupConfirmation.ReservationChanged -> "This reservation has changed. Check the listing status."
                }
                _state.update { it.copy(pickupConfirmation = PickupConfirmationFeedback(reservationId, error)) }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                _state.update {
                    it.copy(pickupConfirmation = PickupConfirmationFeedback(
                        reservationId, "Could not confirm the pickup. Try again."
                    ))
                }
            } finally {
                _state.update { it.copy(busy = false) }
            }
        }
    }

    private fun act(fallbackMessage: String, operation: suspend () -> Unit) {
        if (_state.value.busy) return
        _state.update { it.copy(busy = true, actionError = null) }
        viewModelScope.launch {
            try {
                operation()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w("MyListingsViewModel", fallbackMessage, e)
                val message = when (e) {
                    is InvalidPickupAddressException -> "This pickup address is no longer available. Choose an address."
                    is ListingUnavailableException -> "This listing has changed. Check its current status."
                    else -> fallbackMessage
                }
                _state.update { it.copy(actionError = message) }
            } finally {
                _state.update { it.copy(busy = false) }
            }
        }
    }
}
