package com.yertaypert.foodrescue.data.remote

import com.yertaypert.foodrescue.BuildConfig
import com.yertaypert.foodrescue.domain.location.AddressMatch
import com.yertaypert.foodrescue.domain.location.isAlmatyCity
import com.yertaypert.foodrescue.domain.model.LocationData
import retrofit2.http.GET
import retrofit2.http.Headers
import retrofit2.http.Query

interface PhotonApi {
    @Headers("User-Agent: FoodRescue/${BuildConfig.VERSION_NAME}")
    @GET("api/?lat=43.239&lon=76.945&bbox=76.65,43.0,77.25,43.48&layer=street&layer=house&limit=5")
    suspend fun suggest(@Query("q") query: String): Results

    @Headers("User-Agent: FoodRescue/${BuildConfig.VERSION_NAME}")
    @GET("reverse?limit=1")
    suspend fun reverse(@Query("lat") lat: Double, @Query("lon") lon: Double): Results

    data class Results(val features: List<Feature>?) {
        fun matches() = features.orEmpty().mapNotNull { it.toMatch() }
    }
    data class Geometry(val coordinates: List<Double>?)
    data class Properties(
        val name: String?, val street: String?, val housenumber: String?, val district: String?,
        val city: String?, val state: String?, val countrycode: String?, val type: String?
    )

    data class Feature(val properties: Properties?, val geometry: Geometry?) {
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
                place.street, place.housenumber)
        }
    }
}
