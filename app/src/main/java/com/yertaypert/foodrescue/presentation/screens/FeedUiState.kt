package com.yertaypert.foodrescue.presentation.screens

import com.yertaypert.foodrescue.domain.location.FeedLocationMode
import com.yertaypert.foodrescue.domain.location.FeedLocationPreference
import com.yertaypert.foodrescue.domain.location.isAlmatyCity
import com.yertaypert.foodrescue.domain.model.Category
import com.yertaypert.foodrescue.domain.model.Listing
import com.yertaypert.foodrescue.domain.model.LocationData

sealed interface FeedUiState {
    data object Loading : FeedUiState

    data class Success(
        val listings: List<Listing>,                  // already filtered
        val endingSoon: List<Listing>,                // already sorted
        val selectedCategory: Category?,
        val favouriteIds: Set<String>
    ) : FeedUiState

    data class Error(val message: String) : FeedUiState
}

enum class DeviceLocationStatus { Pending, Ready, Denied, ServicesOff, NoFix }

data class FeedLocationUiState(
    val preference: FeedLocationPreference = FeedLocationPreference(),
    val deviceStatus: DeviceLocationStatus = DeviceLocationStatus.Pending,
    val deviceFix: LocationData? = null
) {
    val activeMode: FeedLocationMode
        get() = when {
            preference.mode == FeedLocationMode.Current && deviceFix != null -> FeedLocationMode.Current
            preference.mode != FeedLocationMode.AllAlmaty && preference.savedAddress != null ->
                FeedLocationMode.SavedAddress
            else -> FeedLocationMode.AllAlmaty
        }

    val activeLocation: LocationData?
        get() = when (activeMode) {
            FeedLocationMode.AllAlmaty -> null
            FeedLocationMode.Current -> deviceFix
            FeedLocationMode.SavedAddress -> preference.savedAddress
        }
}

data class AddressEditorUiState(
    val query: String = "",
    val searching: Boolean = false,
    val matches: List<LocationData> = emptyList(),
    val error: String? = null
)

internal fun availableAlmatyFeed(
    listings: List<Listing>,
    now: Long,
    selectedCategory: Category?,
    favouriteIds: Set<String>,
    distanceTo: (Listing) -> Double?
): FeedUiState.Success {
    val byDeadline = listings.filter {
        isAlmatyCity(it.area) && it.isAvailable(now) &&
            (selectedCategory == null || it.category == selectedCategory)
    }.map { it.atTime(now).copy(distanceKm = distanceTo(it)) }
        .sortedBy { it.pickupEndMillis }
    return FeedUiState.Success(
        listings = byDeadline.sortedBy { it.distanceKm ?: Double.MAX_VALUE },
        endingSoon = byDeadline.take(5),
        selectedCategory = selectedCategory,
        favouriteIds = favouriteIds
    )
}
