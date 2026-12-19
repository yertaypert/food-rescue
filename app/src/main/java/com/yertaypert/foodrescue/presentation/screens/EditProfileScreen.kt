package com.yertaypert.foodrescue.presentation.screens
import androidx.compose.ui.res.stringResource
import com.yertaypert.foodrescue.R
import com.yertaypert.foodrescue.presentation.util.asString
import com.yertaypert.foodrescue.presentation.util.businessTypeLabel

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.yertaypert.foodrescue.domain.model.AccountType
import com.yertaypert.foodrescue.domain.model.UserProfile
import com.yertaypert.foodrescue.presentation.components.DiscardChangesDialog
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
    val saving = current?.saving == true
    val dirty = current?.changed == true && !current.saved && !saving
    var confirmDiscard by rememberSaveable { mutableStateOf(false) }
    fun requestBack() {
        when {
            saving -> Unit
            dirty -> confirmDiscard = true
            else -> onBack()
        }
    }
    BackHandler(enabled = saving || dirty) {
        if (dirty) confirmDiscard = true
    }
    if (current != null) {
        EditProfileScreen(current, viewModel::edit, viewModel::save, ::requestBack)
    } else {
        PickupScaffold(stringResource(R.string.profile_edit_title), ::requestBack) { padding ->
            Box(Modifier.padding(padding).padding(Spacing.md)) {
                if (source.loading) CircularProgressIndicator()
                else PickupError(stringResource(R.string.profile_load_error), profile::retry)
            }
        }
    }
    if (confirmDiscard) {
        DiscardChangesDialog(
            onDiscard = { confirmDiscard = false; onBack() },
            onKeepEditing = { confirmDiscard = false }
        )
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
    PickupScaffold(stringResource(R.string.profile_edit_title), onBack) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).imePadding()
            .verticalScroll(rememberScrollState()).padding(Spacing.md),
            verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
            if (profile.business) {
                Text(profile.name, style = MaterialTheme.typography.titleLarge)
                Text(profile.approvalLabel.asString(), style = MaterialTheme.typography.labelLarge)
            }
            Text(profile.email, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (profile.business) {
                var expanded by remember { mutableStateOf(false) }
                ExposedDropdownMenuBox(expanded, onExpandedChange = { expanded = it && !state.saving }) {
                    OutlinedTextField(value = businessTypeLabel(state.type), onValueChange = {}, readOnly = true,
                        modifier = Modifier.fillMaxWidth().menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable),
                        label = { Text(stringResource(R.string.business_type_label)) }, enabled = !state.saving,
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded) })
                    ExposedDropdownMenu(expanded, onDismissRequest = { expanded = false }) {
                        BUSINESS_TYPES.forEach { type ->
                            DropdownMenuItem(text = { Text(businessTypeLabel(type)) }, onClick = {
                                onEdit(state.copy(type = type))
                                expanded = false
                            })
                        }
                    }
                }
                OutlinedTextField(value = state.address, onValueChange = { onEdit(state.copy(address = it)) },
                    label = { Text(stringResource(R.string.registration_address_label)) }, enabled = !state.saving,
                    modifier = Modifier.fillMaxWidth(), isError = state.address.isBlank())
                Text(stringResource(R.string.profile_change_address_note),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                OutlinedTextField(value = state.name, onValueChange = { onEdit(state.copy(name = it)) },
                    label = { Text(stringResource(R.string.common_name)) }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                    enabled = !state.saving, isError = state.name.isBlank())
            }
            (state.fieldError ?: state.error)?.let { Text(it.asString(), color = MaterialTheme.colorScheme.error) }
            PrimaryButton(onClick = onSave, enabled = state.canSave, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(if (state.saving) R.string.common_saving else R.string.common_save_changes))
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
