package com.yertaypert.foodrescue.data.location

import android.location.Location
import android.os.SystemClock
import com.yertaypert.foodrescue.BuildConfig
import com.yertaypert.foodrescue.domain.location.AddressMatch
import com.yertaypert.foodrescue.domain.location.isAlmatyCity
import com.yertaypert.foodrescue.domain.model.LocationData
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.GET
import retrofit2.http.Headers
import retrofit2.http.Query
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class PhotonAddressSearch @Inject constructor() {
    private val api by lazy {
        Retrofit.Builder().baseUrl("https://photon.komoot.io/")
            .client(OkHttpClient.Builder().callTimeout(3, TimeUnit.SECONDS).build())
            .addConverterFactory(GsonConverterFactory.create()).build().create(Api::class.java)
    }
    private val throttle = Mutex()
    private var nextRequestMillis = 0L

    suspend fun suggest(query: String): List<AddressMatch> {
        awaitRequestSlot()
        val localQuery = if ("almaty" in query.lowercase() || "алматы" in query.lowercase()) query else "$query Almaty"
        return api.suggest(localQuery).features.orEmpty().mapNotNull { it.toMatch() }
            .distinctBy { it.location.displayName }
    }

    suspend fun reverse(latitude: Double, longitude: Double): AddressMatch? {
        awaitRequestSlot()
        val match = api.reverse(latitude, longitude).features?.firstOrNull()?.toMatch() ?: return null
        val distance = FloatArray(1)
        Location.distanceBetween(latitude, longitude, match.location.latitude, match.location.longitude, distance)
        if (distance[0] > 500) return null
        return match.copy(location = match.location.copy(latitude = latitude, longitude = longitude),
            hasBuildingNumber = match.hasBuildingNumber && distance[0] <= 100)
    }

    private suspend fun awaitRequestSlot() = throttle.withLock {
        val waitMillis = nextRequestMillis - SystemClock.elapsedRealtime()
        if (waitMillis > 0) delay(waitMillis)
        nextRequestMillis = SystemClock.elapsedRealtime() + 1_000L
    }

    private interface Api {
        @Headers("User-Agent: FoodRescue/${BuildConfig.VERSION_NAME}")
        @GET("api/?lat=43.239&lon=76.945&bbox=76.65,43.0,77.25,43.48&layer=street&layer=house&limit=5")
        suspend fun suggest(@Query("q") query: String): Results

        @Headers("User-Agent: FoodRescue/${BuildConfig.VERSION_NAME}")
        @GET("reverse?limit=1")
        suspend fun reverse(@Query("lat") lat: Double, @Query("lon") lon: Double): Results
    }

    private data class Results(val features: List<Feature>?)
    private data class Geometry(val coordinates: List<Double>?)
    private data class Properties(
        val name: String?, val street: String?, val housenumber: String?, val district: String?,
        val city: String?, val state: String?, val countrycode: String?, val type: String?
    )

    private data class Feature(val properties: Properties?, val geometry: Geometry?) {
        fun toMatch(): AddressMatch? {
            val place = properties ?: return null
            val city = place.city ?: place.name.takeIf { place.type == "city" } ?: place.state
            if (!place.countrycode.equals("KZ", ignoreCase = true) || !isAlmatyCity(city)) return null
            val longitude = geometry?.coordinates?.getOrNull(0)?.takeIf { it in -180.0..180.0 } ?: return null
            val latitude = geometry.coordinates.getOrNull(1)?.takeIf { it in -90.0..90.0 } ?: return null
            val streetAddress = listOfNotNull(place.street, place.housenumber).joinToString(" ")
            val address = listOfNotNull(place.name, streetAddress.takeIf(String::isNotBlank), place.district, city)
                .distinct().joinToString(", ").take(300)
            return AddressMatch(LocationData(latitude, longitude, address),
                !place.street.isNullOrBlank() && !place.housenumber.isNullOrBlank())
        }
    }
}
