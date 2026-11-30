package io.github.aimindseye.sablehealth

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset

class W1ReminderPolicyTest {
    private val day = W1ReminderConfig(enabled = true)
    private val zone = ZoneOffset.UTC

    private fun at(time: String): Instant = Instant.parse("2026-11-29T${time}:00Z")

    @Test
    fun scheduleRespectsActiveWindowAndDefaultsOff() {
        assertNull(nextReminder(W1ReminderConfig(), at("09:00"), zone))
        assertNull(nextReminder(day.copy(minutes = 1), at("09:00"), zone))
        assertNull(nextReminder(day.copy(startHour = 20), at("09:00"), zone))
        assertFalse(day.copy(endHour = 24).valid())
        assertFalse(day.copy(startHour = -1).valid())
        assertEquals(at("10:00"), nextReminder(day, at("09:00"), zone))
        assertEquals(at("08:00"), nextReminder(day, at("03:00"), zone))
        assertEquals(Instant.parse("2026-11-30T08:00:00Z"), nextReminder(day, at("19:30"), zone))
    }

    @Test
    fun overnightWindowsAndLateDeliveries() {
        val night = day.copy(startHour = 22, endHour = 6)
        assertEquals(at("22:00"), nextReminder(night, at("12:00"), zone))
        assertEquals(at("03:00"), nextReminder(night, at("02:00"), zone))
        assertTrue(reminderDue(night, at("02:00"), at("02:05"), zone))
        assertFalse(reminderDue(night, at("05:50"), at("06:05"), zone))
        assertFalse(reminderDue(day, at("10:00"), at("09:59"), zone))
        assertFalse(reminderDue(day, at("10:00"), at("11:00"), zone))
        assertFalse(reminderDue(day, at("07:59"), at("08:01"), zone))
        assertFalse(reminderDue(day.copy(enabled = false), at("10:00"), at("10:01"), zone))
        assertFalse(reminderDue(day.copy(minutes = 0), at("10:00"), at("10:01"), zone))
    }

    @Test
    fun usesDeviceZoneAndLocalHourAfterDstChange() {
        val eastern = ZoneId.of("America/New_York")
        val now = Instant.parse("2026-03-08T06:00:00Z")
        assertEquals(Instant.parse("2026-03-08T12:00:00Z"), nextReminder(day, now, eastern))
        assertEquals("08:00", reminderHourLabel(8))
        assertEquals("20:00", reminderHourLabel(20))
    }
}
