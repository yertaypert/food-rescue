package com.yertaypert.foodrescue.presentation.components

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.yertaypert.foodrescue.R

@Composable
internal fun DiscardChangesDialog(
    onDiscard: () -> Unit,
    onKeepEditing: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onKeepEditing,
        title = { Text(stringResource(R.string.discard_changes_title)) },
        text = { Text(stringResource(R.string.discard_changes_message)) },
        confirmButton = {
            DestructiveDialogButtons(
                confirmLabel = stringResource(R.string.discard_changes_confirm),
                onConfirm = onDiscard,
                onCancel = onKeepEditing,
                cancelLabel = stringResource(R.string.discard_changes_keep_editing)
            )
        }
    )
}
