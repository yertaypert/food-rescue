package com.yertaypert.foodrescue.presentation.screens
import androidx.compose.ui.res.stringResource
import com.yertaypert.foodrescue.R
import com.yertaypert.foodrescue.presentation.util.UiText
import com.yertaypert.foodrescue.presentation.util.asString
import com.yertaypert.foodrescue.presentation.util.displayLabel
import com.yertaypert.foodrescue.presentation.util.labelRes
import com.yertaypert.foodrescue.presentation.util.displayTitle

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ArrowDropDown
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.delay
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.yertaypert.foodrescue.data.local.SampleData
import com.yertaypert.foodrescue.domain.location.FeedLocationMode
import com.yertaypert.foodrescue.domain.model.Category
import com.yertaypert.foodrescue.presentation.components.AddressPicker
import com.yertaypert.foodrescue.presentation.components.EmptyArt
import com.yertaypert.foodrescue.presentation.components.EmptyState
import com.yertaypert.foodrescue.presentation.components.EndingSoonCarousel
import com.yertaypert.foodrescue.presentation.components.FeedCategories
import com.yertaypert.foodrescue.presentation.components.FeedSearchBar
import com.yertaypert.foodrescue.presentation.components.FeedSkeleton
import com.yertaypert.foodrescue.presentation.components.ListingCard
import com.yertaypert.foodrescue.presentation.components.PrimaryButton
import com.yertaypert.foodrescue.presentation.components.SectionHeader
import com.yertaypert.foodrescue.presentation.components.categoryArtHeight
import com.yertaypert.foodrescue.presentation.theme.FoodRescueTheme
import com.yertaypert.foodrescue.presentation.theme.MoveMillis
import com.yertaypert.foodrescue.presentation.theme.Spacing
import com.yertaypert.foodrescue.presentation.util.TrackScreenView

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FeedScreen(
    uiState: FeedUiState,
    onCategorySelected: (Category) -> Unit,
    onRetry: () -> Unit,
    onListingClick: (String) -> Unit,
    onProfileClick: () -> Unit,
    unreadCount: Int?,
    onSearchQueryChange: (String) -> Unit,
    onClearFilters: () -> Unit,
    modifier: Modifier = Modifier,
    onNotificationsClick: () -> Unit = {},
    onLocationClick: () -> Unit = {},
    onUseDeviceLocation: () -> Unit = {},
    onLocationServicesClick: () -> Unit = {},
    onTryGps: (() -> Unit)? = null
) {
    val searchQuery = uiState.searchQuery
    val searching = searchQuery.isNotBlank()
    val selectedCategory = uiState.selectedCategory
    val location = uiState.location

    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = {
                    TextButton(onClick = onLocationClick) {
                        Icon(Icons.Outlined.LocationOn, contentDescription = null)
                        Text(
                            text = locationTitle(location),
                            modifier = Modifier.weight(1f, fill = false).padding(horizontal = Spacing.xs),
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Icon(Icons.Outlined.ArrowDropDown, contentDescription = stringResource(R.string.feed_change_location))
                    }
                },
                actions = {
                    if (unreadCount != null) IconButton(onClick = onNotificationsClick) {
                        BadgedBox(badge = {
                            if (unreadCount > 0) Badge {
                                Text(if (unreadCount > 99) "99+" else unreadCount.toString())
                            }
                        }) {
                            Icon(Icons.Outlined.Notifications, contentDescription = stringResource(R.string.feed_notifications))
                        }
                    }
                    IconButton(onClick = onProfileClick) {
                        Icon(Icons.Outlined.Person, contentDescription = stringResource(R.string.feed_profile))
                    }
                }
            )
        }
    ) { innerPadding ->
        val list = rememberLazyListState()
        val findingLocation = location.preference.mode == FeedLocationMode.Current &&
            location.deviceStatus == DeviceLocationStatus.Pending
        val hasBanner = findingLocation ||
            (location.deviceStatus != DeviceLocationStatus.Pending &&
                location.deviceStatus != DeviceLocationStatus.Ready)
        val categoryIndex = if (hasBanner) 2 else 1
        val pinned by remember(list, categoryIndex) {
            derivedStateOf { list.firstVisibleItemIndex >= categoryIndex }
        }
        LazyColumn(
            state = list,
            modifier = Modifier.padding(innerPadding).testTag("feed_list"),
            // Reserve the collapsed artwork height at the end so short feeds don't oscillate.
            contentPadding = PaddingValues(start = Spacing.md, end = Spacing.md,
                bottom = if (pinned) Spacing.md + categoryArtHeight else Spacing.md),
            verticalArrangement = Arrangement.spacedBy(Spacing.md)
        ) {
            item { FeedSearchBar(searchQuery, onSearchQueryChange, Modifier.padding(top = Spacing.md)) }
            when (location.deviceStatus) {
                DeviceLocationStatus.Pending -> if (findingLocation) item(key = "location_banner") {
                    FindingLocationBanner()
                }

                DeviceLocationStatus.Denied -> item(key = "location_banner") {
                    LocationBanner(
                        message = stringResource(R.string.feed_location_permission_off),
                        actionLabel = stringResource(R.string.feed_enable),
                        onAction = onUseDeviceLocation
                    )
                }

                DeviceLocationStatus.ServicesOff -> item(key = "location_banner") {
                    LocationBanner(
                        message = stringResource(R.string.feed_services_off),
                        actionLabel = stringResource(R.string.feed_turn_on),
                        onAction = onLocationServicesClick
                    )
                }

                DeviceLocationStatus.NoFix -> item(key = "location_banner") {
                    Column {
                        LocationBanner(
                            message = stringResource(R.string.feed_no_fix),
                            actionLabel = stringResource(R.string.feed_retry),
                            onAction = onUseDeviceLocation
                        )
                        if (onTryGps != null) {
                            TextButton(onClick = onTryGps) { Text(stringResource(R.string.feed_try_gps)) }
                        }
                    }
                }

                else -> Unit
            }

            stickyHeader(key = "categories") {
                FeedCategories(pinned, selectedCategory) { category ->
                    if (pinned) list.requestScrollToItem(categoryIndex)
                    onCategorySelected(category)
                }
            }

            when (val state = uiState.content) {
                FeedContent.Loading -> item(key = "feed_loading") { Column(Modifier.animateItem()) { FeedSkeleton(searching) } }
                is FeedContent.Error -> item { ErrorState(state.message.asString(), onRetry) }
                is FeedContent.Success -> if (state.listings.isEmpty()) {
                    item {
                        FeedEmpty(searchQuery.trim(), selectedCategory, onClearFilters, onRetry)
                    }
                } else {
                    if (searching) {
                        item { SectionHeader(title = stringResource(R.string.feed_search_results, state.listings.size)) }
                    } else {
                        item { SectionHeader(title = stringResource(R.string.feed_ending_soon)) }
                        item {
                            Column(Modifier.animateItem()) { EndingSoonCarousel(state.endingSoon, onListingClick) }
                        }
                        item {
                            SectionHeader(title = stringResource(if (location.activeLocation != null) R.string.feed_closest_pickups else R.string.feed_available_pickups))
                        }
                    }
                    items(state.listings, key = { it.id }) { listing ->
                        ListingCard(
                            modifier = Modifier.animateItem(placementSpec = tween(MoveMillis)),
                            listing = listing,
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
    unreadCount: Int?,
    onNotificationsClick: () -> Unit,
    viewModel: FeedViewModel = hiltViewModel()
) {
    TrackScreenView("feed")
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val location = uiState.location
    val context = LocalContext.current
    val activity = context as? ComponentActivity
    val locationPermission = Manifest.permission.ACCESS_COARSE_LOCATION

    var askedOnce by rememberSaveable { mutableStateOf(false) }
    var showLocationPicker by rememberSaveable { mutableStateOf(false) }
    var editingAddressId by rememberSaveable { mutableStateOf<String?>(null) }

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

    val finePermission = Manifest.permission.ACCESS_FINE_LOCATION
    var askedForGps by rememberSaveable { mutableStateOf(false) }
    val gpsLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        askedForGps = true
        if (isLocationPermissionGranted()) viewModel.onLocationPermissionGranted()
        else viewModel.onLocationPermissionDenied()
    }

    fun tryGps() {
        if (askedForGps && activity != null &&
            !ActivityCompat.shouldShowRequestPermissionRationale(activity, finePermission)
        ) {
            openAppSettings()
        } else {
            gpsLauncher.launch(arrayOf(locationPermission, finePermission))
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

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { viewModel.onResume() }
    RefreshDeviceLocation(viewModel, location.preference.mode)

    LaunchedEffect(accountId) { viewModel.onAccountChanged(accountId) }
    key(accountId) {
        FeedScreen(
            uiState = uiState,
            onSearchQueryChange = viewModel::onSearchQueryChange,
            onClearFilters = viewModel::clearFilters,
            onCategorySelected = viewModel::onCategorySelected,
            onRetry = viewModel::onRetry,
            onListingClick = onListingClick,
            onProfileClick = onProfileClick,
            unreadCount = unreadCount,
            onNotificationsClick = onNotificationsClick,
            onLocationClick = { showLocationPicker = true },
            onUseDeviceLocation = ::useDeviceLocation,
            onLocationServicesClick = { openLocationSettings() },
            onTryGps = if (ContextCompat.checkSelfPermission(context, finePermission) ==
                PackageManager.PERMISSION_GRANTED) null else ::tryGps
        )
    }
    if (showLocationPicker) {
        FeedLocationSheet(
            location = location,
            onDismiss = { showLocationPicker = false },
            onUseCurrent = {
                showLocationPicker = false
                useDeviceLocation()
            },
            onUseSaved = { id ->
                viewModel.selectSavedAddress(id)
                showLocationPicker = false
            },
            onAllAlmaty = {
                viewModel.selectLocationMode(FeedLocationMode.AllAlmaty)
                showLocationPicker = false
            },
            onEditAddress = { id ->
                showLocationPicker = false
                editingAddressId = id
            },
            onRemove = viewModel::removeSavedAddress
        )
    }
    editingAddressId?.let { id ->
        AddressPicker(
            existing = location.preference.addresses.firstOrNull { it.id == id },
            business = false,
            onSave = { address, label ->
                viewModel.saveAddress(id.ifEmpty { null }, address, label)
                editingAddressId = null
            },
            onDismiss = { editingAddressId = null; showLocationPicker = true }
        )
    }
}

@Composable
private fun FeedEmpty(query: String, category: Category?, clear: () -> Unit, refresh: () -> Unit) {
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        when {
            query.isNotEmpty() -> {
                EmptyState(stringResource(R.string.feed_no_results_title), stringResource(R.string.feed_no_results_body, query), EmptyArt.Search)
                TextButton(onClick = clear) {
                    Text(stringResource(if (category == null) R.string.common_clear_search else R.string.feed_clear_filters))
                }
            }
            category != null -> {
                EmptyState(stringResource(R.string.feed_no_category_title, category.displayLabel()), stringResource(R.string.feed_try_another_category), EmptyArt.Search)
                TextButton(onClick = clear) { Text(stringResource(R.string.feed_clear_category)) }
            }
            else -> {
                EmptyState(stringResource(R.string.feed_no_listings_title), stringResource(R.string.feed_no_listings_body), EmptyArt.Bag)
                TextButton(onClick = refresh) { Text(stringResource(R.string.feed_refresh)) }
            }
        }
    }
}

@Composable
internal fun RefreshDeviceLocation(viewModel: FeedViewModel, mode: FeedLocationMode) {
    if (mode != FeedLocationMode.Current) return
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(viewModel, lifecycle, context) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (true) {
                val permission = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION)
                if (permission == PackageManager.PERMISSION_GRANTED) {
                    viewModel.onLocationPermissionGranted()
                } else {
                    viewModel.onLocationPermissionDenied()
                }
                delay(60_000L)
            }
        }
    }
}

@Composable
private fun locationTitle(location: FeedLocationUiState): String = when (location.activeMode) {
    FeedLocationMode.AllAlmaty -> stringResource(R.string.feed_all_almaty)
    FeedLocationMode.Current -> stringResource(R.string.feed_current_location)
    FeedLocationMode.SavedAddress -> location.preference.selectedAddress?.displayTitle()
        ?: stringResource(R.string.feed_all_almaty)
}

@Composable
private fun FindingLocationBanner() {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = Spacing.md, vertical = Spacing.sm),
            horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
            verticalAlignment = Alignment.CenterVertically
        ) {
            CircularProgressIndicator(
                modifier = Modifier.size(Spacing.lg),
                strokeWidth = Spacing.xs / 2
            )
            Text(
                text = stringResource(R.string.feed_finding_location),
                style = MaterialTheme.typography.bodyMedium
            )
        }
    }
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
        PrimaryButton(onClick = onRetry) { Text(stringResource(R.string.common_retry)) }
    }
}

