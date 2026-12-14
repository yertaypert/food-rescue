package com.yertaypert.foodrescue.presentation.screens

import android.location.Location
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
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
    private val locationProvider: LocationProvider
) : ViewModel() {

    private val _uiState = MutableStateFlow<FeedUiState>(FeedUiState.Loading)
    val uiState: StateFlow<FeedUiState> = _uiState.asStateFlow()

    private val _locationStatus = MutableStateFlow<LocationStatus>(LocationStatus.Pending)
    val locationStatus: StateFlow<LocationStatus> = _locationStatus.asStateFlow()

    private var allListings: List<Listing> = emptyList()
    private var accountId: String? = null
    private var selectedCategory: Category? = null
    private var favouriteIds: Set<String> = emptySet()
    private var viewerLocation: LocationData? = null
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

    fun onLocationPermissionGranted() {
        locationRequest?.cancel()
        locationRequest = viewModelScope.launch {
            val outcome = try {
                locationProvider.getCurrentLocation()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                LocationOutcome.NoFix
            }
            viewerLocation = (outcome as? LocationOutcome.Success)?.data
            refreshAvailableListings()
            _locationStatus.value = when (outcome) {
                is LocationOutcome.Success -> LocationStatus.Granted(outcome.data.displayName)
                LocationOutcome.ServicesOff -> LocationStatus.ServicesOff
                LocationOutcome.NoFix -> LocationStatus.NoFix
            }
        }
    }

    fun onLocationPermissionDenied() {
        locationRequest?.cancel()
        viewerLocation = null
        refreshAvailableListings()
        _locationStatus.value = LocationStatus.Denied
    }

    fun onRetryLocation() = onLocationPermissionGranted()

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
        val now = System.currentTimeMillis()
        val available = allListings.filter {
            it.isAvailable(now) && (selectedCategory == null || it.category == selectedCategory)
        }.map { it.atTime(now).copy(distanceKm = distanceTo(it)) }
        val byDeadline = available.sortedBy { it.pickupEndMillis }
        return FeedUiState.Success(
            listings = byDeadline.sortedBy { it.distanceKm ?: Double.MAX_VALUE },
            endingSoon = byDeadline.take(5),
            selectedCategory = selectedCategory,
            favouriteIds = favouriteIds
        )
    }

    private fun distanceTo(listing: Listing): Double? {
        val viewer = viewerLocation ?: return null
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
