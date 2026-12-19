package com.yertaypert.foodrescue.presentation.components
import androidx.compose.ui.res.stringResource
import com.yertaypert.foodrescue.R

import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.yertaypert.foodrescue.presentation.theme.Spacing

@Composable
internal fun FeedSkeleton(searching: Boolean) {
    val pulse = rememberInfiniteTransition(label = "Loading listings")
    val loadingDescription = stringResource(R.string.feed_loading_listings)
    val alpha by pulse.animateFloat(
        initialValue = 0.5f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(850), RepeatMode.Reverse), label = "Pulse"
    )
    Column(
        Modifier.fillMaxWidth().semantics { contentDescription = loadingDescription }
            .graphicsLayer { this.alpha = alpha },
        verticalArrangement = Arrangement.spacedBy(Spacing.md)
    ) {
        if (!searching) {
            Placeholder(Modifier.fillMaxWidth(.4f).height(24.dp))
            LazyRow(userScrollEnabled = false, horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                items(5) { SkeletonCard(Modifier.width(endingSoonWidth), 1.5f) }
            }
        }
        Placeholder(Modifier.fillMaxWidth(.55f).height(24.dp))
        repeat(2) { SkeletonCard(Modifier.fillMaxWidth(), 16f / 9f) }
    }
}

@Composable
private fun SkeletonCard(modifier: Modifier, ratio: Float) {
    Column(modifier.padding(Spacing.sm), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        Placeholder(Modifier.fillMaxWidth().aspectRatio(ratio))
        Placeholder(Modifier.fillMaxWidth(.8f).height(20.dp))
        Placeholder(Modifier.fillMaxWidth(.6f).height(16.dp))
        Placeholder(Modifier.fillMaxWidth(.4f).height(16.dp))
    }
}

@Composable
private fun Placeholder(modifier: Modifier) {
    Spacer(modifier.background(MaterialTheme.colorScheme.surfaceContainerHighest, MaterialTheme.shapes.medium))
}
