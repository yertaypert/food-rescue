package com.yertaypert.foodrescue.presentation.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia
import androidx.activity.result.contract.ActivityResultContracts.TakePicture
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.material3.OutlinedButton
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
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
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.yertaypert.foodrescue.domain.location.SavedAddress
import com.yertaypert.foodrescue.domain.model.Category
import com.yertaypert.foodrescue.domain.model.Listing
import com.yertaypert.foodrescue.domain.model.ListingStatus
import com.yertaypert.foodrescue.domain.model.MAX_PICKUP_INSTRUCTIONS_LENGTH
import com.yertaypert.foodrescue.presentation.components.CategorySelector
import com.yertaypert.foodrescue.presentation.components.AddressPicker
import com.yertaypert.foodrescue.presentation.components.PickupWindowEditor
import com.yertaypert.foodrescue.presentation.components.PickupWindowSelection
import com.yertaypert.foodrescue.presentation.components.defaultPickupWindow
import com.yertaypert.foodrescue.presentation.components.SavedAddressRow
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.key
import com.yertaypert.foodrescue.presentation.theme.FoodRescueTheme
import com.yertaypert.foodrescue.presentation.theme.Spacing
import com.yertaypert.foodrescue.presentation.util.TrackScreenView
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId

@Composable
fun MyListingsRoute(
    userId: String,
    onNewListing: () -> Unit,
    onExistingPickups: () -> Unit,
    targetId: String? = null,
    viewModel: MyListingsViewModel = hiltViewModel()
) {
    TrackScreenView("my_listings")
    val state by viewModel.state.collectAsStateWithLifecycle()
    var showAddresses by rememberSaveable { mutableStateOf(false) }
    MyListingsScreen(
        state, viewModel::retry, onNewListing, onExistingPickups,
        viewModel::withdraw, viewModel::confirm, viewModel::clearPickupConfirmation,
        targetId = targetId,
        onAddresses = { showAddresses = true },
        onLoadListingPickupAddress = viewModel::loadListingPickupAddress
    )
    if (showAddresses && state.approved) BusinessAddressBook(userId, state, viewModel,
        onDismiss = { showAddresses = false })
}

@Composable
fun NewListingRoute(userId: String, onBack: () -> Unit, viewModel: MyListingsViewModel) {
    TrackScreenView("new_listing")
    val photos = hiltViewModel<PhotoDraftViewModel>(key = userId)
    val photo by photos.state.collectAsStateWithLifecycle()
    val camera = rememberLauncherForActivityResult(TakePicture(), photos::cameraResult)
    val gallery = rememberLauncherForActivityResult(PickVisualMedia()) { uri ->
        if (uri != null) photos.select(uri)
    }
    var showSources by rememberSaveable { mutableStateOf(false) }
    if (showSources) {
        AlertDialog(
            onDismissRequest = { showSources = false },
            title = { Text("Food photo") },
            text = {
                Column {
                    TextButton(onClick = {
                        showSources = false
                        try {
                            camera.launch(photos.cameraUri())
                        } catch (_: Exception) {
                            photos.unavailable()
                        }
                    }) { Text("Take photo") }
                    TextButton(onClick = {
                        showSources = false
                        try {
                            gallery.launch(PickVisualMediaRequest(PickVisualMedia.ImageOnly))
                        } catch (_: Exception) {
                            photos.unavailable()
                        }
                    }) { Text("Choose from gallery") }
                }
            },
            confirmButton = { TextButton(onClick = { showSources = false }) { Text("Cancel") } }
        )
    }
    val state by viewModel.state.collectAsStateWithLifecycle()
    var showAddresses by rememberSaveable { mutableStateOf(false) }
    var selectedId by rememberSaveable { mutableStateOf<String?>(null) }
    val selected = if (selectedId == null) state.addresses.singleOrNull()
        else state.addresses.firstOrNull { it.id == selectedId }
    LaunchedEffect(userId, state.approved) {
        if (state.approved) viewModel.observeAddressBook(userId)
    }
    LaunchedEffect(state.published) {
        if (state.published) {
            viewModel.resetEditor()
            onBack()
        }
    }
    PickupScaffold("New listing", onBack) { padding ->
        ListingForm(state, selected, photo, onChoosePhoto = { showSources = true },
            onRemovePhoto = photos::remove, onChooseAddress = { showAddresses = true },
            onPublish = viewModel::publish, onPickupChange = viewModel::clearExpiredPickupError,
            modifier = Modifier.padding(padding))
    }
    if (showAddresses && state.approved) BusinessAddressBook(userId, state, viewModel,
        onDismiss = { showAddresses = false }, selectedId = selected?.id, onSelect = { id ->
            selectedId = id
            showAddresses = false
        })
}

