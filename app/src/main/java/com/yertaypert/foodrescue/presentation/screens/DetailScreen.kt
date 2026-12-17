package com.yertaypert.foodrescue.presentation.screens

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.yertaypert.foodrescue.R
import com.yertaypert.foodrescue.data.local.SampleData
import com.yertaypert.foodrescue.domain.model.Listing
import com.yertaypert.foodrescue.presentation.AccountAccess
import com.yertaypert.foodrescue.presentation.components.AuthChoiceDialog
import com.yertaypert.foodrescue.presentation.components.EmptyState
import com.yertaypert.foodrescue.presentation.components.InfoTile
import com.yertaypert.foodrescue.presentation.components.containerColor
import com.yertaypert.foodrescue.presentation.components.contentColor
import com.yertaypert.foodrescue.presentation.theme.FoodRescueTheme
import com.yertaypert.foodrescue.presentation.theme.Spacing
import com.yertaypert.foodrescue.presentation.util.TrackScreenView
import com.yertaypert.foodrescue.presentation.util.distanceFrom

private fun Listing.endsInText(): String =
    if (minutesLeft < 60) "Ends in $minutesLeft min"
    else "Ends in ${minutesLeft / 60} h"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DetailScreen(
    uiState: DetailUiState,
    onBack: () -> Unit,
    onFavouriteClick: () -> Unit,
    onClaimClick: () -> Unit,
    onDismissAuthDialog: () -> Unit,
    onRetry: () -> Unit,
    onOpenInMaps: (String) -> Unit,
    onRetryPickupInstructions: () -> Unit,
    modifier: Modifier = Modifier,
    onRegisterUser: () -> Unit = {},
    onRegisterGiver: () -> Unit = {},
    onLogin: () -> Unit = {},
    onActivity: () -> Unit = {},
    onRetryAccess: () -> Unit = {},
    access: AccountAccess = AccountAccess.Guest
) {
    val success = uiState as? DetailUiState.Success
    val listing = success?.listing
    val canStartReservation = access == AccountAccess.Regular || access == AccountAccess.Guest
    val canRetryAccess = access == AccountAccess.Error || access == AccountAccess.MissingProfile
    val heroColor = listing?.category?.containerColor() ?: MaterialTheme.colorScheme.surface

    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = listing?.title ?: "Listing",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    if (listing != null) {
                        IconButton(onClick = onFavouriteClick) {
                            Icon(
                                imageVector = if (success?.isFavourite == true) Icons.Filled.Favorite
                                else Icons.Outlined.FavoriteBorder,
                                contentDescription = if (success?.isFavourite == true) "Remove from favourites"
                                else "Add to favourites"
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = heroColor)
            )
        },
        bottomBar = {
            if (listing != null && (access != AccountAccess.Business || success.isClaimed)) {
                Surface(color = MaterialTheme.colorScheme.surface) {
                    Column(modifier = Modifier.navigationBarsPadding()) {
                        HorizontalDivider()
                        success?.claimError?.let { error ->
                            Text(
                                text = error,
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
                                text = if (access == AccountAccess.MissingProfile) "Your account profile is missing. Contact the project administrator if retrying doesn’t help."
                                    else "Could not check your account.",
                                modifier = Modifier.padding(start = Spacing.md, end = Spacing.md, top = Spacing.sm),
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        Button(
                            onClick = when {
                                success.isClaimed -> onActivity
                                canRetryAccess -> onRetryAccess
                                else -> onClaimClick
                            },
                            enabled = success.isClaimed || canRetryAccess ||
                                (canStartReservation && success.canReserve && !success.isClaiming),
                            modifier = Modifier.fillMaxWidth().padding(Spacing.md)
                        ) {
                            Text(
                                when {
                                    success.isClaimed && access == AccountAccess.Business -> "View existing pickup"
                                    success.isClaimed -> "View pickup in Activity"
                                    canRetryAccess -> "Retry account check"
                                    access == AccountAccess.Loading -> "Checking account…"
                                    success.isClaiming -> "Reserving…"
                                    !success.canReserve -> "Unavailable"
                                    else -> "Reserve free pickup"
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
                    title = "Listing not found",
                    message = "It may have been claimed or removed."
                )
            }

            is DetailUiState.Success -> {
                val listing = state.listing
                Column(
                    modifier = Modifier
                        .padding(innerPadding)
                        .verticalScroll(rememberScrollState())
                ) {
                // Hero
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(160.dp)
                        .background(heroColor)
                ) {
                    Image(
                        painter = painterResource(R.drawable.ic_food_hero),
                        contentDescription = "${listing.category.label} listing: ${listing.title}",
                        modifier = Modifier.align(Alignment.Center).size(96.dp),
                        colorFilter = ColorFilter.tint(listing.category.contentColor())
                    )
                    Surface(
                        modifier = Modifier.align(Alignment.BottomStart).padding(Spacing.md),
                        shape = MaterialTheme.shapes.small,
                        color = MaterialTheme.colorScheme.tertiaryContainer
                    ) {
                        Text(
                            text = listing.endsInText(),
                            modifier = Modifier.padding(
                                horizontal = Spacing.sm,
                                vertical = Spacing.xs
                            ),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onTertiaryContainer
                        )
                    }
                }

                Column(
                    modifier = Modifier.padding(Spacing.md),
                    verticalArrangement = Arrangement.spacedBy(Spacing.md)
                ) {
                    Surface(
                        shape = MaterialTheme.shapes.small,
                        color = MaterialTheme.colorScheme.secondaryContainer
                    ) {
                        Text(
                            text = listing.category.label,
                            modifier = Modifier.padding(
                                horizontal = Spacing.sm,
                                vertical = Spacing.xs
                            ),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }

                    Column {
                        Text(
                            text = listing.title,
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = listing.giverName,
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    InfoTile(
                        icon = Icons.Outlined.Schedule,
                        title = state.pickupWindowLabel,
                        subtitle = "Pickup window",
                        modifier = Modifier.fillMaxWidth()
                    )
                    val publicPickupAddress = listing.publicPickupAddress?.takeIf { it.isNotBlank() }
                    val distance = listing.proximityLabel.takeIf { listing.distanceKm != null }
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        InfoTile(
                            icon = Icons.Outlined.LocationOn,
                            title = publicPickupAddress ?: listOfNotNull(listing.area, distance).joinToString(" · "),
                            subtitle = if (publicPickupAddress == null) "Pickup area"
                                else listOfNotNull("Pickup address", distance).joinToString(" · "),
                            modifier = Modifier.fillMaxWidth()
                        )
                        if (publicPickupAddress != null) {
                            TextButton(onClick = { onOpenInMaps(publicPickupAddress) }) {
                                Text("Open in Maps")
                            }
                        }
                    }

                    if (state.pickupInstructions != null || state.pickupInstructionsError) {
                        Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                            Text("Pickup instructions", style = MaterialTheme.typography.titleMedium)
                            state.pickupInstructions?.let {
                                Text(
                                    it,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (state.pickupInstructionsError) {
                                Text("Could not load pickup instructions.", color = MaterialTheme.colorScheme.error)
                                TextButton(onClick = onRetryPickupInstructions) { Text("Try again") }
                            }
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                        Text(
                            text = "Description",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = listing.description,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    if (publicPickupAddress == null && (access != AccountAccess.Business || state.isClaimed)) OutlinedCard(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.padding(Spacing.md),
                            horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = if (state.isClaimed) {
                                    Icons.Outlined.CheckCircle
                                } else {
                                    Icons.Outlined.Lock
                                },
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = if (state.isClaimed) {
                                    if (access == AccountAccess.Business) "See the address and window in Existing pickups."
                                    else "See the exact address and pickup window in Activity."
                                } else {
                                    "Reserve this listing to see the exact pickup address."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
            }
        }
    }

    if (success?.isAuthDialogVisible == true && access == AccountAccess.Guest) {
        AuthChoiceDialog(
            onDismiss = onDismissAuthDialog,
            onRegisterUser = { onDismissAuthDialog(); onRegisterUser() },
            onRegisterGiver = { onDismissAuthDialog(); onRegisterGiver() },
            onLogin = { onDismissAuthDialog(); onLogin() }
        )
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
    onActivity: () -> Unit,
    viewModel: DetailViewModel = hiltViewModel()
) {
    TrackScreenView("listing_detail")
    val context = LocalContext.current
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        viewModel.onResume()
        val permission = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION)
        if (permission != PackageManager.PERMISSION_GRANTED) {
            feedViewModel.onLocationPermissionDenied()
        } else if (feedViewModel.location.value.deviceFix == null) {
            feedViewModel.onLocationPermissionGranted()
        }
    }
    val location by feedViewModel.location.collectAsStateWithLifecycle()
    val detailState by viewModel.uiState.collectAsStateWithLifecycle()
    val pickupInstructions by viewModel.pickupInstructions.collectAsStateWithLifecycle()
    val seekerId = userId.takeIf { access == AccountAccess.Regular && detailState is DetailUiState.Success }
    LaunchedEffect(seekerId) { viewModel.loadPickupInstructions(seekerId) }
    val seekerInstructions = pickupInstructions.takeIf { seekerId != null && it.userId == seekerId }
    val uiState = when (val state = detailState) {
        is DetailUiState.Success -> state.copy(
            listing = state.listing.copy(distanceKm = state.listing.distanceFrom(location.activeLocation)),
            pickupInstructions = seekerInstructions?.text,
            pickupInstructionsError = seekerInstructions?.loadFailed == true
        )
        else -> state
    }
    DetailScreen(
        uiState = uiState,
        onBack = onBack,
        onFavouriteClick = viewModel::onFavouriteClick,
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
                Toast.makeText(context, "No maps app is available on this device.", Toast.LENGTH_SHORT).show()
            }
        },
        onRegisterUser = onRegisterUser,
        onRegisterGiver = onRegisterGiver,
        onLogin = onLogin,
        onActivity = onActivity,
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
    message: String,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.padding(Spacing.md),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(message)
        Button(onClick = onRetry) { Text("Try again") }
    }
}

@Composable
private fun DetailPreviewContent(uiState: DetailUiState) {
    FoodRescueTheme {
        DetailScreen(
            uiState = uiState,
            onBack = {},
            onFavouriteClick = {},
            onClaimClick = {},
            onDismissAuthDialog = {},
            onRetry = {},
            onOpenInMaps = {},
            onRetryPickupInstructions = {}
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun DetailScreenPreview() {
    DetailPreviewContent(
        DetailUiState.Success(
            listing = SampleData.listings.first().copy(publicPickupAddress = "82 Abay Avenue, Almaty"),
            pickupInstructions = "Ask at the counter."
        )
    )
}

@Preview(showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun DetailScreenDarkPreview() {
    DetailPreviewContent(
        DetailUiState.Success(SampleData.listings.first(), isFavourite = true)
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
    DetailPreviewContent(DetailUiState.Error("Could not load listing"))
}

@Preview(showBackground = true)
@Composable
private fun DetailScreenNotFoundPreview() {
    DetailPreviewContent(DetailUiState.NotFound)
}
