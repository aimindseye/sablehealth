package io.github.aimindseye.sablehealth

import android.content.Context
import io.github.aimindseye.sablehealth.core.ChartPolicy
import io.github.aimindseye.sablehealth.core.DashboardWidget
import io.github.aimindseye.sablehealth.core.DashboardWidgetSelection
import io.github.aimindseye.sablehealth.core.DeviceProfile
import io.github.aimindseye.sablehealth.core.LiveMetric

private const val MONTH = 30
private const val WEEK = 7

internal fun healthBackupStore(context: Context): LocalBackupStore {
    val app = context.getSharedPreferences("sable_health_m0", Context.MODE_PRIVATE)
    val reminders = context.getSharedPreferences("w1_reminders", Context.MODE_PRIVATE)
    return PreferenceBackupStore(
        listOf(
            BackupGroup(
                BackupCategory("ui", "Dashboard & appearance", "Widgets, charts, view modes and step goal"),
                app,
                ::healthUiField,
            ),
            BackupGroup(
                BackupCategory("device", "Phone profile", "Restore only to a compatible phone"),
                app,
                { key ->
                    if (key == "profile") backupString { DeviceProfile.normalizeOverride(it) == it } else null
                },
            ),
            BackupGroup(
                BackupCategory("data", "Data mode & refresh", "Permissions must be granted separately"),
                app,
                ::healthDataField,
                ::validateHealthData,
            ),
            BackupGroup(
                BackupCategory("sources", "Wearable sources", "Mappings and strict writer preferences"),
                app,
                ::healthSourceField,
            ),
            BackupGroup(
                BackupCategory(
                    "reminders",
                    "Movement reminder schedule",
                    "Disable reminders first; restore interval and hours, then enable manually",
                ),
                reminders,
                ::healthReminderField,
                ::validateReminder,
                beforeRestore = { require(!reminders.getBoolean("enabled", false)) },
            ),
        ),
    )
}

private fun healthUiField(key: String): BackupField? =
    when (key) {
        "appearance" -> backupString { it in setOf("system", "light", "dark") }
        "dashboard.widgets.v1" ->
            backupString {
                DashboardWidgetSelection.serialize(DashboardWidgetSelection.restore(it)) == it
            }
        "r6.goal.steps" -> backupInteger { it >= 0 }
        "r6.sleep.graph" -> backupString { it in setOf("Timeline", "Donut", "Stacked") }
        "r6.sleep.labels" -> backupString { it in setOf("Key times", "All times", "Selected") }
        else -> healthGraphField(key)
    }

private fun healthGraphField(key: String): BackupField? {
    val name = key.substringAfter('.')
    return when {
        key.startsWith("view.") && Section.entries.any { it.name == name } ->
            backupString { value -> ViewMode.entries.any { it.name == value } }
        key.startsWith("r6.period.") && Section.entries.any { it.name == key.removePrefix("r6.period.") } ->
            backupInteger { it == WEEK || it == MONTH }
        key.startsWith("dashboard.style.") -> dashboardStyleField(key.removePrefix("dashboard.style."))
        key.startsWith("r6.chart.") -> chartField(key.removePrefix("r6.chart."))
        else -> null
    }
}

private fun dashboardStyleField(name: String): BackupField? {
    val widget = DashboardWidget.entries.firstOrNull { it.name == name } ?: return null
    return backupString { DashboardWidgetSelection.styleFor(widget, it).name == it }
}

private fun chartField(name: String): BackupField? {
    val metric = LiveMetric.entries.firstOrNull { it.name == name } ?: return null
    return backupString { ChartPolicy.restore(metric, it).name == it }
}

private fun healthDataField(key: String): BackupField? =
    when (key) {
        "demo", "live_data" -> backupBoolean()
        "refresh_minutes" -> backupInteger { validRefreshMinutes(it) == it }
        else -> null
    }

private fun validateHealthData(values: Map<String, String>) {
    require(!(values["demo"] != "false" && values["live_data"] == "true"))
}

private fun healthReminderField(key: String): BackupField? =
    when (key) {
        "minutes" -> backupInteger { it in reminderIntervals }
        "start", "end" -> backupInteger { it in 0 until HOURS_PER_DAY }
        else -> null
    }

private fun validateReminder(values: Map<String, String>) {
    val defaults = W1ReminderConfig()
    require((values["start"]?.toInt() ?: defaults.startHour) != (values["end"]?.toInt() ?: defaults.endHour))
}
