package com.yertaypert.foodrescue.presentation.screens
import androidx.compose.ui.res.stringResource
import com.yertaypert.foodrescue.R
import com.yertaypert.foodrescue.presentation.util.UiText
import com.yertaypert.foodrescue.presentation.util.asString
import com.yertaypert.foodrescue.presentation.util.displayLabel

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.yertaypert.foodrescue.data.local.SampleData
import com.yertaypert.foodrescue.presentation.AccountAccess
import com.yertaypert.foodrescue.presentation.components.AuthChoiceSheet
import com.yertaypert.foodrescue.presentation.components.EmptyArt
import com.yertaypert.foodrescue.presentation.components.EmptyState
import com.yertaypert.foodrescue.presentation.components.ListingPhoto
import com.yertaypert.foodrescue.presentation.components.PrimaryButton
import com.yertaypert.foodrescue.presentation.theme.FadeMillis
import com.yertaypert.foodrescue.presentation.theme.FoodRescueTheme
import com.yertaypert.foodrescue.presentation.theme.Spacing
import com.yertaypert.foodrescue.presentation.util.TrackScreenView
import com.yertaypert.foodrescue.presentation.util.distanceFrom

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DetailScreen(
    uiState: DetailUiState,
    onBack: () -> Unit,
    onClaimClick: () -> Unit,
    onDismissAuthDialog: () -> Unit,
    onRetry: () -> Unit,
    onOpenInMaps: (String) -> Unit,
    onRetryPickupInstructions: () -> Unit,
    modifier: Modifier = Modifier,
    onRegisterUser: () -> Unit = {},
    onRegisterGiver: () -> Unit = {},
    onLogin: () -> Unit = {},
    onViewPickup: (String) -> Unit = {},
    onRetryAccess: () -> Unit = {},
    access: AccountAccess = AccountAccess.Guest
) {
    val success = uiState as? DetailUiState.Success
    val canStartReservation = access == AccountAccess.Regular || access == AccountAccess.Guest
    val canRetryAccess = access == AccountAccess.Error || access == AccountAccess.MissingProfile
    val colors = MaterialTheme.colorScheme
    val type = MaterialTheme.typography
    Scaffold(
        modifier = modifier,
        contentWindowInsets = if (success == null) ScaffoldDefaults.contentWindowInsets
            else WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom),
        topBar = {
            if (success == null) {
                TopAppBar(title = { Text(stringResource(R.string.detail_title)) }, navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.common_back))
                    }
                })
            }
        },
        bottomBar = {
            if (success != null && (access != AccountAccess.Business || success.isClaimed)) {
                Surface(color = colors.surface) {
                    Column(Modifier.navigationBarsPadding().windowInsetsPadding(
                        WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))) {
                        HorizontalDivider()
                        AnimatedVisibility(success.isClaimed, enter = fadeIn(tween(FadeMillis)), exit = fadeOut(tween(FadeMillis))) {
                            Row(
                                Modifier.padding(horizontal = Spacing.md).padding(top = Spacing.sm)
                                    .semantics { liveRegion = LiveRegionMode.Polite },
                                horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Outlined.CheckCircle, null, tint = MaterialTheme.colorScheme.tertiary)
                                Text(stringResource(R.string.detail_pickup_reserved), style = type.titleMedium)
                            }
                        }
                        success.claimError?.let { error ->
                            Text(
                                text = error.asString(),
                                modifier = Modifier.padding(
                                    start = Spacing.md,
                                    end = Spacing.md,
                                    top = Spacing.sm
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                        if (canRetryAccess && !success.isClaimed) {
                            Text(
                                text = stringResource(if (access == AccountAccess.MissingProfile) R.string.detail_missing_profile else R.string.detail_account_check_failed),
                                modifier = Modifier.padding(start = Spacing.md, end = Spacing.md, top = Spacing.sm),
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        PrimaryButton(
                            onClick = {
                                when {
                                    success.reservationId != null -> onViewPickup(success.reservationId)
                                    canRetryAccess -> onRetryAccess()
                                    else -> onClaimClick()
                                }
                            },
                            enabled = success.isClaimed || canRetryAccess ||
                                (canStartReservation && success.canReserve && !success.isClaiming),
                            modifier = Modifier.fillMaxWidth().padding(Spacing.md)
                        ) {
                            if (success.isClaiming && !success.isClaimed) {
                                CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp,
                                    color = LocalContentColor.current)
                                Spacer(Modifier.width(Spacing.sm))
                            }
                            Text(
                                when {
                                    success.isClaimed -> stringResource(R.string.detail_view_pickup)
                                    canRetryAccess -> stringResource(R.string.detail_retry_account_check)
                                    access == AccountAccess.Loading -> stringResource(R.string.detail_checking_account)
                                    success.isClaiming -> stringResource(R.string.detail_reserving)
                                    !success.canReserve -> stringResource(R.string.detail_unavailable)
                                    else -> stringResource(R.string.detail_reserve)
                                }
                            )
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        when (val state = uiState) {
            DetailUiState.Loading -> DetailLoading(
                modifier = Modifier.fillMaxSize().padding(innerPadding)
            )

            is DetailUiState.Error -> DetailError(
                message = state.message,
                onRetry = onRetry,
                modifier = Modifier.fillMaxSize().padding(innerPadding)
            )

            DetailUiState.NotFound -> Box(
                modifier = Modifier.fillMaxSize().padding(innerPadding),
                contentAlignment = Alignment.Center
            ) {
                EmptyState(
                    title = stringResource(R.string.detail_not_found_title),
                    message = stringResource(R.string.detail_not_found_body),
                    art = EmptyArt.Missing
                )
            }

            is DetailUiState.Success -> {
                DetailContent(state, access, onBack, onOpenInMaps, onRetryPickupInstructions,
                    Modifier.fillMaxSize().padding(innerPadding))
            }
        }
    }

    if (success?.isAuthDialogVisible == true && access == AccountAccess.Guest) {
        AuthChoiceSheet(
            onDismiss = onDismissAuthDialog,
            onRegisterUser = { onDismissAuthDialog(); onRegisterUser() },
            onRegisterGiver = { onDismissAuthDialog(); onRegisterGiver() },
            onLogin = { onDismissAuthDialog(); onLogin() }
        )
    }
}

@Composable
private fun DetailContent(
    state: DetailUiState.Success,
    access: AccountAccess,
    onBack: () -> Unit,
    onOpenInMaps: (String) -> Unit,
    onRetryInstructions: () -> Unit,
    modifier: Modifier
) {
    val listing = state.listing
    val colors = MaterialTheme.colorScheme
    val type = MaterialTheme.typography
    val horizontalInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)
    Box(modifier) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            Box {
                ListingPhoto(listing, ratio = 4f / 3f)
                FilledIconButton(
                    onClick = onBack,
                    modifier = Modifier.windowInsetsPadding(horizontalInsets).statusBarsPadding()
                        .padding(Spacing.sm),
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = colors.surface, contentColor = colors.onSurface)
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.common_back))
                }
            }
            Column(Modifier.fillMaxWidth().windowInsetsPadding(horizontalInsets).padding(Spacing.md),
                verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
                Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    Surface(shape = MaterialTheme.shapes.small, color = colors.primary.copy(alpha = .14f),
                        contentColor = colors.onSurface) {
                        Text(listing.category.displayLabel(), Modifier.padding(horizontal = Spacing.sm, vertical = Spacing.xs),
                            style = type.labelLarge)
                    }
                    Text(listing.title, style = type.headlineMedium, fontWeight = FontWeight.Bold)
                    Row(verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                        Icon(Icons.Outlined.Storefront, null, tint = colors.primary)
                        Text(listing.giverName, style = type.titleLarge, fontWeight = FontWeight.SemiBold)
                    }
                }
                ListingPickupInfo(state, access, onOpenInMaps)
                val instructions = state.pickupInstructions
                if (instructions != null && (instructions.text != null || instructions.loadFailed)) {
                    Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                        Text(stringResource(R.string.detail_pickup_instructions), style = type.titleMedium)
                        instructions.text?.let {
                            Text(it, style = type.bodyMedium, color = colors.onSurfaceVariant)
                        }
                        if (instructions.loadFailed) {
                            Text(stringResource(R.string.detail_instructions_load_error), color = colors.error)
                            TextButton(onClick = onRetryInstructions) { Text(stringResource(R.string.common_retry)) }
                        }
                    }
                }
                Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                    Text(stringResource(R.string.common_description), style = type.titleMedium)
                    Text(listing.description, style = type.bodyMedium, color = colors.onSurfaceVariant)
                }
            }
        }
        // Match the status bar icon appearance chosen by MainActivity, even while scrolling.
        Spacer(Modifier.fillMaxWidth().windowInsetsTopHeight(WindowInsets.statusBars)
            .background(Brush.verticalGradient(listOf(colors.background.copy(alpha = .85f),
                colors.background.copy(alpha = .55f)))))
    }
}

