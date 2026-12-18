package com.yertaypert.foodrescue.presentation.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.yertaypert.foodrescue.domain.location.SavedAddress

@Composable
internal fun SavedAddressRow(
    address: SavedAddress,
    onEdit: () -> Unit,
    onRemove: () -> Unit,
    onSelect: (() -> Unit)? = null,
    selected: Boolean = false,
    enabled: Boolean = true
) {
    var confirmRemoval by rememberSaveable { mutableStateOf(false) }
    Column {
        if (onSelect != null) {
            TextButton(onClick = onSelect, enabled = enabled) {
                Text(if (selected) "${address.title} · Selected" else address.title)
            }
        } else Text(address.title, style = MaterialTheme.typography.titleSmall)
        if (address.label.isNotBlank()) Text(address.location.displayName)
        Row {
            TextButton(onClick = onEdit, enabled = enabled) { Text("Edit") }
            TextButton(onClick = { confirmRemoval = true }, enabled = enabled) { Text("Remove") }
        }
    }
    if (confirmRemoval) {
        RemoveAddressDialog(address, onDismiss = { confirmRemoval = false }, onRemove = onRemove, enabled = enabled)
    }
}

@Composable
internal fun RemoveAddressDialog(
    address: SavedAddress,
    onDismiss: () -> Unit,
    onRemove: () -> Unit,
    enabled: Boolean = true
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Remove this saved address?") },
        text = { Text(address.title) },
        confirmButton = {
            TextButton(onClick = { onDismiss(); onRemove() }, enabled = enabled) { Text("Remove") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
