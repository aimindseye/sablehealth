package io.github.aimindseye.sablehealth

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class HealthBackupStoreTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val prefs = context.getSharedPreferences("sable_health_m0", Context.MODE_PRIVATE)
    private val reminders = context.getSharedPreferences("w1_reminders", Context.MODE_PRIVATE)

    @Test
    fun realSettingsRoundTripWithExclusions() {
        seedSettings()
        val store = healthBackupStore(context)
        val data = store.snapshot()
        check(
            data.keys.none { key ->
                listOf("onboarded", "user_confirmed", "due", "enabled").any(key::endsWith)
            },
        )
        prefs
            .edit()
            .putString("appearance", "light")
            .putString("m3.mapping.com.fitbit.FitbitMobile", "COLMI R02")
            .commit()
        store.restore("ui", data)
        check(prefs.getString("appearance", "") == "dark")
        check(prefs.getString("m3.mapping.com.fitbit.FitbitMobile", "") == "COLMI R02")
        store.restore("sources", data)
        check(prefs.getString("m3.mapping.com.fitbit.FitbitMobile", "") == "Fitbit Air")
        store.restore("data", data)
        store.restore("device", data)
        check(runCatching { store.restore("reminders", data) }.isFailure)
        reminders
            .edit()
            .putBoolean("enabled", false)
            .putInt("minutes", 60)
            .commit()
        store.restore("reminders", data)
        check(reminders.getInt("minutes", 0) == 45 && !reminders.getBoolean("enabled", true))
        check(reminders.getLong("due", 0) == 123L)
        assertInvalidSettings(store, data)
    }

    private fun seedSettings() {
        prefs
            .edit()
            .clear()
            .putString("appearance", "dark")
            .putString("profile", "auto")
            .putString("dashboard.widgets.v1", "STEPS,HEART_RATE,SLEEP_STAGES,HRV")
            .putString("dashboard.style.STEPS", "GRAPH")
            .putString("view.SLEEP", "TEXT")
            .putInt("r6.period.SLEEP", 7)
            .putString("r6.chart.STEPS", "BAR")
            .putString("r6.sleep.graph", "Donut")
            .putString("r6.sleep.labels", "Selected")
            .putInt("r6.goal.steps", 8000)
            .putBoolean("demo", false)
            .putBoolean("live_data", true)
            .putInt("refresh_minutes", 0)
            .putBoolean("onboarded", true)
            .putBoolean("fitbit.sync.user_confirmed", true)
            .putString("m3.mapping.com.fitbit.FitbitMobile", "Fitbit Air")
            .putString("m3.preferred.SLEEP_DURATION", "com.fitbit.FitbitMobile")
            .putStringSet("m3.scope", setOf("com.fitbit.FitbitMobile"))
            .commit()
        reminders
            .edit()
            .clear()
            .putBoolean("enabled", true)
            .putInt("minutes", 45)
            .putInt("start", 7)
            .putInt("end", 20)
            .putLong("due", 123)
            .commit()
    }

    private fun assertInvalidSettings(
        store: LocalBackupStore,
        data: Map<String, String>,
    ) {
        listOf(
            "ui/appearance" to "unknown",
            "ui/dashboard.widgets.v1" to "STEPS",
            "ui/r6.chart.STEPS" to "bad",
            "ui/dashboard.style.STEPS" to "bad",
            "ui/r6.period.SLEEP" to "999",
            "ui/r6.goal.steps" to "-1",
            "ui/view.SLEEP" to "bad",
            "ui/r6.sleep.graph" to "bad",
            "ui/r6.sleep.labels" to "bad",
            "device/profile" to "unknown",
            "data/demo" to "true",
            "data/refresh_minutes" to "-1",
            "reminders/start" to "20",
            "reminders/minutes" to "999",
            "sources/m3.scope" to "bad",
            "sources/m3.preferred.SLEEP_DURATION" to "bad",
            "sources/m3.mapping.com.fitbit.FitbitMobile" to "unknown",
        ).forEach { invalid -> check(runCatching { store.validate(data + invalid) }.isFailure) }
    }
}
