package io.github.aimindseye.sablehealth

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build

internal const val W1_CHANNEL = "movement_reminders"
internal const val W1_NOTIFICATION = 71
private const val OPEN_APP_REQUEST = 72
private const val MOVED_REQUEST = 73

internal class W1PhoneReminder(
    private val context: Context,
) {
    private val manager = context.getSystemService(NotificationManager::class.java)

    fun prepare() {
        val channel = NotificationChannel(W1_CHANNEL, "Movement reminders", NotificationManager.IMPORTANCE_DEFAULT)
        channel.description = "Optional local stand-up reminders"
        channel.enableVibration(true)
        channel.setSound(null, null)
        channel.lockscreenVisibility = Notification.VISIBILITY_PRIVATE
        manager.createNotificationChannel(channel)
    }

    fun available(): Boolean {
        val permitted =
            Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        return permitted &&
            manager.areNotificationsEnabled() &&
            manager.getNotificationChannel(W1_CHANNEL)?.importance != NotificationManager.IMPORTANCE_NONE
    }

    fun post(): Boolean {
        if (!available()) return false
        prepare()
        val open =
            PendingIntent.getActivity(
                context,
                OPEN_APP_REQUEST,
                Intent(context, MainActivity::class.java),
                PendingIntent.FLAG_IMMUTABLE,
            )
        val moved =
            PendingIntent.getBroadcast(
                context,
                MOVED_REQUEST,
                Intent(context, W1ReminderReceiver::class.java).setAction(W1_MOVED),
                PendingIntent.FLAG_IMMUTABLE,
            )
        val notification =
            Notification
                .Builder(context, W1_CHANNEL)
                .setSmallIcon(R.drawable.ic_sable_steps)
                .setContentTitle("Time to move")
                .setContentText("Stand up or move if comfortable.")
                .setContentIntent(open)
                .setAutoCancel(true)
                .setVisibility(Notification.VISIBILITY_PRIVATE)
                .addAction(Notification.Action.Builder(null, "Moved", moved).build())
                .build()
        manager.notify(W1_NOTIFICATION, notification)
        return true
    }

    fun cancel() = manager.cancel(W1_NOTIFICATION)
}
