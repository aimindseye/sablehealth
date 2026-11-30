package io.github.aimindseye.sablehealth

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

@Composable
internal fun W1ReminderSettings() {
    val context = LocalContext.current
    val controller = remember(context) { W1ReminderController(context) }
    var config by remember { mutableStateOf(controller.config()) }
    var status by remember { mutableStateOf("") }
    val save: (W1ReminderConfig) -> Unit = {
        controller.update(it)
        config = controller.config()
        status = ""
    }
    val permission =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) save(config.copy(enabled = true)) else status = "Notification permission not granted."
        }
    val toggle = {
        when {
            config.enabled -> save(config.copy(enabled = false))
            controller.available() -> save(config.copy(enabled = true))
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU -> {
                permission.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
            else -> {
                status = "Enable notifications in Android settings."
            }
        }
    }
    W1ReminderControls(config, save, toggle)
    R7aGroup("Delivery") {
        R7aRow("Phone vibration", "Android settings")
        R7aRule()
        R7aRow("Fitbit Air haptics", "Unavailable")
        R7aRule()
        R7aRow("Test phone reminder", action = {
            status =
                if (controller.testPhone()) {
                    "Test notification posted."
                } else {
                    "Enable notifications in Android settings."
                }
        })
        if (config.enabled) {
            R7aRule()
            R7aRow("I moved", "Restart timer", action = {
                controller.reset()
                status = "Timer restarted."
            })
        }
    }
    if (status.isNotEmpty()) R7aNote(status)
    R7aNote("Timer-based, not activity detection. Outside active hours is quiet time. Android may delay reminders.")
    R7aNote("Direct Fitbit Bluetooth control is not qualified.")
}

@Composable
private fun W1ReminderControls(
    config: W1ReminderConfig,
    save: (W1ReminderConfig) -> Unit,
    toggle: () -> Unit,
) {
    R7aGroup("Schedule") {
        R7aRow("Movement reminders", if (config.enabled) "On" else "Off", chosen = config.enabled, action = toggle)
        R7aRule()
        val intervals = reminderIntervals.map { "$it min" }
        R7aChoiceRow("Interval", "${config.minutes} min", intervals) { value ->
            save(config.copy(minutes = reminderIntervals[intervals.indexOf(value)]))
        }
        R7aRule()
        W1ReminderHours(config, save)
    }
}

@Composable
private fun W1ReminderHours(
    config: W1ReminderConfig,
    save: (W1ReminderConfig) -> Unit,
) {
    if (d1ExpandedSquare()) {
        ReminderHour("Active from", config.startHour, config.endHour) { save(config.copy(startHour = it)) }
        R7aRule()
        ReminderHour("Quiet from", config.endHour, config.startHour) { save(config.copy(endHour = it)) }
    } else {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(Modifier.weight(1f)) {
                ReminderHour("Active from", config.startHour, config.endHour) { save(config.copy(startHour = it)) }
            }
            Box(Modifier.weight(1f)) {
                ReminderHour("Quiet from", config.endHour, config.startHour) { save(config.copy(endHour = it)) }
            }
        }
    }
}

@Composable
private fun ReminderHour(
    title: String,
    current: Int,
    other: Int,
    choose: (Int) -> Unit,
) {
    val hours = (0 until HOURS_PER_DAY).filter { it != other }
    val labels = hours.map(::reminderHourLabel)
    R7aChoiceRow(title, reminderHourLabel(current), labels) { choose(hours[labels.indexOf(it)]) }
}

internal fun reminderHourLabel(hour: Int): String = "${hour.toString().padStart(2, '0')}:00"
