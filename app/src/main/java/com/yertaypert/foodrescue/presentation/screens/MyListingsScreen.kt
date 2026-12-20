package com.yertaypert.foodrescue.presentation.screens
import androidx.compose.ui.res.stringResource
import com.yertaypert.foodrescue.R
import com.yertaypert.foodrescue.presentation.util.UiText
import com.yertaypert.foodrescue.presentation.util.asString
import com.yertaypert.foodrescue.presentation.util.displayTitle
import com.yertaypert.foodrescue.presentation.util.labelRes

import android.graphics.Bitmap
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia
import androidx.activity.result.contract.ActivityResultContracts.TakePicture
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.AddAPhoto
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.yertaypert.foodrescue.domain.location.SavedAddress
import com.yertaypert.foodrescue.domain.model.Category
import com.yertaypert.foodrescue.domain.model.Listing
import com.yertaypert.foodrescue.domain.model.ListingStatus
import com.yertaypert.foodrescue.domain.model.LocationData
import com.yertaypert.foodrescue.domain.model.MAX_LISTING_DESCRIPTION_LENGTH
import com.yertaypert.foodrescue.domain.model.MAX_LISTING_TITLE_LENGTH
import com.yertaypert.foodrescue.domain.model.MAX_PICKUP_INSTRUCTIONS_LENGTH
import com.yertaypert.foodrescue.presentation.components.AddressPicker
import com.yertaypert.foodrescue.presentation.components.CategorySelector
import com.yertaypert.foodrescue.presentation.components.DestructiveDialogButtons
import com.yertaypert.foodrescue.presentation.components.DiscardChangesDialog
import com.yertaypert.foodrescue.presentation.components.EmptyArt
import com.yertaypert.foodrescue.presentation.components.EmptyState
import com.yertaypert.foodrescue.presentation.components.FoodRescueBottomSheet
import com.yertaypert.foodrescue.presentation.components.PickupWindowEditor
import com.yertaypert.foodrescue.presentation.components.PickupWindowSelection
import com.yertaypert.foodrescue.presentation.components.PrimaryButton
import com.yertaypert.foodrescue.presentation.components.RemoveAddressDialog
import com.yertaypert.foodrescue.presentation.components.SheetHeader
import com.yertaypert.foodrescue.presentation.components.defaultPickupWindow
import com.yertaypert.foodrescue.presentation.theme.Dimensions
import com.yertaypert.foodrescue.presentation.theme.FoodRescueTheme
import com.yertaypert.foodrescue.presentation.theme.MoveMillis
import com.yertaypert.foodrescue.presentation.theme.Spacing
import com.yertaypert.foodrescue.presentation.theme.fadeOnChange
import com.yertaypert.foodrescue.presentation.util.TrackScreenView
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId

