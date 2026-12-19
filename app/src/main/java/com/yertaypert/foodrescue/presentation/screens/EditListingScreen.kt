package com.yertaypert.foodrescue.presentation.screens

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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.yertaypert.foodrescue.domain.model.Category
import com.yertaypert.foodrescue.domain.model.Listing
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
    LaunchedEffect(state == EditListingUiState.Saved) {
        if (state == EditListingUiState.Saved) onBack()
    }
    BackHandler(enabled = (state as? EditListingUiState.Form)?.saving == true) {}
    EditListingScreen(state, onBack, viewModel::retry, viewModel::title, viewModel::description,
        viewModel::category, viewModel::pickup, viewModel::save)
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
    PickupScaffold("Edit listing", if (saving) null else onBack) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).imePadding().verticalScroll(rememberScrollState())
                .padding(Spacing.md),
            verticalArrangement = Arrangement.spacedBy(Spacing.md)
        ) {
            when (state) {
                EditListingUiState.Loading, EditListingUiState.Saved ->
                    CircularProgressIndicator(Modifier.align(Alignment.CenterHorizontally))
                EditListingUiState.Error -> PickupError("Could not load this listing.", onRetry)
                EditListingUiState.Unavailable -> {
                    Text("This listing changed or is no longer available to edit.")
                    PrimaryButton(onClick = onBack) { Text("Back to My Listings") }
                }
                is EditListingUiState.Form -> {
                    val zone = ZoneId.systemDefault()
                    FormSection("Food details") {
                        FoodDetailsFields(state.title, state.description, state.category, !saving,
                            onTitle, onDescription, onCategory)
                    }
                    FormSection("Pickup time") {
                        PickupWindowEditor(state.selection(zone),
                            LocalDateTime.ofInstant(Instant.ofEpochMilli(state.now), zone), !saving, onPickup)
                    }
                    Text("The photo, pickup address and instructions will stay the same.",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    state.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                    PrimaryButton(onClick = onSave, enabled = !saving && state.changed,
                        modifier = Modifier.fillMaxWidth()) {
                        Text(if (saving) "Saving…" else "Save changes")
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
