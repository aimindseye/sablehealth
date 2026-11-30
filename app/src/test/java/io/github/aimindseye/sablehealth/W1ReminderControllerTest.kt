package io.github.aimindseye.sablehealth

import android.app.AlarmManager
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.time.Instant
import java.time.ZoneOffset

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [30])
class W1ReminderControllerTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val store = W1ReminderStore(context)
    private val manager = context.getSystemService(NotificationManager::class.java)
    private val alarms = shadowOf(context.getSystemService(AlarmManager::class.java))
    private var now = Instant.parse("2026-11-29T09:00:00Z")
    private val controller = W1ReminderController(context, { now }, { ZoneOffset.UTC })
    private val enabled = W1ReminderConfig(enabled = true)

    @Before
    fun clear() {
        context
            .getSharedPreferences("w1_reminders", Context.MODE_PRIVATE)
            .edit()
            .clear()
            .commit()
        manager.cancelAll()
    }

    @Test
    fun defaultOffEnablePersistReplaceAndDisable() {
        assertFalse(controller.config().enabled)
        controller.reconcile()
        assertNull(store.due())
        assertTrue(controller.available())
        controller.update(enabled)
        val due = store.due()
        assertEquals(now.plusSeconds(3600), due)
        assertEquals(1, alarms.scheduledAlarms.size)
        controller.reconcile()
        assertEquals(due, store.due())
        assertEquals(1, alarms.scheduledAlarms.size)
        now = now.plusSeconds(60)
        controller.reset()
        assertEquals(now.plusSeconds(3600), store.due())
        assertEquals(1, alarms.scheduledAlarms.size)
        controller.update(enabled.copy(enabled = false))
        assertNull(store.due())
        assertEquals(0, alarms.scheduledAlarms.size)
    }

    @Test
    fun validAlarmNotifiesOnceAndStaleOrEarlyDeliveryCannotNotify() {
        controller.update(enabled)
        val due = requireNotNull(store.due())
        controller.deliver(due)
        controller.deliver(due.minusSeconds(1))
        assertEquals(0, manager.activeNotifications.size)
        now = due
        controller.deliver(due)
        assertEquals(1, manager.activeNotifications.size)
        val next = store.due()
        controller.deliver(due)
        assertEquals(next, store.due())
        assertEquals(1, manager.activeNotifications.size)
        val notification = manager.activeNotifications.single().notification
        assertEquals(W1_CHANNEL, notification.channelId)
        assertTrue(manager.getNotificationChannel(W1_CHANNEL).shouldVibrate())
        controller.reset()
        assertEquals(0, manager.activeNotifications.size)
    }

    @Test
    fun quietOrLateAlarmAndBlockedNotificationsDoNotPost() {
        controller.update(enabled)
        val due = requireNotNull(store.due())
        now = due.plusSeconds(3600)
        controller.deliver(due)
        assertEquals(0, manager.activeNotifications.size)
        shadowOf(manager).setNotificationsEnabled(false)
        assertFalse(controller.testPhone())
        controller.reconcile()
        assertNull(store.due())
        assertEquals(0, alarms.scheduledAlarms.size)
        shadowOf(manager).setNotificationsEnabled(true)
        assertTrue(controller.testPhone())
        assertEquals(1, manager.activeNotifications.size)
    }

    @Test
    fun receiverIgnoresUnexpectedActionsAndInvalidTokens() {
        val receiver = W1ReminderReceiver()
        receiver.onReceive(context, Intent("unexpected"))
        receiver.onReceive(context, Intent(W1_ALARM))
        assertNull(store.due())
        receiver.onReceive(context, Intent(Intent.ACTION_BOOT_COMPLETED))
        receiver.onReceive(context, Intent(W1_MOVED))
        assertNull(store.due())
    }
}
