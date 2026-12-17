package com.fridgechef.app.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.fridgechef.app.MainActivity
import com.fridgechef.app.R
import com.fridgechef.app.model.FridgeItem

/**
 * Centralized helper for creating notification channels, verifying runtime permissions, and
 * dispatching high-priority perishable food alerts.
 *
 * ### What
 * Manages [CHANNEL_ID] registration on Android 8.0+ (API 26+), checks `POST_NOTIFICATIONS`
 * permission on Android 13+ (API 33+), and builds/posts [NotificationCompat] alerts linking
 * back to [MainActivity].
 *
 * ### Why
 * Encapsulating Android version-gated notification boilerplate in a stateless helper lets both
 * [ExpiryCheckWorker] (background) and [com.fridgechef.app.ui.settings.SettingsScreen]
 * (foreground test trigger) share identical channel and permission behavior.
 *
 * ### How
 * - [createNotificationChannel] registers an `IMPORTANCE_HIGH` channel with vibration enabled.
 * - [hasNotificationPermission] returns `true` below API 33 and checks
 *   `Manifest.permission.POST_NOTIFICATIONS` on API 33+.
 * - [sendPerishableAlertNotification] builds an immutable `PendingIntent` (`FLAG_IMMUTABLE`),
 *   uses `NotificationCompat.BigTextStyle`, and catches `SecurityException` defensively.
 *
 * ### Available Alternatives (APIs used)
 * - **`NotificationCompat` + `NotificationManagerCompat`**: Could be paired with
 *   `NotificationCompat.Action` buttons (e.g., "Snooze 1 day", "View Recipe") or replaced by
 *   **Firebase Cloud Messaging (FCM)** for cross-device / cloud-triggered alerts.
 */
object FridgeNotificationHelper {

    const val CHANNEL_ID = "fridge_perishable_alerts_channel"
    const val CHANNEL_NAME = "Perishable Food Alerts"
    const val NOTIFICATION_ID = 1001

    /**
     * Registers the high-importance perishable alerts [NotificationChannel] on Android 8.0+
     * (API 26+). Safe to call repeatedly (no-op if the channel already exists).
     *
     * @param context Context used to retrieve the system `NotificationManager`.
     */
    fun createNotificationChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                CHANNEL_NAME,
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Notifies when perishable fridge ingredients are about to spoil"
                enableVibration(true)
            }
            val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            notificationManager.createNotificationChannel(channel)
        }
    }

    /**
     * Checks whether the app is permitted to post notifications on the current OS version.
     *
     * @param context Context used for `ContextCompat.checkSelfPermission`.
     * @return `true` if `POST_NOTIFICATIONS` is granted (or OS is below Android 13 / API 33).
     */
    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    /**
     * Dispatches an urgent local notification flagging expiring fridge ingredients and
     * recommending a zero-waste recipe.
     *
     * @param context Context used to create the channel, PendingIntent, and post the notification.
     * @param expiringItems List of perishable [FridgeItem]s at or below the user's alert threshold.
     * @param recipeSuggestion Title of the top suggested recipe to highlight in the alert body.
     * @return `true` if the notification was posted successfully, or `false` if permission was
     * denied or a `SecurityException` occurred.
     */
    fun sendPerishableAlertNotification(
        context: Context,
        expiringItems: List<FridgeItem>,
        recipeSuggestion: String = "Skillet Veggie Frittata"
    ): Boolean {
        createNotificationChannel(context)

        if (!hasNotificationPermission(context)) {
            return false
        }

        val itemNames = expiringItems.take(3).joinToString(", ") { it.name }
        val count = expiringItems.size
        val title = if (count == 1) {
            "⚠️ Perishable Alert: $itemNames expires soon!"
        } else {
            "⚠️ Food Waste Alert: $count items expire in 24-48 hours!"
        }

        val bodyText = if (expiringItems.isNotEmpty()) {
            "Your $itemNames should be cooked soon! AI Chef recommends '$recipeSuggestion' tonight to save ingredients."
        } else {
            "Your fridge inventory is healthy! Open FridgeChef to brainstorm quick zero-waste dinner ideas."
        }

        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_dialog_alert)
            .setContentTitle(title)
            .setContentText(bodyText)
            .setStyle(
                NotificationCompat.BigTextStyle()
                    .bigText("$bodyText\n\nTap to view step-by-step recipe options.")
            )
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .build()

        try {
            NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, notification)
            return true
        } catch (e: SecurityException) {
            return false
        }
    }
}
