package com.yertaypert.foodrescue.data.notifications

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.yertaypert.foodrescue.MainActivity
import com.yertaypert.foodrescue.R
import com.yertaypert.foodrescue.domain.model.Reservation
import com.yertaypert.foodrescue.domain.notifications.GiverChange
import com.yertaypert.foodrescue.domain.notifications.GiverListing
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

const val NOTIFICATION_CHANNEL_ID = "food_rescue_updates"

internal const val REMINDER_ID = 1
internal const val OPEN_LISTINGS = "com.yertaypert.foodrescue.OPEN_LISTINGS"
internal const val OPEN_PICKUPS = "com.yertaypert.foodrescue.OPEN_PICKUPS"
private const val CHANNEL_NAME = "Food Rescue updates"
private const val CHANNEL_DESCRIPTION = "Pickup reminders and food rescue updates"
private const val DEFAULT_TITLE = "Food Rescue"

object NotificationHelper {

    fun createChannel(context: Context) {
        val channel = NotificationChannel(
            NOTIFICATION_CHANNEL_ID,
            CHANNEL_NAME,
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = CHANNEL_DESCRIPTION
        }
        context.getSystemService(NotificationManager::class.java)
            .createNotificationChannel(channel)
    }

    fun show(context: Context, title: String, body: String) = post(context, title, body)

    fun showReminder(context: Context, uid: String, reservation: Reservation) {
        val time = Instant.ofEpochMilli(reservation.pickupEndMillis).atZone(ZoneId.systemDefault())
            .format(DateTimeFormatter.ofPattern("HH:mm"))
        post(context, "Your pickup ends soon",
            "Pick up ${reservation.title} from ${reservation.giverName} by $time.",
            reminderKey(uid, reservation.id), reservation.pickupEndMillis, uid)
    }

    internal fun showGiverChange(
        context: Context, uid: String, key: String, listing: GiverListing, change: GiverChange
    ) {
        val time = Instant.ofEpochMilli(listing.deadline).atZone(ZoneId.systemDefault())
            .format(DateTimeFormatter.ofPattern("HH:mm"))
        val (title, body) = when (change) {
            GiverChange.Reserved -> "New reservation" to "Someone reserved ${listing.title}. Pickup by $time."
            GiverChange.Cancelled -> "Reservation cancelled" to "${listing.title} is available again."
            else -> return
        }
        post(context, title, body, key, listing.deadline, uid, OPEN_LISTINGS)
    }

    @SuppressLint("MissingPermission")
    private fun post(
        context: Context, title: String, body: String,
        key: String? = null, deadline: Long = 0, uid: String? = null, destination: String = OPEN_PICKUPS
    ) {
        if (!canPostNotifications(context)) return

        createChannel(context)

        val openAppIntent = Intent(context, MainActivity::class.java).apply {
            if (key != null) {
                action = destination
                data = Uri.fromParts("pickup", key, null)
                putExtra("uid", uid)
                addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP)
            }
            flags = flags or Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentIntent = PendingIntent.getActivity(
            context,
            0,
            openAppIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val notification = NotificationCompat.Builder(context, NOTIFICATION_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title.ifBlank { DEFAULT_TITLE })
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(contentIntent)
            .apply {
                if (key != null) {
                    val remaining = deadline - System.currentTimeMillis()
                    if (remaining <= 0) return
                    setTimeoutAfter(remaining)
                    setOnlyAlertOnce(destination == OPEN_PICKUPS)
                }
            }
            .build()

        val notificationId = if (key != null) REMINDER_ID else (System.currentTimeMillis() % Int.MAX_VALUE).toInt()
        NotificationManagerCompat.from(context).notify(key, notificationId, notification)
    }

    private fun canPostNotifications(context: Context): Boolean {
        val permissionGranted = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        return permissionGranted && NotificationManagerCompat.from(context).areNotificationsEnabled()
    }
}
