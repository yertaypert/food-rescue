package com.yertaypert.foodrescue.presentation.components
import androidx.compose.ui.res.stringResource
import com.yertaypert.foodrescue.R
import com.yertaypert.foodrescue.presentation.util.displayTitle
import com.yertaypert.foodrescue.presentation.util.savedAddressIcon

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import com.yertaypert.foodrescue.domain.location.SavedAddress
import com.yertaypert.foodrescue.presentation.theme.Spacing

@Composable
internal fun SavedAddressRow(
    address: SavedAddress,
    selected: Boolean,
    onSelect: () -> Unit,
    onEdit: () -> Unit,
    onRemove: () -> Unit,
    enabled: Boolean = true
) {
    var menu by remember { mutableStateOf(false) }
    var confirmRemoval by rememberSaveable { mutableStateOf(false) }
    val colors = MaterialTheme.colorScheme
    OutlinedCard(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.outlinedCardColors(
            containerColor = if (selected) colors.surfaceContainerHighest else colors.surface
        )
    ) {
        Row(
            Modifier.fillMaxWidth()
                .selectable(selected = selected, enabled = enabled, onClick = onSelect)
                .padding(start = Spacing.md, top = Spacing.md, bottom = Spacing.md, end = Spacing.xs),
            horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                Modifier.size(Spacing.lg + Spacing.md)
                    .background(if (selected) colors.primary else colors.surfaceContainerHigh, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    if (selected) Icons.Outlined.Check else savedAddressIcon(address.label),
                    contentDescription = null,
                    tint = if (selected) colors.onPrimary else colors.onSurface
                )
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                Text(address.displayTitle(), style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                if (address.label.isNotBlank()) {
                    Text(address.location.displayName, style = MaterialTheme.typography.bodyMedium,
                        color = colors.onSurfaceVariant, maxLines = 3, overflow = TextOverflow.Ellipsis)
                }
                if (selected) Text(stringResource(R.string.common_selected), style = MaterialTheme.typography.labelMedium,
                    color = colors.primary)
            }
            Box {
                IconButton(onClick = { menu = true }, enabled = enabled) {
                    Icon(Icons.Outlined.MoreVert, contentDescription = stringResource(R.string.common_manage_address, address.displayTitle()))
                }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.common_edit)) },
                        leadingIcon = { Icon(Icons.Outlined.Edit, contentDescription = null) },
                        onClick = { menu = false; onEdit() }
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.common_remove)) },
                        leadingIcon = { Icon(Icons.Outlined.DeleteOutline, contentDescription = null) },
                        onClick = { menu = false; confirmRemoval = true }
                    )
                }
            }
        }
    }
    if (confirmRemoval) {
        RemoveAddressDialog(
            address = address,
            onDismiss = { confirmRemoval = false },
            onRemove = onRemove,
            enabled = enabled
        )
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
        title = { Text(stringResource(R.string.address_remove_title)) },
        text = { Text(address.displayTitle()) },
        confirmButton = {
            TextButton(onClick = { onDismiss(); onRemove() }, enabled = enabled) { Text(stringResource(R.string.common_remove)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_cancel)) } }
    )
}
