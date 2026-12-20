package com.yertaypert.foodrescue.presentation.screens

import com.yertaypert.foodrescue.presentation.util.UiText
import com.yertaypert.foodrescue.domain.location.FeedLocationMode
import com.yertaypert.foodrescue.domain.location.FeedLocationPreference
import com.yertaypert.foodrescue.domain.location.isAlmatyCity
import com.yertaypert.foodrescue.domain.model.Category
import com.yertaypert.foodrescue.domain.model.Listing
import com.yertaypert.foodrescue.domain.model.LocationData

data class FeedUiState(
    val content: FeedContent = FeedContent.Loading,
    val location: FeedLocationUiState = FeedLocationUiState(),
    val searchQuery: String = "",
    val selectedCategory: Category? = null
)

sealed interface FeedContent {
    data object Loading : FeedContent

    data class Success(
        val listings: List<Listing>,
        val endingSoon: List<Listing>
    ) : FeedContent

    data class Error(val message: UiText) : FeedContent
}

enum class DeviceLocationStatus { Pending, Ready, Denied, ServicesOff, NoFix }

data class FeedLocationUiState(
    val preference: FeedLocationPreference = FeedLocationPreference(),
    val deviceStatus: DeviceLocationStatus = DeviceLocationStatus.Pending,
    val deviceFix: LocationData? = null
) {
    val activeMode: FeedLocationMode
        get() = when {
            preference.mode == FeedLocationMode.Current &&
                (deviceStatus == DeviceLocationStatus.Pending ||
                    (deviceStatus == DeviceLocationStatus.Ready && deviceFix != null)) -> FeedLocationMode.Current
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

internal fun availableAlmatyFeed(
    listings: List<Listing>,
    now: Long,
    selectedCategory: Category?,
    searchQuery: String = "",
    distanceTo: (Listing) -> Double?
): FeedContent.Success {
    val query = searchQuery.trim()
    val byDeadline = listings.filter {
        isAlmatyCity(it.area) && it.isAvailable(now) &&
            (selectedCategory == null || it.category == selectedCategory) &&
            (query.isEmpty() || it.title.contains(query, ignoreCase = true) ||
                it.giverName.contains(query, ignoreCase = true))
    }.map { it.atTime(now).copy(distanceKm = distanceTo(it)) }
        .sortedBy { it.pickupEndMillis }
    return FeedContent.Success(
        listings = byDeadline.sortedBy { it.distanceKm ?: Double.MAX_VALUE },
        endingSoon = if (query.isEmpty()) byDeadline.take(5) else emptyList()
    )
}
