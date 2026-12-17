package com.yertaypert.foodrescue.presentation.util

import android.app.NotificationManager
import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.yertaypert.foodrescue.data.notifications.NOTIFICATION_CHANNEL_ID

internal data class NotificationSettings(val enabled: Boolean, val open: () -> Unit)

@Composable
internal fun rememberNotificationSettings(): NotificationSettings {
    val context = LocalContext.current
    val manager = context.getSystemService(NotificationManager::class.java)
    fun blockedAction(): String? = when {
        !manager.areNotificationsEnabled() -> Settings.ACTION_APP_NOTIFICATION_SETTINGS
        manager.getNotificationChannel(NOTIFICATION_CHANNEL_ID)?.importance == NotificationManager.IMPORTANCE_NONE ->
            Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS
        else -> null
    }
    var action by remember { mutableStateOf(blockedAction()) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { action = blockedAction() }
    return NotificationSettings(action == null) {
        try {
            context.startActivity(Intent(action ?: Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                if (action == Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS) {
                    putExtra(Settings.EXTRA_CHANNEL_ID, NOTIFICATION_CHANNEL_ID)
                }
            })
        } catch (_: ActivityNotFoundException) {
            context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.fromParts("package", context.packageName, null)))
        }
    }
}
