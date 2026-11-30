package io.github.aimindseye.sablehealth

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import java.time.Instant
import java.time.ZoneId

internal const val W1_ALARM = "io.github.aimindseye.sablehealth.W1_ALARM"
internal const val W1_MOVED = "io.github.aimindseye.sablehealth.W1_MOVED"
private const val ALARM_REQUEST = 74

/** All callers are on the main thread in the app's default process. */
internal class W1ReminderController(
    private val context: Context,
    private val clock: () -> Instant = Instant::now,
    private val zone: () -> ZoneId = ZoneId::systemDefault,
) {
    private val store = W1ReminderStore(context)
    private val alarm = context.getSystemService(AlarmManager::class.java)
    private val phone = W1PhoneReminder(context)

    fun config(): W1ReminderConfig = store.config()

    fun available(): Boolean = phone.available()

    fun update(config: W1ReminderConfig) {
        store.save(config)
        reset()
    }

    fun reset() {
        cancelAlarm()
        phone.cancel()
        val next = nextReminder(store.config(), clock(), zone())
        if (next != null && phone.available()) schedule(next)
    }

    fun reconcile() {
        val current = store.config()
        val due = store.due()
        val deliveryEnabled = current.enabled && phone.available()
        if (deliveryEnabled && due != null && due > clock()) {
            schedule(due)
        } else {
            reset()
        }
    }

    fun deliver(token: Instant) {
        if (store.due() != token) return
        val now = clock()
        if (now < token) return
        cancelAlarm()
        val current = store.config()
        if (reminderDue(current, token, now, zone())) phone.post()
        val next = nextReminder(current, now, zone())
        if (next != null && phone.available()) schedule(next)
    }

    fun testPhone(): Boolean = phone.post()

    private fun cancelAlarm() {
        store.due()?.let { due ->
            val pending = alarmIntent(due)
            alarm.cancel(pending)
            pending.cancel()
        }
        store.setDue(null)
    }

    private fun schedule(due: Instant) {
        val normalized = Instant.ofEpochMilli(due.toEpochMilli())
        store.setDue(normalized)
        alarm.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, normalized.toEpochMilli(), alarmIntent(normalized))
    }

    private fun alarmIntent(due: Instant): PendingIntent =
        PendingIntent.getBroadcast(
            context,
            ALARM_REQUEST,
            Intent(context, W1ReminderReceiver::class.java)
                .setAction(W1_ALARM)
                .setData(Uri.parse("sablehealth://movement/${due.toEpochMilli()}")),
            PendingIntent.FLAG_IMMUTABLE,
        )
}
