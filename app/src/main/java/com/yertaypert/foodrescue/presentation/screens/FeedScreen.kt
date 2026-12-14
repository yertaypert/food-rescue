package com.yertaypert.foodrescue.presentation.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ArrowDropDown
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.tooling.preview.Preview
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.yertaypert.foodrescue.domain.model.Category
import com.yertaypert.foodrescue.domain.location.FeedLocationMode
import com.yertaypert.foodrescue.domain.model.LocationData
import com.yertaypert.foodrescue.presentation.components.CategoryChip
import com.yertaypert.foodrescue.presentation.components.EmptyState
import com.yertaypert.foodrescue.presentation.components.EndingSoonCard
import com.yertaypert.foodrescue.presentation.components.SectionHeader
import com.yertaypert.foodrescue.presentation.theme.Spacing
import com.yertaypert.foodrescue.data.local.SampleData
import com.yertaypert.foodrescue.presentation.components.ListingCard
import com.yertaypert.foodrescue.presentation.theme.FoodRescueTheme
import com.yertaypert.foodrescue.presentation.util.TrackScreenView

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FeedScreen(
    uiState: FeedUiState,
    onCategorySelected: (Category) -> Unit,
    onFavouriteClick: (String) -> Unit,
    onRetry: () -> Unit,
    onListingClick: (String) -> Unit,
    onProfileClick: () -> Unit,
    modifier: Modifier = Modifier,
    onNotificationsClick: () -> Unit = {},
    location: FeedLocationUiState = FeedLocationUiState(),
    onLocationClick: () -> Unit = {},
    onUseDeviceLocation: () -> Unit = {},
    onLocationServicesClick: () -> Unit = {}
) {
    val selectedCategory = (uiState as? FeedUiState.Success)?.selectedCategory

    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = {
                    TextButton(onClick = onLocationClick) {
                        Icon(Icons.Outlined.LocationOn, contentDescription = null)
                        Text(
                            text = locationTitle(location.activeMode),
                            modifier = Modifier.padding(horizontal = Spacing.xs),
                            style = MaterialTheme.typography.titleMedium
                        )
                        Icon(Icons.Outlined.ArrowDropDown, contentDescription = "Change feed location")
                    }
                },
                actions = {
                    IconButton(onClick = onNotificationsClick) {
                        Icon(Icons.Outlined.Notifications, contentDescription = "Notifications")
                    }
                    IconButton(onClick = onProfileClick) {
                        Icon(Icons.Outlined.Person, contentDescription = "Profile")
                    }
                }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier.padding(innerPadding),
            contentPadding = PaddingValues(Spacing.md),
            verticalArrangement = Arrangement.spacedBy(Spacing.md)
        ) {
            when (location.deviceStatus) {
                DeviceLocationStatus.Denied -> item(key = "location_banner") {
                    LocationBanner(
                        message = "Location permission is off.",
                        actionLabel = "Enable",
                        onAction = onUseDeviceLocation
                    )
                }

                DeviceLocationStatus.ServicesOff -> item(key = "location_banner") {
                    LocationBanner(
                        message = "Device location services are off.",
                        actionLabel = "Turn on",
                        onAction = onLocationServicesClick
                    )
                }

                DeviceLocationStatus.NoFix -> item(key = "location_banner") {
                    LocationBanner(
                        message = "Current location is unavailable.",
                        actionLabel = "Retry",
                        onAction = onUseDeviceLocation
                    )
                }

                else -> Unit
            }

            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    items(Category.entries, key = { it.name }) { category ->
                        CategoryChip(
                            category = category,
                            selected = category == selectedCategory,
                            onClick = { onCategorySelected(category) }
                        )
                    }
                }
            }

            when (val state = uiState) {
                FeedUiState.Loading -> item { LoadingState() }
                is FeedUiState.Error -> item { ErrorState(state.message, onRetry) }
                is FeedUiState.Success -> if (state.listings.isEmpty()) {
                    item {
                        EmptyState(
                            title = "No listings right now",
                            message = "Nothing matches here yet. Try another category or check back soon."
                        )
                    }
                } else {
                    item { SectionHeader(title = "Ending soon") }
                    item {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
                            items(state.endingSoon, key = { it.id }) { listing ->
                                EndingSoonCard(listing, onClick = { onListingClick(listing.id) })
                            }
                        }
                    }
                    item { SectionHeader(title = if (location.activeLocation != null) "Closest pickups" else "Available pickups") }
                    items(state.listings, key = { it.id }) { listing ->
                        ListingCard(
                            listing = listing,
                            isFavourite = listing.id in state.favouriteIds,
                            onFavouriteClick = { onFavouriteClick(listing.id) },
                            onClick = { onListingClick(listing.id) }
                        )
                    }
                }
            }
        }
    }
}

