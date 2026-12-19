package com.yertaypert.foodrescue.presentation.components

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.yertaypert.foodrescue.presentation.util.UiText
import com.yertaypert.foodrescue.presentation.util.asString

@Composable
fun FormErrorText(message: UiText?, modifier: Modifier = Modifier) {
    if (message == null) return
    Text(
        text = message.asString(),
        modifier = modifier,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.error
    )
}
