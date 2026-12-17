package com.yertaypert.foodrescue.presentation.screens

import android.app.NotificationManager
import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.yertaypert.foodrescue.data.notifications.NOTIFICATION_CHANNEL_ID
import com.yertaypert.foodrescue.domain.notifications.InboxNotification
import com.yertaypert.foodrescue.domain.notifications.NotificationType
import com.yertaypert.foodrescue.presentation.theme.FoodRescueTheme
import com.yertaypert.foodrescue.presentation.theme.Spacing
import com.yertaypert.foodrescue.presentation.util.TrackScreenView
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@Composable
fun NotificationsRoute(
    state: NotificationsUiState,
    viewModel: NotificationsViewModel,
    onBack: () -> Unit,
    onOpen: (String) -> Unit
) {
    TrackScreenView("notifications")
    val context = LocalContext.current
    val manager = context.getSystemService(NotificationManager::class.java)
    var settings by remember { mutableStateOf<String?>(null) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        settings = when {
            !manager.areNotificationsEnabled() -> Settings.ACTION_APP_NOTIFICATION_SETTINGS
            manager.getNotificationChannel(NOTIFICATION_CHANNEL_ID)?.importance == NotificationManager.IMPORTANCE_NONE ->
                Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS
            else -> null
        }
    }
    NotificationsScreen(state, settings != null, onBack, viewModel::retry,
        onEnable = {
            context.startActivity(Intent(settings).apply {
                putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                putExtra(Settings.EXTRA_CHANNEL_ID, NOTIFICATION_CHANNEL_ID)
            })
        },
        onMarkAll = { viewModel.markRead(state) },
        onOpen = {
            viewModel.markRead(state, it)
            onOpen(it.targetId)
        })
}

private val timeFormat = DateTimeFormatter.ofPattern("HH:mm")
private val dateFormat = DateTimeFormatter.ofPattern("d MMM yyyy")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotificationsScreen(
    state: NotificationsUiState,
    alertsDisabled: Boolean,
    onBack: () -> Unit,
    onRetry: () -> Unit,
    onEnable: () -> Unit,
    onMarkAll: () -> Unit,
    onOpen: (InboxNotification) -> Unit
) {
    val zone = ZoneId.systemDefault()
    val today = Instant.ofEpochMilli(state.now).atZone(zone).toLocalDate()
    val groups = remember(state.items, zone) {
        state.items.groupBy { Instant.ofEpochMilli(it.time).atZone(zone).toLocalDate() }
    }
    Scaffold(topBar = {
        TopAppBar(
            title = { Text("Notifications") },
            navigationIcon = {
                IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") }
            }
        )
    }) { padding ->
        LazyColumn(Modifier.fillMaxSize().padding(padding)) {
            if (alertsDisabled) item {
                Row(Modifier.fillMaxWidth().padding(horizontal = Spacing.md),
                    verticalAlignment = Alignment.CenterVertically) {
                    Text("Android alerts are off", Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
                    TextButton(onClick = onEnable) { Text("Enable notifications") }
                }
            }
            when {
                state.loading -> item {
                    Box(Modifier.fillMaxWidth().padding(Spacing.lg), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }
                state.loadError -> item { PickupError("Could not load notifications.", onRetry) }
                groups.isEmpty() -> item {
                    Column(Modifier.fillMaxWidth().padding(Spacing.lg), horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(Icons.Outlined.NotificationsNone, null, tint = MaterialTheme.colorScheme.primary)
                        Text("You're all caught up", Modifier.padding(Spacing.sm), style = MaterialTheme.typography.titleMedium)
                    }
                }
                else -> {
                    if (state.writeError) item {
                        Text("Couldn't save read status. Try marking notifications again.",
                            Modifier.padding(Spacing.md), color = MaterialTheme.colorScheme.error)
                    }
                    groups.entries.forEachIndexed { index, (date, entries) ->
                        item(key = date.toString()) {
                            Row(Modifier.fillMaxWidth().padding(horizontal = Spacing.md),
                                verticalAlignment = Alignment.CenterVertically) {
                                val label = when (date) {
                                    today -> "Today"
                                    today.minusDays(1) -> "Yesterday"
                                    else -> date.format(dateFormat)
                                }
                                Text(label, Modifier.weight(1f).padding(vertical = Spacing.sm),
                                    style = MaterialTheme.typography.titleMedium)
                                if (index == 0) TextButton(onClick = onMarkAll, enabled = state.unreadIds.isNotEmpty()) {
                                    Text("Mark all as read")
                                }
                            }
                        }
                        items(entries, key = { it.id }) { entry ->
                            NotificationRow(entry, zone) { onOpen(entry) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun NotificationRow(entry: InboxNotification, zone: ZoneId, onClick: () -> Unit) {
    val (icon, label) = when (entry.type) {
        NotificationType.NewReservation -> Icons.Outlined.ShoppingBag to "New reservation"
        NotificationType.Confirmed -> Icons.Outlined.EventAvailable to "Reservation confirmed"
        NotificationType.Cancelled -> Icons.Outlined.Cancel to "Reservation cancelled"
        NotificationType.Completed -> Icons.Outlined.CheckCircle to "Pickup completed"
        NotificationType.Reminder -> Icons.Outlined.Alarm to "Pickup reminder"
        NotificationType.Missed -> Icons.Outlined.EventBusy to "Pickup missed"
        NotificationType.ListingExpired -> Icons.Outlined.HourglassEmpty to "Listing expired"
    }
    val colors = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth()
            .background(if (entry.isRead) colors.surface else colors.primaryContainer.copy(alpha = 0.32f))
            .clickable(onClick = onClick)
            .semantics { stateDescription = if (entry.isRead) "Read" else "Unread" }
            .padding(Spacing.md),
        horizontalArrangement = Arrangement.spacedBy(Spacing.sm)
    ) {
        Icon(icon, null, tint = if (entry.isRead) colors.onSurfaceVariant else colors.primary)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            Text(label, style = MaterialTheme.typography.titleSmall)
            Text(entry.title, style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
        }
        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            Text(Instant.ofEpochMilli(entry.time).atZone(zone).format(timeFormat),
                style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
            if (!entry.isRead) Box(Modifier.size(Spacing.sm).background(colors.primary, CircleShape))
        }
    }
}

@Composable
private fun PreviewNotificationsScreen(state: NotificationsUiState) {
    FoodRescueTheme { NotificationsScreen(state, false, {}, {}, {}, {}, {}) }
}

@Preview(showBackground = true)
@Composable
private fun NotificationsPreview() {
    val now = System.currentTimeMillis()
    PreviewNotificationsScreen(NotificationsUiState(loading = false, items = listOf(
        InboxNotification("a", NotificationType.NewReservation, "Chocolate croissant", now, "1", false),
        InboxNotification("b", NotificationType.Completed, "Blueberry muffin", now - 86_400_000, "2", true)
    )))
}

@Preview(showBackground = true)
@Composable
private fun EmptyNotificationsPreview() = PreviewNotificationsScreen(NotificationsUiState(loading = false))