@Composable
internal fun BusinessAddressBook(
    userId: String,
    state: MyListingsUiState,
    viewModel: MyListingsViewModel,
    onDismiss: () -> Unit,
    selectedId: String? = null,
    onSelect: ((String) -> Unit)? = null
) {
    var editing by rememberSaveable { mutableStateOf<String?>(null) }
    LaunchedEffect(userId) { viewModel.observeAddressBook(userId) }
    LaunchedEffect(state.savedAddress) {
        val saved = state.savedAddress ?: return@LaunchedEffect
        if (editing != null) {
            editing = null
            viewModel.clearAddressResult()
            onSelect?.invoke(saved.id)
        }
    }
    val addressId = editing
    if (addressId != null) {
        AddressPicker(state.addresses.firstOrNull { it.id == addressId }, business = true,
            onSave = { address, label -> viewModel.savePickupLocation(addressId.ifEmpty { null }, address, label) },
            onDismiss = { editing = null; viewModel.clearAddressResult() },
            saving = state.addressBusy, saveError = state.addressError)
    } else {
        AlertDialog(onDismissRequest = onDismiss, title = { Text("Pickup addresses") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    when (state.addressBookStatus) {
                        PickupAddressBookStatus.Loading -> CircularProgressIndicator()
                        PickupAddressBookStatus.Unavailable -> PickupError("Could not connect to pickup addresses. Check your connection.") {
                            viewModel.observeAddressBook(userId, retry = true)
                        }
                        PickupAddressBookStatus.AccessDenied -> PickupError("This account cannot access pickup addresses. If you’re an approved business, contact the project administrator.") {
                            viewModel.observeAddressBook(userId, retry = true)
                        }
                        PickupAddressBookStatus.Ready -> if (state.addresses.isEmpty()) {
                            Text("Add a location to reuse it on new listings.")
                        }
                    }
                    state.addressError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                    state.addresses.forEach { address ->
                        key(address.id) {
                            SavedAddressRow(address, onEdit = { viewModel.clearAddressResult(); editing = address.id },
                                onRemove = { viewModel.removePickupLocation(address.id) },
                                onSelect = onSelect?.let { { it(address.id) } },
                                selected = selectedId == address.id, enabled = !state.addressBusy)
                        }
                    }
                    if (state.addressBookStatus == PickupAddressBookStatus.Ready) {
                        TextButton(onClick = { viewModel.clearAddressResult(); editing = "" },
                            enabled = !state.addressBusy) { Text("Add pickup address") }
                    }
                }
            }, confirmButton = { TextButton(onClick = onDismiss) { Text("Done") } })
    }
}

