package com.yertaypert.foodrescue.presentation.screens

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import com.yertaypert.foodrescue.domain.model.Listing
import com.yertaypert.foodrescue.domain.model.ListingStatus
import com.yertaypert.foodrescue.presentation.components.ListingPhoto
import com.yertaypert.foodrescue.presentation.theme.Dimensions
import com.yertaypert.foodrescue.presentation.theme.Spacing

@Composable
internal fun BusinessListingCard(
    listing: Listing,
    now: Long,
    address: ListingPickupAddressState?,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
    actions: @Composable () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    OutlinedCard(modifier = modifier, shape = MaterialTheme.shapes.large) {
        Column(Modifier.fillMaxWidth().padding(Spacing.md),
            verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.md),
                verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(Dimensions.thumbnail).clip(MaterialTheme.shapes.medium)) {
                    ListingPhoto(listing, ratio = 1f, showCountdown = false)
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                    when {
                        listing.status == ListingStatus.PickedUp -> StatusBadge("Picked up", MaterialTheme.colorScheme.tertiary)
                        listing.status == ListingStatus.Withdrawn -> StatusBadge("Withdrawn", colors.error)
                        now >= listing.pickupEndMillis -> StatusBadge("Expired", colors.outline)
                        listing.status == ListingStatus.Reserved -> StatusBadge("Reserved", colors.primary)
                        else -> StatusBadge("Available", colors.secondary)
                    }
                    Text(listing.title, style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
            }
            PickupInfo(Icons.Outlined.CalendarToday) { Text(listing.pickupWindow) }
            PickupInfo(Icons.Outlined.LocationOn) {
                when (address) {
                    is ListingPickupAddressState.Ready -> Text(address.address)
                    ListingPickupAddressState.Unavailable -> PickupError("Could not load the pickup address.", onRetry)
                    ListingPickupAddressState.Loading, null -> Text("Loading pickup address…")
                }
            }
            actions()
        }
    }
}
