package io.github.aimindseye.sablehealth

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class M8HealthRecoveryTest {
    @Test
    fun freshPreferenceRestoreDoesNotTransferConsentOrAlarm() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = context.getSharedPreferences("sable_health_m0", Context.MODE_PRIVATE)
        val reminders = context.getSharedPreferences("w1_reminders", Context.MODE_PRIVATE)
        prefs
            .edit()
            .putString("appearance", "dark")
            .putInt("r6.goal.steps", 8000)
            .putString("m3.preferred.SLEEP_DURATION", "com.fitbit.FitbitMobile")
            .putBoolean("onboarded", true)
            .putBoolean("fitbit.sync.user_confirmed", true)
            .commit()
        reminders
            .edit()
            .putBoolean("enabled", true)
            .putInt("minutes", 45)
            .putLong("due", 123L)
            .commit()
        val before = healthBackupStore(context).snapshot()
        prefs.edit().clear().commit()
        reminders.edit().clear().commit()
        val after = healthBackupStore(context)
        after.categories.forEach { after.restore(it.id, before) }
        check(after.snapshot() == before)
        check(!prefs.getBoolean("onboarded", false) && !prefs.getBoolean("fitbit.sync.user_confirmed", false))
        check(!reminders.getBoolean("enabled", false) && !reminders.contains("due"))
    }
}
