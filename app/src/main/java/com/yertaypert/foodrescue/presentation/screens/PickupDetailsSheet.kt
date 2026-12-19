package com.yertaypert.foodrescue.presentation.screens
import androidx.compose.ui.res.stringResource
import com.yertaypert.foodrescue.R

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.EventBusy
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.sp
import com.yertaypert.foodrescue.domain.model.*
import com.yertaypert.foodrescue.presentation.components.DestructiveDialogButtons
import com.yertaypert.foodrescue.presentation.components.FoodRescueBottomSheet
import com.yertaypert.foodrescue.presentation.components.PrimaryButton
import com.yertaypert.foodrescue.presentation.components.SheetHeader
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
    FoodRescueBottomSheet(onDismiss, dismissible = !cancelling) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
                .padding(horizontal = Spacing.md).padding(bottom = Spacing.md),
            verticalArrangement = Arrangement.spacedBy(Spacing.md)
        ) {
            SheetHeader(stringResource(R.string.pickup_details_title), stringResource(R.string.pickup_details_close), onDismiss, enabled = !cancelling)
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                ReservationBadge(reservation.status)
                Text(reservation.title, style = type.titleLarge, fontWeight = FontWeight.SemiBold)
                Text(reservation.giverName, color = colors.onSurfaceVariant)
            }
            PickupCodePanel(state.pickupCodes[id], onRetryCode)
            PickupInfo(Icons.Outlined.Schedule) {
                Text(stringResource(R.string.common_pickup_time), style = type.labelLarge)
                Text(pickupWindowLabel(reservation.pickupStartMillis, reservation.pickupEndMillis))
                if (showCountdown) Text(reservation.activityCountdownLabel(state.now), style = type.labelLarge)
            }
            AddressRow(address, id in state.addressErrors, onRetryAddress)
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                PrimaryButton(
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
                    Text(stringResource(R.string.common_open_in_maps))
                }
                if (mapsUnavailable) Text(stringResource(R.string.common_maps_unavailable))
                TextButton(onClick = { confirming = true }, enabled = state.cancellingId == null) {
                    Text(stringResource(R.string.pickup_cancel_reservation), color = colors.error)
                }
            }
        }
    }
    if (confirming) {
        AlertDialog(
            onDismissRequest = { if (!cancelling) confirming = false },
            icon = {
                Box(Modifier.size(Spacing.lg * 2).background(colors.errorContainer, CircleShape),
                    contentAlignment = Alignment.Center) {
                    Icon(Icons.Outlined.EventBusy, contentDescription = null,
                        tint = colors.onErrorContainer)
                }
            },
            title = { Text(stringResource(R.string.pickup_cancel_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    Text(stringResource(R.string.pickup_cancel_body, reservation.title))
                    if (state.cancellationErrorId == id) {
                        Text(stringResource(R.string.pickup_cancel_error), color = colors.error)
                    }
                }
            },
            confirmButton = {
                DestructiveDialogButtons(
                    confirmLabel = stringResource(
                        if (cancelling) R.string.pickup_cancelling else R.string.pickup_cancel_confirm
                    ),
                    confirmEnabled = !cancelling,
                    cancelLabel = stringResource(R.string.pickup_keep_reservation),
                    cancelEnabled = !cancelling,
                    onConfirm = onCancel,
                    onCancel = { confirming = false }
                )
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
            Text(stringResource(R.string.pickup_code), style = MaterialTheme.typography.labelLarge)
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
                    Text(stringResource(R.string.pickup_code_hint),
                        textAlign = TextAlign.Center, style = MaterialTheme.typography.bodyMedium)
                }
                PickupCodeState.Error -> PickupError(stringResource(R.string.pickup_code_load_error), retry)
                else -> Text(stringResource(R.string.pickup_code_loading))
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
