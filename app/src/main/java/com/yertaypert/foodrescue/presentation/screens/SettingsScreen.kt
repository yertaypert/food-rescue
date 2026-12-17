package com.yertaypert.foodrescue.presentation.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.yertaypert.foodrescue.domain.repository.Appearance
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
    if (chooseTheme) AlertDialog(onDismissRequest = { chooseTheme = false },
        title = { Text("Appearance") },
        text = {
            Column(Modifier.selectableGroup()) {
                Appearance.entries.forEach { mode ->
                    val selected = state.appearance == mode
                    Row(Modifier.fillMaxWidth().selectable(selected, role = Role.RadioButton,
                        onClick = { onAppearance(mode); chooseTheme = false }).padding(vertical = Spacing.md),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
                        RadioButton(selected, onClick = null)
                        Text(if (mode == Appearance.System) "System default" else mode.name)
                    }
                }
            }
        }, confirmButton = { TextButton(onClick = { chooseTheme = false }) { Text("Cancel") } })
    if (confirm) AlertDialog(onDismissRequest = { confirm = false }, title = { Text("Reset password?") },
        text = { Text("Send a password reset link to ${state.email}?") },
        confirmButton = { TextButton(onClick = { confirm = false; onReset() }) { Text("Send link") } },
        dismissButton = { TextButton(onClick = { confirm = false }) { Text("Cancel") } })
}

@Composable
private fun PreviewSettings(state: SettingsUiState) {
    FoodRescueTheme { SettingsScreen(state, true, {}, {}, {}, {}) }
}

@Preview(showBackground = true)
@Composable
private fun SettingsPreview() = PreviewSettings(SettingsUiState("aidana@example.com", Appearance.System))
