package com.yertaypert.foodrescue.presentation.util

import android.location.Location
import com.yertaypert.foodrescue.domain.model.Listing
import com.yertaypert.foodrescue.domain.model.LocationData

internal fun Listing.distanceFrom(origin: LocationData?): Double? {
    if (origin == null) return null
    val pickupLatitude = latitude ?: return null
    val pickupLongitude = longitude ?: return null
    val result = FloatArray(1)
    Location.distanceBetween(origin.latitude, origin.longitude, pickupLatitude, pickupLongitude, result)
    return result[0] / 1_000.0
}
