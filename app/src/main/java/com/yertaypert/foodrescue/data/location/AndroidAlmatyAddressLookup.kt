package com.yertaypert.foodrescue.data.location

import android.content.Context
import android.location.Address
import android.location.Geocoder
import android.location.Location
import android.os.Build
import com.yertaypert.foodrescue.domain.location.AddressLookupUnavailableException
import com.yertaypert.foodrescue.domain.location.AddressMatch
import com.yertaypert.foodrescue.domain.location.AlmatyAddressLookup
import com.yertaypert.foodrescue.domain.location.PILOT_CITY
import com.yertaypert.foodrescue.domain.location.isAlmatyCity
import com.yertaypert.foodrescue.domain.model.LocationData
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runInterruptible
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

private const val MAX_RESULTS = 5
private const val SEARCH_TIMEOUT_MS = 8_000L
private val buildingNumber = Regex("""(?<![\p{L}\d])\d+[\p{L}\d]*(?:[-/]\d+[\p{L}\d]*)*""")

@Singleton
class AndroidAlmatyAddressLookup @Inject constructor(
    @param:ApplicationContext private val context: Context
) : AlmatyAddressLookup {

    override suspend fun search(streetAddress: String): List<LocationData> {
        val requestedNumbers = buildingNumber.findAll(streetAddress).map { it.value.lowercase() }.toSet()
        if (requestedNumbers.isEmpty()) return emptyList()
        return forward(streetAddress).mapNotNull { address ->
            val number = address.subThoroughfare?.trim()?.lowercase()
            address.toMatch()?.takeIf { it.hasBuildingNumber && number in requestedNumbers }?.location
        }.distinct()
    }

    override suspend fun suggest(query: String): List<AddressMatch> = forward(query)
        .filter { !it.thoroughfare.isNullOrBlank() }.mapNotNull { it.toMatch() }.distinct()

    @Suppress("DEPRECATION")
    private suspend fun forward(query: String): List<Address> {
        val fullQuery = "${query.trim()}, $PILOT_CITY, Kazakhstan"
        return lookup({ getFromLocationName(fullQuery, MAX_RESULTS, it) },
            { getFromLocationName(fullQuery, MAX_RESULTS).orEmpty() })
    }

    @Suppress("DEPRECATION")
    override suspend fun reverse(latitude: Double, longitude: Double): AddressMatch? {
        val results = lookup({ getFromLocation(latitude, longitude, MAX_RESULTS, it) },
            { getFromLocation(latitude, longitude, MAX_RESULTS).orEmpty() })
        val match = results.firstOrNull()?.toMatch() ?: return null
        val distance = FloatArray(1)
        Location.distanceBetween(latitude, longitude, match.location.latitude, match.location.longitude, distance)
        return match.copy(location = match.location.copy(latitude = latitude, longitude = longitude),
            hasBuildingNumber = match.hasBuildingNumber && distance[0] <= 100)
    }

    private suspend fun lookup(
        async: Geocoder.(Geocoder.GeocodeListener) -> Unit,
        blocking: Geocoder.() -> List<Address>
    ): List<Address> = try {
        if (!Geocoder.isPresent()) throw AddressLookupUnavailableException()
        val geocoder = Geocoder(context)
        withTimeoutOrNull(SEARCH_TIMEOUT_MS) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                suspendCancellableCoroutine { continuation ->
                    geocoder.async(object : Geocoder.GeocodeListener {
                        override fun onGeocode(addresses: MutableList<Address>) {
                            continuation.resume(addresses)
                        }

                        override fun onError(errorMessage: String?) {
                            continuation.resumeWithException(AddressLookupUnavailableException())
                        }
                    })
                }
            } else {
                runInterruptible(Dispatchers.IO) { geocoder.blocking() }
            }
        } ?: throw AddressLookupUnavailableException()
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        throw AddressLookupUnavailableException()
    }

    private fun Address.toMatch(): AddressMatch? {
        val city = locality?.takeIf(String::isNotBlank) ?: subAdminArea ?: adminArea
        if (!countryCode.equals("KZ", ignoreCase = true) ||
            !isAlmatyCity(city) ||
            !hasLatitude() || !hasLongitude() ||
            latitude !in -90.0..90.0 || longitude !in -180.0..180.0
        ) return null
        val label = getAddressLine(0)?.trim()?.takeIf { it.isNotEmpty() && it.length <= 300 } ?: return null
        return AddressMatch(LocationData(latitude, longitude, label),
            !thoroughfare.isNullOrBlank() && !subThoroughfare.isNullOrBlank())
    }
}
