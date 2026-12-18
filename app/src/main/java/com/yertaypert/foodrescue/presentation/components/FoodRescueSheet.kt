package com.yertaypert.foodrescue.presentation.components

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import com.yertaypert.foodrescue.presentation.theme.Spacing

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun FoodRescueBottomSheet(
    onDismiss: () -> Unit,
    dismissible: Boolean = true,
    content: @Composable ColumnScope.() -> Unit
) {
    val canClose by rememberUpdatedState(dismissible)
    ModalBottomSheet(
        onDismissRequest = { if (canClose) onDismiss() },
        sheetState = rememberModalBottomSheetState(
            skipPartiallyExpanded = true,
            confirmValueChange = { it != SheetValue.Hidden || canClose }
        ),
        containerColor = MaterialTheme.colorScheme.surface,
        content = content
    )
}

@Composable
internal fun SheetHeader(
    title: String,
    closeLabel: String,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    enabled: Boolean = true
) {
    val colors = MaterialTheme.colorScheme
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            Text(title, Modifier.semantics { heading() }, style = MaterialTheme.typography.headlineMedium)
            if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodyMedium,
                color = colors.onSurfaceVariant)
        }
        FilledTonalIconButton(onClick = onDismiss, enabled = enabled,
            colors = IconButtonDefaults.filledTonalIconButtonColors(
                containerColor = colors.surfaceContainerHigh, contentColor = colors.onSurface
            )) { Icon(Icons.Outlined.Close, closeLabel) }
    }
}
