package com.yertaypert.foodrescue.presentation.screens

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.tooling.preview.Preview
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.yertaypert.foodrescue.domain.model.Reservation
import com.yertaypert.foodrescue.domain.model.PickupAddress
import com.yertaypert.foodrescue.domain.model.ReservationStatus
import com.yertaypert.foodrescue.domain.model.pickupWindowLabel
import com.yertaypert.foodrescue.presentation.theme.FoodRescueTheme
import com.yertaypert.foodrescue.presentation.theme.Spacing
import com.yertaypert.foodrescue.presentation.util.TrackScreenView
import com.yertaypert.foodrescue.presentation.util.activityCountdownLabel

@Composable
fun ClaimsRoute(
    onBrowse: () -> Unit,
    onBack: (() -> Unit)? = null,
    targetId: String? = null,
    viewModel: ClaimsViewModel = hiltViewModel()
) {
    TrackScreenView("claims")
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    ActivityScreen(
        state, onBrowse, viewModel::retry, viewModel::loadAddress, viewModel::cancel, viewModel::loadPickupCode,
        title = if (onBack == null) "Activity" else "Existing pickups",
        onBack = onBack,
        targetId = targetId,
        showPickupCountdown = onBack == null
    )
}

@Composable
fun ActivityScreen(
    state: ActivityUiState,
    onBrowse: () -> Unit,
    onRetry: () -> Unit,
    onRetryAddress: (Reservation) -> Unit,
    onCancel: (Reservation) -> Unit,
    onLoadPickupCode: (Reservation, Boolean) -> Unit,
    title: String = "Activity",
    onBack: (() -> Unit)? = null,
    targetId: String? = null,
    showPickupCountdown: Boolean = true
) {
    var detailsId by rememberSaveable { mutableStateOf<String?>(null) }
    var confirmingCancellation by rememberSaveable { mutableStateOf(false) }
    val listState = rememberInboxTarget(targetId, state.loading || state.loadError) { id ->
        val upcoming = state.upcoming.indexOfFirst { it.id == id }
        val past = state.past.indexOfFirst { it.id == id }
        when {
            upcoming >= 0 -> upcoming + 1
            past >= 0 -> past + 1 + if (state.upcoming.isEmpty()) 0 else state.upcoming.size + 1
            else -> null
        }
    }
    PickupScaffold(title, onBack) { padding ->
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(Spacing.md),
            verticalArrangement = Arrangement.spacedBy(Spacing.md)
        ) {
            when {
                state.loading -> item { CircularProgressIndicator() }
                state.loadError -> item { PickupError("Could not load your pickups.", onRetry) }
                state.upcoming.isEmpty() && state.past.isEmpty() -> item {
                    Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                        Text("No pickups yet", style = MaterialTheme.typography.titleLarge)
                        Text("Reserve a free listing to see its pickup details here.")
                        Button(onClick = onBrowse) { Text("Browse food") }
                    }
                }
                else -> {
                    if (state.upcoming.isNotEmpty()) {
                        item { Text("Upcoming pickups", style = MaterialTheme.typography.titleLarge) }
                        items(state.upcoming, key = { it.id }) { reservation ->
                            PickupCard(reservation.title, reservation.giverName, reservation.status.label) {
                                Text(pickupWindowLabel(reservation.pickupStartMillis, reservation.pickupEndMillis))
                                if (showPickupCountdown) Text(reservation.activityCountdownLabel(state.now))
                                val address = state.addresses[reservation.id]
                                when {
                                    address != null -> Text(address.address)
                                    reservation.id in state.addressErrors ->
                                        PickupError("Could not load the address.") { onRetryAddress(reservation) }
                                    else -> Text("Loading pickup address…")
                                }
                                TextButton(onClick = {
                                    confirmingCancellation = false
                                    detailsId = reservation.id
                                }) { Text("Pickup details") }
                            }
                        }
                    }
                    if (state.past.isNotEmpty()) {
                        item { Text("Past pickups", style = MaterialTheme.typography.titleLarge) }
                        items(state.past, key = { it.id }) { reservation ->
                            PickupCard(reservation.title, reservation.giverName, reservation.status.label) {
                                Text(pickupWindowLabel(reservation.pickupStartMillis, reservation.pickupEndMillis))
                            }
                        }
                    }
                }
            }
        }
    }

    val selected = state.upcoming.firstOrNull { it.id == detailsId }
    if (selected != null) {
        val cancelling = state.cancellingId == selected.id
        if (!confirmingCancellation) {
            LaunchedEffect(selected.id) { onLoadPickupCode(selected, false) }
        }
        AlertDialog(
            onDismissRequest = { if (!cancelling) detailsId = null },
            title = { Text(if (confirmingCancellation) "Cancel pickup?" else selected.title) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    if (confirmingCancellation) {
                        Text("Your reservation for ${selected.title} will be released.")
                    } else {
                        Text(selected.giverName)
                        Text(pickupWindowLabel(selected.pickupStartMillis, selected.pickupEndMillis))
                        state.addresses[selected.id]?.let { PickupAddressDetails(it) }
                        when (val pickupCode = state.pickupCodes[selected.id]) {
                            is PickupCodeState.Ready -> {
                                Text("Pickup code")
                                Text(pickupCode.code, style = MaterialTheme.typography.headlineMedium)
                                Text("Show or tell this code to the giver when you collect the food.")
                            }
                            PickupCodeState.Error -> PickupError("Could not load your pickup code.") {
                                onLoadPickupCode(selected, true)
                            }
                            PickupCodeState.Loading, null -> Text("Loading pickup code…")
                        }
                    }
                    if (state.cancellationErrorId == selected.id) {
                        Text("Could not cancel. Try again.", color = MaterialTheme.colorScheme.error)
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = !cancelling,
                    onClick = {
                        if (confirmingCancellation) onCancel(selected) else confirmingCancellation = true
                    }
                ) { Text(if (cancelling) "Cancelling…" else "Cancel reservation") }
            },
            dismissButton = {
                TextButton(enabled = !cancelling, onClick = { detailsId = null }) {
                    Text(if (confirmingCancellation) "Keep reservation" else "Close")
                }
            }
        )
    }
}

