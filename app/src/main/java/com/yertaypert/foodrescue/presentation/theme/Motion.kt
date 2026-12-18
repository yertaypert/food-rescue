package com.yertaypert.foodrescue.presentation.theme

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer

internal const val FadeMillis = 160
internal const val MoveMillis = 220

// Keep the current list mounted so scroll state, focus and inbox effects survive a tab change.
@Composable
internal fun Modifier.fadeOnChange(key: Any): Modifier {
    val opacity = remember { Animatable(1f) }
    var previous by remember { mutableStateOf(key) }
    LaunchedEffect(key) {
        if (previous != key) {
            previous = key
            opacity.snapTo(0.45f)
            opacity.animateTo(1f, tween(FadeMillis))
        }
    }
    return graphicsLayer { alpha = opacity.value }
}
