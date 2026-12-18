package com.yertaypert.foodrescue.presentation.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.yertaypert.foodrescue.domain.model.AccountType
import com.yertaypert.foodrescue.domain.model.UserProfile
import com.yertaypert.foodrescue.presentation.components.PrimaryButton
import com.yertaypert.foodrescue.presentation.theme.FoodRescueTheme
import com.yertaypert.foodrescue.presentation.theme.Spacing
import com.yertaypert.foodrescue.presentation.util.TrackScreenView

@Composable
fun EditProfileRoute(
    profile: ProfileViewModel,
    viewModel: EditProfileViewModel,
    business: Boolean,
    approved: Boolean,
    onBack: () -> Unit
) {
    TrackScreenView("edit_profile")
    val source by profile.uiState.collectAsStateWithLifecycle()
    val form by viewModel.uiState.collectAsStateWithLifecycle()
    LaunchedEffect(source, business, approved) {
        viewModel.start(source.copy(business = business, approved = approved))
    }
    LaunchedEffect(form?.saved) { if (form?.saved == true) onBack() }
    val current = form
    if (current != null) {
        EditProfileScreen(current, viewModel::edit, viewModel::save, onBack)
    } else {
        PickupScaffold("Edit profile", onBack) { padding ->
            Box(Modifier.padding(padding).padding(Spacing.md)) {
                if (source.loading) CircularProgressIndicator()
                else PickupError("Could not load your profile.", profile::retry)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditProfileScreen(
    state: EditProfileUiState,
    onEdit: (EditProfileUiState) -> Unit,
    onSave: () -> Unit,
    onBack: () -> Unit
) {
    val profile = state.original
    PickupScaffold("Edit profile", onBack) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).imePadding()
            .verticalScroll(rememberScrollState()).padding(Spacing.md),
            verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
            if (profile.business) {
                Text(profile.name, style = MaterialTheme.typography.titleLarge)
                Text(profile.approvalLabel, style = MaterialTheme.typography.labelLarge)
            }
            Text(profile.email, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (profile.business) {
                var expanded by remember { mutableStateOf(false) }
                ExposedDropdownMenuBox(expanded, onExpandedChange = { expanded = it && !state.saving }) {
                    OutlinedTextField(value = state.type, onValueChange = {}, readOnly = true,
                        modifier = Modifier.fillMaxWidth().menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable),
                        label = { Text("Business type") }, enabled = !state.saving,
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded) })
                    ExposedDropdownMenu(expanded, onDismissRequest = { expanded = false }) {
                        BUSINESS_TYPES.forEach { type ->
                            DropdownMenuItem(text = { Text(type) }, onClick = {
                                onEdit(state.copy(type = type))
                                expanded = false
                            })
                        }
                    }
                }
                OutlinedTextField(value = state.address, onValueChange = { onEdit(state.copy(address = it)) },
                    label = { Text("Registration address") }, enabled = !state.saving,
                    modifier = Modifier.fillMaxWidth(), isError = state.address.isBlank())
                Text("Changing this address won’t change your pickup locations.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                OutlinedTextField(value = state.name, onValueChange = { onEdit(state.copy(name = it)) },
                    label = { Text("Name") }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                    enabled = !state.saving, isError = state.name.isBlank())
            }
            (state.fieldError ?: state.error)?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            PrimaryButton(onClick = onSave, enabled = state.canSave, modifier = Modifier.fillMaxWidth()) {
                Text(if (state.saving) "Saving…" else "Save changes")
            }
        }
    }
}

@Composable
private fun PreviewEditProfile(state: EditProfileUiState) {
    FoodRescueTheme { EditProfileScreen(state, {}, {}, {}) }
}

@Preview(showBackground = true)
@Composable
private fun EditProfilePreview() = PreviewEditProfile(EditProfileUiState(ProfileUiState("shop@example.com",
    UserProfile("2", "shop@example.com", "Golden Crumb", AccountType.BUSINESS, "Bakery", "82 Abay Avenue"),
    loading = false, business = true, approved = true)))