// Route: knows the ViewModel
@Composable
fun FeedRoute(
    onListingClick: (String) -> Unit,
    onProfileClick: () -> Unit,
    accountId: String?,
    onNotificationsClick: () -> Unit,
    viewModel: FeedViewModel = hiltViewModel()
) {
    TrackScreenView("feed")
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val location by viewModel.location.collectAsStateWithLifecycle()
    val addressEditor by viewModel.addressEditor.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val activity = context as? ComponentActivity
    val locationPermission = Manifest.permission.ACCESS_COARSE_LOCATION

    var askedOnce by rememberSaveable { mutableStateOf(false) }
    var showLocationPicker by rememberSaveable { mutableStateOf(false) }

    fun isLocationPermissionGranted(): Boolean =
        ContextCompat.checkSelfPermission(context, locationPermission) ==
            PackageManager.PERMISSION_GRANTED

    fun openAppSettings() {
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.fromParts("package", context.packageName, null)
        }
        context.startActivity(intent)
    }

    fun openLocationSettings() {
        context.startActivity(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS))
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        askedOnce = true
        if (granted) {
            viewModel.onLocationPermissionGranted()
        } else {
            viewModel.onLocationPermissionDenied()
        }
    }

    fun useDeviceLocation() {
        viewModel.selectLocationMode(FeedLocationMode.Current)
        if (isLocationPermissionGranted()) {
            viewModel.onLocationPermissionGranted()
        } else if (askedOnce && activity != null &&
            !ActivityCompat.shouldShowRequestPermissionRationale(activity, locationPermission)
        ) {
            openAppSettings()
        } else {
            permissionLauncher.launch(locationPermission)
        }
    }

    // Re-check on resume so enabling (or revoking) the permission in Settings is picked up.
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        viewModel.onResume()
        if (isLocationPermissionGranted()) {
            viewModel.onLocationPermissionGranted()
        } else {
            viewModel.onLocationPermissionDenied()
        }
    }

    LaunchedEffect(accountId) { viewModel.onAccountChanged(accountId) }
    key(accountId) {
        FeedScreen(
            uiState = uiState,
            onCategorySelected = viewModel::onCategorySelected,
            onFavouriteClick = viewModel::onFavouriteClick,
            onRetry = viewModel::onRetry,
            onListingClick = onListingClick,
            onProfileClick = onProfileClick,
            onNotificationsClick = onNotificationsClick,
            location = location,
            onLocationClick = { showLocationPicker = true },
            onUseDeviceLocation = ::useDeviceLocation,
            onLocationServicesClick = { openLocationSettings() }
        )
    }
    if (showLocationPicker) {
        LocationPicker(
            location = location,
            onDismiss = { showLocationPicker = false },
            onUseCurrent = {
                showLocationPicker = false
                useDeviceLocation()
            },
            onUseSaved = {
                viewModel.selectLocationMode(FeedLocationMode.SavedAddress)
                showLocationPicker = false
            },
            onAllAlmaty = {
                viewModel.selectLocationMode(FeedLocationMode.AllAlmaty)
                showLocationPicker = false
            },
            onEditAddress = {
                showLocationPicker = false
                viewModel.openAddressEditor()
            },
            onRemove = viewModel::removeSavedAddress
        )
    }
    addressEditor?.let { editor ->
        AddressEditor(
            editor = editor,
            onEdit = viewModel::editAddress,
            onSearch = viewModel::searchAddress,
            onConfirm = viewModel::confirmAddress,
            onDismiss = viewModel::closeAddressEditor
        )
    }
}

