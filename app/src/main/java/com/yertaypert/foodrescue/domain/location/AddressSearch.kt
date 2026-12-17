package com.yertaypert.foodrescue.domain.location

import com.yertaypert.foodrescue.domain.model.LocationData

data class SavedAddress(val id: String, val location: LocationData, val label: String = "") {
    val title: String get() = label.ifBlank { location.displayName }
}

data class AddressMatch(
    val location: LocationData,
    val street: String?,
    val number: String?,
    val approximate: Boolean = street.isNullOrBlank() || number.isNullOrBlank(),
    val russianAlias: String? = null
)

interface AddressSearch {
    val usesGeoapify: Boolean
    suspend fun suggest(query: String): List<AddressMatch>
    suspend fun reverse(latitude: Double, longitude: Double): AddressMatch?
}
