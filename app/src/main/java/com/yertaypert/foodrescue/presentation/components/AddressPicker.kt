package com.yertaypert.foodrescue.presentation.components
import androidx.compose.ui.res.stringResource
import com.yertaypert.foodrescue.R
import com.yertaypert.foodrescue.presentation.util.asString

import android.Manifest
import android.app.Activity
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.yertaypert.foodrescue.domain.location.SavedAddress
import com.yertaypert.foodrescue.domain.model.LocationData
import com.yertaypert.foodrescue.presentation.theme.Spacing
import com.yertaypert.foodrescue.presentation.util.UiText
import java.util.UUID

@Composable
internal fun AddressPicker(
    existing: SavedAddress?,
    business: Boolean,
    onSave: (LocationData, String) -> Unit,
    onDismiss: () -> Unit,
    saving: Boolean = false,
    saveError: UiText? = null,
    viewModel: AddressPickerViewModel = hiltViewModel()
) {
    val session = rememberSaveable { UUID.randomUUID().toString() }
    val activity = LocalContext.current as? Activity
    var initialized by remember(session) { mutableStateOf(false) }
    DisposableEffect(session, viewModel) {
        viewModel.open(session, existing, business)
        initialized = true
        onDispose { if (activity?.isChangingConfigurations != true) viewModel.close() }
    }
    if (!initialized) return
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val draft = uiState.draft
    var searching by rememberSaveable { mutableStateOf(false) }
    var expanded by rememberSaveable { mutableStateOf(false) }
    var label by rememberSaveable { mutableStateOf(existing?.label.orEmpty()) }
    var custom by rememberSaveable { mutableStateOf(!label.equals("Home", true) && !label.equals("Work", true)) }
    var mapFailed by remember { mutableStateOf(false) }
    var attempt by remember { mutableIntStateOf(0) }
    val permission = Manifest.permission.ACCESS_COARSE_LOCATION
    val context = LocalContext.current
    val request = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        if (it) viewModel.locate() else viewModel.permissionDenied()
    }
    fun back() {
        if (saving) return
        when {
            searching -> { searching = false; viewModel.clearSearch() }
            expanded -> expanded = false
            else -> onDismiss()
        }
    }
    Dialog(
        onDismissRequest = ::back,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surfaceContainer) {
            Box(Modifier.fillMaxSize().safeDrawingPadding().imePadding()) {
                BoxWithConstraints(Modifier.fillMaxSize()) {
                    val panelLimit = if (expanded) maxHeight else maxHeight * 0.55f
                    val background = if (searching) Modifier.clearAndSetSemantics {} else Modifier
                    Column(background.fillMaxSize()) {
                        Box(Modifier.fillMaxWidth().weight(1f)) {
                            if (mapFailed) {
                                Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(stringResource(R.string.address_map_failed))
                                    TextButton(onClick = { attempt++; mapFailed = false }) { Text(stringResource(R.string.address_retry_map)) }
                                }
                            } else key(attempt) {
                                AddressMap(
                                    position = draft.position,
                                    cameraRequest = draft.cameraRequest,
                                    usesGeoapify = viewModel.usesGeoapify,
                                    onMoving = viewModel::moving,
                                    onIdle = viewModel::settled,
                                    onError = {
                                        mapFailed = true
                                        if (draft.moving) viewModel.settled(draft.position)
                                    },
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                            Row(
                                Modifier.fillMaxWidth().padding(Spacing.md),
                                horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(onClick = ::back, enabled = !saving, shape = CircleShape, shadowElevation = Spacing.xs) {
                                    Icon(Icons.AutoMirrored.Outlined.ArrowBack, stringResource(R.string.common_back), Modifier.padding(Spacing.sm + Spacing.xs))
                                }
                                Surface(
                                    onClick = { searching = true },
                                    enabled = !saving,
                                    modifier = Modifier.weight(1f),
                                    shape = CircleShape,
                                    shadowElevation = Spacing.xs
                                ) {
                                    Row(Modifier.padding(horizontal = Spacing.md, vertical = Spacing.sm + Spacing.xs),
                                        horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                                        Icon(Icons.Outlined.Search, null)
                                        Text(stringResource(R.string.address_search_placeholder), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                            }
                            if (!mapFailed) Surface(
                                onClick = {
                                    if (ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED)
                                        viewModel.locate() else request.launch(permission)
                                },
                                enabled = !saving && !draft.locating && !draft.moving,
                                modifier = Modifier.align(Alignment.BottomEnd).padding(Spacing.md),
                                shape = CircleShape,
                                shadowElevation = Spacing.xs
                            ) {
                                Box(Modifier.padding(Spacing.sm + Spacing.xs)) {
                                    if (draft.locating) CircularProgressIndicator(Modifier.size(Spacing.lg))
                                    else Icon(Icons.Outlined.MyLocation, stringResource(R.string.address_center_current))
                                }
                            }
                            if (saving) Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.scrim.copy(alpha = 0.2f)) {}
                        }
                        AddressPanel(
                            modifier = Modifier.fillMaxWidth().heightIn(max = panelLimit),
                            draft = draft, business = business, saving = saving, saveError = saveError,
                            expanded = expanded, onExpand = { expanded = it },
                            label = label, onLabel = { label = it },
                            custom = custom, onCustom = { custom = it },
                            onAddress = viewModel::editAddress, onRetry = viewModel::retryPin,
                            onConfirm = { onSave(draft.location(), label.trim()) },
                            usesGeoapify = viewModel.usesGeoapify
                        )
                    }
                }
                if (searching) AddressSearchOverlay(viewModel, uiState.results, onBack = ::back) { match ->
                    viewModel.select(match)
                    searching = false
                    expanded = false
                }
            }
        }
    }
}

@Composable
private fun AddressPanel(
    modifier: Modifier,
    draft: AddressDraft,
    business: Boolean,
    saving: Boolean,
    saveError: UiText?,
    expanded: Boolean,
    onExpand: (Boolean) -> Unit,
    label: String,
    onLabel: (String) -> Unit,
    custom: Boolean,
    onCustom: (Boolean) -> Unit,
    onAddress: (String) -> Unit,
    onRetry: () -> Unit,
    onConfirm: () -> Unit,
    usesGeoapify: Boolean
) {
    val keyboard = LocalSoftwareKeyboardController.current
    val density = LocalDensity.current
    val threshold = with(density) { Spacing.lg.toPx() }
    // Keep the map viewport and pin steady while the previous address is being replaced.
    var panelHeight by remember { mutableIntStateOf(0) }
    val pending = draft.moving || draft.lookingUp
    val panelSize = if (pending && panelHeight > 0) {
        Modifier.height(with(density) { panelHeight.toDp() })
    } else Modifier.onSizeChanged { panelHeight = it.height }
    var drag by remember { mutableFloatStateOf(0f) }
    fun expand(open: Boolean) {
        keyboard?.hide()
        onExpand(open)
    }
    Surface(
        modifier = modifier.animateContentSize().then(panelSize),
        shape = MaterialTheme.shapes.extraLarge.copy(bottomStart = CornerSize(0),
            bottomEnd = CornerSize(0)),
        shadowElevation = Spacing.sm
    ) {
        Column(Modifier.padding(horizontal = Spacing.md)) {
            Row(
                Modifier.fillMaxWidth().draggable(
                    state = rememberDraggableState { drag += it },
                    orientation = Orientation.Vertical,
                    onDragStarted = { drag = 0f },
                    onDragStopped = { if (kotlin.math.abs(drag) > threshold) expand(drag < 0) }
                ),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(stringResource(if (business) R.string.address_form_business else R.string.address_form_personal),
                    Modifier.weight(1f), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                IconButton(onClick = { expand(!expanded) }) {
                    if (expanded) Icon(Icons.Outlined.ExpandMore, stringResource(R.string.address_collapse_details))
                    else Icon(Icons.Outlined.ExpandLess, stringResource(R.string.address_expand_details))
                }
            }
            Column(
                Modifier.weight(1f, fill = pending && panelHeight > 0).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(Spacing.sm)
            ) {
                when {
                    draft.moving -> Text(stringResource(R.string.address_release_map))
                    draft.lookingUp -> LinearProgressIndicator(Modifier.fillMaxWidth())
                    draft.pinError != null -> {
                        Text(draft.pinError.asString(), color = MaterialTheme.colorScheme.error)
                        TextButton(onClick = onRetry) { Text(stringResource(R.string.address_retry_lookup)) }
                    }
                    !draft.resolved -> Text(stringResource(R.string.address_search_prompt))
                    else -> {
                        if (draft.approximate) Text(
                            stringResource(if (business) R.string.address_approximate_business
                                else R.string.address_approximate_personal),
                            style = MaterialTheme.typography.bodyMedium
                        )
                        if (expanded) {
                            OutlinedTextField(draft.address, onAddress, Modifier.fillMaxWidth(), enabled = !saving,
                                label = { Text(stringResource(if (business) R.string.address_street_label else R.string.address_label)) })
                        } else Row(verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                            Icon(Icons.Outlined.LocationOn, null, tint = MaterialTheme.colorScheme.primary)
                            Text(draft.address.ifBlank { stringResource(if (business) R.string.address_street_placeholder else R.string.address_enter_placeholder) },
                                Modifier.weight(1f), style = MaterialTheme.typography.titleMedium,
                                maxLines = 2, overflow = TextOverflow.Ellipsis)
                            IconButton(onClick = { expand(true) }, enabled = !saving) {
                                Icon(Icons.Outlined.Edit, stringResource(R.string.address_edit))
                            }
                        }
                        draft.alias?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                    }
                }
                draft.locationError?.let { Text(it.asString(), color = MaterialTheme.colorScheme.error) }
                if (draft.resolved && !draft.moving) {
                    AddressLabels(business, label, !saving, onLabel, custom, onCustom, onExpand)
                }
                saveError?.let { Text(it.asString(), color = MaterialTheme.colorScheme.error) }
                AddressCredits(usesGeoapify, map = true)
            }
            PrimaryButton(
                onClick = onConfirm,
                enabled = !saving && draft.canSave(business),
                modifier = Modifier.fillMaxWidth().padding(vertical = Spacing.sm)
            ) {
                Text(stringResource(if (saving) R.string.common_saving else R.string.address_confirm), style = MaterialTheme.typography.titleMedium)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AddressLabels(
    business: Boolean,
    label: String,
    enabled: Boolean,
    onLabel: (String) -> Unit,
    custom: Boolean,
    onCustom: (Boolean) -> Unit,
    onExpand: (Boolean) -> Unit
) {
    if (!business) {
        Text(stringResource(R.string.address_save_as), style = MaterialTheme.typography.labelLarge)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            val homeLabel = stringResource(R.string.address_label_home)
            val workLabel = stringResource(R.string.address_label_work)
            val otherLabel = stringResource(R.string.address_label_other)
            listOf(homeLabel to Icons.Outlined.Home, workLabel to Icons.Outlined.WorkOutline,
                otherLabel to Icons.Outlined.LocationOn).forEach { (name, icon) ->
                val other = name == otherLabel
                FilterChip(
                    selected = if (other) custom else !custom && label.equals(name, true),
                    onClick = {
                        if (other) {
                            if (!custom) onLabel("")
                            onExpand(true)
                        } else onLabel(if (name == homeLabel) "Home" else "Work")
                        onCustom(other)
                    },
                    enabled = enabled,
                    label = { Text(name) },
                    leadingIcon = { Icon(icon, null, Modifier.size(Spacing.md)) }
                )
            }
        }
    }
    if (business || custom) {
        OutlinedTextField(label, { if (it.length <= 60) onLabel(it) },
            Modifier.fillMaxWidth(), singleLine = true, enabled = enabled,
            label = { Text(stringResource(if (business) R.string.address_location_name else R.string.address_label_optional)) })
    }
}
