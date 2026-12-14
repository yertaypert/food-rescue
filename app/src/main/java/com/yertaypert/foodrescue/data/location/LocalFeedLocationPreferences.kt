package com.yertaypert.foodrescue.data.location

import android.content.Context
import com.yertaypert.foodrescue.domain.location.FeedLocationMode
import com.yertaypert.foodrescue.domain.location.FeedLocationPreference
import com.yertaypert.foodrescue.domain.location.FeedLocationPreferences
import com.yertaypert.foodrescue.domain.model.LocationData
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class LocalFeedLocationPreferences @Inject constructor(
    @ApplicationContext context: Context
) : FeedLocationPreferences {
    private val preferences = context.getSharedPreferences("feed_location", Context.MODE_PRIVATE)

    override fun read(): FeedLocationPreference {
        val address = preferences.getString("address", null)?.takeIf(String::isNotBlank)
        val latitude = preferences.getString("latitude", null)?.toDoubleOrNull()
        val longitude = preferences.getString("longitude", null)?.toDoubleOrNull()
        val savedAddress = if (address != null && latitude != null && longitude != null &&
            latitude in -90.0..90.0 && longitude in -180.0..180.0
        ) LocationData(latitude, longitude, address) else null
        val savedMode = preferences.getString("mode", null)
        val mode = FeedLocationMode.entries.firstOrNull { it.name == savedMode }
        return FeedLocationPreference(
            mode = when {
                mode == null -> FeedLocationMode.AllAlmaty
                mode == FeedLocationMode.SavedAddress && savedAddress == null -> FeedLocationMode.AllAlmaty
                else -> mode
            },
            savedAddress = savedAddress,
            addressQuery = if (savedAddress != null) preferences.getString("address_query", null) else null
        )
    }

    override fun save(preference: FeedLocationPreference) {
        preferences.edit()
            .putString("mode", preference.mode.name)
            .putString("address", preference.savedAddress?.displayName)
            .putString("latitude", preference.savedAddress?.latitude?.toString())
            .putString("longitude", preference.savedAddress?.longitude?.toString())
            .putString("address_query", preference.addressQuery)
            .apply()
    }
}