@Composable
internal fun MyListingsScreen(
    state: MyListingsUiState,
    onRetry: () -> Unit,
    onNewListing: () -> Unit,
    onExistingPickups: () -> Unit,
    onWithdraw: (Listing) -> Unit,
    onConfirm: (Listing, String) -> Unit,
    onOpenConfirmation: () -> Unit,
    onAddresses: () -> Unit,
    onLoadListingPickupAddress: (listingId: String, retry: Boolean) -> Unit,
    targetId: String?
) {
    var pendingWithdrawalId by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingReservationId by rememberSaveable { mutableStateOf<String?>(null) }
    val listState = rememberInboxTarget(targetId, state.loading || state.loadError) { id ->
        val index = state.listings.indexOfFirst { it.id == id }
        var headers = if (state.approved) 2 else 1
        if (state.hasExistingPickups) headers++
        if (state.actionError != null) headers++
        if (index >= 0) headers + index else null
    }
    PickupScaffold("My Listings", onBack = null) { padding ->
        LazyColumn(
            state = listState,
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
                        item { TextButton(onClick = onAddresses) { Text("Pickup addresses") } }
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
                        LaunchedEffect(listing.id) { onLoadListingPickupAddress(listing.id, false) }
                        PickupCard(listing.title, listing.pickupWindow, listing.statusLabel(state.now)) {
                            when (val address = state.listingPickupAddresses[listing.id]) {
                                is ListingPickupAddressState.Ready -> Text(address.address)
                                ListingPickupAddressState.Unavailable ->
                                    PickupError("Could not load the pickup address.") {
                                        onLoadListingPickupAddress(listing.id, true)
                                    }
                                ListingPickupAddressState.Loading, null -> Text("Loading pickup address…")
                            }
                            if (listing.isAvailable(state.now)) {
                                TextButton(enabled = !state.busy, onClick = {
                                    pendingWithdrawalId = listing.id
                                }) { Text("Withdraw listing") }
                            }
                            val reservationId = listing.activeReservationId
                            if (reservationId != null && listing.canConfirmPickup(state.now) &&
                                state.pickupConfirmation?.let { it.reservationId == reservationId && it.error == null } != true
                            ) {
                                Button(enabled = !state.busy, onClick = {
                                    onOpenConfirmation()
                                    pendingReservationId = reservationId
                                }) { Text("Confirm pickup") }
                            }
                        }
                    }
                }
            }
        }
    }
    val withdrawal = state.listings.firstOrNull { it.id == pendingWithdrawalId && it.isAvailable(state.now) }
    if (withdrawal != null) {
        AlertDialog(
            onDismissRequest = { pendingWithdrawalId = null },
            title = { Text("Withdraw listing?") },
            text = { Text("${withdrawal.title} will be removed from the feed.") },
            confirmButton = {
                TextButton(enabled = !state.busy, onClick = {
                    pendingWithdrawalId = null
                    onWithdraw(withdrawal)
                }) { Text("Withdraw") }
            },
            dismissButton = { TextButton(onClick = { pendingWithdrawalId = null }) { Text("Cancel") } }
        )
    }

    val reservationId = pendingReservationId
    if (reservationId != null) {
        val listing = state.listings.firstOrNull {
            it.activeReservationId == reservationId && it.canConfirmPickup(state.now)
        }
        val feedback = state.pickupConfirmation?.takeIf { it.reservationId == reservationId }
        val confirmed = feedback != null && feedback.error == null
        if (listing != null && !confirmed) {
            key(reservationId) {
                ConfirmPickupDialog(state.busy, feedback?.error,
                    onConfirm = { onConfirm(listing, it) },
                    onDismiss = { pendingReservationId = null })
            }
        } else if (confirmed || !state.loading && !state.loadError) {
            LaunchedEffect(reservationId) { pendingReservationId = null }
        }
    }
}

private fun Listing.canConfirmPickup(now: Long) =
    status == ListingStatus.Reserved && now in pickupStartMillis until pickupEndMillis

