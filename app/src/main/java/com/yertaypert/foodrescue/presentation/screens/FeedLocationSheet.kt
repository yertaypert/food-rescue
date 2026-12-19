package com.yertaypert.foodrescue.presentation.screens
import androidx.compose.ui.res.stringResource
import com.yertaypert.foodrescue.R
import com.yertaypert.foodrescue.presentation.util.displayTitle
import com.yertaypert.foodrescue.presentation.util.savedAddressIcon

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import com.yertaypert.foodrescue.domain.location.FeedLocationMode
import com.yertaypert.foodrescue.domain.location.SavedAddress
import com.yertaypert.foodrescue.presentation.components.FoodRescueBottomSheet
import com.yertaypert.foodrescue.presentation.components.PrimaryButton
import com.yertaypert.foodrescue.presentation.components.RemoveAddressDialog
import com.yertaypert.foodrescue.presentation.components.SheetHeader
import com.yertaypert.foodrescue.presentation.theme.Spacing

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun FeedLocationSheet(
    location: FeedLocationUiState,
    onDismiss: () -> Unit,
    onUseCurrent: () -> Unit,
    onUseSaved: (String) -> Unit,
    onAllAlmaty: () -> Unit,
    onEditAddress: (String) -> Unit,
    onRemove: (String) -> Unit
) {
    FoodRescueBottomSheet(onDismiss) {
        Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
            SheetHeader(stringResource(R.string.feed_location_sheet_title), stringResource(R.string.feed_location_sheet_close), onDismiss,
                Modifier.padding(horizontal = Spacing.md).padding(bottom = Spacing.md))
            LocationChoice(
                title = stringResource(R.string.feed_use_current_location),
                subtitle = stringResource(R.string.feed_use_current_location_subtitle),
                icon = Icons.Outlined.MyLocation,
                selected = location.activeMode == FeedLocationMode.Current,
                onClick = onUseCurrent
            )
            location.preference.addresses.forEach { address ->
                key(address.id) {
                    HorizontalDivider(Modifier.padding(start = Spacing.md))
                    LocationChoice(
                        title = address.displayTitle(),
                        subtitle = if (address.label.isBlank()) stringResource(R.string.feed_almaty) else address.location.displayName,
                        icon = savedAddressIcon(address.label),
                        selected = location.activeMode == FeedLocationMode.SavedAddress &&
                            location.preference.selectedId == address.id,
                        onClick = { onUseSaved(address.id) }
                    ) {
                        AddressActions(address, onEdit = { onEditAddress(address.id) },
                            onRemove = { onRemove(address.id) })
                    }
                }
            }
            HorizontalDivider(Modifier.padding(start = Spacing.md))
            LocationChoice(
                title = stringResource(R.string.feed_all_almaty),
                subtitle = stringResource(R.string.feed_all_almaty_subtitle),
                icon = Icons.Outlined.Map,
                selected = location.activeMode == FeedLocationMode.AllAlmaty,
                onClick = onAllAlmaty
            )
        }
        HorizontalDivider()
        PrimaryButton(
            onClick = { onEditAddress("") },
            modifier = Modifier.fillMaxWidth().padding(Spacing.md)
        ) {
            Icon(Icons.Outlined.Add, contentDescription = null)
            Spacer(Modifier.width(Spacing.sm))
            Text(stringResource(R.string.feed_add_new_address), style = MaterialTheme.typography.titleMedium)
        }
    }
}

@Composable
private fun LocationChoice(
    title: String,
    subtitle: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    actions: @Composable () -> Unit = {}
) {
    val colors = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth().padding(end = Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
        Row(
            Modifier.weight(1f).selectable(selected = selected, onClick = onClick)
                .padding(start = Spacing.md, end = Spacing.sm, top = Spacing.md, bottom = Spacing.md),
            horizontalArrangement = Arrangement.spacedBy(Spacing.md),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                icon, contentDescription = null,
                modifier = Modifier.background(
                    if (selected) colors.primary else colors.surfaceContainerHigh, CircleShape
                ).padding(Spacing.sm),
                tint = if (selected) colors.onPrimary else colors.onSurface
            )
            Column(Modifier.weight(1f)) {
                Text(
                    title, style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = if (selected) colors.primary else colors.onSurface,
                    maxLines = 2, overflow = TextOverflow.Ellipsis
                )
                Text(
                    subtitle, style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis
                )
            }
            if (selected) Icon(Icons.Outlined.Check, contentDescription = null, tint = colors.primary)
        }
        actions()
    }
}

@Composable
private fun AddressActions(address: SavedAddress, onEdit: () -> Unit, onRemove: () -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    var confirmRemoval by rememberSaveable { mutableStateOf(false) }
    Box {
        IconButton(onClick = { expanded = true }) {
            Icon(Icons.Outlined.MoreVert, contentDescription = stringResource(R.string.common_manage_address, address.displayTitle()))
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.common_edit)) },
                leadingIcon = { Icon(Icons.Outlined.Edit, contentDescription = null) },
                onClick = { expanded = false; onEdit() }
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.common_remove)) },
                leadingIcon = { Icon(Icons.Outlined.DeleteOutline, contentDescription = null) },
                onClick = { expanded = false; confirmRemoval = true }
            )
        }
    }
    if (confirmRemoval) {
        RemoveAddressDialog(address, onDismiss = { confirmRemoval = false }, onRemove = onRemove)
    }
}
