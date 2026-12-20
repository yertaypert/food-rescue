package com.yertaypert.foodrescue.presentation.screens

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.yertaypert.foodrescue.R
import com.yertaypert.foodrescue.domain.location.FeedLocationMode
import com.yertaypert.foodrescue.domain.location.FeedLocationPreference
import com.yertaypert.foodrescue.domain.location.FeedLocationPreferences
import com.yertaypert.foodrescue.domain.location.LocationOutcome
import com.yertaypert.foodrescue.domain.location.LocationProvider
import com.yertaypert.foodrescue.domain.location.SavedAddress
import com.yertaypert.foodrescue.domain.model.Category
import com.yertaypert.foodrescue.domain.model.Listing
import com.yertaypert.foodrescue.domain.model.LocationData
import com.yertaypert.foodrescue.domain.repository.ListingRepository
import com.yertaypert.foodrescue.presentation.util.UiText
import com.yertaypert.foodrescue.presentation.util.pickupClock
import com.yertaypert.foodrescue.presentation.util.distanceFrom
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject
import java.util.UUID

private const val TAG = "FeedViewModel"

@HiltViewModel
class FeedViewModel @Inject constructor(
    private val listingRepository: ListingRepository,
    private val locationProvider: LocationProvider,
    private val locationPreferences: FeedLocationPreferences
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        FeedUiState(location = FeedLocationUiState(locationPreferences.read()))
    )
    val uiState: StateFlow<FeedUiState> = _uiState.asStateFlow()

    private var allListings: List<Listing> = emptyList()
    private var accountId: String? = null
    private var locationRequest: Job? = null
    private var listingSubscription: Job? = null

    init {
        Log.d(TAG, "init")
        loadListings()
        viewModelScope.launch {
            pickupClock().collect { refreshAvailableListings() }
        }
    }

    fun onAccountChanged(uid: String?) {
        if (accountId == uid) return
        accountId = uid
        clearFilters()
    }

    fun clearFilters() {
        refreshAvailableListings { it.copy(selectedCategory = null, searchQuery = "") }
    }

    fun onSearchQueryChange(query: String) {
        refreshAvailableListings { it.copy(searchQuery = query) }
    }

    fun onCategorySelected(category: Category) {
        refreshAvailableListings { state ->
            state.copy(selectedCategory = if (state.selectedCategory == category) null else category)
        }
    }

    fun onRetry() = loadListings()

    fun onResume() {
        if (_uiState.value.content is FeedContent.Error) loadListings()
        refreshAvailableListings()
    }

    private fun refreshAvailableListings(transform: (FeedUiState) -> FeedUiState = { it }) {
        _uiState.update { current ->
            val state = transform(current)
            if (state.content is FeedContent.Success) state.withListings() else state
        }
    }

    private fun updateLocation(transform: (FeedLocationUiState) -> FeedLocationUiState) {
        refreshAvailableListings { it.copy(location = transform(it.location)) }
    }

    fun selectLocationMode(mode: FeedLocationMode) {
        val preference = _uiState.value.location.preference
        if (mode == FeedLocationMode.SavedAddress && preference.savedAddress == null) return
        if (mode == preference.mode) return
        updateLocationPreference(preference.copy(mode = mode))
    }

    fun onLocationPermissionGranted() {
        val location = _uiState.value.location
        if (location.preference.mode != FeedLocationMode.Current ||
            locationRequest?.isActive == true
        ) return
        if (location.deviceFix == null) {
            updateLocation { it.copy(deviceStatus = DeviceLocationStatus.Pending) }
        }
        locationRequest = viewModelScope.launch {
            val outcome = try {
                locationProvider.getCurrentLocation()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Location provider failed", e)
                LocationOutcome.NoFix
            }
            ensureActive()
            val status = when (outcome) {
                is LocationOutcome.Success -> DeviceLocationStatus.Ready
                LocationOutcome.ServicesOff -> DeviceLocationStatus.ServicesOff
                LocationOutcome.NoFix -> DeviceLocationStatus.NoFix
            }
            updateLocation { current ->
                current.copy(
                    deviceStatus = status,
                    deviceFix = (outcome as? LocationOutcome.Success)?.data
                )
            }
        }
    }

    fun onLocationPermissionDenied() {
        if (_uiState.value.location.preference.mode != FeedLocationMode.Current) return
        locationRequest?.cancel()
        updateLocation { it.copy(deviceStatus = DeviceLocationStatus.Denied, deviceFix = null) }
    }

    fun selectSavedAddress(id: String) {
        val preference = _uiState.value.location.preference
        if (preference.addresses.none { it.id == id }) return
        updateLocationPreference(preference.copy(mode = FeedLocationMode.SavedAddress, selectedId = id))
    }

    fun saveAddress(existingId: String?, location: LocationData, label: String) {
        val preference = _uiState.value.location.preference
        val item = SavedAddress(existingId ?: UUID.randomUUID().toString(), location, label)
        val addresses = if (existingId == null) preference.addresses + item
            else preference.addresses.map { if (it.id == existingId) item else it }
        updateLocationPreference(preference.copy(addresses = addresses,
            mode = if (existingId == null) FeedLocationMode.SavedAddress else preference.mode,
            selectedId = if (existingId == null) item.id else preference.selectedId))
    }

    fun removeSavedAddress(id: String) {
        val preference = _uiState.value.location.preference
        val isSelected = preference.selectedId == id
        updateLocationPreference(preference.copy(addresses = preference.addresses.filterNot { it.id == id },
            selectedId = preference.selectedId.takeUnless { isSelected },
            mode = if (isSelected && preference.mode == FeedLocationMode.SavedAddress) FeedLocationMode.AllAlmaty
                else preference.mode))
    }

    private fun updateLocationPreference(preference: FeedLocationPreference) {
        if (_uiState.value.location.preference.mode != preference.mode) locationRequest?.cancel()
        updateLocation {
            if (it.preference.mode == preference.mode) it.copy(preference = preference)
            else FeedLocationUiState(preference)
        }
        locationPreferences.save(preference)
    }

    private fun loadListings() {
        listingSubscription?.cancel()
        listingSubscription = viewModelScope.launch {
            _uiState.update { it.copy(content = FeedContent.Loading) }
            try {
                listingRepository.observeListings().collect { listings ->
                    allListings = listings
                    _uiState.update { it.withListings() }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Could not load listings", e)
                val error = FeedContent.Error(UiText.res(R.string.feed_load_error))
                _uiState.update { it.copy(content = error) }
            }
        }
    }

    private fun FeedUiState.withListings(): FeedUiState {
        val origin = location.activeLocation
        val results = availableAlmatyFeed(
            listings = allListings,
            now = System.currentTimeMillis(),
            selectedCategory = selectedCategory,
            searchQuery = searchQuery
        ) { it.distanceFrom(origin) }
        return copy(content = results)
    }

    override fun onCleared() {
        Log.d(TAG, "onCleared")
        super.onCleared()
    }
}