@Composable
private fun ConfirmPickupDialog(
    busy: Boolean,
    error: String?,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var code by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = { Text("Confirm pickup") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                Text("Enter the six-digit code from the seeker’s Pickup details.")
                OutlinedTextField(
                    value = code,
                    onValueChange = { code = it.filter { digit -> digit in '0'..'9' }.take(6) },
                    label = { Text("Pickup code") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    enabled = !busy,
                    modifier = Modifier.fillMaxWidth()
                )
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            TextButton(enabled = !busy && code.length == 6, onClick = { onConfirm(code) }) {
                Text(if (busy) "Confirming…" else "Confirm")
            }
        },
        dismissButton = { TextButton(enabled = !busy, onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun ListingForm(
    state: MyListingsUiState,
    address: SavedAddress?,
    photo: PhotoDraft,
    onChoosePhoto: () -> Unit,
    onRemovePhoto: () -> Unit,
    onChooseAddress: () -> Unit,
    onPublish: (String, String, Category, String, LocalDateTime?, LocalDateTime, String, ByteArray?) -> PickupPublishResult,
    onPickupChange: () -> Unit,
    modifier: Modifier = Modifier
) {
    var title by rememberSaveable { mutableStateOf("") }
    var description by rememberSaveable { mutableStateOf("") }
    var pickupInstructions by rememberSaveable { mutableStateOf("") }
    var category by rememberSaveable { mutableStateOf(Category.Bakery) }
    var pickup by rememberSaveable {
        mutableStateOf<PickupWindowSelection?>(defaultPickupWindow(LocalDateTime.now()))
    }
    val enabled = !state.busy && state.approved
    val instructionsTooLong = pickupInstructions.trim().length > MAX_PICKUP_INSTRUCTIONS_LENGTH
    LazyColumn(
        modifier = modifier.fillMaxSize().imePadding(),
        contentPadding = PaddingValues(Spacing.md),
        verticalArrangement = Arrangement.spacedBy(Spacing.md)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
                Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                    Text("Food photo (optional)", style = MaterialTheme.typography.titleSmall)
                    Text("Anyone can see this photo. Show only the food.",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    photo.preview?.let {
                        Image(it.asImageBitmap(), "Food photo preview",
                            Modifier.fillMaxWidth().aspectRatio(16f / 9f).clip(MaterialTheme.shapes.medium),
                            contentScale = ContentScale.Crop)
                    }
                    if (photo.processing) {
                        Text("Preparing photo…")
                    } else {
                        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                            OutlinedButton(onClick = onChoosePhoto, enabled = enabled) {
                                Text(if (photo.preview == null) "Add photo" else "Replace photo")
                            }
                            if (photo.preview != null) {
                                TextButton(onClick = onRemovePhoto, enabled = enabled) { Text("Remove") }
                            }
                        }
                    }
                    photo.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                }
                OutlinedTextField(title, { title = it }, Modifier.fillMaxWidth(), enabled = enabled,
                    label = { Text("Food name") }, singleLine = true)
                OutlinedTextField(description, { description = it }, Modifier.fillMaxWidth(), enabled = enabled,
                    label = { Text("Description") }, minLines = 2)
                CategorySelector("Category", Category.entries.map { it.label }, category.label, onSelect = { label ->
                    if (enabled) category = Category.entries.first { it.label == label }
                })
                Column {
                    Text("Pickup address", style = MaterialTheme.typography.titleSmall)
                    address?.let { Text(it.location.displayName) }
                    Text(
                        "Choose a customer-facing storefront. Anyone can see its address on the listing.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    TextButton(onClick = onChooseAddress, enabled = enabled) {
                        Text(if (address == null) "Choose pickup address" else "Change pickup address")
                    }
                }
                OutlinedTextField(
                    value = pickupInstructions,
                    onValueChange = { pickupInstructions = it },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = enabled,
                    label = { Text("Pickup instructions (optional)") },
                    placeholder = { Text("Ask at the counter") },
                    supportingText = {
                        Text(
                            if (instructionsTooLong) {
                                "Keep pickup instructions to $MAX_PICKUP_INSTRUCTIONS_LENGTH characters or fewer."
                            } else {
                                "Signed-in seekers can read this before reserving."
                            }
                        )
                    },
                    isError = instructionsTooLong,
                    maxLines = 4
                )
                PickupWindowEditor(
                    pickup, Instant.ofEpochMilli(state.now).atZone(ZoneId.systemDefault()).toLocalDateTime(),
                    enabled, onChange = {
                        pickup = it
                        onPickupChange()
                    }
                )
                state.actionError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                if (!state.approved) Text("This account is no longer approved to publish.")
                Button(enabled = enabled && !photo.processing && address != null && pickup != null && !instructionsTooLong, onClick = {
                    val window = pickup
                    if (address != null && window != null) {
                        val result = onPublish(
                            title, description, category, address.id, window.start, window.end, pickupInstructions, photo.jpeg
                        )
                        if (result == PickupPublishResult.DeadlineExpired) pickup = null
                    }
                }) {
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
            {}, {}, {}, {}, { _, _ -> }, {}, {}, { _, _ -> }, targetId = null
        )
    }
}