@Composable
private fun PickupAddressDetails(address: PickupAddress) {
    Text(address.address)
    val pin = address.pin ?: return
    val context = LocalContext.current
    var showCoordinates by rememberSaveable(address.address) { mutableStateOf(false) }
    val coordinates = "${pin.latitude},${pin.longitude}"
    TextButton(onClick = {
        val uri = Uri.parse("geo:$coordinates?q=$coordinates")
        try {
            context.startActivity(Intent(Intent.ACTION_VIEW, uri))
        } catch (_: ActivityNotFoundException) {
            showCoordinates = true
        }
    }) { Text("Open pickup pin in Maps") }
    if (showCoordinates) Text(coordinates)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PickupScaffold(title: String, onBack: (() -> Unit)?, content: @Composable (PaddingValues) -> Unit) {
    Scaffold(topBar = {
        TopAppBar(
            title = { Text(title) },
            navigationIcon = {
                if (onBack != null) IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                }
            }
        )
    }, content = content)
}

@Composable
internal fun PickupCard(title: String, subtitle: String, status: String, content: @Composable () -> Unit) {
    ElevatedCard(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(Spacing.md), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            Text(status, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            Text(title, style = MaterialTheme.typography.titleLarge)
            Text(subtitle, color = MaterialTheme.colorScheme.onSurfaceVariant)
            content()
        }
    }
}

@Composable
internal fun PickupError(message: String, onRetry: () -> Unit) {
    Column {
        Text(message, color = MaterialTheme.colorScheme.error)
        TextButton(onClick = onRetry) { Text("Try again") }
    }
}

@Preview(showBackground = true)
@Composable
private fun ActivityPreview() {
    val now = System.currentTimeMillis()
    val reservation = Reservation("1", "1", "Mixed pastries", "Golden Crumb", now, now + 3600000,
        ReservationStatus.Reserved, now)
    FoodRescueTheme {
        ActivityScreen(
            ActivityUiState(
                loading = false,
                upcoming = listOf(reservation),
                addresses = mapOf("1" to PickupAddress("82 Abay Avenue")),
                now = now
            ),
            onBrowse = {}, onRetry = {}, onRetryAddress = {}, onCancel = {}, onLoadPickupCode = { _, _ -> }
        )
    }
}
