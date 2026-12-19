package com.yertaypert.foodrescue.presentation.screens
import androidx.compose.ui.res.stringResource
import com.yertaypert.foodrescue.R
import com.yertaypert.foodrescue.presentation.util.displayLabel

import android.graphics.Bitmap
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import com.yertaypert.foodrescue.domain.model.*
import com.yertaypert.foodrescue.presentation.components.LocalPhotoLoader
import com.yertaypert.foodrescue.presentation.theme.*
import com.yertaypert.foodrescue.presentation.theme.Dimensions
import com.yertaypert.foodrescue.presentation.theme.FadeMillis

@Composable
internal fun ReservationCard(
    reservation: Reservation,
    countdown: String?,
    address: PickupAddress?,
    addressError: Boolean,
    onRetryAddress: () -> Unit,
    onDetails: () -> Unit,
    modifier: Modifier = Modifier
) {
    val active = reservation.status == ReservationStatus.Reserved
    val colors = MaterialTheme.colorScheme
    val type = MaterialTheme.typography
    OutlinedCard(modifier = modifier, shape = MaterialTheme.shapes.large) {
        Column(
            Modifier.fillMaxWidth()
                .then(if (active) Modifier.clickable(onClickLabel = stringResource(R.string.common_pickup_details), onClick = onDetails) else Modifier)
                .padding(Spacing.md),
            verticalArrangement = Arrangement.spacedBy(Spacing.sm)
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.md),
                verticalAlignment = Alignment.CenterVertically) {
                ReservationThumbnail(reservation.listingId)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                    ReservationBadge(reservation.status)
                    Text(reservation.title, style = type.titleMedium, fontWeight = FontWeight.SemiBold,
                        maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text(reservation.giverName, style = type.bodyMedium, color = colors.onSurfaceVariant)
                }
            }
            PickupInfo(Icons.Outlined.CalendarToday) {
                Text(pickupWindowLabel(reservation.pickupStartMillis, reservation.pickupEndMillis))
                if (countdown != null) Text(countdown, style = type.labelLarge)
            }
            if (active) {
                AddressRow(address, addressError, onRetryAddress)
                HorizontalDivider()
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.common_pickup_details), Modifier.weight(1f), style = type.labelLarge)
                    Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, null, tint = colors.primary)
                }
            }
        }
    }
}

@Composable
private fun ReservationThumbnail(listingId: String) {
    val loader = LocalPhotoLoader.current
    var photo by remember(listingId, loader) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(listingId, loader) { photo = loader?.load(listingId) }
    Surface(Modifier.size(Dimensions.thumbnail), shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerHigh) {
        val image = photo
        if (image == null) {
            Icon(Icons.Outlined.Restaurant, null, Modifier.padding(Spacing.lg).testTag("food_placeholder"),
                tint = MaterialTheme.colorScheme.onSurfaceVariant)
        } else {
            Image(image.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        }
    }
}

@Composable
internal fun ReservationBadge(status: ReservationStatus) {
    val colors = MaterialTheme.colorScheme
    val accent = when (status) {
        ReservationStatus.Reserved -> colors.primary
        ReservationStatus.PickedUp -> MaterialTheme.colorScheme.tertiary
        ReservationStatus.Cancelled -> colors.error
        ReservationStatus.Expired -> colors.outline
    }
    StatusBadge(status.displayLabel(), accent)
}

@Composable
internal fun StatusBadge(label: String, accent: Color) {
    val colors = MaterialTheme.colorScheme
    val tint = animateColorAsState(accent, tween(FadeMillis), label = "Status").value
    Surface(shape = CircleShape, color = tint.copy(alpha = .18f), contentColor = colors.onSurface) {
        Row(Modifier.padding(horizontal = Spacing.sm, vertical = Spacing.xs),
            horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
            verticalAlignment = Alignment.CenterVertically) {
            Surface(Modifier.size(8.dp), shape = CircleShape, color = tint) {}
            Text(label, style = MaterialTheme.typography.labelMedium)
        }
    }
}

@Composable
internal fun PickupInfo(icon: ImageVector, content: @Composable ColumnScope.() -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        Icon(icon, null, Modifier.size(20.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        ProvideTextStyle(MaterialTheme.typography.bodyMedium) {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs), content = content)
        }
    }
}

@Composable
internal fun AddressRow(address: PickupAddress?, error: Boolean, retry: () -> Unit) {
    PickupInfo(Icons.Outlined.LocationOn) {
        when {
            address != null -> Text(address.address)
            error -> PickupError(stringResource(R.string.reservation_load_address_error), retry)
            else -> Text(stringResource(R.string.common_loading_pickup_address))
        }
    }
}

@PreviewLightDark
@Composable
private fun HistoryPreview() {
    val now = System.currentTimeMillis()
    val past = ReservationStatus.entries.filter { it != ReservationStatus.Reserved }.map {
        Reservation(it.name, "1", "Mixed pastries", "Golden Crumb", now - 3600000, now, it, now)
    }
    FoodRescueTheme {
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            past.forEach { ReservationCard(it, null, null, false, {}, {}) }
        }
    }
}