@Composable
private fun ListingPickupInfo(
    state: DetailUiState.Success,
    access: AccountAccess,
    onOpenInMaps: (String) -> Unit
) {
    val listing = state.listing
    val address = listing.publicPickupAddress?.takeIf { it.isNotBlank() }
    val type = MaterialTheme.typography
    val colors = MaterialTheme.colorScheme
    OutlinedCard(Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large) {
        Column(Modifier.fillMaxWidth().padding(Spacing.md),
            verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            Text(stringResource(R.string.common_pickup_details), style = type.titleMedium)
            PickupInfo(Icons.Outlined.Schedule) {
                val todayLabel = stringResource(R.string.common_today)
                val tomorrowLabel = stringResource(R.string.common_tomorrow)
                val window = if (listing.pickupEndMillis == Long.MAX_VALUE) listing.pickupWindow
                else listing.detailPickupWindowLabel(state.now, todayLabel, tomorrowLabel)
                Text(window, style = type.bodyLarge)
            }
            HorizontalDivider()
            PickupInfo(Icons.Outlined.LocationOn) {
                Text(address ?: listing.area, style = type.bodyLarge)
                if (listing.distanceKm != null) {
                    val distance = stringResource(R.string.detail_distance_format, listing.distanceKm)
                    Text(stringResource(R.string.detail_approx_distance, distance), color = colors.onSurfaceVariant)
                }
            }
            if (address != null) {
                TextButton(onClick = { onOpenInMaps(address) }) {
                    Text(stringResource(R.string.common_open_in_maps))
                    Spacer(Modifier.width(Spacing.xs))
                    Icon(Icons.AutoMirrored.Outlined.OpenInNew, null, Modifier.size(18.dp))
                }
            } else if (access != AccountAccess.Business || state.isClaimed) {
                Text(when {
                    !state.isClaimed -> stringResource(R.string.detail_reserve_to_see_address)
                    access == AccountAccess.Business -> stringResource(R.string.detail_business_see_address)
                    else -> stringResource(R.string.detail_seeker_see_address)
                }, style = type.bodySmall, color = colors.onSurfaceVariant)
            }
        }
    }
}

