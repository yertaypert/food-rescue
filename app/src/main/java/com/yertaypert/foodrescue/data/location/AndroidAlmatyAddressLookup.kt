package com.yertaypert.foodrescue.data.location

import android.content.Context
import android.location.Address
import android.location.Geocoder
import android.os.Build
import com.yertaypert.foodrescue.domain.location.AddressLookupUnavailableException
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
        val addresses = try {
            if (!Geocoder.isPresent()) throw AddressLookupUnavailableException()
            withTimeoutOrNull(SEARCH_TIMEOUT_MS) {
                lookup(Geocoder(context), "${streetAddress.trim()}, $PILOT_CITY, Kazakhstan")
            } ?: throw AddressLookupUnavailableException()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            throw AddressLookupUnavailableException()
        }
        return addresses.mapNotNull { it.toAlmatyAddress(requestedNumbers) }.distinct()
    }

    @Suppress("DEPRECATION")
    private suspend fun lookup(geocoder: Geocoder, query: String): List<Address> =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            suspendCancellableCoroutine { continuation ->
                geocoder.getFromLocationName(query, MAX_RESULTS, object : Geocoder.GeocodeListener {
                    override fun onGeocode(addresses: MutableList<Address>) {
                        continuation.resume(addresses)
                    }

                    override fun onError(errorMessage: String?) {
                        continuation.resumeWithException(AddressLookupUnavailableException())
                    }
                })
            }
        } else {
            runInterruptible(Dispatchers.IO) {
                geocoder.getFromLocationName(query, MAX_RESULTS).orEmpty()
            }
        }

    private fun Address.toAlmatyAddress(requestedNumbers: Set<String>): LocationData? {
        val city = locality?.takeIf(String::isNotBlank) ?: subAdminArea
        if (!countryCode.equals("KZ", ignoreCase = true) ||
            !isAlmatyCity(city) ||
            !hasLatitude() || !hasLongitude() ||
            latitude !in -90.0..90.0 || longitude !in -180.0..180.0
        ) return null
        val street = thoroughfare?.trim()?.takeIf(String::isNotEmpty) ?: return null
        val number = subThoroughfare?.trim()?.takeIf { it.lowercase() in requestedNumbers }
            ?: return null
        val label = getAddressLine(0)?.takeIf(String::isNotBlank)
            ?: "$street $number, $PILOT_CITY"
        return LocationData(latitude, longitude, label)
    }
}
