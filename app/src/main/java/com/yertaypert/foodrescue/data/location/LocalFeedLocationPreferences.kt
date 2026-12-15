package com.yertaypert.foodrescue.data.location

import android.content.Context
import com.yertaypert.foodrescue.domain.location.FeedLocationMode
import com.yertaypert.foodrescue.domain.location.FeedLocationPreference
import com.yertaypert.foodrescue.domain.location.FeedLocationPreferences
import com.yertaypert.foodrescue.domain.location.SavedAddress
import com.yertaypert.foodrescue.domain.model.LocationData
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class LocalFeedLocationPreferences @Inject constructor(
    @ApplicationContext context: Context
) : FeedLocationPreferences {
    private val preferences = context.getSharedPreferences("feed_location", Context.MODE_PRIVATE)

    override fun read(): FeedLocationPreference {
        val stored = preferences.getString("addresses", null)
        val addresses = if (stored == null) readLegacyAddress() else readAddresses(stored)
        val selectedId = if (stored == null) addresses.firstOrNull()?.id
            else preferences.getString("selected_address", null)?.takeIf { id -> addresses.any { it.id == id } }
        val mode = FeedLocationMode.entries.firstOrNull { it.name == preferences.getString("mode", null) }
        return FeedLocationPreference(
            mode = if (mode == FeedLocationMode.SavedAddress && selectedId == null) FeedLocationMode.AllAlmaty
                else mode ?: FeedLocationMode.AllAlmaty,
            addresses = addresses,
            selectedId = selectedId
        ).also { if (stored == null && addresses.isNotEmpty()) save(it) }
    }

    private fun readLegacyAddress(): List<SavedAddress> {
        val address = preferences.getString("address", null)?.takeIf(String::isNotBlank)
        val latitude = preferences.getString("latitude", null)?.toDoubleOrNull()
        val longitude = preferences.getString("longitude", null)?.toDoubleOrNull()
        return if (address != null && latitude != null && longitude != null &&
            latitude in -90.0..90.0 && longitude in -180.0..180.0
        ) listOf(SavedAddress("legacy", LocationData(latitude, longitude, address))) else emptyList()
    }

    private fun readAddresses(stored: String): List<SavedAddress> {
        val array = try { JSONArray(stored) } catch (_: JSONException) { return emptyList() }
        return (0 until array.length()).mapNotNull { index ->
            val item = array.optJSONObject(index) ?: return@mapNotNull null
            val id = item.optString("id").takeIf(String::isNotBlank) ?: return@mapNotNull null
            val address = item.optString("address").takeIf(String::isNotBlank) ?: return@mapNotNull null
            val latitude = item.optDouble("latitude").takeIf { it in -90.0..90.0 } ?: return@mapNotNull null
            val longitude = item.optDouble("longitude").takeIf { it in -180.0..180.0 } ?: return@mapNotNull null
            SavedAddress(id, LocationData(latitude, longitude, address), item.optString("label"))
        }.distinctBy(SavedAddress::id)
    }

    override fun save(preference: FeedLocationPreference) {
        val addresses = JSONArray()
        preference.addresses.forEach { address ->
            addresses.put(JSONObject().put("id", address.id).put("label", address.label)
                .put("address", address.location.displayName)
                .put("latitude", address.location.latitude).put("longitude", address.location.longitude))
        }
        preferences.edit()
            .putString("mode", preference.mode.name)
            .putString("addresses", addresses.toString())
            .putString("selected_address", preference.selectedId)
            .remove("address").remove("latitude").remove("longitude").remove("address_query")
            .apply()
    }
}
