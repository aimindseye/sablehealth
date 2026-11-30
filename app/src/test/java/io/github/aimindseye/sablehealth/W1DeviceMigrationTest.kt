package io.github.aimindseye.sablehealth

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import io.github.aimindseye.sablehealth.core.DeviceProfile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class W1DeviceMigrationTest {
    @Test
    fun retiredProfileMigratesWithoutResettingOtherPreferences() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = context.getSharedPreferences("w1-device-migration", Context.MODE_PRIVATE)
        listOf("Q25", "P26", "unknown").forEach { retired ->
            prefs
                .edit()
                .clear()
                .putString("profile", retired)
                .putString("appearance", "dark")
                .putBoolean("onboarded", true)
                .commit()
            val state = SableAppState(prefs)
            assertEquals("auto", state.profileOverride)
            assertEquals("auto", prefs.getString("profile", null))
            assertEquals("dark", state.appearance)
            assertTrue(state.onboarded)
            assertEquals(DeviceProfile.S25_ULTRA, state.selectedProfile(DeviceProfile.S25_ULTRA))
            state.chooseProfile("TITAN2")
            assertEquals(DeviceProfile.TITAN2, SableAppState(prefs).selectedProfile(DeviceProfile.S25_ULTRA))
            state.chooseProfile("P26")
            assertEquals("auto", state.profileOverride)
        }
        prefs.edit().clear().commit()
        assertEquals("auto", SableAppState(prefs).profileOverride)
    }
}
