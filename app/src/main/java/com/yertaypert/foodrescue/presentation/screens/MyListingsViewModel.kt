package com.yertaypert.foodrescue.presentation.screens

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.yertaypert.foodrescue.domain.location.AddressLookupUnavailableException
import com.yertaypert.foodrescue.domain.model.Category
import com.yertaypert.foodrescue.domain.model.Listing
import com.yertaypert.foodrescue.domain.model.ListingDraft
import com.yertaypert.foodrescue.domain.repository.InvalidPickupAddressException
import com.yertaypert.foodrescue.domain.repository.ListingRepository
import com.yertaypert.foodrescue.domain.repository.ListingUnavailableException
import com.yertaypert.foodrescue.presentation.util.pickupClock
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.time.format.ResolverStyle
import java.util.Locale
import javax.inject.Inject

internal val pickupInputFormat = DateTimeFormatter.ofPattern("uuuu-MM-dd HH:mm", Locale.ROOT)
    .withResolverStyle(ResolverStyle.STRICT)

data class MyListingsUiState(
    val loading: Boolean = true,
    val loadError: Boolean = false,
    val approved: Boolean = false,
    val listings: List<Listing> = emptyList(),
    val now: Long = System.currentTimeMillis(),
    val busy: Boolean = false,
    val published: Boolean = false,
    val hasExistingPickups: Boolean = false,
    val actionError: String? = null
)

@HiltViewModel
class MyListingsViewModel @Inject constructor(private val repository: ListingRepository) : ViewModel() {
    private val _state = MutableStateFlow(MyListingsUiState())
    val state = _state.asStateFlow()
    private var observation: Job? = null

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

    fun resetEditor() = _state.update { it.copy(published = false, actionError = null) }

    fun publish(title: String, description: String, category: Category, address: String, start: String, end: String) {
        if (_state.value.busy || !_state.value.approved) return
        val draft = try {
            ListingDraft(title.trim(), description.trim(), category, address.trim(), parseTime(start), parseTime(end))
        } catch (_: DateTimeParseException) {
            _state.update { it.copy(actionError = "Enter valid pickup dates and times using YYYY-MM-DD HH:MM.") }
            return
        }
        val error = when {
            draft.title.length !in 1..100 -> "Enter a food name between 1 and 100 characters."
            draft.description.length !in 1..1000 -> "Enter a description between 1 and 1,000 characters."
            draft.address.length !in 1..300 || draft.address.none(Char::isDigit) ->
                "Enter an Almaty street and building number."
            draft.pickupStartMillis >= draft.pickupEndMillis -> "Pickup must end after it starts."
            draft.pickupEndMillis <= System.currentTimeMillis() -> "Choose a pickup window that ends in the future."
            else -> null
        }
        if (error != null) {
            _state.update { it.copy(actionError = error) }
            return
        }
        act("Could not publish the listing. Try again.") {
            repository.publish(draft)
            _state.update { it.copy(published = true) }
        }
    }

    fun withdraw(listing: Listing) = act("Could not withdraw the listing. Try again.") {
        repository.withdraw(listing.id)
    }

    fun confirm(listing: Listing) = act("Could not confirm the pickup. Try again.") {
        repository.confirmPickup(listing)
    }

    private fun parseTime(input: String): Long {
        val value = LocalDateTime.parse(input.trim(), pickupInputFormat)
        val offset = ZoneId.systemDefault().rules.getValidOffsets(value).singleOrNull()
            ?: throw DateTimeParseException("Ambiguous or invalid local time", input, 0)
        return value.toInstant(offset).toEpochMilli()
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
                    is InvalidPickupAddressException -> "Enter a more specific Almaty street and building number."
                    is AddressLookupUnavailableException -> "Address search is unavailable. Try again."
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
