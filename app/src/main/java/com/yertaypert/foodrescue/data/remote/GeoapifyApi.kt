package com.yertaypert.foodrescue.data.remote

import com.google.gson.annotations.SerializedName
import com.yertaypert.foodrescue.domain.location.AddressMatch
import com.yertaypert.foodrescue.domain.location.isAlmatyCity
import com.yertaypert.foodrescue.domain.model.LocationData
import retrofit2.http.GET
import retrofit2.http.Query

interface GeoapifyApi {
    @GET("v1/geocode/autocomplete?format=json&limit=5&filter=countrycode:kz&bias=proximity:76.945,43.239")
    suspend fun suggest(@Query("text") query: String, @Query("apiKey") key: String): Results

    @GET("v1/geocode/reverse?format=json&limit=1")
    suspend fun reverse(@Query("lat") lat: Double, @Query("lon") lon: Double, @Query("apiKey") key: String): Results

    data class Results(val results: List<Result>?)

    data class Result(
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
