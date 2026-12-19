package com.yertaypert.foodrescue.data.location

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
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

/** Max time to wait for a location fix before reporting NoFix. */
private const val FIX_TIMEOUT_MS = 5_000L

private const val MAX_FIX_AGE_MS = 30_000L

/** Coarse location provider backed by the Play Services fused provider. */
@Singleton
class AndroidLocationProvider @Inject constructor(
    @param:ApplicationContext private val context: Context
) : LocationProvider {

    private val fusedClient by lazy { LocationServices.getFusedLocationProviderClient(context) }

    override suspend fun getCurrentLocation(): LocationOutcome = withContext(Dispatchers.Default) {
        val location = try {
            if (!isLocationEnabled()) return@withContext LocationOutcome.ServicesOff
            withTimeoutOrNull(FIX_TIMEOUT_MS) { requestLocation() }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        } ?: return@withContext LocationOutcome.NoFix

        LocationOutcome.Success(LocationData(location.latitude, location.longitude, "Current location"))
    }

    private fun isLocationEnabled(): Boolean {
        val manager = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
        return LocationManagerCompat.isLocationEnabled(manager)
    }

    private suspend fun requestLocation(): Location? {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION)
            != PackageManager.PERMISSION_GRANTED
        ) return null

        val request = CurrentLocationRequest.Builder()
            .setPriority(Priority.PRIORITY_BALANCED_POWER_ACCURACY)
            .setMaxUpdateAgeMillis(MAX_FIX_AGE_MS)
            .setDurationMillis(FIX_TIMEOUT_MS)
            .build()
        val cancellation = CancellationTokenSource()
        return try {
            fusedClient.getCurrentLocation(request, cancellation.token).awaitOrNull()
        } catch (_: SecurityException) {
            // Permission can be revoked between the check and the Play Services call.
            null
        } finally {
            cancellation.cancel()
        }
    }
}

/** Awaits a Play Services [Task]; resolves to null on failure or cancellation instead of throwing. */
private suspend fun <T> Task<T>.awaitOrNull(): T? = suspendCancellableCoroutine { continuation ->
    addOnSuccessListener { result ->
        if (continuation.isActive) continuation.resume(result)
    }
    addOnFailureListener {
        if (continuation.isActive) continuation.resume(null)
    }
    addOnCanceledListener {
        if (continuation.isActive) continuation.resume(null)
    }
}
