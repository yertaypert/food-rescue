package com.yertaypert.foodrescue.presentation.screens

import android.location.Location
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.yertaypert.foodrescue.domain.location.FeedLocationMode
import com.yertaypert.foodrescue.domain.location.FeedLocationPreference
import com.yertaypert.foodrescue.domain.location.FeedLocationPreferences
import com.yertaypert.foodrescue.domain.location.LocationOutcome
import com.yertaypert.foodrescue.domain.location.LocationProvider
import com.yertaypert.foodrescue.domain.location.SavedAddress
import com.yertaypert.foodrescue.domain.model.Category
import com.yertaypert.foodrescue.domain.model.Listing
import com.yertaypert.foodrescue.domain.model.LocationData
import com.yertaypert.foodrescue.domain.repository.FavouritesRepository
import com.yertaypert.foodrescue.domain.repository.ListingRepository
import com.yertaypert.foodrescue.presentation.util.pickupClock
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject
import java.util.UUID

private const val TAG = "FeedViewModel"

@HiltViewModel
class FeedViewModel @Inject constructor(
    private val listingRepository: ListingRepository,
    private val favouritesRepository: FavouritesRepository,
    private val locationProvider: LocationProvider,
    private val locationPreferences: FeedLocationPreferences
) : ViewModel() {

    private val _uiState = MutableStateFlow<FeedUiState>(FeedUiState.Loading)
    val uiState: StateFlow<FeedUiState> = _uiState.asStateFlow()

    private val _location = MutableStateFlow(FeedLocationUiState(locationPreferences.read()))
    val location: StateFlow<FeedLocationUiState> = _location.asStateFlow()

    private var allListings: List<Listing> = emptyList()
    private var accountId: String? = null
    private var selectedCategory: Category? = null
    private var favouriteIds: Set<String> = emptySet()
    private var locationRequest: Job? = null
    private var listingSubscription: Job? = null

    init {
        Log.d(TAG, "init")
        loadListings()
        viewModelScope.launch {
            pickupClock().collect { refreshAvailableListings() }
        }
        viewModelScope.launch {
            favouritesRepository.favouriteIds.collect { ids ->
                favouriteIds = ids
                (_uiState.value as? FeedUiState.Success)?.let { state ->
                    _uiState.value = state.copy(favouriteIds = ids)
                }
            }
        }
    }

    fun onAccountChanged(uid: String?) {
        if (accountId == uid) return
        accountId = uid
        selectedCategory = null
        refreshAvailableListings()
    }

    fun onCategorySelected(category: Category) {
        selectedCategory = if (selectedCategory == category) null else category
        (_uiState.value as? FeedUiState.Success)?.let {
            _uiState.value = successState()
        }
    }

    fun onFavouriteClick(id: String) {
        favouritesRepository.toggleFavourite(id)
    }

    fun onRetry() = loadListings()

    fun onResume() {
        if (_uiState.value is FeedUiState.Error) loadListings()
        refreshAvailableListings()
    }

    private fun refreshAvailableListings() {
        if (_uiState.value is FeedUiState.Success) _uiState.value = successState()
    }

    fun selectLocationMode(mode: FeedLocationMode) {
        val preference = _location.value.preference
        if (mode == FeedLocationMode.SavedAddress && preference.savedAddress == null) return
        if (mode == preference.mode) return
        updateLocationPreference(preference.copy(mode = mode))
    }

    fun onLocationPermissionGranted() {
        if (_location.value.preference.mode != FeedLocationMode.Current ||
            locationRequest?.isActive == true
        ) return
        if (_location.value.deviceFix == null) {
            _location.value = _location.value.copy(deviceStatus = DeviceLocationStatus.Pending)
        }
        locationRequest = viewModelScope.launch {
            val outcome = try {
                locationProvider.getCurrentLocation()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                LocationOutcome.NoFix
            }
            val status = when (outcome) {
                is LocationOutcome.Success -> DeviceLocationStatus.Ready
                LocationOutcome.ServicesOff -> DeviceLocationStatus.ServicesOff
                LocationOutcome.NoFix -> DeviceLocationStatus.NoFix
            }
            _location.value = _location.value.copy(
                deviceStatus = status,
                deviceFix = (outcome as? LocationOutcome.Success)?.data
            )
            refreshAvailableListings()
        }
    }

    fun onLocationPermissionDenied() {
        if (_location.value.preference.mode != FeedLocationMode.Current) return
        locationRequest?.cancel()
        _location.value = _location.value.copy(
            deviceStatus = DeviceLocationStatus.Denied,
            deviceFix = null
        )
        refreshAvailableListings()
    }

    fun selectSavedAddress(id: String) {
        val preference = _location.value.preference
        if (preference.addresses.none { it.id == id }) return
        updateLocationPreference(preference.copy(mode = FeedLocationMode.SavedAddress, selectedId = id))
    }

    fun saveAddress(existingId: String?, location: LocationData, label: String) {
        val preference = _location.value.preference
        val item = SavedAddress(existingId ?: UUID.randomUUID().toString(), location, label)
        val addresses = if (existingId == null) preference.addresses + item
            else preference.addresses.map { if (it.id == existingId) item else it }
        updateLocationPreference(preference.copy(addresses = addresses,
            mode = if (existingId == null) FeedLocationMode.SavedAddress else preference.mode,
            selectedId = if (existingId == null) item.id else preference.selectedId))
    }

    fun removeSavedAddress(id: String) {
        val preference = _location.value.preference
        val isSelected = preference.selectedId == id
        updateLocationPreference(preference.copy(addresses = preference.addresses.filterNot { it.id == id },
            selectedId = preference.selectedId.takeUnless { isSelected },
            mode = if (isSelected && preference.mode == FeedLocationMode.SavedAddress) FeedLocationMode.AllAlmaty
                else preference.mode))
    }

    private fun updateLocationPreference(preference: FeedLocationPreference) {
        val state = _location.value
        _location.value = if (state.preference.mode == preference.mode) {
            state.copy(preference = preference)
        } else {
            locationRequest?.cancel()
            FeedLocationUiState(preference)
        }
        locationPreferences.save(preference)
        refreshAvailableListings()
    }

    private fun loadListings() {
        listingSubscription?.cancel()
        listingSubscription = viewModelScope.launch {
            _uiState.value = FeedUiState.Loading
            try {
                listingRepository.observeListings().collect { listings ->
                    allListings = listings
                    _uiState.value = successState()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Could not load listings", e)
                _uiState.value = FeedUiState.Error("Could not load listings. Check your connection and try again.")
            }
        }
    }

    private fun successState(): FeedUiState.Success {
        val origin = _location.value.activeLocation
        return availableAlmatyFeed(
            listings = allListings,
            now = System.currentTimeMillis(),
            selectedCategory = selectedCategory,
            favouriteIds = favouriteIds
        ) { distanceTo(origin, it) }
    }

    private fun distanceTo(viewer: LocationData?, listing: Listing): Double? {
        if (viewer == null) return null
        val latitude = listing.latitude ?: return null
        val longitude = listing.longitude ?: return null
        val result = FloatArray(1)
        Location.distanceBetween(viewer.latitude, viewer.longitude, latitude, longitude, result)
        return result[0] / 1_000.0
    }

    override fun onCleared() {
        Log.d(TAG, "onCleared")
        super.onCleared()
    }
}