private fun previewScreenState(state: FeedContent, query: String = ""): @Composable () -> Unit = {
    FoodRescueTheme {
        FeedScreen(
            uiState = FeedUiState(content = state, searchQuery = query),
            onCategorySelected = {}, onRetry = {}, onListingClick = {},
            onProfileClick = {}, unreadCount = 3,
            onSearchQueryChange = {}, onClearFilters = {}
        )
    }
}

@PreviewLightDark @Composable
private fun FeedLoadingPreview() = previewScreenState(FeedContent.Loading)()

@PreviewLightDark @Composable
private fun FeedContentPreview() {
    val l = SampleData.listings
    previewScreenState(
        FeedContent.Success(
            listings = l,
            endingSoon = l.sortedBy { it.minutesLeft }.take(5)
        )
    )()
}

@PreviewLightDark @Composable
private fun FeedEmptyPreview() = previewScreenState(
    FeedContent.Success(
        listings = emptyList(),
        endingSoon = emptyList()
    )
)()

@PreviewLightDark @Composable
private fun FeedErrorPreview() =
    previewScreenState(FeedContent.Error(UiText.res(R.string.feed_load_error)))()

@PreviewLightDark @Composable
private fun FeedSearchPreview() = previewScreenState(
    FeedContent.Success(listOf(SampleData.listings.first()), emptyList()),
    query = "Golden"
)()
