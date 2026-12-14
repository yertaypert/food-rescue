package com.yertaypert.foodrescue.presentation.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.yertaypert.foodrescue.domain.model.Category
import com.yertaypert.foodrescue.domain.model.Listing
import com.yertaypert.foodrescue.domain.model.ListingStatus
import com.yertaypert.foodrescue.presentation.components.CategorySelector
import com.yertaypert.foodrescue.presentation.theme.FoodRescueTheme
import com.yertaypert.foodrescue.presentation.theme.Spacing
import com.yertaypert.foodrescue.presentation.util.TrackScreenView
import java.time.LocalDateTime

@Composable
fun MyListingsRoute(
    onNewListing: () -> Unit,
    onExistingPickups: () -> Unit,
    viewModel: MyListingsViewModel = hiltViewModel()
) {
    TrackScreenView("my_listings")
    val state by viewModel.state.collectAsStateWithLifecycle()
    MyListingsScreen(
        state, viewModel::retry, onNewListing, onExistingPickups,
        viewModel::withdraw, viewModel::confirm
    )
}

@Composable
fun NewListingRoute(onBack: () -> Unit, viewModel: MyListingsViewModel) {
    TrackScreenView("new_listing")
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(state.published) {
        if (state.published) {
            viewModel.resetEditor()
            onBack()
        }
    }
    PickupScaffold("New listing", onBack) { padding ->
        ListingForm(state, viewModel::publish, Modifier.padding(padding))
    }
}

@Composable
private fun MyListingsScreen(
    state: MyListingsUiState,
    onRetry: () -> Unit,
    onNewListing: () -> Unit,
    onExistingPickups: () -> Unit,
    onWithdraw: (Listing) -> Unit,
    onConfirm: (Listing) -> Unit
) {
    var pendingActionId by rememberSaveable { mutableStateOf<String?>(null) }
    var withdrawing by rememberSaveable { mutableStateOf(false) }
    PickupScaffold("My Listings", onBack = null) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(Spacing.md),
            verticalArrangement = Arrangement.spacedBy(Spacing.md)
        ) {
            when {
                state.loading -> item { CircularProgressIndicator() }
                state.loadError -> item { PickupError("Could not load your listings.", onRetry) }
                else -> {
                    if (state.approved) {
                        item { Button(enabled = !state.busy, onClick = onNewListing) { Text("New listing") } }
                    } else {
                        item { Text("Your business needs publishing approval before you can post a listing.") }
                    }
                    if (state.hasExistingPickups) item {
                        TextButton(onClick = onExistingPickups) { Text("Existing pickups") }
                    }
                    state.actionError?.let { error ->
                        item { Text(error, color = MaterialTheme.colorScheme.error) }
                    }
                    if (state.listings.isEmpty()) item { Text("No listings yet.") }
                    items(state.listings, key = { it.id }) { listing ->
                        PickupCard(listing.title, listing.pickupWindow, listing.statusLabel(state.now)) {
                            if (listing.isAvailable(state.now)) {
                                TextButton(enabled = !state.busy, onClick = {
                                    withdrawing = true
                                    pendingActionId = listing.id
                                }) { Text("Withdraw listing") }
                            }
                            if (listing.status == ListingStatus.Reserved &&
                                state.now in listing.pickupStartMillis until listing.pickupEndMillis
                            ) {
                                Button(enabled = !state.busy, onClick = {
                                    withdrawing = false
                                    pendingActionId = listing.id
                                }) { Text("Confirm pickup") }
                            }
                        }
                    }
                }
            }
        }
    }
    val selected = state.listings.firstOrNull { it.id == pendingActionId }
    if (selected != null) {
        AlertDialog(
            onDismissRequest = { pendingActionId = null },
            title = { Text(if (withdrawing) "Withdraw listing?" else "Confirm pickup?") },
            text = {
                Text(if (withdrawing) "${selected.title} will be removed from the feed."
                    else "Confirm that you handed over ${selected.title}.")
            },
            confirmButton = {
                TextButton(enabled = !state.busy, onClick = {
                    pendingActionId = null
                    if (withdrawing) onWithdraw(selected) else onConfirm(selected)
                }) { Text(if (withdrawing) "Withdraw" else "Confirm") }
            },
            dismissButton = { TextButton(onClick = { pendingActionId = null }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun ListingForm(
    state: MyListingsUiState,
    onPublish: (String, String, Category, String, String, String) -> Unit,
    modifier: Modifier = Modifier
) {
    var title by rememberSaveable { mutableStateOf("") }
    var description by rememberSaveable { mutableStateOf("") }
    var address by rememberSaveable { mutableStateOf("") }
    var category by rememberSaveable { mutableStateOf(Category.Bakery) }
    var start by rememberSaveable { mutableStateOf(LocalDateTime.now().format(pickupInputFormat)) }
    var end by rememberSaveable { mutableStateOf(LocalDateTime.now().plusHours(1).format(pickupInputFormat)) }
    val enabled = !state.busy && state.approved
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(Spacing.md),
        verticalArrangement = Arrangement.spacedBy(Spacing.md)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
                OutlinedTextField(title, { title = it }, Modifier.fillMaxWidth(), enabled = enabled,
                    label = { Text("Food name") }, singleLine = true)
                OutlinedTextField(description, { description = it }, Modifier.fillMaxWidth(), enabled = enabled,
                    label = { Text("Description") }, minLines = 2)
                CategorySelector("Category", Category.entries.map { it.label }, category.label, onSelect = { label ->
                    if (enabled) category = Category.entries.first { it.label == label }
                })
                OutlinedTextField(address, { address = it }, Modifier.fillMaxWidth(), enabled = enabled,
                    label = { Text("Almaty street and building number") },
                    supportingText = { Text("The exact address is shared with the person who reserves the listing.") })
                OutlinedTextField(start, { start = it }, Modifier.fillMaxWidth(), enabled = enabled,
                    label = { Text("Pickup starts") }, singleLine = true)
                OutlinedTextField(end, { end = it }, Modifier.fillMaxWidth(), enabled = enabled,
                    label = { Text("Pickup ends") }, singleLine = true,
                    supportingText = { Text("Local time, YYYY-MM-DD HH:MM") })
                state.actionError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                if (!state.approved) Text("This account is no longer approved to publish.")
                Button(enabled = enabled, onClick = { onPublish(title, description, category, address, start, end) }) {
                    Text(if (state.busy) "Publishing…" else "Publish free listing")
                }
            }
        }
    }
}

private fun Listing.statusLabel(now: Long): String = when (status) {
    ListingStatus.Available -> if (now < pickupEndMillis) "Available" else "Expired"
    ListingStatus.Reserved -> if (now < pickupEndMillis) "Reserved" else "Expired"
    ListingStatus.PickedUp -> "Picked up"
    ListingStatus.Withdrawn -> "Withdrawn"
}

@Preview(showBackground = true)
@Composable
private fun MyListingsPreview() {
    FoodRescueTheme {
        MyListingsScreen(
            MyListingsUiState(loading = false, approved = true),
            {}, {}, {}, {}, {}
        )
    }
}