@Composable
fun DetailRoute(
    feedViewModel: FeedViewModel,
    access: AccountAccess,
    userId: String?,
    onRetryAccess: () -> Unit,
    onBack: () -> Unit,
    onRegisterUser: () -> Unit,
    onRegisterGiver: () -> Unit,
    onLogin: () -> Unit,
    onViewPickup: (String) -> Unit,
    viewModel: DetailViewModel = hiltViewModel()
) {
    TrackScreenView("listing_detail")
    val context = LocalContext.current
    val noMapsApp = stringResource(R.string.common_no_maps_app)
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        viewModel.onResume()
        val permission = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION)
        if (permission != PackageManager.PERMISSION_GRANTED) {
            feedViewModel.onLocationPermissionDenied()
        } else if (feedViewModel.uiState.value.location.deviceFix == null) {
            feedViewModel.onLocationPermissionGranted()
        }
    }
    val feedState by feedViewModel.uiState.collectAsStateWithLifecycle()
    val detailState by viewModel.uiState.collectAsStateWithLifecycle()
    val seekerId = userId.takeIf { access == AccountAccess.Regular && detailState is DetailUiState.Success }
    val instructions = (detailState as? DetailUiState.Success)?.pickupInstructions
    LaunchedEffect(seekerId, instructions?.userId) {
        if (instructions?.userId != seekerId) viewModel.loadPickupInstructions(seekerId)
    }
    val uiState = when (val state = detailState) {
        is DetailUiState.Success -> state.copy(
            listing = state.listing.copy(distanceKm = state.listing.distanceFrom(feedState.location.activeLocation)),
            pickupInstructions = instructions?.takeIf { it.userId == seekerId }
        )
        else -> state
    }
    DetailScreen(
        uiState = uiState,
        onBack = onBack,
        onClaimClick = {
            if (access == AccountAccess.Guest || access == AccountAccess.Regular) viewModel.onClaimClick()
        },
        onDismissAuthDialog = viewModel::onAuthDialogDismiss,
        onRetry = viewModel::onRetry,
        onRetryPickupInstructions = { viewModel.loadPickupInstructions(seekerId) },
        onOpenInMaps = { address ->
            val uri = Uri.parse("geo:0,0?q=${Uri.encode(address)}")
            try {
                context.startActivity(Intent(Intent.ACTION_VIEW, uri))
            } catch (_: ActivityNotFoundException) {
                Toast.makeText(context, noMapsApp, Toast.LENGTH_SHORT).show()
            }
        },
        onRegisterUser = onRegisterUser,
        onRegisterGiver = onRegisterGiver,
        onLogin = onLogin,
        onViewPickup = onViewPickup,
        onRetryAccess = onRetryAccess,
        access = access
    )
}