@Composable
fun MyListingsRoute(
    userId: String,
    onNewListing: () -> Unit,
    onEditListing: (Listing) -> Unit,
    onExistingPickups: () -> Unit,
    targetId: String? = null,
    viewModel: MyListingsViewModel = hiltViewModel()
) {
    TrackScreenView("my_listings")
    val state by viewModel.state.collectAsStateWithLifecycle()
    var showAddresses by rememberSaveable { mutableStateOf(false) }
    MyListingsScreen(
        state, viewModel::retry, onNewListing, onEditListing, onExistingPickups,
        viewModel::withdraw, viewModel::confirm, viewModel::clearPickupConfirmation,
        targetId = targetId,
        onReturnedToActive = viewModel::onReturnedToActive,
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
        PhotoSourceSheet(
            onTakePhoto = {
                showSources = false
                try {
                    camera.launch(photos.cameraUri())
                } catch (_: Exception) {
                    photos.unavailable()
                }
            },
            onChooseGallery = {
                showSources = false
                try {
                    gallery.launch(PickVisualMediaRequest(PickVisualMedia.ImageOnly))
                } catch (_: Exception) {
                    photos.unavailable()
                }
            },
            onDismiss = { showSources = false }
        )
    }
    val state by viewModel.state.collectAsStateWithLifecycle()
    var showAddresses by rememberSaveable { mutableStateOf(false) }
    var selectedId by rememberSaveable { mutableStateOf<String?>(null) }
    var edited by rememberSaveable { mutableStateOf(false) }
    var confirmDiscard by rememberSaveable { mutableStateOf(false) }
    val selected = if (selectedId == null) state.addresses.singleOrNull()
        else state.addresses.firstOrNull { it.id == selectedId }
    val busy = state.busy
    val hasChanges = edited || photo.jpeg != null || photo.processing
    fun requestBack() {
        when {
            busy -> Unit
            hasChanges -> confirmDiscard = true
            else -> onBack()
        }
    }
    LaunchedEffect(photo) {
        if (photo.jpeg != null || photo.processing) edited = true
    }
    BackHandler(enabled = busy || hasChanges) {
        if (!busy && hasChanges) confirmDiscard = true
    }
    LaunchedEffect(userId, state.approved) {
        if (state.approved) viewModel.observeAddressBook(userId)
    }
    LaunchedEffect(state.published) {
        if (state.published) {
            viewModel.resetEditor()
            edited = false
            confirmDiscard = false
            onBack()
        }
    }
    PickupScaffold(stringResource(R.string.mylistings_new_listing), if (busy) null else ::requestBack) { padding ->
        ListingForm(state, selected, photo, onChoosePhoto = { showSources = true },
            onRemovePhoto = { edited = true; photos.remove() }, onChooseAddress = { showAddresses = true },
            onPublish = viewModel::publish, onPickupChange = viewModel::clearExpiredPickupError,
            onFieldChange = { edited = true }, modifier = Modifier.padding(padding))
    }
    if (confirmDiscard) {
        DiscardChangesDialog(
            onDiscard = {
                confirmDiscard = false
                edited = false
                onBack()
            },
            onKeepEditing = { confirmDiscard = false }
        )
    }
    if (showAddresses && state.approved) BusinessAddressBook(userId, state, viewModel,
        onDismiss = { showAddresses = false }, selectedId = selected?.id, onSelect = { id ->
            if (id != selected?.id) edited = true
            selectedId = id
            showAddresses = false
        })
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PhotoSourceSheet(
    onTakePhoto: () -> Unit,
    onChooseGallery: () -> Unit,
    onDismiss: () -> Unit
) {
    FoodRescueBottomSheet(onDismiss) {
        PhotoSourceSheetContent(onTakePhoto, onChooseGallery, onDismiss)
    }
}

@Composable
internal fun PhotoSourceSheetContent(
    onTakePhoto: () -> Unit,
    onChooseGallery: () -> Unit,
    onDismiss: () -> Unit
) {
    Column(
        Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
            .padding(horizontal = Spacing.md).padding(bottom = Spacing.md),
        verticalArrangement = Arrangement.spacedBy(Spacing.md)
    ) {
        SheetHeader(stringResource(R.string.mylistings_photo_sheet_title), stringResource(R.string.mylistings_photo_sheet_close), onDismiss,
            subtitle = stringResource(R.string.mylistings_photo_sheet_subtitle))
        PhotoSourceOption(
            title = stringResource(R.string.mylistings_take_photo),
            subtitle = stringResource(R.string.mylistings_take_photo_subtitle),
            icon = Icons.Outlined.CameraAlt,
            onClick = onTakePhoto
        )
        PhotoSourceOption(
            title = stringResource(R.string.mylistings_choose_gallery),
            subtitle = stringResource(R.string.mylistings_choose_gallery_subtitle),
            icon = Icons.Outlined.PhotoLibrary,
            onClick = onChooseGallery
        )
        TextButton(onClick = onDismiss, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.common_cancel)) }
    }
}

