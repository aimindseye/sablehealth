package io.github.aimindseye.sablehealth

import android.content.Context
import android.content.SharedPreferences
import java.time.Instant

internal class W1ReminderStore(
    context: Context,
) {
    private val preferences: SharedPreferences = context.getSharedPreferences("w1_reminders", Context.MODE_PRIVATE)

    fun config(): W1ReminderConfig {
        val defaults = W1ReminderConfig()
        val saved =
            W1ReminderConfig(
                preferences.getBoolean("enabled", false),
                preferences.getInt("minutes", defaults.minutes),
                preferences.getInt("start", defaults.startHour),
                preferences.getInt("end", defaults.endHour),
            )
        return if (saved.valid()) saved else defaults
    }

    fun save(config: W1ReminderConfig) {
        require(config.valid())
        check(
            preferences
                .edit()
                .putBoolean("enabled", config.enabled)
                .putInt("minutes", config.minutes)
                .putInt("start", config.startHour)
                .putInt("end", config.endHour)
                .commit(),
        )
    }

    fun due(): Instant? = preferences.getLong("due", 0L).takeIf { it > 0 }?.let(Instant::ofEpochMilli)

    fun setDue(due: Instant?) {
        check(preferences.edit().putLong("due", due?.toEpochMilli() ?: 0L).commit())
    }
}
