package com.yertaypert.foodrescue.presentation.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.yertaypert.foodrescue.BuildConfig
import com.yertaypert.foodrescue.presentation.theme.Spacing
import org.maplibre.android.MapLibre
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.maps.MapLibreMapOptions
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style

@Composable
internal fun AddressMap(
    initialCenter: LatLng,
    initialZoom: Double,
    usesGeoapify: Boolean,
    onMoving: () -> Unit,
    onIdle: (LatLng, Double) -> Unit,
    onError: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val moving = rememberUpdatedState(onMoving)
    val idle = rememberUpdatedState(onIdle)
    val failure = rememberUpdatedState(onError)
    val mapView = remember {
        MapLibre.getInstance(context.applicationContext)
        MapView(context, MapLibreMapOptions.createFromAttributes(context).textureMode(true)).apply {
            onCreate(null)
            addOnDidFailLoadingMapListener { failure.value() }
            getMapAsync { map ->
                var styleReady = false
                map.uiSettings.isLogoEnabled = false
                map.uiSettings.isAttributionEnabled = false
                map.uiSettings.isRotateGesturesEnabled = false
                map.uiSettings.isTiltGesturesEnabled = false
                map.cameraPosition = CameraPosition.Builder().target(initialCenter).zoom(initialZoom).build()
                map.addOnCameraMoveStartedListener { moving.value() }
                map.addOnCameraIdleListener {
                    if (styleReady) map.cameraPosition.target?.let { idle.value(it, map.cameraPosition.zoom) }
                }
                val style = if (usesGeoapify) "https://maps.geoapify.com/v1/styles/osm-bright/style.json?apiKey=${BuildConfig.GEOAPIFY_KEY}"
                    else "https://tiles.openfreemap.org/styles/liberty"
                map.setStyle(Style.Builder().fromUri(style)) {
                    styleReady = true
                    map.cameraPosition.target?.let { idle.value(it, map.cameraPosition.zoom) }
                }
            }
        }
    }
    DisposableEffect(mapView, lifecycle) {
        var started = false
        var resumed = false
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> {
                    mapView.onStart()
                    started = true
                }
                Lifecycle.Event.ON_RESUME -> {
                    mapView.onResume()
                    resumed = true
                }
                Lifecycle.Event.ON_PAUSE -> {
                    mapView.onPause()
                    resumed = false
                }
                Lifecycle.Event.ON_STOP -> {
                    mapView.onStop()
                    started = false
                }
                else -> Unit
            }
        }
        lifecycle.addObserver(observer)
        onDispose {
            lifecycle.removeObserver(observer)
            if (resumed) mapView.onPause()
            if (started) mapView.onStop()
            mapView.onDestroy()
        }
    }
    Box(modifier) {
        AndroidView(factory = { mapView }, modifier = Modifier.fillMaxSize())
        Icon(Icons.Filled.LocationOn, contentDescription = "Selected point",
            tint = MaterialTheme.colorScheme.primary, modifier = Modifier.align(Alignment.Center).offset(y = -Spacing.md))
    }
}
