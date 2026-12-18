package com.yertaypert.foodrescue.presentation.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BrightnessAuto
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.yertaypert.foodrescue.domain.repository.Appearance
import com.yertaypert.foodrescue.presentation.components.FoodRescueBottomSheet
import com.yertaypert.foodrescue.presentation.components.SheetHeader
import com.yertaypert.foodrescue.presentation.theme.FoodRescueTheme
import com.yertaypert.foodrescue.presentation.theme.Spacing
import com.yertaypert.foodrescue.presentation.util.TrackScreenView
import com.yertaypert.foodrescue.presentation.util.rememberNotificationSettings

@Composable
fun SettingsRoute(viewModel: SettingsViewModel, onBack: () -> Unit) {
    TrackScreenView("settings")
    val state by viewModel.state.collectAsStateWithLifecycle()
    val alerts = rememberNotificationSettings()
    SettingsScreen(state, alerts.enabled, onBack, viewModel::select, alerts.open, viewModel::resetPassword)
}

@Composable
fun SettingsScreen(
    state: SettingsUiState,
    alertsEnabled: Boolean,
    onBack: () -> Unit,
    onAppearance: (Appearance) -> Unit,
    onAlerts: () -> Unit,
    onReset: () -> Unit
) {
    var chooseTheme by rememberSaveable { mutableStateOf(false) }
    var confirm by rememberSaveable { mutableStateOf(false) }
    PickupScaffold("Settings", onBack) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(Spacing.md),
            verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            Text("Preferences", style = MaterialTheme.typography.titleMedium)
            AccountGroup {
                AccountRow(Icons.Outlined.Palette, "Appearance", state.appearance.name) { chooseTheme = true }
                AccountRow(Icons.Outlined.Notifications, "Notifications",
                    if (alertsEnabled) "On" else "Off", onClick = onAlerts)
            }
            Text("Account", Modifier.padding(top = Spacing.md), style = MaterialTheme.typography.titleMedium)
            AccountGroup {
                AccountRow(Icons.Outlined.Key, if (state.sending) "Sending email…" else "Reset password",
                    enabled = !state.sending && state.email.isNotBlank()) { confirm = true }
            }
            state.message?.let {
                Text(it, style = MaterialTheme.typography.bodyMedium,
                    color = if (state.failed) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface)
            }
        }
    }
    if (chooseTheme) FoodRescueBottomSheet(onDismiss = { chooseTheme = false }) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
            .padding(horizontal = Spacing.md).padding(bottom = Spacing.md),
            verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
            SheetHeader("Appearance", "Close appearance", { chooseTheme = false })
            val colors = MaterialTheme.colorScheme
            Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                Appearance.entries.forEach { mode ->
                    val selected = state.appearance == mode
                    val icon = when (mode) {
                        Appearance.System -> Icons.Outlined.BrightnessAuto
                        Appearance.Light -> Icons.Outlined.LightMode
                        Appearance.Dark -> Icons.Outlined.DarkMode
                    }
                    Row(
                        Modifier.fillMaxWidth()
                            .clip(MaterialTheme.shapes.large)
                            .background(if (selected) colors.surfaceContainerHighest else Color.Transparent)
                            .selectable(selected, role = Role.RadioButton,
                                onClick = { onAppearance(mode); chooseTheme = false })
                            .padding(Spacing.sm),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(Spacing.md)
                    ) {
                        Box(
                            Modifier.size(Spacing.lg + Spacing.md)
                                .background(if (selected) colors.primary else colors.surfaceContainerHigh, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(icon, contentDescription = null,
                                tint = if (selected) colors.onPrimary else colors.onSurface)
                        }
                        Text(
                            if (mode == Appearance.System) "System default" else mode.name,
                            Modifier.weight(1f),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                        )
                        if (selected) Icon(Icons.Outlined.Check, contentDescription = null,
                            tint = colors.primary)
                    }
                }
            }
            OutlinedButton(
                onClick = { chooseTheme = false },
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.large,
                contentPadding = PaddingValues(Spacing.md)
            ) { Text("Cancel", style = MaterialTheme.typography.titleMedium) }
        }
    }
    if (confirm) AlertDialog(
        onDismissRequest = { confirm = false },
        icon = {
            Box(
                Modifier.size(Spacing.lg * 2).background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Outlined.Key, contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer)
            }
        },
        title = { Text("Reset password?") },
        text = { Text("Send a password reset link to ${state.email}?") },
        confirmButton = {
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                FilledTonalButton(
                    onClick = { confirm = false; onReset() },
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.large,
                    contentPadding = PaddingValues(Spacing.md),
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                ) { Text("Send link", style = MaterialTheme.typography.titleMedium) }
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
private fun PreviewSettings(state: SettingsUiState) {
    FoodRescueTheme { SettingsScreen(state, true, {}, {}, {}, {}) }
}

@Preview(showBackground = true)
@Composable
private fun SettingsPreview() = PreviewSettings(SettingsUiState("aidana@example.com", Appearance.System))
