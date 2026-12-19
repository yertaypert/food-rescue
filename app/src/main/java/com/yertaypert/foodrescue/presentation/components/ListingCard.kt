package com.yertaypert.foodrescue.presentation.components
import androidx.compose.ui.res.stringResource
import com.yertaypert.foodrescue.R

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import com.yertaypert.foodrescue.data.local.SampleData
import com.yertaypert.foodrescue.domain.model.Listing
import com.yertaypert.foodrescue.presentation.theme.FoodRescueTheme
import com.yertaypert.foodrescue.presentation.theme.Spacing
import com.yertaypert.foodrescue.presentation.util.pickupDurationLabel

@Composable
fun ListingCard(listing: Listing, onClick: () -> Unit, modifier: Modifier = Modifier) {
    FeedCard(listing, onClick, modifier.fillMaxWidth(), compact = false)
}

@Composable
internal fun FeedCard(listing: Listing, onClick: () -> Unit, modifier: Modifier, compact: Boolean) {
    val type = MaterialTheme.typography
    val colors = MaterialTheme.colorScheme
    val inset = if (compact) Spacing.sm else Spacing.md
    OutlinedCard(onClick = onClick, modifier = modifier, shape = MaterialTheme.shapes.large) {
        Box(Modifier.padding(Spacing.sm).clip(MaterialTheme.shapes.medium)) {
            ListingPhoto(listing, ratio = if (compact) 1.5f else 16f / 9f, feedCard = true)
        }
        Column(
            Modifier.fillMaxWidth().padding(start = inset, end = inset, bottom = inset),
            verticalArrangement = Arrangement.spacedBy(Spacing.xs)
        ) {
            Text(listing.title, style = if (compact) type.titleMedium else type.titleLarge,
                fontWeight = FontWeight.SemiBold, color = colors.onSurface,
                maxLines = if (compact) 1 else 2, overflow = TextOverflow.Ellipsis)
            Text(listing.giverName, style = if (compact) type.bodySmall else type.bodyMedium,
                color = colors.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Row(verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                Icon(Icons.Outlined.LocationOn, null, Modifier.size(16.dp), tint = colors.primary)
                val proximity = listing.distanceKm?.let {
                    stringResource(R.string.detail_approx_distance_value,
                        stringResource(R.string.detail_distance_format, it))
                } ?: listing.area
                Text(proximity, style = type.labelMedium, color = colors.onSurface,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
internal fun FeedCountdown(minutes: Int, modifier: Modifier) {
    val urgent = minutes < 10
    val colors = MaterialTheme.colorScheme
    Surface(modifier, shape = CircleShape,
        color = if (urgent) colors.error else colors.inverseSurface,
        contentColor = if (urgent) colors.onError else colors.inverseOnSurface) {
        Row(Modifier.padding(horizontal = Spacing.sm, vertical = Spacing.xs),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            Icon(Icons.Outlined.Schedule, null, Modifier.size(16.dp))
            Text(stringResource(R.string.feed_ends_in, pickupDurationLabel(minutes)),
                style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
        }
    }
}

@PreviewLightDark
@Composable
private fun ListingCardPreview() {
    FoodRescueTheme { ListingCard(SampleData.listings[4], onClick = {}) }
}
