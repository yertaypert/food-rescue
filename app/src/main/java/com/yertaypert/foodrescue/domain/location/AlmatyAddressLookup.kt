package com.yertaypert.foodrescue.domain.location

import java.util.Locale

const val PILOT_CITY = "Almaty"

fun isAlmatyCity(name: String?): Boolean = when (name?.trim()?.lowercase(Locale.ROOT)) {
    "almaty", "almaty city", "алматы", "алматы қаласы", "алма-ата" -> true
    else -> false
}

interface AlmatyAddressLookup {
    /** Returns verified matches for both the street and building number, or throws when lookup is unavailable. */
    suspend fun search(streetAddress: String): List<AddressMatch>
    suspend fun suggest(query: String): List<AddressMatch>
    suspend fun reverse(latitude: Double, longitude: Double): AddressMatch?
}

class AddressLookupUnavailableException : Exception()
