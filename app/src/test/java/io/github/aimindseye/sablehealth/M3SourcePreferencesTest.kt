package io.github.aimindseye.sablehealth

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import io.github.aimindseye.sablehealth.core.LiveMetric
import io.github.aimindseye.sablehealth.core.LiveSnapshot
import io.github.aimindseye.sablehealth.core.LiveWindow
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Instant
import java.time.ZoneOffset

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class M3SourcePreferencesTest {
    @Test
    fun mappingScopePreferenceRestoreAndRemovalAreIndependent() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = context.getSharedPreferences("m3-prefs", Context.MODE_PRIVATE)
        prefs
            .edit()
            .clear()
            .putString("appearance", "dark")
            .putString("m3.mapping.bad", "invalid")
            .putInt("m3.mapping.invalid-type", 1)
            .commit()
        val state = M3SourcePreferences(prefs)
        check(state.scopeLabel() == "All sources")
        check(state.mappings.isEmpty())
        check(state.writers(setOf("writer.a", "")) == setOf("writer.a"))
        state.map("writer.a", "COLMI R02")
        state.map("writer.b", "Fitbit Air")
        check(state.prefer(LiveMetric.SPO2, "writer.a"))
        check(!state.prefer(LiveMetric.SPO2, "writer.a"))
        check(state.select(setOf("writer.b")))
        check(!state.select(setOf("writer.b")))
        check(state.scopeLabel() == "Fitbit Air")
        check(prefs.getStringSet("m3.scope", emptySet()) == setOf("writer.b"))
        val restored = M3SourcePreferences(prefs)
        check(restored.mappings == state.mappings)
        check(restored.preferred == state.preferred)
        check(restored.selected == state.selected)
        check(restored.plan().origins(LiveMetric.SPO2) == setOf("writer.b"))
        check(restored.select(emptySet()))
        check(restored.plan().origins(LiveMetric.SPO2) == setOf("writer.a"))
        check(restored.writers(emptySet()) == setOf("writer.a", "writer.b"))
        restored.map("writer.a", null)
        check(restored.prefer(LiveMetric.SPO2, null))
        check(M3SourcePreferences(prefs).writers(emptySet()) == setOf("writer.b"))
        check(prefs.getString("appearance", null) == "dark")
        check(runCatching { restored.map("", "Fitbit Air") }.isFailure)
        check(runCatching { restored.map("writer", "invalid") }.isFailure)
        check(runCatching { restored.prefer(LiveMetric.HRV, "") }.isFailure)
        check(runCatching { restored.select(setOf("")) }.isFailure)
    }

    @Test
    fun sourceChangeImmediatelyInvalidatesOldSnapshotAndPreservesDiscovery() =
        runBlocking {
            val context = ApplicationProvider.getApplicationContext<Context>()
            val prefs = context.getSharedPreferences("m3-state", Context.MODE_PRIVATE)
            prefs.edit().clear().commit()
            val state = SableAppState(prefs)
            val window = LiveWindow(Instant.parse("2026-11-30T13:00:00Z"), ZoneOffset.UTC)
            val access = ConnectStatus("Available", "fixture", 0)
            val snapshot = LiveSnapshot(window, emptyMap(), emptyList(), writerPackages = setOf("writer.a", "writer.b"))
            state.chooseDataMode("real")
            state.connect = access
            state.liveHealth.load(access) { snapshot }
            check(state.liveHealth.snapshot == snapshot)
            state.chooseSourceScope(setOf("writer.a"))
            check(state.liveHealth.snapshot == null)
            check(state.knownWriters() == setOf("writer.a", "writer.b"))
            check(state.liveRefreshVersion == 1)
            state.chooseSourceScope(setOf("writer.a"))
            check(state.liveRefreshVersion == 1)
            state.choosePreferredSource(LiveMetric.STEPS, "writer.b")
            check(state.liveRefreshVersion == 2)
            state.liveHealth.clear()
            check(state.liveHealth.observedWriters.isEmpty())
        }
}
