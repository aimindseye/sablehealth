package io.github.aimindseye.sablehealth

import java.time.Duration
import java.time.Instant
import java.time.ZoneId

private const val SHORT_INTERVAL = 30
private const val MEDIUM_INTERVAL = 45
private const val DEFAULT_INTERVAL = 60
private const val LONG_INTERVAL = 90
private const val MAX_INTERVAL = 120
internal val reminderIntervals = listOf(SHORT_INTERVAL, MEDIUM_INTERVAL, DEFAULT_INTERVAL, LONG_INTERVAL, MAX_INTERVAL)
internal const val HOURS_PER_DAY = 24
private const val DEFAULT_START = 8
private const val DEFAULT_END = 20

internal data class W1ReminderConfig(
    val enabled: Boolean = false,
    val minutes: Int = DEFAULT_INTERVAL,
    val startHour: Int = DEFAULT_START,
    val endHour: Int = DEFAULT_END,
) {
    fun valid(): Boolean =
        minutes in reminderIntervals &&
            startHour in 0 until HOURS_PER_DAY &&
            endHour in 0 until HOURS_PER_DAY &&
            startHour != endHour

    fun active(hour: Int): Boolean =
        if (startHour < endHour) {
            hour in startHour until endHour
        } else {
            hour >= startHour || hour < endHour
        }
}

/** Inexact reminders, not a claim that a person has been inactive. */
internal fun nextReminder(
    config: W1ReminderConfig,
    now: Instant,
    zone: ZoneId,
): Instant? {
    if (!config.enabled || !config.valid()) return null
    val candidate = now.plus(Duration.ofMinutes(config.minutes.toLong())).atZone(zone)
    return if (config.active(candidate.hour)) {
        candidate.toInstant()
    } else {
        val date =
            if (candidate.hour < config.startHour) candidate.toLocalDate() else candidate.toLocalDate().plusDays(1)
        date
            .atStartOfDay()
            .plusHours(config.startHour.toLong())
            .atZone(zone)
            .toInstant()
    }
}

internal fun reminderDue(
    config: W1ReminderConfig,
    due: Instant,
    now: Instant,
    zone: ZoneId,
): Boolean =
    config.enabled &&
        config.valid() &&
        now >= due &&
        now < due.plus(Duration.ofMinutes(config.minutes.toLong())) &&
        config.active(due.atZone(zone).hour) &&
        config.active(now.atZone(zone).hour)
