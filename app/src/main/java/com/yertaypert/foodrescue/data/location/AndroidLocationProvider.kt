package com.yertaypert.foodrescue.data.location

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import android.location.LocationRequest
import android.os.Build
import android.os.CancellationSignal
import android.os.SystemClock
import android.util.Log
import androidx.annotation.RequiresApi
import androidx.core.content.ContextCompat
import androidx.core.location.LocationManagerCompat
import com.google.android.gms.location.CurrentLocationRequest
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import com.google.android.gms.tasks.Task
import com.yertaypert.foodrescue.domain.location.LocationOutcome
import com.yertaypert.foodrescue.domain.location.LocationProvider
import com.yertaypert.foodrescue.domain.model.LocationData
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume
import kotlin.math.roundToInt

private const val TAG = "AndroidLocationProvider"

/** Accept an existing cached fix immediately when it is this recent. */
private const val IMMEDIATE_FIX_MAX_AGE_MS = 60_000L

/** How long to wait for a fresh fix before falling back to the last known location. */
private const val FIRST_TIMEOUT_MS = 5_000L
private const val RETRY_TIMEOUT_MS = 10_000L

/** Extra time for Play Services to deliver a result after its own timeout. */
private const val TASK_GRACE_MS = 2_000L

/** How long the last-known location may be used when no fresh fix arrives. */
private const val FALLBACK_FIX_MAX_AGE_MS = 10 * 60_000L

private const val LAST_KNOWN_TIMEOUT_MS = 3_000L

/** Approximate by default. GPS is available after an explicit precise-location grant. */
@Singleton
class AndroidLocationProvider @Inject constructor(
    @param:ApplicationContext private val context: Context
) : LocationProvider {

    private val fusedClient by lazy { LocationServices.getFusedLocationProviderClient(context) }

    override suspend fun getCurrentLocation(): LocationOutcome = withContext(Dispatchers.Default) {
        if (!isLocationEnabled()) return@withContext LocationOutcome.ServicesOff
        val fix = try {
            requestLocation()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Location request failed", e)
            null
        }
        if (!isLocationEnabled()) return@withContext LocationOutcome.ServicesOff
        if (fix == null) return@withContext LocationOutcome.NoFix

        // Keep raw GPS coordinates out of feed state and the map picker's reverse lookup.
        fun approximate(value: Double) = (value * 1_000).roundToInt() / 1_000.0
        LocationOutcome.Success(
            LocationData(approximate(fix.latitude), approximate(fix.longitude), "Current location")
        )
    }

    private fun isLocationEnabled(): Boolean {
        val manager = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
        return LocationManagerCompat.isLocationEnabled(manager)
    }

    private suspend fun requestLocation(): LocationFix? {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION)
            != PackageManager.PERMISSION_GRANTED
        ) return null

        val precise = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED
        val priority = if (precise) Priority.PRIORITY_HIGH_ACCURACY else Priority.PRIORITY_BALANCED_POWER_ACCURACY
        val current = requestCurrentFix(priority, FIRST_TIMEOUT_MS) ?: when {
            !isLocationEnabled() -> return null
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> requestPlatformFix(precise)
            else -> requestCurrentFix(Priority.PRIORITY_HIGH_ACCURACY, RETRY_TIMEOUT_MS)
        }
        val lastKnown = if (current == null) requestLastKnownFix() else null
        val selected = selectLocationFix(current, lastKnown, FALLBACK_FIX_MAX_AGE_MS)
        if (selected != null) {
            Log.d(TAG, "Using location, ageMs=${selected.ageMillis}")
        } else {
            Log.w(TAG, "No fresh or recent last known location")
        }
        return selected
    }

    // A cold Play Services cache can leave balanced requests without a network fix.
    // Use satellite fixes directly only with precise permission.
    @RequiresApi(Build.VERSION_CODES.S)
    private suspend fun requestPlatformFix(precise: Boolean): LocationFix? {
        val manager = context.getSystemService(LocationManager::class.java) ?: return null
        val signal = CancellationSignal()
        return try {
            withTimeoutOrNull(RETRY_TIMEOUT_MS) {
                suspendCancellableCoroutine<Location?> { continuation ->
                    continuation.invokeOnCancellation { signal.cancel() }
                    val request = LocationRequest.Builder(0L)
                        .setQuality(LocationRequest.QUALITY_HIGH_ACCURACY)
                        .setDurationMillis(RETRY_TIMEOUT_MS)
                        .build()
                    val provider = if (precise && manager.isProviderEnabled(LocationManager.GPS_PROVIDER))
                        LocationManager.GPS_PROVIDER else LocationManager.FUSED_PROVIDER
                    manager.getCurrentLocation(provider, request, signal, context.mainExecutor) {
                        if (continuation.isActive) continuation.resume(it)
                    }
                }
            }?.toFix()?.takeIf { it.ageMillis <= IMMEDIATE_FIX_MAX_AGE_MS }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Platform location request failed", e)
            null
        }
    }

    private suspend fun requestCurrentFix(priority: Int, timeoutMillis: Long): LocationFix? {
        val request = CurrentLocationRequest.Builder()
            .setPriority(priority)
            .setMaxUpdateAgeMillis(IMMEDIATE_FIX_MAX_AGE_MS)
            .setDurationMillis(timeoutMillis)
            .build()
        val cancellation = CancellationTokenSource()
        return try {
            withTimeoutOrNull(timeoutMillis + TASK_GRACE_MS) {
                fusedClient.getCurrentLocation(request, cancellation.token).awaitOrNull("current location")
            }?.toFix()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Current location request failed", e)
            null
        } finally {
            cancellation.cancel()
        }
    }

    private suspend fun requestLastKnownFix(): LocationFix? = try {
        withTimeoutOrNull(LAST_KNOWN_TIMEOUT_MS) {
            fusedClient.lastLocation.awaitOrNull("last known location")
        }?.toFix()
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.w(TAG, "Last known location request failed", e)
        null
    }
}

private fun Location.toFix(): LocationFix {
    val ageMillis = when {
        elapsedRealtimeNanos > 0L ->
            ((SystemClock.elapsedRealtimeNanos() - elapsedRealtimeNanos) / 1_000_000L).coerceAtLeast(0L)
        time > 0L -> (System.currentTimeMillis() - time).coerceAtLeast(0L)
        else -> Long.MAX_VALUE
    }
    return LocationFix(latitude, longitude, ageMillis)
}

/** Awaits a Play Services [Task]; resolves to null on failure or cancellation instead of throwing. */
private suspend fun <T> Task<T>.awaitOrNull(label: String): T? = suspendCancellableCoroutine { continuation ->
    addOnSuccessListener { result ->
        if (continuation.isActive) continuation.resume(result)
    }
    addOnFailureListener { error ->
        Log.w(TAG, "$label task failed", error)
        if (continuation.isActive) continuation.resume(null)
    }
    addOnCanceledListener {
        Log.d(TAG, "$label task canceled")
        if (continuation.isActive) continuation.resume(null)
    }
}
