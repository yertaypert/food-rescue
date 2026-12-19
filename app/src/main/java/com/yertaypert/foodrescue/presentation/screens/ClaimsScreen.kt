package com.yertaypert.foodrescue.presentation.screens
import androidx.compose.ui.res.stringResource
import com.yertaypert.foodrescue.R
import com.yertaypert.foodrescue.presentation.util.asString

import android.widget.Toast
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.yertaypert.foodrescue.domain.model.PickupAddress
import com.yertaypert.foodrescue.domain.model.Reservation
import com.yertaypert.foodrescue.domain.model.ReservationStatus
import com.yertaypert.foodrescue.presentation.components.EmptyArt
import com.yertaypert.foodrescue.presentation.components.EmptyState
import com.yertaypert.foodrescue.presentation.components.PrimaryButton
import com.yertaypert.foodrescue.presentation.theme.FoodRescueTheme
import com.yertaypert.foodrescue.presentation.theme.MoveMillis
import com.yertaypert.foodrescue.presentation.theme.Spacing
import com.yertaypert.foodrescue.presentation.theme.fadeOnChange
import com.yertaypert.foodrescue.presentation.util.TrackScreenView
import com.yertaypert.foodrescue.presentation.util.activityCountdownLabel

@Composable
fun ClaimsRoute(
    onBrowse: () -> Unit,
    onBack: (() -> Unit)? = null,
    targetId: String? = null,
    openPickupId: String? = null,
    viewModel: ClaimsViewModel = hiltViewModel()
) {
    TrackScreenView("claims")
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    ActivityScreen(
        state, onBrowse, viewModel::retry, viewModel::loadAddress, viewModel::cancel, viewModel::loadPickupCode,
        title = stringResource(if (onBack == null) R.string.nav_activity else R.string.claims_existing_pickups),
        onBack = onBack,
        targetId = targetId,
        openPickupId = openPickupId,
        showPickupCountdown = onBack == null
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ActivityScreen(
    state: ActivityUiState,
    onBrowse: () -> Unit,
    onRetry: () -> Unit,
    onRetryAddress: (Reservation) -> Unit,
    onCancel: (Reservation) -> Unit,
    onLoadPickupCode: (Reservation, Boolean) -> Unit,
    title: String? = null,
    onBack: (() -> Unit)? = null,
    targetId: String? = null,
    openPickupId: String? = null,
    showPickupCountdown: Boolean = true
) {
    var history by rememberSaveable { mutableStateOf(false) }
    var detailsId by rememberSaveable { mutableStateOf<String?>(null) }
    val upcomingList = rememberLazyListState()
    val historyList = rememberLazyListState()
    val context = LocalContext.current
    val itemUnavailable = stringResource(R.string.claims_item_unavailable)
    val target = openPickupId ?: targetId
    var handled by rememberSaveable(targetId, openPickupId) { mutableStateOf(false) }
    LaunchedEffect(target, state.loading, state.loadError, state.upcoming, state.past) {
        if (target == null || handled || state.loading || state.loadError) return@LaunchedEffect
        val upcoming = state.upcoming.indexOfFirst { it.id == target }
        val past = state.past.indexOfFirst { it.id == target }
        when {
            upcoming >= 0 -> {
                history = false
                upcomingList.requestScrollToItem(upcoming)
                if (openPickupId != null) detailsId = openPickupId
            }
            past >= 0 -> {
                history = true
                historyList.requestScrollToItem(past)
            }
            // A cached query can arrive before the newly committed reservation.
            openPickupId != null -> return@LaunchedEffect
            else -> Toast.makeText(context, itemUnavailable, Toast.LENGTH_SHORT).show()
        }
        handled = true
    }

    PickupScaffold(title ?: stringResource(R.string.nav_activity), onBack) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            PrimaryTabRow(selectedTabIndex = if (history) 1 else 0) {
                Tab(selected = !history, onClick = { history = false }, text = {
                    Text(if (state.loading || state.loadError) stringResource(R.string.claims_upcoming)
                        else stringResource(R.string.claims_upcoming_count, state.upcoming.size))
                })
                Tab(selected = history, onClick = { history = true }, text = { Text(stringResource(R.string.claims_history)) })
            }
            val reservations = if (history) state.past else state.upcoming
            LazyColumn(
                state = if (history) historyList else upcomingList,
                modifier = Modifier.fillMaxSize().fadeOnChange(history),
                contentPadding = PaddingValues(Spacing.md),
                verticalArrangement = Arrangement.spacedBy(Spacing.md)
            ) {
                when {
                    state.loading -> item { CircularProgressIndicator() }
                    state.loadError -> item { PickupError(stringResource(R.string.claims_load_error), onRetry) }
                    reservations.isEmpty() -> item {
                        if (history) EmptyState(stringResource(R.string.claims_history_empty_title),
                            stringResource(R.string.claims_history_empty_body), EmptyArt.History)
                        else EmptyState(stringResource(R.string.claims_upcoming_empty_title),
                            stringResource(R.string.claims_upcoming_empty_body), EmptyArt.Upcoming) {
                            PrimaryButton(onClick = onBrowse) { Text(stringResource(R.string.claims_browse_food)) }
                        }
                    }
                    else -> items(reservations, key = { it.id }) { reservation ->
                        ReservationCard(
                            modifier = Modifier.animateItem(placementSpec = tween(MoveMillis)),
                            reservation = reservation,
                            countdown = if (!history && showPickupCountdown)
                                reservation.activityCountdownLabel(state.now) else null,
                            address = state.addresses[reservation.id],
                            addressError = reservation.id in state.addressErrors,
                            onRetryAddress = { onRetryAddress(reservation) },
                            onDetails = { detailsId = reservation.id }
                        )
                    }
                }
            }
        }
    }

    val selected = state.upcoming.firstOrNull { it.id == detailsId }
    if (selected != null) {
        key(selected.id) {
            LaunchedEffect(selected.id) { onLoadPickupCode(selected, false) }
            PickupDetailsSheet(
                selected, state, showPickupCountdown,
                onRetryAddress = { onRetryAddress(selected) },
                onRetryCode = { onLoadPickupCode(selected, true) },
                onCancel = { onCancel(selected) },
                onDismiss = { detailsId = null }
            )
        }
    } else if (!state.loading && detailsId != null) {
        LaunchedEffect(detailsId) { detailsId = null }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PickupScaffold(
    title: String,
    onBack: (() -> Unit)?,
    actions: @Composable RowScope.() -> Unit = {},
    floatingActionButton: @Composable () -> Unit = {},
    content: @Composable (PaddingValues) -> Unit
) {
    Scaffold(topBar = {
        TopAppBar(
            title = { Text(title) },
            actions = actions,
            navigationIcon = {
                if (onBack != null) IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.common_back))
                }
            }
        )
    }, floatingActionButton = floatingActionButton, content = content)
}

@Composable
internal fun PickupError(message: String, onRetry: () -> Unit) {
    Column {
        Text(message, color = MaterialTheme.colorScheme.error)
        TextButton(onClick = onRetry) { Text(stringResource(R.string.common_retry)) }
    }
}

@PreviewLightDark
@Composable
private fun ActivityPreview() {
    val now = System.currentTimeMillis()
    val reservation = Reservation("1", "1", "Mixed pastries", "Golden Crumb", now, now + 3600000,
        ReservationStatus.Reserved, now)
    FoodRescueTheme {
        ActivityScreen(
            ActivityUiState(
                loading = false,
                upcoming = listOf(reservation),
                addresses = mapOf("1" to PickupAddress("82 Abay Avenue")),
                now = now
            ),
            onBrowse = {}, onRetry = {}, onRetryAddress = {}, onCancel = {}, onLoadPickupCode = { _, _ -> }
        )
    }
}


@PreviewLightDark
@Composable
private fun EmptyActivityPreview() {
    FoodRescueTheme {
        ActivityScreen(ActivityUiState(loading = false), {}, {}, {}, {}, { _, _ -> })
    }
}
