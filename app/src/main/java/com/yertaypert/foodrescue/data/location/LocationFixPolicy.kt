package com.yertaypert.foodrescue.data.location

internal data class LocationFix(
    val latitude: Double,
    val longitude: Double,
    val ageMillis: Long
)

/** Uses the fresh fix when available, otherwise a recent last-known fix within the fallback window. */
internal fun selectLocationFix(
    current: LocationFix?,
    lastKnown: LocationFix?,
    fallbackMaxAgeMillis: Long
): LocationFix? = current ?: lastKnown?.takeIf { it.ageMillis in 0..fallbackMaxAgeMillis }
