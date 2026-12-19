package com.yertaypert.foodrescue.data.location

import android.location.Location
import android.os.SystemClock
import com.yertaypert.foodrescue.data.remote.PhotonApi
import com.yertaypert.foodrescue.domain.location.AddressMatch
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class PhotonAddressSearch @Inject constructor(
    private val api: PhotonApi
) {
    private val throttle = Mutex()
    private var nextRequestMillis = 0L

    suspend fun suggest(query: String): List<AddressMatch> {
        awaitRequestSlot()
        val localQuery = if ("almaty" in query.lowercase() || "алматы" in query.lowercase()) query else "$query Almaty"
        return api.suggest(localQuery).matches()
    }

    suspend fun reverse(latitude: Double, longitude: Double): AddressMatch? {
        awaitRequestSlot()
        val match = api.reverse(latitude, longitude).features?.firstOrNull()?.toMatch() ?: return null
        val distance = FloatArray(1)
        Location.distanceBetween(latitude, longitude, match.location.latitude, match.location.longitude, distance)
        if (distance[0] > 500) return null
        return match.copy(location = match.location.copy(latitude = latitude, longitude = longitude),
            approximate = match.approximate || distance[0] > 100)
    }

    private suspend fun awaitRequestSlot() = throttle.withLock {
        val waitMillis = nextRequestMillis - SystemClock.elapsedRealtime()
        if (waitMillis > 0) delay(waitMillis)
        nextRequestMillis = SystemClock.elapsedRealtime() + 1_000L
    }
}
