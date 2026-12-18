package com.yertaypert.foodrescue.presentation.components

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.yertaypert.foodrescue.domain.location.*
import com.yertaypert.foodrescue.domain.model.LocationData
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject

internal data class PinPosition(val latitude: Double, val longitude: Double, val zoom: Double)

internal data class AddressDraft(
    val position: PinPosition = PinPosition(43.239, 76.945, 13.0),
    val address: String = "",
    val alias: String? = null,
    val approximate: Boolean = false,
    val resolved: Boolean = false,
    val moving: Boolean = false,
    val lookingUp: Boolean = false,
    val locating: Boolean = false,
    val pinError: String? = null,
    val locationError: String? = null,
    val cameraRequest: Int = 0
) {
    fun canSave(business: Boolean) = resolved && !moving && !lookingUp && !locating &&
        address.isNotBlank() && (!business || address.any(Char::isDigit))

    fun location() = LocationData(position.latitude, position.longitude, address.trim())
}

internal data class AddressResults(
    val loading: Boolean = false,
    val matches: List<AddressMatch> = emptyList(),
    val error: String? = null
)

@HiltViewModel
class AddressPickerViewModel @Inject constructor(
    private val search: AddressSearch,
    private val manualLookup: AlmatyAddressLookup,
    private val provider: LocationProvider
) : ViewModel() {
    internal val usesGeoapify = search.usesGeoapify
    private val draft = MutableStateFlow(AddressDraft())
    internal val state = draft.asStateFlow()
    private val results = MutableStateFlow(AddressResults())
    internal val suggestions = results.asStateFlow()
    private var searchJob: Job? = null
    private var reverseJob: Job? = null
    private var locationJob: Job? = null
    private var session: String? = null
    private var business = false

    internal fun open(id: String, existing: SavedAddress?, business: Boolean) {
        if (session == id) return
        close()
        session = id
        this.business = business
        existing?.location?.let {
            draft.value = AddressDraft(PinPosition(it.latitude, it.longitude, 17.0),
                address = it.displayName, resolved = true)
        }
    }

    internal fun close() {
        clearSearch()
        reverseJob?.cancel()
        locationJob?.cancel()
        session = null
        draft.value = AddressDraft()
    }

    internal fun clearSearch() {
        searchJob?.cancel()
        results.value = AddressResults()
    }

    internal fun lookup(input: String, manual: Boolean) {
        clearSearch()
        val query = input.trim()
        if (!manual && query.length < 3) return
        if (manual && query.none(Char::isDigit)) {
            results.value = AddressResults(error = "Enter a street and building number.")
            return
        }
        searchJob = viewModelScope.launch {
            results.value = AddressResults(loading = true)
            try {
                if (!manual) delay(350)
                val matches = if (manual) manualLookup.search(query) else search.suggest(query)
                ensureActive()
                results.value = if (matches.isEmpty()) AddressResults(error = "No matching address in Almaty.")
                    else AddressResults(matches = matches)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                ensureActive()
                results.value = AddressResults(error = "Address search is unavailable.")
            }
        }
    }

    internal fun select(match: AddressMatch) {
        clearSearch()
        locationJob?.cancel()
        reverseJob?.cancel()
        val location = match.location
        val position = PinPosition(location.latitude, location.longitude, if (match.approximate) 16.0 else 17.0)
        draft.value = AddressDraft(position, cameraRequest = draft.value.cameraRequest + 1)
        if (match.approximate) reverse(position, fromApproximate = true)
        else resolve(match, false)
    }

    internal fun moving() {
        locationJob?.cancel()
        reverseJob?.cancel()
        draft.value = draft.value.copy(moving = true, lookingUp = false, locating = false,
            pinError = null, locationError = null)
    }

    internal fun settled(position: PinPosition) {
        val old = draft.value
        if (!old.moving) return
        if (old.position.latitude == position.latitude && old.position.longitude == position.longitude && old.resolved) {
            draft.value = old.copy(position = position, moving = false)
        } else reverse(position)
    }

    internal fun retryPin() = reverse(draft.value.position, draft.value.approximate)

    private fun reverse(position: PinPosition, fromApproximate: Boolean = false) {
        reverseJob?.cancel()
        draft.value = AddressDraft(position, approximate = fromApproximate, lookingUp = true,
            cameraRequest = draft.value.cameraRequest, locating = draft.value.locating)
        reverseJob = viewModelScope.launch {
            try {
                delay(350)
                val match = search.reverse(position.latitude, position.longitude)
                ensureActive()
                if (match == null) draft.value = draft.value.copy(lookingUp = false,
                    pinError = "Move the pin to an address in Almaty.")
                else resolve(match, fromApproximate || match.approximate)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                ensureActive()
                draft.value = draft.value.copy(lookingUp = false, pinError = "Could not look up this pin.")
            }
        }
    }

    private fun resolve(match: AddressMatch, approximate: Boolean) {
        // The provider describes the point. The pin itself stays at the user's coordinates.
        draft.value = draft.value.copy(
            address = if (business && approximate) "" else match.location.displayName,
            alias = match.russianAlias, approximate = approximate, resolved = true, lookingUp = false
        )
    }

    internal fun editAddress(address: String) {
        if (address.length <= 300) draft.value = draft.value.copy(address = address, alias = null)
    }

    internal fun permissionDenied() {
        draft.value = draft.value.copy(locationError = "Location permission is off. Search or move the map.")
    }

    internal fun locate() {
        locationJob?.cancel()
        draft.value = draft.value.copy(locating = true, locationError = null)
        locationJob = viewModelScope.launch {
            val outcome = provider.getCurrentLocation()
            ensureActive()
            draft.value = draft.value.copy(locating = false)
            when (outcome) {
                LocationOutcome.ServicesOff -> draft.value = draft.value.copy(locationError = "Turn on device location or search for an address.")
                LocationOutcome.NoFix -> draft.value = draft.value.copy(locationError = "Location unavailable. Try again or search.")
                is LocationOutcome.Success -> {
                    draft.value = draft.value.copy(cameraRequest = draft.value.cameraRequest + 1)
                    reverse(PinPosition(outcome.data.latitude, outcome.data.longitude, 17.0))
                }
            }
        }
    }
}
