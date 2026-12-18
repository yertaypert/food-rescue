package com.yertaypert.foodrescue.presentation.screens

import android.content.res.Configuration
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.yertaypert.foodrescue.domain.location.FeedLocationMode
import com.yertaypert.foodrescue.domain.location.FeedLocationPreference
import com.yertaypert.foodrescue.domain.model.AccountType
import com.yertaypert.foodrescue.domain.model.UserProfile
import com.yertaypert.foodrescue.presentation.components.AddressPicker
import com.yertaypert.foodrescue.presentation.components.SavedAddressRow
import com.yertaypert.foodrescue.presentation.theme.FoodRescueTheme
import com.yertaypert.foodrescue.presentation.theme.Spacing
import com.yertaypert.foodrescue.presentation.util.TrackScreenView

@Composable
fun ProfileRoute(
    uid: String,
    business: Boolean,
    approved: Boolean,
    hasAccountRole: Boolean,
    unreadCount: Int,
    feed: FeedViewModel,
    onBack: () -> Unit,
    onEdit: () -> Unit,
    onPickups: () -> Unit,
    onInbox: () -> Unit,
    onSettings: () -> Unit,
    onSignedOut: () -> Unit,
    viewModel: ProfileViewModel = hiltViewModel(key = uid)
) {
    TrackScreenView("profile")
    val profile by viewModel.uiState.collectAsStateWithLifecycle()
    var addresses by rememberSaveable(uid, business) { mutableStateOf(false) }
    val state = profile.copy(business = business, approved = approved,
        hasAccountRole = hasAccountRole, unreadCount = unreadCount)
    ProfileScreen(state, onBack, viewModel::retry, onEdit, onPickups, onInbox,
        onAddresses = { addresses = true }, onSettings = onSettings,
        onSignOut = { viewModel.onSignOut(); onSignedOut() })
    if (addresses && state.hasAccountRole && state.showAddresses) {
        if (business) {
            val listings = hiltViewModel<MyListingsViewModel>(key = "addresses:$uid")
            val data by listings.state.collectAsStateWithLifecycle()
            BusinessAddressBook(uid, data, listings, onDismiss = { addresses = false })
        } else {
            MyAddresses(feed) { addresses = false }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MyAddresses(feed: FeedViewModel, onDismiss: () -> Unit) {
    val location by feed.location.collectAsStateWithLifecycle()
    val saved = location.preference
    var editing by rememberSaveable { mutableStateOf<String?>(null) }
    val id = editing
    if (id != null) {
        AddressPicker(saved.addresses.firstOrNull { it.id == id }, business = false,
            onSave = { address, label ->
                feed.saveAddress(id.ifEmpty { null }, address, label)
                editing = null
            }, onDismiss = { editing = null })
    } else {
        ModalBottomSheet(
            onDismissRequest = onDismiss,
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            MyAddressesContent(
                preference = saved,
                activeMode = location.activeMode,
                onSelect = { addressId ->
                    feed.selectSavedAddress(addressId)
                    onDismiss()
                },
                onAdd = { editing = "" },
                onEdit = { editing = it },
                onRemove = feed::removeSavedAddress,
                onDismiss = onDismiss
            )
        }
    }
}

@Composable
internal fun ColumnScope.MyAddressesContent(
    preference: FeedLocationPreference,
    activeMode: FeedLocationMode,
    onSelect: (String) -> Unit,
    onAdd: () -> Unit,
    onEdit: (String) -> Unit,
    onRemove: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth().padding(horizontal = Spacing.md).padding(bottom = Spacing.md),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(Spacing.sm)
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            Text(
                "My addresses",
                Modifier.semantics { heading() },
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold
            )
            Text(
                "Saved on this device and shared by everyone who uses it.",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.onSurfaceVariant
            )
        }
        FilledTonalIconButton(
            onClick = onDismiss,
            colors = IconButtonDefaults.filledTonalIconButtonColors(
                containerColor = colors.surfaceContainerHigh,
                contentColor = colors.onSurface
            )
        ) {
            Icon(Icons.Outlined.Close, contentDescription = "Close saved addresses")
        }
    }
    Column(
        Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())
            .padding(horizontal = Spacing.md),
        verticalArrangement = Arrangement.spacedBy(Spacing.sm)
    ) {
        if (preference.addresses.isEmpty()) EmptyAddresses()
        else preference.addresses.forEach { address ->
            key(address.id) {
                SavedAddressRow(
                    address = address,
                    selected = activeMode == FeedLocationMode.SavedAddress &&
                        preference.selectedId == address.id,
                    onSelect = { onSelect(address.id) },
                    onEdit = { onEdit(address.id) },
                    onRemove = { onRemove(address.id) }
                )
            }
        }
    }
    HorizontalDivider()
    Button(
        onClick = onAdd,
        modifier = Modifier.fillMaxWidth().padding(Spacing.md),
        shape = MaterialTheme.shapes.large,
        contentPadding = PaddingValues(Spacing.md)
    ) {
        Icon(Icons.Outlined.Add, contentDescription = null)
        Spacer(Modifier.width(Spacing.sm))
        Text("Add address", style = MaterialTheme.typography.titleMedium)
    }
}

