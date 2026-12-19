package com.yertaypert.foodrescue.presentation.components
import androidx.compose.ui.res.stringResource
import com.yertaypert.foodrescue.R

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.*
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material3.Icon
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.yertaypert.foodrescue.BuildConfig
import com.yertaypert.foodrescue.presentation.theme.Spacing
import org.maplibre.android.MapLibre
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.maps.MapLibreMapOptions
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style

@Composable
internal fun AddressMap(
    position: PinPosition,
    cameraRequest: Int,
    usesGeoapify: Boolean,
    onMoving: () -> Unit,
    onIdle: (PinPosition) -> Unit,
    onError: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val moving = rememberUpdatedState(onMoving)
    val idle = rememberUpdatedState(onIdle)
    val failure = rememberUpdatedState(onError)
    val latestPosition by rememberUpdatedState(position)
    var controller by remember { mutableStateOf<MapLibreMap?>(null) }
    var dragging by remember { mutableStateOf(false) }
    var disposed by remember { mutableStateOf(false) }
    val mapView = remember {
        MapLibre.getInstance(context.applicationContext)
        MapView(context, MapLibreMapOptions.createFromAttributes(context).textureMode(true)).apply {
            onCreate(null)
            addOnDidFailLoadingMapListener { if (!disposed) failure.value() }
            getMapAsync { map ->
                if (disposed) return@getMapAsync
                map.uiSettings.isLogoEnabled = false
                map.uiSettings.isAttributionEnabled = false
                map.uiSettings.isRotateGesturesEnabled = false
                map.uiSettings.isTiltGesturesEnabled = false
                val start = latestPosition
                map.cameraPosition = CameraPosition.Builder()
                    .target(LatLng(start.latitude, start.longitude)).zoom(start.zoom).build()
                map.addOnCameraMoveStartedListener { reason ->
                    if (!disposed && reason == MapLibreMap.OnCameraMoveStartedListener.REASON_API_GESTURE) {
                        dragging = true
                        moving.value()
                    }
                }
                map.addOnCameraIdleListener {
                    if (!disposed && dragging) {
                        dragging = false
                        val camera = map.cameraPosition
                        camera.target?.let { idle.value(PinPosition(it.latitude, it.longitude, camera.zoom)) }
                    }
                }
                val style = if (usesGeoapify) "https://maps.geoapify.com/v1/styles/osm-bright/style.json?apiKey=${BuildConfig.GEOAPIFY_KEY}"
                    else "https://tiles.openfreemap.org/styles/liberty"
                map.setStyle(Style.Builder().fromUri(style)) {
                    if (!disposed) controller = map
                }
            }
        }
    }
    // Only explicit selections recenter the map. Idle callbacks must never trigger another animation.
    LaunchedEffect(controller, cameraRequest) {
        val map = controller ?: return@LaunchedEffect
        if (cameraRequest == 0 || dragging) return@LaunchedEffect
        val target = LatLng(position.latitude, position.longitude)
        if (map.cameraPosition.target != target || map.cameraPosition.zoom != position.zoom) {
            map.easeCamera(CameraUpdateFactory.newLatLngZoom(target, position.zoom), 450)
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
            if (dragging) {
                controller?.cameraPosition?.let { camera ->
                    camera.target?.let { idle.value(PinPosition(it.latitude, it.longitude, camera.zoom)) }
                } ?: idle.value(latestPosition)
            }
            disposed = true
            lifecycle.removeObserver(observer)
            if (resumed) mapView.onPause()
            if (started) mapView.onStop()
            mapView.onDestroy()
        }
    }
    Box(modifier) {
        AndroidView(factory = { mapView }, modifier = Modifier.fillMaxSize())
        if (controller == null) {
            CircularProgressIndicator(Modifier.align(Alignment.Center))
            return@Box
        }
        val lift by animateDpAsState(if (dragging) Spacing.sm else Dp.Hairline, label = "Pin lift")
        Icon(
            Icons.Filled.LocationOn, contentDescription = stringResource(R.string.address_selected_point),
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.align(Alignment.Center)
                .offset(y = -Spacing.lg + Spacing.xs - lift)
                .size(Spacing.lg * 2)
        )
    }
}
