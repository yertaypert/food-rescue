package com.yertaypert.foodrescue.presentation.components

import androidx.compose.foundation.gestures.snapping.SnapPosition
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import com.yertaypert.foodrescue.data.local.SampleData
import com.yertaypert.foodrescue.domain.model.Listing
import com.yertaypert.foodrescue.presentation.theme.FoodRescueTheme
import com.yertaypert.foodrescue.presentation.theme.Spacing

internal val endingSoonWidth = 208.dp

@Composable
internal fun EndingSoonCarousel(listings: List<Listing>, onListingClick: (String) -> Unit) {
    val state = rememberLazyListState()
    LazyRow(
        modifier = Modifier.testTag("ending_soon"),
        state = state,
        flingBehavior = rememberSnapFlingBehavior(state, snapPosition = SnapPosition.Start),
        horizontalArrangement = Arrangement.spacedBy(Spacing.sm)
    ) {
        items(listings, key = { it.id }) { listing ->
            FeedCard(listing, { onListingClick(listing.id) }, Modifier.width(endingSoonWidth), compact = true)
        }
    }
}

@PreviewLightDark
@Composable
private fun EndingSoonPreview() {
    FoodRescueTheme { EndingSoonCarousel(SampleData.listings.take(5)) {} }
}