@Composable
private fun PhotoSourceOption(
    title: String,
    subtitle: String,
    icon: ImageVector,
    onClick: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    OutlinedCard(onClick = onClick, shape = MaterialTheme.shapes.large) {
        Row(
            Modifier.fillMaxWidth().padding(Spacing.md),
            horizontalArrangement = Arrangement.spacedBy(Spacing.md),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                Modifier.size(Spacing.lg + Spacing.md)
                    .background(colors.primaryContainer, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = colors.onPrimaryContainer)
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                Text(title, style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold)
                Text(subtitle, style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant)
            }
            Icon(
                Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                contentDescription = null,
                tint = colors.onSurfaceVariant
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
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
        FoodRescueBottomSheet(onDismiss) {
            BusinessAddressBookContent(
                state = state,
                onRetry = { viewModel.observeAddressBook(userId, retry = true) },
                onAdd = { viewModel.clearAddressResult(); editing = "" },
                onEdit = { id -> viewModel.clearAddressResult(); editing = id },
                onRemove = viewModel::removePickupLocation,
                onDismiss = onDismiss,
                selectedId = selectedId,
                onSelect = onSelect
            )
        }
    }
}

@Composable
internal fun ColumnScope.BusinessAddressBookContent(
    state: MyListingsUiState,
    onRetry: () -> Unit,
    onAdd: () -> Unit,
    onEdit: (String) -> Unit,
    onRemove: (String) -> Unit,
    onDismiss: () -> Unit,
    selectedId: String? = null,
    onSelect: ((String) -> Unit)? = null
) {
    val colors = MaterialTheme.colorScheme
    val selecting = onSelect != null
    SheetHeader(stringResource(R.string.mylistings_pickup_addresses_title), stringResource(R.string.mylistings_pickup_addresses_close), onDismiss,
        modifier = Modifier.padding(horizontal = Spacing.md).padding(bottom = Spacing.md),
        subtitle = stringResource(R.string.mylistings_pickup_addresses_subtitle))
    Column(
        Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())
            .padding(horizontal = Spacing.md),
        verticalArrangement = Arrangement.spacedBy(Spacing.sm)
    ) {
        when (state.addressBookStatus) {
            PickupAddressBookStatus.Loading -> Column(
                Modifier.fillMaxWidth().padding(vertical = Spacing.lg),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(Spacing.sm)
            ) {
                CircularProgressIndicator()
                Text(stringResource(R.string.mylistings_loading_addresses), style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant)
            }
            PickupAddressBookStatus.Unavailable -> PickupError(
                stringResource(R.string.mylistings_addresses_connection_error), onRetry)
            PickupAddressBookStatus.AccessDenied -> PickupError(
                stringResource(R.string.mylistings_addresses_access_denied),
                onRetry)
            PickupAddressBookStatus.Ready -> if (state.addresses.isEmpty()) EmptyAddressBook()
        }
        state.addressError?.let { message ->
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = colors.errorContainer,
                contentColor = colors.onErrorContainer
            ) {
                Row(
                    Modifier.fillMaxWidth().padding(Spacing.md),
                    horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Outlined.ErrorOutline, contentDescription = null)
                    Text(message.asString(), style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
        if (state.addressBookStatus == PickupAddressBookStatus.Ready) {
            state.addresses.forEach { address ->
                key(address.id) {
                    BusinessAddressRow(
                        address = address,
                        selected = selecting && selectedId == address.id,
                        enabled = !state.addressBusy,
                        onSelect = onSelect?.let { select -> { select(address.id) } },
                        onEdit = { onEdit(address.id) },
                        onRemove = { onRemove(address.id) }
                    )
                }
            }
            Spacer(Modifier.height(Spacing.xs))
        }
    }
    if (state.addressBookStatus == PickupAddressBookStatus.Ready) {
        HorizontalDivider()
        PrimaryButton(
            onClick = onAdd,
            enabled = !state.addressBusy,
            modifier = Modifier.fillMaxWidth().padding(Spacing.md)
        ) {
            Icon(Icons.Default.Add, contentDescription = null)
            Spacer(Modifier.width(Spacing.sm))
            Text(stringResource(R.string.mylistings_add_pickup_address), style = MaterialTheme.typography.titleMedium)
        }
    }
}

@Composable
private fun EmptyAddressBook() {
    EmptyState(stringResource(R.string.mylistings_no_pickup_addresses_title),
        stringResource(R.string.mylistings_no_pickup_addresses_body), EmptyArt.Address)
}

@Composable
private fun BusinessAddressRow(
    address: SavedAddress,
    selected: Boolean,
    enabled: Boolean,
    onSelect: (() -> Unit)?,
    onEdit: () -> Unit,
    onRemove: () -> Unit
) {
    var menu by remember { mutableStateOf(false) }
    var confirmRemoval by rememberSaveable { mutableStateOf(false) }
    val colors = MaterialTheme.colorScheme
    OutlinedCard(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.outlinedCardColors(
            containerColor = if (selected) colors.surfaceContainerHighest else colors.surface
        )
    ) {
        Row(
            Modifier.fillMaxWidth()
                .then(
                    if (onSelect != null) Modifier.selectable(
                        selected = selected, enabled = enabled, onClick = onSelect
                    ) else Modifier
                )
                .padding(start = Spacing.md, top = Spacing.md, bottom = Spacing.md, end = Spacing.xs),
            horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                Modifier.size(Spacing.lg + Spacing.md)
                    .background(if (selected) colors.primary else colors.surfaceContainerHigh, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    if (selected) Icons.Outlined.Check else Icons.Outlined.Storefront,
                    contentDescription = null,
                    tint = if (selected) colors.onPrimary else colors.onSurface
                )
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                Text(address.displayTitle(), style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                if (address.label.isNotBlank()) {
                    Text(address.location.displayName, style = MaterialTheme.typography.bodyMedium,
                        color = colors.onSurfaceVariant, maxLines = 3, overflow = TextOverflow.Ellipsis)
                }
                if (selected) Text(stringResource(R.string.common_selected), style = MaterialTheme.typography.labelMedium,
                    color = colors.primary)
            }
            Box {
                IconButton(onClick = { menu = true }, enabled = enabled) {
                    Icon(Icons.Outlined.MoreVert, contentDescription = stringResource(R.string.common_manage_address, address.displayTitle()))
                }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.common_edit)) },
                        leadingIcon = { Icon(Icons.Outlined.Edit, contentDescription = null) },
                        onClick = { menu = false; onEdit() }
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.common_remove)) },
                        leadingIcon = { Icon(Icons.Outlined.DeleteOutline, contentDescription = null) },
                        onClick = { menu = false; confirmRemoval = true }
                    )
                }
            }
        }
    }
    if (confirmRemoval) {
        RemoveAddressDialog(
            address = address,
            onDismiss = { confirmRemoval = false },
            onRemove = onRemove,
            enabled = enabled
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun MyListingsScreen(
    state: MyListingsUiState,
    onRetry: () -> Unit,
    onNewListing: () -> Unit,
    onEditListing: (Listing) -> Unit,
    onExistingPickups: () -> Unit,
    onWithdraw: (Listing) -> Unit,
    onConfirm: (Listing, String) -> Unit,
    onOpenConfirmation: () -> Unit,
    onAddresses: () -> Unit,
    onLoadListingPickupAddress: (listingId: String, retry: Boolean) -> Unit,
    targetId: String?,
    onReturnedToActive: () -> Unit = {}
) {
    var pendingWithdrawalId by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingReservationId by rememberSaveable { mutableStateOf<String?>(null) }
    var past by rememberSaveable { mutableStateOf(false) }
    val activeList = rememberLazyListState()
    val pastList = rememberLazyListState()
    val context = LocalContext.current
    val itemUnavailable = stringResource(R.string.claims_item_unavailable)
    val ready = !state.loading && !state.loadError
    val canPublish = ready && state.approved
    var handled by rememberSaveable(targetId) { mutableStateOf(false) }
    LaunchedEffect(targetId, ready, state.returnToActive) {
        if (state.returnToActive) {
            past = false
            activeList.requestScrollToItem(0)
            handled = true
            onReturnedToActive()
        } else if (ready && targetId != null && !handled) {
            val activeIndex = state.active.indexOfFirst { it.id == targetId }
            val pastIndex = state.past.indexOfFirst { it.id == targetId }
            if (activeIndex >= 0 || pastIndex >= 0) {
                past = pastIndex >= 0
                val index = if (past) pastIndex else activeIndex
                (if (past) pastList else activeList).requestScrollToItem(index + 1)
            } else Toast.makeText(context, itemUnavailable, Toast.LENGTH_SHORT).show()
            handled = true
        }
    }
    PickupScaffold(stringResource(R.string.mylistings_title), onBack = null, actions = {
        if (canPublish) IconButton(onClick = onAddresses) {
            Icon(Icons.Outlined.LocationOn, stringResource(R.string.profile_pickup_addresses))
        }
    }, floatingActionButton = {
        if (canPublish) ExtendedFloatingActionButton(
            onClick = { if (!state.busy) onNewListing() },
            modifier = Modifier.semantics { if (state.busy) disabled() }
        ) {
            Icon(Icons.Default.Add, null)
            Spacer(Modifier.width(Spacing.sm))
            Text(stringResource(R.string.mylistings_new_listing))
        }
    }) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            PrimaryTabRow(selectedTabIndex = if (past) 1 else 0) {
                Tab(selected = !past, onClick = { past = false }, text = {
                    Text(if (ready) stringResource(R.string.mylistings_active_count, state.active.size)
                    else stringResource(R.string.mylistings_active))
                })
                Tab(selected = past, onClick = { past = true }, text = { Text(stringResource(R.string.mylistings_past)) })
            }
            val listings = if (past) state.past else state.active
            LazyColumn(
                state = if (past) pastList else activeList,
                modifier = Modifier.fillMaxSize().fadeOnChange(past),
                contentPadding = PaddingValues(start = Spacing.md, end = Spacing.md,
                    bottom = if (canPublish) Spacing.lg * 4 else Spacing.md),
                verticalArrangement = Arrangement.spacedBy(Spacing.md)
            ) {
                when {
                    state.loading -> item { CircularProgressIndicator(Modifier.padding(Spacing.md)) }
                    state.loadError -> item { PickupError(stringResource(R.string.mylistings_load_error), onRetry) }
                    else -> {
                        // One header keeps inbox offsets stable as account actions change.
                        item {
                            Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                                if (!state.approved) Text(
                                    stringResource(R.string.mylistings_approval_required),
                                    Modifier.padding(top = Spacing.md)
                                )
                                if (state.hasExistingPickups) TextButton(onClick = onExistingPickups) {
                                    Text(stringResource(R.string.mylistings_existing_pickups))
                                }
                                state.actionError?.let { Text(it.asString(), color = MaterialTheme.colorScheme.error) }
                            }
                        }
                        if (listings.isEmpty()) item {
                            if (past) EmptyState(stringResource(R.string.mylistings_past_empty_title),
                                stringResource(R.string.mylistings_past_empty_body), EmptyArt.Completed)
                            else EmptyState(stringResource(R.string.mylistings_active_empty_title),
                                if (canPublish) stringResource(R.string.mylistings_active_empty_body) else null, EmptyArt.OpenBox)
                        }
                        items(listings, key = { it.id }) { listing ->
                            LaunchedEffect(listing.id) { onLoadListingPickupAddress(listing.id, false) }
                            val reservationId = listing.activeReservationId
                            BusinessListingCard(
                                listing, state.now, state.listingPickupAddresses[listing.id],
                                modifier = Modifier.animateItem(placementSpec = tween(MoveMillis)),
                                onRetry = { onLoadListingPickupAddress(listing.id, true) }
                            ) {
                                if (listing.isAvailable(state.now)) {
                                    FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                                        if (canPublish && listing.canEdit(state.now)) {
                                            OutlinedButton(enabled = !state.busy, onClick = { onEditListing(listing) }) {
                                                Icon(Icons.Outlined.Edit, contentDescription = null)
                                                Spacer(Modifier.width(Spacing.xs))
                                                Text(stringResource(R.string.mylistings_edit_listing))
                                            }
                                        }
                                        TextButton(enabled = !state.busy, onClick = {
                                            pendingWithdrawalId = listing.id
                                        }) { Text(stringResource(R.string.mylistings_withdraw_listing)) }
                                    }
                                } else if (reservationId != null && listing.canConfirmPickup(state.now) &&
                                    state.pickupConfirmation?.let { it.reservationId == reservationId && it.error == null } != true
                                ) {
                                    PrimaryButton(enabled = !state.busy, onClick = {
                                        onOpenConfirmation()
                                        pendingReservationId = reservationId
                                    }) { Text(stringResource(R.string.mylistings_confirm_pickup)) }
                                }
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
            title = { Text(stringResource(R.string.mylistings_withdraw_title)) },
            text = { Text(stringResource(R.string.mylistings_withdraw_body, withdrawal.title)) },
            confirmButton = {
                DestructiveDialogButtons(
                    confirmLabel = stringResource(R.string.mylistings_withdraw_confirm),
                    confirmEnabled = !state.busy,
                    onConfirm = {
                        pendingWithdrawalId = null
                        onWithdraw(withdrawal)
                    },
                    onCancel = { pendingWithdrawalId = null }
                )
            }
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
    error: UiText?,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var code by remember { mutableStateOf("") }
    val pickupCodeDescription = stringResource(R.string.mylistings_pickup_code)
    val focus = remember { FocusRequester() }
    var focused by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = { Text(stringResource(R.string.mylistings_confirm_pickup)) },
        text = {
            LaunchedEffect(error, busy) {
                if (!busy) {
                    if (error != null) code = ""
                    focus.requestFocus()
                }
            }
            Column(Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                Text(stringResource(R.string.mylistings_confirm_pickup_hint))
                BasicTextField(
                    // Keep the cursor aligned with the next box even after tapping the row.
                    value = TextFieldValue(code, selection = TextRange(code.length)),
                    onValueChange = { code = it.text.filter { digit -> digit in '0'..'9' }.take(6) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    enabled = !busy,
                    modifier = Modifier.fillMaxWidth().focusRequester(focus)
                        .onFocusChanged { focused = it.isFocused }
                        .semantics { contentDescription = pickupCodeDescription },
                    decorationBox = { input ->
                        Box {
                            Row(Modifier.fillMaxWidth().clearAndSetSemantics {},
                                horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                                repeat(6) { index ->
                                    val current = focused && index == code.length
                                    val colors = MaterialTheme.colorScheme
                                    Box(Modifier.weight(1f).border(
                                        if (current) TextFieldDefaults.FocusedIndicatorThickness
                                        else TextFieldDefaults.UnfocusedIndicatorThickness,
                                        if (current) colors.primary else colors.outline,
                                        MaterialTheme.shapes.small
                                    ).padding(vertical = Spacing.sm), contentAlignment = Alignment.Center) {
                                        Text(code.getOrNull(index)?.toString() ?: " ",
                                            style = MaterialTheme.typography.titleLarge, maxLines = 1)
                                    }
                                }
                            }
                            Box(Modifier.matchParentSize().alpha(0f)) { input() }
                        }
                    }
                )
                error?.let { Text(it.asString(), color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            TextButton(enabled = !busy && code.length == 6, onClick = { onConfirm(code) }) {
                Text(stringResource(if (busy) R.string.mylistings_confirming else R.string.mylistings_confirm))
            }
        },
        dismissButton = { TextButton(enabled = !busy, onClick = onDismiss) { Text(stringResource(R.string.common_cancel)) } }
    )
}

@Composable
internal fun FormSection(
    title: String,
    required: Boolean = false,
    content: @Composable ColumnScope.() -> Unit
) {
    OutlinedCard(shape = MaterialTheme.shapes.large) {
        Column(Modifier.fillMaxWidth().padding(Spacing.md),
            verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
            Text(
                if (required) requiredLabel(title) else AnnotatedString(title),
                Modifier.semantics { heading() }, style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary
            )
            content()
        }
    }
}

@Composable
internal fun PhotoField(
    photo: PhotoDraft,
    enabled: Boolean,
    onChoosePhoto: () -> Unit,
    onRemovePhoto: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            Text(stringResource(R.string.mylistings_photo_section), style = MaterialTheme.typography.titleSmall)
            Text(stringResource(R.string.mylistings_photo_note),
                style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
        }
        if (photo.preview != null) {
            Box(
                Modifier.fillMaxWidth().aspectRatio(16f / 9f)
                    .clip(MaterialTheme.shapes.medium).background(colors.surfaceContainerHigh),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    photo.preview.asImageBitmap(), stringResource(R.string.common_food_photo_preview),
                    Modifier.matchParentSize(), contentScale = ContentScale.Crop
                )
                if (photo.processing) {
                    Box(
                        Modifier.matchParentSize().background(colors.scrim.copy(alpha = 0.35f)),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = colors.onPrimary)
                    }
                } else if (enabled) {
                    Surface(
                        onClick = onRemovePhoto,
                        shape = CircleShape,
                        shadowElevation = Spacing.xs,
                        modifier = Modifier.align(Alignment.TopEnd).padding(Spacing.sm)
                    ) {
                        Icon(
                            Icons.Outlined.DeleteOutline, stringResource(R.string.common_remove_photo),
                            Modifier.padding(Spacing.sm + Spacing.xs), tint = colors.onSurface
                        )
                    }
                }
            }
            if (photo.processing) {
                Text(stringResource(R.string.common_photo_preparing), style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant)
            } else {
                OutlinedButton(
                    shape = MaterialTheme.shapes.large,
                    onClick = onChoosePhoto,
                    enabled = enabled,
                    modifier = Modifier.fillMaxWidth().heightIn(min = Dimensions.primaryAction)
                ) {
                    Icon(Icons.Outlined.AddAPhoto, contentDescription = null)
                    Spacer(Modifier.width(Spacing.sm))
                    Text(stringResource(R.string.mylistings_replace_photo))
                }
            }
        } else if (photo.processing) {
            OutlinedCard(
                shape = MaterialTheme.shapes.medium,
                colors = CardDefaults.outlinedCardColors(containerColor = colors.surfaceContainerLow),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    Modifier.fillMaxWidth().heightIn(min = Spacing.lg * 6).padding(Spacing.md),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    CircularProgressIndicator()
                    Spacer(Modifier.height(Spacing.sm))
                    Text(stringResource(R.string.common_photo_preparing), style = MaterialTheme.typography.bodyMedium,
                        color = colors.onSurfaceVariant)
                }
            }
        } else {
            val contentColor = if (enabled) colors.onSurfaceVariant else colors.onSurfaceVariant.copy(alpha = 0.38f)
            OutlinedCard(
                onClick = onChoosePhoto,
                enabled = enabled,
                shape = MaterialTheme.shapes.medium,
                colors = CardDefaults.outlinedCardColors(containerColor = colors.surfaceContainerLow),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    Modifier.fillMaxWidth().heightIn(min = Spacing.lg * 6).padding(Spacing.md),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Box(
                        Modifier.size(Spacing.lg + Spacing.md)
                            .background(colors.surfaceContainerHigh, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Outlined.CameraAlt, contentDescription = null,
                            tint = contentColor)
                    }
                    Spacer(Modifier.height(Spacing.sm))
                    Text(
                        stringResource(R.string.common_add_photo),
                        style = MaterialTheme.typography.titleSmall,
                        color = contentColor
                    )
                }
            }
        }
        photo.error?.let { message ->
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = colors.errorContainer,
                contentColor = colors.onErrorContainer
            ) {
                Row(
                    Modifier.fillMaxWidth().padding(Spacing.md),
                    horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Outlined.ErrorOutline, contentDescription = null)
                    Text(message.asString(), style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
    }
}

@Composable
private fun requiredLabel(label: String): AnnotatedString {
    val marker = stringResource(R.string.common_required_marker)
    val markerColor = MaterialTheme.colorScheme.error
    return buildAnnotatedString {
        append(label)
        append(' ')
        withStyle(SpanStyle(color = markerColor)) { append(marker) }
    }
}

@Composable
private fun highlightRequiredMarkers(template: String): AnnotatedString {
    val marker = stringResource(R.string.common_required_marker)
    val markerColor = MaterialTheme.colorScheme.error
    return buildAnnotatedString {
        var start = 0
        while (true) {
            val index = template.indexOf(marker, start)
            if (index < 0) {
                append(template.substring(start))
                break
            }
            append(template.substring(start, index))
            withStyle(SpanStyle(color = markerColor)) { append(marker) }
            start = index + marker.length
        }
    }
}

@Composable
private fun fieldLabel(label: String, required: Boolean): AnnotatedString =
    if (required) requiredLabel(label) else AnnotatedString(label)

@Composable
internal fun FoodDetailsFields(
    title: String,
    description: String,
    category: Category,
    enabled: Boolean,
    onTitle: (String) -> Unit,
    onDescription: (String) -> Unit,
    onCategory: (Category) -> Unit,
    markRequired: Boolean = false,
    titleError: String? = null,
    descriptionError: String? = null
) {
    OutlinedTextField(
        title, onTitle, Modifier.fillMaxWidth(), enabled = enabled,
        label = { Text(fieldLabel(stringResource(R.string.mylistings_food_name), markRequired)) },
        isError = titleError != null,
        supportingText = titleError?.let { error -> { Text(error) } },
        singleLine = true
    )
    OutlinedTextField(
        description, onDescription, Modifier.fillMaxWidth(), enabled = enabled,
        label = { Text(fieldLabel(stringResource(R.string.common_description), markRequired)) },
        isError = descriptionError != null,
        supportingText = descriptionError?.let { error -> { Text(error) } },
        minLines = 2
    )
    val categoryLabels = Category.entries.map { stringResource(it.labelRes()) }
    CategorySelector(
        label = stringResource(R.string.common_category),
        options = categoryLabels,
        selected = stringResource(category.labelRes()),
        onSelect = { label ->
            val selected = categoryLabels.indexOf(label)
            if (enabled && selected >= 0) onCategory(Category.entries[selected])
        },
        required = markRequired
    )
}

@Composable
internal fun ListingForm(
    state: MyListingsUiState,
    address: SavedAddress?,
    photo: PhotoDraft,
    onChoosePhoto: () -> Unit,
    onRemovePhoto: () -> Unit,
    onChooseAddress: () -> Unit,
    onPublish: (String, String, Category, String, LocalDateTime?, LocalDateTime, String, ByteArray?) -> PickupPublishResult,
    onPickupChange: () -> Unit,
    onFieldChange: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    var title by rememberSaveable { mutableStateOf("") }
    var description by rememberSaveable { mutableStateOf("") }
    var pickupInstructions by rememberSaveable { mutableStateOf("") }
    var category by rememberSaveable { mutableStateOf(Category.Bakery) }
    var pickup by rememberSaveable {
        mutableStateOf<PickupWindowSelection?>(defaultPickupWindow(LocalDateTime.now()))
    }
    var submitted by rememberSaveable { mutableStateOf(false) }
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val enabled = !state.busy && state.approved
    val titleInvalid = title.trim().length !in 1..MAX_LISTING_TITLE_LENGTH
    val descriptionInvalid = description.trim().length !in 1..MAX_LISTING_DESCRIPTION_LENGTH
    val instructionsTooLong = pickupInstructions.trim().length > MAX_PICKUP_INSTRUCTIONS_LENGTH
    val titleError = if (submitted && titleInvalid) stringResource(R.string.listing_validation_title) else null
    val descriptionError = if (submitted && descriptionInvalid) stringResource(R.string.listing_validation_description) else null
    val addressError = if (submitted && address == null) stringResource(R.string.listing_validation_address) else null
    val pickupError = if (submitted && pickup == null) stringResource(R.string.listing_validation_expired_pickup) else null
    LazyColumn(
        state = listState,
        modifier = modifier.fillMaxSize().imePadding(),
        contentPadding = PaddingValues(Spacing.md),
        verticalArrangement = Arrangement.spacedBy(Spacing.md)
    ) {
        item {
            Text(
                highlightRequiredMarkers(stringResource(R.string.mylistings_required_legend)),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        item {
            FormSection(stringResource(R.string.common_food_details)) {
                PhotoField(photo, enabled, onChoosePhoto, onRemovePhoto)
                FoodDetailsFields(
                    title, description, category, enabled,
                    onTitle = { title = it; onFieldChange() },
                    onDescription = { description = it; onFieldChange() },
                    onCategory = { category = it; onFieldChange() },
                    markRequired = true,
                    titleError = titleError,
                    descriptionError = descriptionError
                )
            }
        }
        item {
            FormSection(stringResource(R.string.common_pickup_address), required = true) {
                Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                    address?.let {
                        Text(it.location.displayName, style = MaterialTheme.typography.titleSmall)
                    }
                    Text(
                        stringResource(R.string.mylistings_pickup_address_note),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    TextButton(onClick = onChooseAddress, enabled = enabled) {
                        Text(stringResource(if (address == null) R.string.mylistings_choose_pickup_address else R.string.mylistings_change_pickup_address))
                    }
                    addressError?.let {
                        Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                    }
                }
                OutlinedTextField(
                    value = pickupInstructions,
                    onValueChange = { pickupInstructions = it; onFieldChange() },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = enabled,
                    label = { Text(stringResource(R.string.mylistings_pickup_instructions)) },
                    placeholder = { Text(stringResource(R.string.mylistings_instructions_placeholder)) },
                    supportingText = if (instructionsTooLong) {
                        {
                            Text(
                                stringResource(
                                    R.string.mylistings_instructions_length_error,
                                    MAX_PICKUP_INSTRUCTIONS_LENGTH
                                )
                            )
                        }
                    } else null,
                    isError = instructionsTooLong,
                    maxLines = 4
                )
            }
        }
        item {
            FormSection(stringResource(R.string.common_pickup_time), required = true) {
                PickupWindowEditor(
                    pickup, Instant.ofEpochMilli(state.now).atZone(ZoneId.systemDefault()).toLocalDateTime(),
                    enabled, onChange = {
                        pickup = it
                        onPickupChange()
                        onFieldChange()
                    }
                )
                pickupError?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }
            }
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                state.actionError?.let { Text(it.asString(), color = MaterialTheme.colorScheme.error) }
                if (!state.approved) Text(stringResource(R.string.mylistings_not_approved))
                PrimaryButton(
                    modifier = Modifier.fillMaxWidth(),
                    enabled = enabled && !photo.processing,
                    onClick = {
                        submitted = true
                        val firstInvalid = when {
                            titleInvalid || descriptionInvalid -> 1
                            address == null || instructionsTooLong -> 2
                            pickup == null -> 3
                            else -> null
                        }
                        if (firstInvalid != null) {
                            scope.launch { listState.animateScrollToItem(firstInvalid) }
                        } else {
                            val window = pickup
                            if (address != null && window != null) {
                                val result = onPublish(
                                    title, description, category, address.id, window.start, window.end,
                                    pickupInstructions, photo.jpeg
                                )
                                if (result == PickupPublishResult.DeadlineExpired) {
                                    pickup = null
                                    scope.launch { listState.animateScrollToItem(3) }
                                }
                            }
                        }
                    }
                ) {
                    Text(stringResource(if (state.busy) R.string.mylistings_publishing else R.string.mylistings_publish))
                }
            }
        }
    }
}

@Composable
private fun previewMyListings(state: MyListingsUiState) {
    FoodRescueTheme {
        MyListingsScreen(state, {}, {}, {}, {}, {}, { _, _ -> }, {}, {}, { _, _ -> }, targetId = null)
    }
}

@PreviewLightDark
@Composable
private fun MyListingsPreview() {
    val bread = Listing("1", "Fresh rye bread", "Bakery", null, Category.Bakery, 30, "")
    val meal = bread.copy(id = "2", title = "Vegetable pilaf", category = Category.Meals,
        status = ListingStatus.Reserved, activeReservationId = "r")
    previewMyListings(MyListingsUiState(loading = false, approved = true, listings = listOf(meal, bread),
        listingPickupAddresses = listOf(meal, bread).associate {
            it.id to ListingPickupAddressState.Ready("82 Abay Avenue, Almaty")
        }))
}

@PreviewLightDark
@Composable
private fun EmptyListingsPreview() {
    previewMyListings(MyListingsUiState(loading = false, approved = true))
}

@PreviewLightDark
@Composable
private fun ConfirmPickupPreview() {
    FoodRescueTheme { ConfirmPickupDialog(false, null, {}, {}) }
}

@Composable
private fun previewAddressBook(state: MyListingsUiState, selectedId: String? = null) {
    FoodRescueTheme {
        Surface(Modifier.height(520.dp), color = MaterialTheme.colorScheme.surface) {
            Column(Modifier.fillMaxSize()) {
                BusinessAddressBookContent(
                    state = state,
                    onRetry = {},
                    onAdd = {},
                    onEdit = {},
                    onRemove = {},
                    onDismiss = {},
                    selectedId = selectedId,
                    onSelect = if (selectedId != null) ({}) else null
                )
            }
        }
    }
}

@PreviewLightDark
@Composable
private fun PickupAddressesPreview() {
    val addresses = listOf(
        SavedAddress("1", LocationData(43.24, 76.89, "82 Abay Avenue, Almaty"), "Golden Crumb Bakery"),
        SavedAddress("2", LocationData(43.25, 76.93, "15 Dostyk Avenue, Almaty"), "")
    )
    previewAddressBook(MyListingsUiState(approved = true, addresses = addresses,
        addressBookStatus = PickupAddressBookStatus.Ready))
}

@PreviewLightDark
@Composable
private fun SelectedPickupAddressPreview() {
    val addresses = listOf(
        SavedAddress("1", LocationData(43.24, 76.89, "82 Abay Avenue, Almaty"), "Golden Crumb Bakery")
    )
    previewAddressBook(MyListingsUiState(approved = true, addresses = addresses,
        addressBookStatus = PickupAddressBookStatus.Ready), selectedId = "1")
}

@PreviewLightDark
@Composable
private fun EmptyPickupAddressesPreview() {
    previewAddressBook(MyListingsUiState(approved = true,
        addressBookStatus = PickupAddressBookStatus.Ready))
}

@PreviewLightDark
@Composable
private fun LoadingPickupAddressesPreview() {
    previewAddressBook(MyListingsUiState(approved = true))
}

@PreviewLightDark
@Composable
private fun PickupAddressesErrorPreview() {
    previewAddressBook(MyListingsUiState(approved = true,
        addressBookStatus = PickupAddressBookStatus.Unavailable))
}

@PreviewLightDark
@Composable
private fun PhotoSourceSheetPreview() {
    FoodRescueTheme {
        Surface(color = MaterialTheme.colorScheme.surface) {
            PhotoSourceSheetContent({}, {}, {})
        }
    }
}

@PreviewLightDark
@Composable
private fun EmptyPhotoFieldPreview() {
    FoodRescueTheme {
        Surface(color = MaterialTheme.colorScheme.surface) {
            Column(Modifier.fillMaxWidth().padding(Spacing.md)) {
                PhotoField(PhotoDraft(), true, {}, {})
            }
        }
    }
}

@PreviewLightDark
@Composable
private fun SelectedPhotoFieldPreview() {
    val preview = Bitmap.createBitmap(160, 90, Bitmap.Config.ARGB_8888).apply {
        eraseColor(0xFFF4A261.toInt())
    }
    FoodRescueTheme {
        Surface(color = MaterialTheme.colorScheme.surface) {
            Column(Modifier.fillMaxWidth().padding(Spacing.md)) {
                PhotoField(PhotoDraft(preview = preview), true, {}, {})
            }
        }
    }
}

@PreviewLightDark
@Composable
private fun ProcessingPhotoFieldPreview() {
    FoodRescueTheme {
        Surface(color = MaterialTheme.colorScheme.surface) {
            Column(Modifier.fillMaxWidth().padding(Spacing.md)) {
                PhotoField(PhotoDraft(processing = true), true, {}, {})
            }
        }
    }
}

@PreviewLightDark
@Composable
private fun PhotoFieldErrorPreview() {
    FoodRescueTheme {
        Surface(color = MaterialTheme.colorScheme.surface) {
            Column(Modifier.fillMaxWidth().padding(Spacing.md)) {
                PhotoField(
                    PhotoDraft(error = UiText.res(R.string.photo_read_error)),
                    true, {}, {}
                )
            }
        }
    }
}
