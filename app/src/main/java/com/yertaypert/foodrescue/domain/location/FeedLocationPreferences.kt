package com.yertaypert.foodrescue.domain.location

import com.yertaypert.foodrescue.domain.model.LocationData

enum class FeedLocationMode { AllAlmaty, Current, SavedAddress }

data class FeedLocationPreference(
    val mode: FeedLocationMode = FeedLocationMode.AllAlmaty,
    val savedAddress: LocationData? = null,
    val addressQuery: String? = null
)

interface FeedLocationPreferences {
    fun read(): FeedLocationPreference
    fun save(preference: FeedLocationPreference)
}
