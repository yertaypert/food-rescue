package com.yertaypert.foodrescue.presentation.screens

import android.location.Location
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.yertaypert.foodrescue.domain.location.AlmatyAddressLookup
import com.yertaypert.foodrescue.domain.location.FeedLocationMode
import com.yertaypert.foodrescue.domain.location.FeedLocationPreference
import com.yertaypert.foodrescue.domain.location.FeedLocationPreferences
import com.yertaypert.foodrescue.domain.location.LocationOutcome
import com.yertaypert.foodrescue.domain.location.LocationProvider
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

private const val TAG = "FeedViewModel"

@HiltViewModel
class FeedViewModel @Inject constructor(
    private val listingRepository: ListingRepository,
    private val favouritesRepository: FavouritesRepository,
    private val locationProvider: LocationProvider,
    private val addressLookup: AlmatyAddressLookup,
    private val locationPreferences: FeedLocationPreferences
) : ViewModel() {

    private val _uiState = MutableStateFlow<FeedUiState>(FeedUiState.Loading)
    val uiState: StateFlow<FeedUiState> = _uiState.asStateFlow()

    private val _location = MutableStateFlow(FeedLocationUiState(locationPreferences.read()))
    val location: StateFlow<FeedLocationUiState> = _location.asStateFlow()

    private val _addressEditor = MutableStateFlow<AddressEditorUiState?>(null)
    val addressEditor: StateFlow<AddressEditorUiState?> = _addressEditor.asStateFlow()

    private var allListings: List<Listing> = emptyList()
    private var accountId: String? = null
    private var selectedCategory: Category? = null
    private var favouriteIds: Set<String> = emptySet()
    private var locationRequest: Job? = null
    private var addressRequest: Job? = null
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

    fun openAddressEditor() {
        _addressEditor.value = AddressEditorUiState(query = _location.value.preference.addressQuery.orEmpty())
    }

    fun closeAddressEditor() {
        addressRequest?.cancel()
        _addressEditor.value = null
    }

    fun editAddress(query: String) {
        addressRequest?.cancel()
        _addressEditor.value = AddressEditorUiState(query = query)
    }

    fun searchAddress() {
        val editor = _addressEditor.value ?: return
        if (editor.searching) return
        val query = editor.query.trim()
        if (query.length !in 1..300 || query.none(Char::isDigit)) {
            _addressEditor.value = editor.copy(error = "Enter a street and building number.")
            return
        }
        _addressEditor.value = editor.copy(searching = true, matches = emptyList(), error = null)
        addressRequest = viewModelScope.launch {
            val matches = try {
                addressLookup.search(query)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                _addressEditor.value = editor.copy(
                    matches = emptyList(),
                    error = "Address search is unavailable. Try again."
                )
                return@launch
            }
            _addressEditor.value = editor.copy(
                matches = matches,
                error = if (matches.isEmpty()) "No matching Almaty address. Check the street and building number." else null
            )
        }
    }

    fun confirmAddress(address: LocationData) {
        val editor = _addressEditor.value ?: return
        if (address !in editor.matches) return
        updateLocationPreference(
            FeedLocationPreference(FeedLocationMode.SavedAddress, address, editor.query.trim())
        )
        closeAddressEditor()
    }

    fun removeSavedAddress() {
        val state = _location.value
        val mode = if (state.activeMode == FeedLocationMode.SavedAddress) FeedLocationMode.AllAlmaty
            else state.preference.mode
        updateLocationPreference(FeedLocationPreference(mode))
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
