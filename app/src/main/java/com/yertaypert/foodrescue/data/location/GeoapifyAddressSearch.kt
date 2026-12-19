package com.yertaypert.foodrescue.data.location

import android.util.Log
import com.yertaypert.foodrescue.BuildConfig
import com.yertaypert.foodrescue.data.remote.GeoapifyApi
import com.yertaypert.foodrescue.domain.location.AddressMatch
import com.yertaypert.foodrescue.domain.location.AddressSearch
import com.yertaypert.foodrescue.domain.location.AlmatyAddressLookup
import kotlinx.coroutines.CancellationException
import javax.inject.Inject
import javax.inject.Singleton

private const val TAG = "AddressSearch"

@Singleton
class GeoapifyAddressSearch @Inject constructor(
    private val api: GeoapifyApi,
    private val photon: PhotonAddressSearch,
    private val streets: AlmatyStreets,
    private val androidLookup: AlmatyAddressLookup,
    private val cache: AddressSuggestionCache
) : AddressSearch {
    override val usesGeoapify: Boolean get() = BuildConfig.GEOAPIFY_KEY.isNotEmpty()

    override suspend fun suggest(query: String): List<AddressMatch> =
        streets.matcher().suggestions(query, primary = { text ->
            cache.lookup(text, usesGeoapify) {
                if (usesGeoapify) api.suggest(text, BuildConfig.GEOAPIFY_KEY).results.orEmpty()
                    .mapNotNull { it.toMatch() }
                else photon.suggest(text)
            }
        }, fallback = androidLookup::suggest)

    override suspend fun reverse(latitude: Double, longitude: Double): AddressMatch? {
        val match = if (!usesGeoapify) {
            photonOrNull { photon.reverse(latitude, longitude) } ?: androidLookup.reverse(latitude, longitude)
        } else {
            val result = api.reverse(latitude, longitude, BuildConfig.GEOAPIFY_KEY).results.orEmpty()
                .firstOrNull() ?: return null
            result.toMatch()?.let {
                it.copy(location = it.location.copy(latitude = latitude, longitude = longitude),
                    approximate = it.approximate || (result.distance ?: 0.0) > 100)
            }
        }
        return match?.let { streets.matcher().label(it) }
    }

    private suspend fun <T> photonOrNull(request: suspend () -> T): T? = try {
        request()
    } catch (e: CancellationException) {
        throw e
    } catch (error: Exception) {
        Log.d(TAG, "Photon lookup unavailable (${error.javaClass.simpleName})")
        null
    }
}