@Composable
private fun EmptyAddresses() {
    val colors = MaterialTheme.colorScheme
    Column(
        Modifier.fillMaxWidth().padding(vertical = Spacing.lg),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Spacing.sm)
    ) {
        Box(
            Modifier.background(colors.surfaceContainerHigh, CircleShape).padding(Spacing.md),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                Icons.Outlined.LocationOn, contentDescription = null,
                modifier = Modifier.size(Spacing.lg), tint = colors.onSurfaceVariant
            )
        }
        Text("No saved addresses yet", style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold)
        Text(
            "Save a home, work or favorite pickup spot to find nearby food faster.",
            style = MaterialTheme.typography.bodyMedium,
            color = colors.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
internal fun AccountGroup(content: @Composable ColumnScope.() -> Unit) {
    Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainerLow) {
        Column(Modifier.fillMaxWidth(), content = content)
    }
}

@Composable
internal fun AccountRow(
    icon: ImageVector, label: String, value: String? = null, badge: Int = 0,
    enabled: Boolean = true, onClick: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth().clickable(enabled = enabled, onClick = onClick).padding(Spacing.md),
        horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = colors.onSurfaceVariant)
        Text(label, Modifier.weight(1f).padding(start = Spacing.xs), style = MaterialTheme.typography.bodyLarge)
        if (value != null) Text(value, style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
        if (badge > 0) Badge { Text(if (badge > 99) "99+" else badge.toString()) }
        Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, null, tint = colors.onSurfaceVariant)
    }
}

@Composable
fun ProfileScreen(
    state: ProfileUiState,
    onBack: () -> Unit,
    onRetry: () -> Unit,
    onEdit: () -> Unit,
    onPickups: () -> Unit,
    onInbox: () -> Unit,
    onAddresses: () -> Unit,
    onSettings: () -> Unit,
    onSignOut: () -> Unit
) {
    var confirm by rememberSaveable { mutableStateOf(false) }
    val colors = MaterialTheme.colorScheme
    PickupScaffold("Profile", onBack) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(Spacing.md),
            verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
            Row(Modifier.fillMaxWidth().clickable(enabled = state.canEdit, onClick = onEdit)
                .padding(vertical = Spacing.md), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
                Box(Modifier.size(Spacing.md * 4).background(colors.primaryContainer, CircleShape),
                    contentAlignment = Alignment.Center) {
                    Text(state.initials, style = MaterialTheme.typography.titleLarge, color = colors.onPrimaryContainer)
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                    Text(state.name, style = MaterialTheme.typography.titleLarge)
                    Text(state.email, style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
                    if (state.business) {
                        Text(listOfNotNull(state.profile?.businessType, state.approvalLabel).joinToString(" · "),
                            style = MaterialTheme.typography.labelLarge)
                    }
                }
                if (state.canEdit) Icon(Icons.Outlined.Edit, "Edit profile", tint = colors.onSurfaceVariant)
            }
            if (state.loading) LinearProgressIndicator(Modifier.fillMaxWidth())
            else if (state.profile == null) PickupError("Could not load your profile.", onRetry)
            if (state.hasAccountRole) AccountGroup {
                if (state.business) AccountRow(Icons.Outlined.Storefront, "My listings", onClick = onPickups)
                else AccountRow(Icons.Outlined.ShoppingBag, "My pickups", onClick = onPickups)
                AccountRow(Icons.Outlined.Notifications, "Notifications", badge = state.unreadCount, onClick = onInbox)
                if (state.showAddresses) AccountRow(Icons.Outlined.LocationOn,
                    if (state.business) "Pickup addresses" else "My addresses", onClick = onAddresses)
            }
            AccountGroup { AccountRow(Icons.Outlined.Settings, "Settings", onClick = onSettings) }
            Surface(
                onClick = { confirm = true },
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.large,
                color = colors.errorContainer,
                contentColor = colors.onErrorContainer
            ) {
                Row(Modifier.padding(Spacing.md),
                    horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
                    verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.AutoMirrored.Outlined.Logout, contentDescription = null)
                    Text("Log out", Modifier.weight(1f).padding(start = Spacing.xs), style = MaterialTheme.typography.bodyLarge)
                }
            }
        }
    }
    if (confirm) AlertDialog(
        onDismissRequest = { confirm = false },
        icon = {
            Box(Modifier.size(Spacing.lg * 2).background(colors.errorContainer, CircleShape),
                contentAlignment = Alignment.Center) {
                Icon(Icons.AutoMirrored.Outlined.Logout, contentDescription = null,
                    tint = colors.onErrorContainer)
            }
        },
        title = { Text("Log out?") },
        text = { Text("You’ll be signed out of ${state.email} on this device.") },
        confirmButton = {
            Column(Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                FilledTonalButton(
                    onClick = { confirm = false; onSignOut() },
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.large,
                    contentPadding = PaddingValues(Spacing.md),
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = colors.errorContainer,
                        contentColor = colors.onErrorContainer
                    )
                ) { Text("Log out", style = MaterialTheme.typography.titleMedium) }
                OutlinedButton(
                    onClick = { confirm = false },
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.large,
                    contentPadding = PaddingValues(Spacing.md)
                ) { Text("Cancel", style = MaterialTheme.typography.titleMedium) }
            }
        }
    )
}

@Composable
private fun PreviewProfile(state: ProfileUiState) {
    FoodRescueTheme { ProfileScreen(state, {}, {}, {}, {}, {}, {}, {}, {}) }
}

@Preview(showBackground = true)
@Composable
private fun ProfilePreview() = PreviewProfile(ProfileUiState("aidana@example.com",
    UserProfile("1", "aidana@example.com", "Aidana Karim", AccountType.USER), loading = false, unreadCount = 3))

@Preview(showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun BusinessProfilePreview() = PreviewProfile(ProfileUiState("shop@example.com",
    UserProfile("2", "shop@example.com", "Golden Crumb", AccountType.BUSINESS, "Bakery"),
    loading = false, business = true, approved = true, unreadCount = 0))