@Composable
private fun LocationPicker(
    location: FeedLocationUiState,
    onDismiss: () -> Unit,
    onUseCurrent: () -> Unit,
    onUseSaved: () -> Unit,
    onAllAlmaty: () -> Unit,
    onEditAddress: () -> Unit,
    onRemove: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Feed location") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                TextButton(onClick = onUseCurrent) { Text("Use current location") }
                val savedAddress = location.preference.savedAddress
                if (savedAddress == null) {
                    TextButton(onClick = onEditAddress) { Text("Enter address") }
                } else {
                    TextButton(onClick = onUseSaved) { Text("Use saved address") }
                    Text(savedAddress.displayName, style = MaterialTheme.typography.bodyMedium)
                    Row {
                        TextButton(onClick = onEditAddress) { Text("Edit address") }
                        TextButton(onClick = onRemove) { Text("Remove address") }
                    }
                }
                TextButton(onClick = onAllAlmaty) { Text("All Almaty") }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Done") } }
    )
}

@Composable
private fun AddressEditor(
    editor: AddressEditorUiState,
    onEdit: (String) -> Unit,
    onSearch: () -> Unit,
    onConfirm: (LocationData) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Find an address in Almaty") },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(Spacing.sm)
            ) {
                OutlinedTextField(
                    value = editor.query,
                    onValueChange = { if (it.length <= 300) onEdit(it) },
                    label = { Text("Street and building number") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (editor.searching) Text("Searching…")
                editor.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                if (editor.matches.isNotEmpty()) Text("Choose an address to save on this device.")
                editor.matches.forEach { match ->
                    TextButton(onClick = { onConfirm(match) }) { Text(match.displayName) }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onSearch, enabled = !editor.searching) { Text("Search") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun LoadingState() {
    Box(Modifier.fillMaxWidth().padding(Spacing.md), contentAlignment = Alignment.Center) {
        CircularProgressIndicator()
    }
}

private fun locationTitle(mode: FeedLocationMode): String = when (mode) {
    FeedLocationMode.AllAlmaty -> "All Almaty"
    FeedLocationMode.Current -> "Current location"
    FeedLocationMode.SavedAddress -> "Saved address"
}

@Composable
private fun LocationBanner(
    message: String,
    actionLabel: String,
    onAction: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(
                start = Spacing.md,
                end = Spacing.xs,
                top = Spacing.xs,
                bottom = Spacing.xs
            ),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.weight(1f)
            )
            TextButton(onClick = onAction) { Text(actionLabel) }
        }
    }
}

@Composable
private fun ErrorState(message: String, onRetry: () -> Unit) {
    Column(
        Modifier.fillMaxWidth().padding(Spacing.md),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Spacing.sm)
    ) {
        Text(message)
        Button(onClick = onRetry) { Text("Try again") }
    }
}

private fun previewScreenState(state: FeedUiState): @Composable () -> Unit = {
    FoodRescueTheme {
        FeedScreen(state, {}, {}, {}, {}, {})
    }
}

@Preview(showBackground = true) @Composable
private fun FeedLoadingPreview() = previewScreenState(FeedUiState.Loading)()

@Preview(showBackground = true) @Composable
private fun FeedContentPreview() {
    val l = SampleData.listings
    previewScreenState(
        FeedUiState.Success(
            listings = l,
            endingSoon = l.sortedBy { it.minutesLeft }.take(5),
            selectedCategory = null,
            favouriteIds = emptySet()
        )
    )()
}

@Preview(showBackground = true) @Composable
private fun FeedEmptyPreview() = previewScreenState(
    FeedUiState.Success(
        listings = emptyList(),
        endingSoon = emptyList(),
        selectedCategory = null,
        favouriteIds = emptySet()
    )
)()

@Preview(showBackground = true) @Composable
private fun FeedErrorPreview() =
    previewScreenState(FeedUiState.Error("Could not load listings"))()
