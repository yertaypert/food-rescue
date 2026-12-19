package com.yertaypert.foodrescue.presentation.components
import androidx.compose.ui.res.stringResource
import com.yertaypert.foodrescue.R

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.yertaypert.foodrescue.presentation.theme.Spacing

@Composable
internal fun DestructiveDialogButtons(
    confirmLabel: String,
    onConfirm: () -> Unit,
    onCancel: () -> Unit,
    confirmEnabled: Boolean = true,
    cancelLabel: String? = null,
    cancelEnabled: Boolean = true
) {
    val colors = MaterialTheme.colorScheme
    val resolvedCancelLabel = cancelLabel ?: stringResource(R.string.common_cancel)
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        FilledTonalButton(
            onClick = onConfirm,
            enabled = confirmEnabled,
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.large,
            contentPadding = PaddingValues(Spacing.md),
            colors = ButtonDefaults.filledTonalButtonColors(
                containerColor = colors.errorContainer,
                contentColor = colors.onErrorContainer
            )
        ) { Text(confirmLabel, style = MaterialTheme.typography.titleMedium) }
        OutlinedButton(
            onClick = onCancel,
            enabled = cancelEnabled,
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.large,
            contentPadding = PaddingValues(Spacing.md)
        ) { Text(resolvedCancelLabel, style = MaterialTheme.typography.titleMedium) }
    }
}