@Composable
private fun DetailLoading(modifier: Modifier = Modifier) {
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        CircularProgressIndicator()
    }
}

@Composable
private fun DetailError(
    message: UiText,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.padding(Spacing.md),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(message.asString())
        PrimaryButton(onClick = onRetry) { Text(stringResource(R.string.common_retry)) }
    }
}

@Composable
private fun DetailPreviewContent(uiState: DetailUiState) {
    FoodRescueTheme {
        DetailScreen(
            uiState = uiState,
            onBack = {},
            onClaimClick = {},
            onDismissAuthDialog = {},
            onRetry = {},
            onOpenInMaps = {},
            onRetryPickupInstructions = {}
        )
    }
}

@PreviewLightDark
@Composable
private fun DetailScreenPreview() {
    DetailPreviewContent(
        DetailUiState.Success(
            listing = SampleData.listings.first().copy(publicPickupAddress = "82 Abay Avenue, Almaty"),
            pickupInstructions = PickupInstructionsUiState("preview", "Ask at the counter.")
        )
    )
}

@PreviewLightDark
@Composable
private fun DetailLegacyPreview() {
    DetailPreviewContent(
        DetailUiState.Success(SampleData.listings.first())
    )
}

@Preview(showBackground = true)
@Composable
private fun DetailScreenLoadingPreview() {
    DetailPreviewContent(DetailUiState.Loading)
}

@Preview(showBackground = true)
@Composable
private fun DetailScreenErrorPreview() {
    DetailPreviewContent(DetailUiState.Error(UiText.res(R.string.detail_load_error)))
}

@Preview(showBackground = true)
@Composable
private fun DetailScreenNotFoundPreview() {
    DetailPreviewContent(DetailUiState.NotFound)
}

@PreviewLightDark
@Composable
private fun DetailReservedPreview() {
    DetailPreviewContent(DetailUiState.Success(SampleData.listings.first(),
        reservationId = "reserved", canReserve = false))
}

@PreviewLightDark
@Composable
private fun DetailUnavailablePreview() {
    DetailPreviewContent(DetailUiState.Success(SampleData.listings.last(), canReserve = false))
}
