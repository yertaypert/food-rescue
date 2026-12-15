package com.yertaypert.foodrescue.domain.location

import com.yertaypert.foodrescue.domain.model.LocationData

enum class FeedLocationMode { AllAlmaty, Current, SavedAddress }

data class FeedLocationPreference(
    val mode: FeedLocationMode = FeedLocationMode.AllAlmaty,
    val addresses: List<SavedAddress> = emptyList(),
    val selectedId: String? = null
) {
    val selectedAddress: SavedAddress? get() = addresses.firstOrNull { it.id == selectedId }
    val savedAddress: LocationData? get() = selectedAddress?.location
}

interface FeedLocationPreferences {
    fun read(): FeedLocationPreference
    fun save(preference: FeedLocationPreference)
}
