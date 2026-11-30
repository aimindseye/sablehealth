package io.github.aimindseye.sablehealth

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import java.time.Instant

/** Private receiver: no external app, BLE access or Health Connect read. */
class W1ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(
        context: Context,
        intent: Intent,
    ) {
        val controller = W1ReminderController(context)
        when (intent.action) {
            W1_ALARM -> {
                val token = intent.data?.lastPathSegment?.toLongOrNull()
                if (token != null && token > 0) controller.deliver(Instant.ofEpochMilli(token))
            }
            W1_MOVED, Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED, Intent.ACTION_MY_PACKAGE_REPLACED,
            -> controller.reset()
        }
    }
}
