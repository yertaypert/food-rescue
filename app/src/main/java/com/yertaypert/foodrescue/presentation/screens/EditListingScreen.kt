package com.yertaypert.foodrescue.presentation.screens
import androidx.compose.ui.res.stringResource
import com.yertaypert.foodrescue.R
import com.yertaypert.foodrescue.presentation.util.asString

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.yertaypert.foodrescue.domain.model.Category
import com.yertaypert.foodrescue.domain.model.Listing
import com.yertaypert.foodrescue.presentation.components.DiscardChangesDialog
import com.yertaypert.foodrescue.presentation.components.PickupWindowEditor
import com.yertaypert.foodrescue.presentation.components.PickupWindowSelection
import com.yertaypert.foodrescue.presentation.components.PrimaryButton
import com.yertaypert.foodrescue.presentation.theme.FoodRescueTheme
import com.yertaypert.foodrescue.presentation.theme.Spacing
import com.yertaypert.foodrescue.presentation.util.TrackScreenView
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId

@Composable
internal fun EditListingRoute(viewModel: EditListingViewModel, onBack: () -> Unit) {
    TrackScreenView("edit_listing")
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val form = state as? EditListingUiState.Form
    val saving = form?.saving == true
    val dirty = form?.changed == true && !saving
    var confirmDiscard by rememberSaveable { mutableStateOf(false) }
    fun requestBack() {
        when {
            saving -> Unit
            dirty -> confirmDiscard = true
            else -> onBack()
        }
    }
    LaunchedEffect(state == EditListingUiState.Saved) {
        if (state == EditListingUiState.Saved) onBack()
    }
    BackHandler(enabled = saving || dirty) {
        if (dirty) confirmDiscard = true
    }
    EditListingScreen(state, ::requestBack, viewModel::retry, viewModel::title, viewModel::description,
        viewModel::category, viewModel::pickup, viewModel::save)
    if (confirmDiscard) {
        DiscardChangesDialog(
            onDiscard = { confirmDiscard = false; onBack() },
            onKeepEditing = { confirmDiscard = false }
        )
    }
}

@Composable
internal fun EditListingScreen(
    state: EditListingUiState,
    onBack: () -> Unit,
    onRetry: () -> Unit,
    onTitle: (String) -> Unit,
    onDescription: (String) -> Unit,
    onCategory: (Category) -> Unit,
    onPickup: (PickupWindowSelection) -> Unit,
    onSave: () -> Unit
) {
    val saving = (state as? EditListingUiState.Form)?.saving == true
    PickupScaffold(stringResource(R.string.edit_listing_title), if (saving) null else onBack) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).imePadding().verticalScroll(rememberScrollState())
                .padding(Spacing.md),
            verticalArrangement = Arrangement.spacedBy(Spacing.md)
        ) {
            when (state) {
                EditListingUiState.Loading, EditListingUiState.Saved ->
                    CircularProgressIndicator(Modifier.align(Alignment.CenterHorizontally))
                EditListingUiState.Error -> PickupError(stringResource(R.string.edit_listing_load_error), onRetry)
                EditListingUiState.Unavailable -> {
                    Text(stringResource(R.string.edit_listing_unavailable))
                    PrimaryButton(onClick = onBack) { Text(stringResource(R.string.edit_listing_back)) }
                }
                is EditListingUiState.Form -> {
                    val zone = ZoneId.systemDefault()
                    FormSection(stringResource(R.string.common_food_details)) {
                        FoodDetailsFields(state.title, state.description, state.category, !saving,
                            onTitle, onDescription, onCategory)
                    }
                    FormSection(stringResource(R.string.common_pickup_time)) {
                        PickupWindowEditor(state.selection(zone),
                            LocalDateTime.ofInstant(Instant.ofEpochMilli(state.now), zone), !saving, onPickup)
                    }
                    Text(stringResource(R.string.edit_listing_fixed_note),
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    state.error?.let { Text(it.asString(), color = MaterialTheme.colorScheme.error) }
                    PrimaryButton(onClick = onSave, enabled = !saving && state.changed,
                        modifier = Modifier.fillMaxWidth()) {
                        Text(stringResource(if (saving) R.string.common_saving else R.string.common_save_changes))
                    }
                }
            }
        }
    }
}

@Composable
private fun PreviewEditListingScreen(state: EditListingUiState) {
    FoodRescueTheme { EditListingScreen(state, {}, {}, {}, {}, {}, {}, {}) }
}

@PreviewLightDark
@Composable
private fun EditListingPreview() {
    val now = System.currentTimeMillis()
    PreviewEditListingScreen(EditListingUiState.Form(
        Listing("1", "Bread", "Bakery", null, Category.Bakery, 60, "One loaf",
            pickupStartMillis = now, pickupEndMillis = now + 3_600_000), now))
}
