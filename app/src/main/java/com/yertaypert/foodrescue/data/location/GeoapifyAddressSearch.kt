package com.yertaypert.foodrescue.data.location

import android.util.Log
import com.google.gson.annotations.SerializedName
import com.yertaypert.foodrescue.BuildConfig
import com.yertaypert.foodrescue.domain.location.AddressMatch
import com.yertaypert.foodrescue.domain.location.AddressSearch
import com.yertaypert.foodrescue.domain.location.AlmatyAddressLookup
import com.yertaypert.foodrescue.domain.location.isAlmatyCity
import com.yertaypert.foodrescue.domain.model.LocationData
import kotlinx.coroutines.CancellationException
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.GET
import retrofit2.http.Query
import javax.inject.Inject
import javax.inject.Singleton

private const val TAG = "AddressSearch"

@Singleton
class GeoapifyAddressSearch @Inject constructor(
    private val photon: PhotonAddressSearch,
    private val streets: AlmatyStreets,
    private val androidLookup: AlmatyAddressLookup,
    private val cache: AddressSuggestionCache
) : AddressSearch {
    private val api by lazy {
        Retrofit.Builder().baseUrl("https://api.geoapify.com/")
            .addConverterFactory(GsonConverterFactory.create()).build().create(Api::class.java)
    }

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

    private interface Api {
        @GET("v1/geocode/autocomplete?format=json&limit=5&filter=countrycode:kz&bias=proximity:76.945,43.239")
        suspend fun suggest(@Query("text") query: String, @Query("apiKey") key: String): Results

        @GET("v1/geocode/reverse?format=json&limit=1")
        suspend fun reverse(@Query("lat") lat: Double, @Query("lon") lon: Double, @Query("apiKey") key: String): Results
    }

    private data class Results(val results: List<Result>?)

    private data class Result(
        val city: String?, val state: String?, val formatted: String?, val street: String?,
        val housenumber: String?, val lat: Double?, val lon: Double?, val distance: Double?,
        @SerializedName("country_code") val countryCode: String?
    ) {
        fun toMatch(): AddressMatch? {
            if (!countryCode.equals("kz", ignoreCase = true) || !isAlmatyCity(city ?: state)) return null
            val latitude = lat?.takeIf { it in -90.0..90.0 } ?: return null
            val longitude = lon?.takeIf { it in -180.0..180.0 } ?: return null
            val address = formatted?.takeIf { it.isNotBlank() && it.length <= 300 } ?: return null
            return AddressMatch(LocationData(latitude, longitude, address),
                street, housenumber)
        }
    }
}
