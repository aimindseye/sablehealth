package io.github.aimindseye.sablehealth

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class HealthBackupValidationTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val prefs = context.getSharedPreferences("sable_health_m0", Context.MODE_PRIVATE)
    private val reminders = context.getSharedPreferences("w1_reminders", Context.MODE_PRIVATE)

    @Test
    fun unknownWidgetMetricSectionAndWriterKeysAreRejected() {
        val store = emptyStore()
        val snapshot = store.snapshot()
        listOf(
            "ui/view.UNKNOWN",
            "ui/r6.period.UNKNOWN",
            "ui/dashboard.style.UNKNOWN",
            "ui/r6.chart.UNKNOWN",
            "sources/m3.mapping.invalid",
            "sources/m3.preferred.UNKNOWN",
            "sources/m3.mapping.com.${"a".repeat(200)}",
            "device/unknown",
            "reminders/unknown",
            "data/unknown",
        ).forEach { key ->
            check(runCatching { store.restore(key.substringBefore('/'), snapshot + (key to "x")) }.isFailure)
            check(store.snapshot() == snapshot)
        }
    }

    @Test
    fun sourceScopeRejectsDuplicatesOversizeAndInvalidPackages() {
        val store = emptyStore()
        val snapshot = store.snapshot()
        listOf(
            "com.example\ncom.example",
            (1..65).joinToString("\n") { "com.example$it" },
            "com.example\ninvalid",
            "com.${"a".repeat(200)}",
        ).forEach { value ->
            val invalid = snapshot + ("sources/m3.scope" to value)
            check(runCatching { store.restore("sources", invalid) }.isFailure)
            check(store.snapshot() == snapshot)
        }
        val empty = snapshot + ("sources/m3.scope" to "")
        store.restore("sources", empty)
        check(prefs.getStringSet("m3.scope", null) == emptySet<String>())
    }

    @Test
    fun defaultReminderBoundsAndLiveModeCrossChecks() {
        val store = emptyStore()
        val snapshot = store.snapshot()
        listOf(
            "reminders/start" to "20",
            "reminders/end" to "8",
            "reminders/start" to "-1",
            "reminders/end" to "24",
            "data/live_data" to "true",
        ).forEach { value ->
            check(runCatching { store.restore(value.first.substringBefore('/'), snapshot + value) }.isFailure)
            check(store.snapshot() == snapshot)
        }
        val valid = snapshot + ("data/live_data" to "false")
        store.restore("data", valid)
        check(!prefs.getBoolean("live_data", true))
    }

    private fun emptyStore(): LocalBackupStore {
        check(prefs.edit().clear().commit())
        check(reminders.edit().clear().commit())
        return healthBackupStore(context)
    }
}
