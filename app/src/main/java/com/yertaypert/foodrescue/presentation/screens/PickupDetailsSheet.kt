package com.yertaypert.foodrescue.presentation.screens

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.sp
import com.yertaypert.foodrescue.domain.model.*
import com.yertaypert.foodrescue.presentation.theme.FoodRescueTheme
import com.yertaypert.foodrescue.presentation.theme.Spacing
import com.yertaypert.foodrescue.presentation.util.activityCountdownLabel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PickupDetailsSheet(
    reservation: Reservation,
    state: ActivityUiState,
    showCountdown: Boolean,
    onRetryAddress: () -> Unit,
    onRetryCode: () -> Unit,
    onCancel: () -> Unit,
    onDismiss: () -> Unit
) {
    val id = reservation.id
    val cancelling = state.cancellingId == id
    var confirming by rememberSaveable { mutableStateOf(false) }
    val address = state.addresses[id]
    val context = LocalContext.current
    var mapsUnavailable by rememberSaveable { mutableStateOf(false) }
    val type = MaterialTheme.typography
    val colors = MaterialTheme.colorScheme
    val busy by rememberUpdatedState(cancelling)
    ModalBottomSheet(
        onDismissRequest = { if (!cancelling) onDismiss() },
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true,
            confirmValueChange = { it != SheetValue.Hidden || !busy }),
        containerColor = colors.surface
    ) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
                .padding(horizontal = Spacing.md).padding(bottom = Spacing.md),
            verticalArrangement = Arrangement.spacedBy(Spacing.md)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Pickup details", Modifier.weight(1f).semantics { heading() },
                    style = type.headlineMedium, fontWeight = FontWeight.Bold)
                FilledTonalIconButton(onClick = onDismiss, enabled = !cancelling) {
                    Icon(Icons.Outlined.Close, "Close pickup details")
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                ReservationBadge(reservation.status)
                Text(reservation.title, style = type.titleLarge, fontWeight = FontWeight.SemiBold)
                Text(reservation.giverName, color = colors.onSurfaceVariant)
            }
            PickupCodePanel(state.pickupCodes[id], onRetryCode)
            PickupInfo(Icons.Outlined.Schedule) {
                Text("Pickup time", style = type.labelLarge)
                Text(pickupWindowLabel(reservation.pickupStartMillis, reservation.pickupEndMillis))
                if (showCountdown) Text(reservation.activityCountdownLabel(state.now), style = type.labelLarge)
            }
            AddressRow(address, id in state.addressErrors, onRetryAddress)
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Button(
                    modifier = Modifier.fillMaxWidth(),
                    enabled = address != null && !cancelling,
                    onClick = {
                        if (address != null) {
                            mapsUnavailable = try {
                                context.startActivity(Intent(Intent.ACTION_VIEW, pickupMapUri(address)))
                                false
                            } catch (_: ActivityNotFoundException) {
                                true
                            }
                        }
                    }
                ) {
                    Icon(Icons.Outlined.Map, null)
                    Spacer(Modifier.width(Spacing.sm))
                    Text("Open in Maps")
                }
                if (mapsUnavailable) Text("No maps app is available. Use the pickup address above.")
                TextButton(onClick = { confirming = true }, enabled = state.cancellingId == null) {
                    Text("Cancel reservation", color = colors.error)
                }
            }
        }
    }
    if (confirming) {
        AlertDialog(
            onDismissRequest = { if (!cancelling) confirming = false },
            title = { Text("Cancel pickup?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    Text("Your reservation for ${reservation.title} will be released.")
                    if (state.cancellationErrorId == id) {
                        Text("Could not cancel. Try again.", color = colors.error)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = onCancel, enabled = !cancelling) {
                    Text(if (cancelling) "Cancelling…" else "Yes, cancel pickup", color = colors.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirming = false }, enabled = !cancelling) {
                    Text("Keep reservation")
                }
            }
        )
    }
}

internal fun pickupMapUri(address: PickupAddress): Uri {
    val pin = address.pin ?: return Uri.parse("geo:0,0?q=${Uri.encode(address.address)}")
    val coordinates = "${pin.latitude},${pin.longitude}"
    return Uri.parse("geo:$coordinates?q=$coordinates")
}

@Composable
private fun PickupCodePanel(state: PickupCodeState?, retry: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Surface(shape = MaterialTheme.shapes.large, color = colors.surfaceContainerHigh) {
        Column(Modifier.fillMaxWidth().padding(Spacing.md),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            Text("Pickup code", style = MaterialTheme.typography.labelLarge)
            when (state) {
                is PickupCodeState.Ready -> {
                    BasicText(
                        text = state.code.chunked(3).joinToString(" "),
                        modifier = Modifier.clearAndSetSemantics {
                            contentDescription = state.code.toList().joinToString(" ")
                        },
                        style = MaterialTheme.typography.displayMedium.copy(
                            fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold,
                            color = colors.onSurface, lineHeight = androidx.compose.ui.unit.TextUnit.Unspecified
                        ),
                        autoSize = TextAutoSize.StepBased(minFontSize = 16.sp,
                            maxFontSize = MaterialTheme.typography.displayMedium.fontSize),
                        maxLines = 1
                    )
                    Text("Show or tell this code to the giver when you collect the food.",
                        textAlign = TextAlign.Center, style = MaterialTheme.typography.bodyMedium)
                }
                PickupCodeState.Error -> PickupError("Could not load your pickup code.", retry)
                else -> Text("Loading pickup code…")
            }
        }
    }
}

@PreviewLightDark
@Composable
private fun PickupDetailsPreview() {
    val now = System.currentTimeMillis()
    val pickup = Reservation("1", "1", "Mixed pastries", "Golden Crumb", now, now + 3600000,
        ReservationStatus.Reserved, now)
    FoodRescueTheme {
        PickupDetailsSheet(pickup, ActivityUiState(loading = false, upcoming = listOf(pickup),
            addresses = mapOf("1" to PickupAddress("82 Abay Avenue")),
            pickupCodes = mapOf("1" to PickupCodeState.Ready("042817"))), true, {}, {}, {}, {})
    }
}
