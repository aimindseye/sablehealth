package io.github.aimindseye.sablehealth

import android.content.Context
import android.graphics.Bitmap
import android.os.SystemClock
import android.view.View
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.core.view.WindowCompat
import androidx.test.platform.app.InstrumentationRegistry
import io.github.aimindseye.sablehealth.core.DashboardWidget
import io.github.aimindseye.sablehealth.core.DeviceProfile
import io.github.aimindseye.sablehealth.core.LiveHealthPolicy
import io.github.aimindseye.sablehealth.core.LiveMetric
import io.github.aimindseye.sablehealth.core.LivePoint
import io.github.aimindseye.sablehealth.core.LiveSeries
import io.github.aimindseye.sablehealth.core.LiveSleep
import io.github.aimindseye.sablehealth.core.LiveSnapshot
import io.github.aimindseye.sablehealth.core.LiveStage
import io.github.aimindseye.sablehealth.core.LiveStatus
import io.github.aimindseye.sablehealth.core.LiveWindow
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import java.io.File
import java.time.Instant
import java.time.ZoneOffset
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.math.abs

/** Native synthetic-only viewport exercise. Never starts MainActivity or reads Health Connect. */
class M21NativeViewportTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()
    private val window = LiveWindow(Instant.parse("2026-11-26T20:00:00Z"), ZoneOffset.UTC)

    @Test
    fun lightS25Ultra() = exercise("light")

    @Test
    fun darkS25Ultra() = exercise("dark")

    @Test
    fun lightTitan2() = exercise("light", DeviceProfile.TITAN2)

    @Test
    fun darkTitan2() = exercise("dark", DeviceProfile.TITAN2)

    private fun exercise(
        appearance: String,
        profile: DeviceProfile = DeviceProfile.S25_ULTRA,
    ) {
        val current = mutableStateOf(fixtureState(appearance))
        compose.setContent {
            SableHealthTheme(appearance) {
                Surface(Modifier.fillMaxSize()) {
                    key(current.value) {
                        Box { HealthAppContent(current.value, profile) }
                    }
                }
            }
        }
        val failures = mutableListOf<String>()
        val cases =
            linkedMapOf<String, () -> Unit>(
                "dashboard" to { dashboard(appearance, profile) },
                "vitals" to { vitals(appearance, profile) },
                "hrv-graph" to { historyGraph(appearance, LiveMetric.HRV) },
                "hrv-text" to { historyText(appearance, LiveMetric.HRV) },
                "hrv-method" to { historyMethods(appearance, LiveMetric.HRV) },
                "resting-hr-graph" to { historyGraph(appearance, LiveMetric.RESTING_HR) },
                "resting-hr-text" to { historyText(appearance, LiveMetric.RESTING_HR) },
                "resting-hr-method" to { historyMethods(appearance, LiveMetric.RESTING_HR) },
                "move" to { move(appearance, profile) },
                "trends" to { trends(appearance, profile) },
                "sleep-graph" to { sleepGraph(appearance, profile) },
                "sleep-text" to { sleepText(appearance) },
                "sleep-efficiency" to { sleepEfficiencyDetails(appearance) },
                "sources" to { sources(appearance) },
                "source-selection" to { sourceSelection() },
                "overview-methods" to { overviewMethods(appearance) },
                "settings" to { settings(appearance) },
            )
        cases.entries.forEachIndexed { index, (name, run) ->
            if (index > 0) {
                val next = fixtureState(appearance)
                compose.runOnIdle { current.value = next }
                compose.waitForIdle()
            }
            runScreenGroup(name, failures, run)
        }
        check(failures.isEmpty()) { "HOLD_NATIVE_GROUPS: ${failures.joinToString("\n")}" }
    }

    private fun runScreenGroup(
        name: String,
        failures: MutableList<String>,
        run: () -> Unit,
    ) {
        try {
            run()
        } catch (failure: AssertionError) {
            failures.add("$name: ${failure.message}")
        } catch (failure: IllegalStateException) {
            failures.add("$name: ${failure.message}")
        }
    }

    private fun dashboard(
        appearance: String,
        profile: DeviceProfile,
    ) {
        DashboardWidget.entries
            .filter {
                it in listOf(DashboardWidget.STEPS, DashboardWidget.HEART_RATE, DashboardWidget.SLEEP_STAGES, DashboardWidget.HRV)
            }.forEach { full(tag("r7-widget-${it.name}")) }
        if (profile == DeviceProfile.TITAN2) {
            val hero = tag("r7-widget-STEPS").fetchSemanticsNode().boundsInRoot
            val wide = tag("r7-widget-SLEEP_STAGES").fetchSemanticsNode().boundsInRoot
            check(wide.width > hero.width && wide.top >= hero.bottom)
            filledBody(tag("r7-widget-HRV"))
        }
        capture(appearance, "dashboard")
    }

    private fun vitals(
        appearance: String,
        profile: DeviceProfile,
    ) {
        tab(Section.VITALS)
        listOf(LiveMetric.HEART_RATE, LiveMetric.RESTING_HR, LiveMetric.HRV, LiveMetric.RESPIRATORY_RATE).forEach {
            full(tag("r7-metric-${it.name}"))
        }
        if (profile == DeviceProfile.TITAN2) {
            full(tag("r7-metric-SPO2"))
            filledBody(tag("r7-metric-BODY_TEMPERATURE"))
        }
        capture(appearance, "vitals")
    }

    private fun move(
        appearance: String,
        profile: DeviceProfile,
    ) {
        tab(Section.MOVE)
        full(tag("r7-metric-STEPS"))
        full(tag("r7-metric-DISTANCE"))
        full(tag("r7-metric-CALORIES"))
        full(tag("r7-metric-ACTIVE_CALORIES"))
        full(tag("r7-metric-ACTIVE_MINUTES"))
        full(tag("r7-metric-EXERCISE_SESSIONS"))
        full(tag("r7a-row-Heart-rate zones"))
        if (profile == DeviceProfile.TITAN2) {
            filledBody(tag("r7a-row-Heart-rate zones"))
        } else {
            compose.onNodeWithContentDescription("Next metrics").assertDoesNotExist()
        }
        capture(appearance, "move")
        tag("r7-metric-STEPS").performClick()
        full(compose.onNodeWithContentDescription("Steps, 7 days; gaps are missing data"))
        capture(appearance, "move-more")
    }

    private fun trends(
        appearance: String,
        profile: DeviceProfile,
    ) {
        tab(Section.TRENDS)
        listOf(LiveMetric.STEPS, LiveMetric.DISTANCE, LiveMetric.ACTIVE_CALORIES, LiveMetric.CALORIES).forEach {
            full(tag("r7-metric-${it.name}"))
        }
        if (profile == DeviceProfile.TITAN2) {
            full(tag("r7-metric-ACTIVE_MINUTES"))
            filledBody(tag("r7-metric-EXERCISE_SESSIONS"))
        }
        capture(appearance, "trends")
        if (profile == DeviceProfile.TITAN2) {
            repeat(2) { clickIcon("Next metrics") }
        } else {
            compose.onNodeWithContentDescription("Next metrics").assertDoesNotExist()
            full(tag("r7-metric-ACTIVE_MINUTES"))
            full(tag("r7-metric-EXERCISE_SESSIONS"))
            tag("r7-metric-SKIN_TEMPERATURE").performScrollTo()
        }
        full(tag("r7-metric-SKIN_TEMPERATURE"))
    }

    private fun sleepGraph(
        appearance: String,
        profile: DeviceProfile,
    ) {
        tab(Section.SLEEP)
        full(tag("r7-sleep-summary"))
        full(compose.onNodeWithContentDescription("Sleep stage transitions with recorded times"))
        listOf("Previous stage", "Next stage", "Sleep details").forEach { full(tag("r7-icon-$it")) }
        full(tag("r7-choice-Transition labels"))
        if (profile == DeviceProfile.TITAN2) {
            full(compose.onNodeWithText("Light · 20 min"))
            full(compose.onNodeWithText("REM · 20 min"))
            filledBody(tag("d1-sleep-card"))
        }
        capture(appearance, "sleep")
        clickIcon("Sleep details")
        tag("r7a-row-Sleep efficiency").performScrollTo().assertIsDisplayed()
        clickIcon("Sleep details")
    }

    private fun sleepText(appearance: String) {
        tab(Section.SLEEP)
        clickIcon("Text")
        capture(appearance, "sleep-text")
        full(tag("r7-sleep-summary"))
        full(tag("r7a-row-Sleep efficiency"))
        full(tag("r7a-row-Recorded stages"))
        full(tag("r7a-row-Sleep history"))
        full(compose.onNodeWithText("Session-based estimate"))
        full(compose.onNodeWithText("80%"))
        listOf("Light · 20 min", "Deep · 20 min", "REM · 20 min", "Awake · 15 min").forEach {
            full(compose.onNodeWithText(it))
        }
    }

    private fun sleepEfficiencyDetails(appearance: String) {
        tab(Section.SLEEP)
        clickIcon("Text")
        tag("r7a-row-Sleep efficiency").performScrollTo().performClick()
        compose.onNodeWithText("Asleep / session duration × 100").performScrollTo().assertIsDisplayed()
        compose
            .onNodeWithText("Awake location unknown. Only the session ratio is available.")
            .performScrollTo()
            .assertIsDisplayed()
        capture(appearance, "sleep-efficiency")
        tag("r7a-row-Sleep efficiency").performScrollTo().performClick()
    }

    private fun sources(appearance: String) {
        clickIcon("Sources")
        compose.onNodeWithText("Health Connect").assertIsDisplayed()
        capture(appearance, "sources")
        clickIcon("Back")
    }

    private fun sourceSelection() {
        tag("m3-source-selector").performClick()
        full(tag("r7a-row-All sources"))
        tag("r7a-row-COLMI R02").performScrollTo().performClick()
        full(compose.onNodeWithText("COLMI R02 ▾ · Not loaded", useUnmergedTree = true))
        tag("m3-source-selector").performClick()
        tag("r7a-row-All sources").performScrollTo().performClick()
        clickIcon("Sources")
        tag("r7a-row-Identify wearables").performScrollTo().performClick()
        compose.onNodeWithText("Only map an app", substring = true).assertIsDisplayed()
        compose.onNodeWithText("Close").performClick()
        tag("r7a-row-Preferred sources").performScrollTo().performClick()
        tag("r7a-row-SpO₂").performScrollTo().performClick()
        tag("r7a-row-fixture.ring").performScrollTo().performClick()
        compose.onNodeWithText("Close").performClick()
        tag("r7a-row-Compare measurements").performScrollTo().performClick()
        compose.onNodeWithTag("r7-choice-Compare metric", useUnmergedTree = true).assertIsDisplayed()
        full(tag("r7-choice-Compare metric"))
        compose.onNodeWithText("Close").performClick()
        tag("r7a-row-Source coverage").performScrollTo().performClick()
        compose.onNodeWithText("Wearable source coverage").assertIsDisplayed()
        compose.onNodeWithText("Close").performClick()
    }

    private fun overviewMethods(appearance: String) {
        val expected =
            mapOf(
                Section.SLEEP to LiveMetric.SLEEP_DURATION,
                Section.MOVE to LiveMetric.STEPS,
                Section.VITALS to LiveMetric.HEART_RATE,
                Section.TRENDS to LiveMetric.STEPS,
            )
        expected.forEach { (section, metric) ->
            tab(section)
            listOf("Graphs", "Text").forEach { mode ->
                clickIcon(mode)
                val entry = tag("r7-icon-Methods & sources")
                full(entry)
                capture(appearance, "methods-${section.name.lowercase()}-${mode.lowercase()}")
                entry.performClick()
                compose.onNodeWithText("Current source: All sources").assertIsDisplayed()
                compose.onNodeWithText(historyMethod(metric)).performScrollTo().assertIsDisplayed()
                compose.onNodeWithText("Close").performClick()
                full(entry)
            }
        }
    }

    private fun settings(appearance: String) {
        clickIcon("Settings")
        compose.onNodeWithText("Dashboard widgets").assertIsDisplayed()
        capture(appearance, "settings")
        tag("r7a-row-Movement reminders").performScrollTo().performClick()
        full(tag("r7a-row-Movement reminders"))
        listOf("Interval", "Active from", "Quiet from").forEach { full(tag("r7-choice-$it")) }
        full(compose.onNodeWithText("Fitbit Air haptics"))
        full(compose.onNodeWithText("Phone vibration"))
        full(tag("r7a-row-Test phone reminder"))
        capture(appearance, "movement-reminders")
    }

    private fun openHistory(metric: LiveMetric) {
        tab(Section.VITALS)
        clickIcon("Graphs")
        tag("r7-metric-${metric.name}").performClick()
    }

    private fun historyGraph(
        appearance: String,
        metric: LiveMetric,
    ) {
        openHistory(metric)
        val chart = compose.onNodeWithContentDescription("${metric.label}, 7 days; gaps are missing data")
        full(chart)
        listOf("All metrics", "Text", "Graphs", "Previous day", "Next day").forEach { full(tag("r7-icon-$it")) }
        listOf("Historical metric", "History period", "Graph type").forEach { full(tag("r7-choice-$it")) }
        val methods = tag("r7a-row-Method and sources")
        full(methods)
        val methodBounds = methods.fetchSemanticsNode().boundsInRoot
        val dayBounds = tag("r7-icon-Previous day").fetchSemanticsNode().boundsInRoot
        check(methodBounds.bottom <= dayBounds.top + 1f) { "Methods must remain in the history heading" }
        full(compose.onNodeWithText("7/7 days observed"))
        full(compose.onNodeWithText("Observed mean (excl. today):", substring = true))
        capture(appearance, metric.name.lowercase())
    }

    private fun historyText(
        appearance: String,
        metric: LiveMetric,
    ) {
        openHistory(metric)
        clickIcon("Text")
        compose.onNodeWithContentDescription("${metric.label}, 7 days; gaps are missing data").assertDoesNotExist()
        capture(appearance, "${metric.name.lowercase()}-text")
        fullReadingGrid("text")
        verifySharedHistoryControls()
    }

    private fun historyMethods(
        appearance: String,
        metric: LiveMetric,
    ) {
        openHistory(metric)
        clickIcon("Text")
        tag("r7a-row-Method and sources").performClick()
        capture(appearance, "${metric.name.lowercase()}-method")
        full(compose.onNodeWithText(historyMethod(metric)))
        val coverage = compose.onNodeWithText("Coverage: ${LiveStatus.PARTIAL.label} · method v1")
        full(coverage)
        val pager = tag("r10-history-page-controls").fetchSemanticsNode().boundsInRoot
        val status = coverage.fetchSemanticsNode().boundsInRoot
        check(status.top >= pager.top && status.bottom <= pager.bottom)
        compose.onNodeWithText("Observed mean (excl. today):", substring = true).assertDoesNotExist()
        fullReadingGrid("method")
        tag("r10-method-${window.today}").performClick()
        compose.onNodeWithText("Timestamp: ${window.now.atZone(window.zone)}").assertIsDisplayed()
        compose.onNodeWithText("Close").performClick()
        clickIcon("Next observations")
        full(tag("r10-method-${window.today.minusDays(6)}"))
        tag("r7a-row-Method and sources").performClick()
        clickIcon("All metrics")
        clickIcon("Graphs")
    }

    private fun verifySharedHistoryControls() {
        val pager = tag("r10-history-page-controls")
        full(pager)
        val bounds = pager.fetchSemanticsNode().boundsInRoot
        val controls =
            listOf(
                tag("r7-choice-History period"),
                tag("r7-icon-Previous observations"),
                tag("r7-icon-Next observations"),
            )
        controls.forEach {
            full(it)
            val control = it.fetchSemanticsNode().boundsInRoot
            check(control.top >= bounds.top && control.bottom <= bounds.bottom)
        }
    }

    private fun fullReadingGrid(kind: String) {
        val readings = (0L..3L).map { tag("r10-$kind-${window.today.minusDays(it)}") }
        val density = compose.activity.resources.displayMetrics.density
        readings.forEach {
            full(it)
            check(it.fetchSemanticsNode().boundsInRoot.height >= 48f * density - 1f)
        }
        val first = readings[0].fetchSemanticsNode().boundsInRoot
        val second = readings[1].fetchSemanticsNode().boundsInRoot
        val third = readings[2].fetchSemanticsNode().boundsInRoot
        check(first.top == second.top && first.right <= second.left) { "Expected two observations per row" }
        check(third.top >= first.bottom) { "Expected second row" }
        full(tag("r7-icon-Previous observations"))
        full(tag("r7-icon-Next observations"))
        full(compose.onNodeWithText("Page 1/2"))
    }

    private fun tab(section: Section) {
        tag("r7-tab-${section.name}").performClick()
        compose.waitForIdle()
    }

    private fun tag(value: String): SemanticsNodeInteraction = compose.onNodeWithTag(value, useUnmergedTree = true)

    private fun clickIcon(label: String) {
        val node = compose.onNodeWithContentDescription(label)
        if (label == "All metrics" || label == "Sleep details") node.performScrollTo()
        node.performClick()
        compose.waitForIdle()
    }

    private fun full(node: SemanticsNodeInteraction) {
        node.assertIsDisplayed()
        val measured = node.fetchSemanticsNode()
        check(abs(measured.boundsInRoot.width - measured.size.width) <= 1f) {
            "Horizontally clipped: ${measured.config}"
        }
        check(abs(measured.boundsInRoot.height - measured.size.height) <= 1f) {
            "Vertically clipped: ${measured.config}; " +
                "visible=${measured.boundsInRoot.height}, full=${measured.size.height}"
        }
    }

    /** Reject a visible but underfilled primary page. No scrolling before this check. */
    private fun filledBody(last: SemanticsNodeInteraction) {
        full(last)
        val body = tag("d1-page-viewport").fetchSemanticsNode().boundsInRoot
        val end = last.fetchSemanticsNode().boundsInRoot.bottom
        val density = compose.activity.resources.displayMetrics.density
        val gap = (body.bottom - end) / density
        check(gap in 0f..24f) { "HOLD_D1_BODY_FILL: unused bottom gap=${gap}dp; maximum=24dp" }
    }

    private fun capture(
        appearance: String,
        name: String,
    ) {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        compose.runOnIdle {
            val window = compose.activity.window
            val controller = WindowCompat.getInsetsController(window, window.decorView)
            check(controller.isAppearanceLightStatusBars == (appearance == "light"))
            check(controller.isAppearanceLightNavigationBars == (appearance == "light"))
        }
        val directory = File(instrumentation.targetContext.filesDir, "m21-native")
        check(directory.isDirectory || directory.mkdirs())
        val rejected = File(directory, "$appearance-$name-rejected.png")
        val image = renderedFrame(compose.activity.window.decorView, appearance, rejected)
        try {
            saveFrame(image, File(directory, "$appearance-$name.png"))
        } finally {
            image.recycle()
        }
    }

    private fun saveFrame(
        image: Bitmap,
        destination: File,
    ) {
        destination.outputStream().use {
            check(image.compress(Bitmap.CompressFormat.PNG, 100, it))
        }
    }

    private fun awaitDisplayFrame(decor: View) {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        compose.waitForIdle()
        instrumentation.waitForIdleSync()
        // Compose idleness alone does not include the emulator's display compositor and navigation ripples.
        SystemClock.sleep(250)
        val drawn = CountDownLatch(1)
        instrumentation.runOnMainSync {
            decor.postOnAnimation {
                decor.postOnAnimation { drawn.countDown() }
            }
        }
        check(drawn.await(5, TimeUnit.SECONDS)) { "Frame synchronization timed out" }
    }

    private fun renderedFrame(
        decor: View,
        appearance: String,
        rejected: File,
    ): Bitmap {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val diagnostics = mutableListOf<String>()
        var previous: Bitmap? = null
        var previousValid = false
        try {
            repeat(16) { attempt ->
                awaitDisplayFrame(decor)
                val image = instrumentation.uiAutomation.takeScreenshot()
                if (image == null) {
                    diagnostics.add("attempt=${attempt + 1} null screenshot")
                    previousValid = false
                } else {
                    val valid = M21RenderedFrame.valid(image, appearance == "light")
                    val earlier = previous
                    val stable = valid && previousValid && earlier != null && M21RenderedFrame.sameBody(earlier, image)
                    diagnostics.add("attempt=${attempt + 1} valid=$valid stable=$stable ${M21RenderedFrame.describe(image)}")
                    if (stable) return image
                    previous?.recycle()
                    previous = image
                    previousValid = valid
                }
            }
            previous?.let { saveFrame(it, rejected) }
            error("HOLD_RENDERED_SCREENSHOT: ${rejected.name}; ${diagnostics.joinToString("; ")}")
        } finally {
            previous?.recycle()
        }
    }

    private fun fixtureState(appearance: String): SableAppState {
        val preferences = compose.activity.getSharedPreferences("m21-native-fixture-$appearance", Context.MODE_PRIVATE)
        preferences.edit().clear().commit()
        val state = SableAppState(preferences)
        state.chooseDataMode("real")
        state.m3.map("fixture.ring", "COLMI R02")
        state.m3.map("fixture.fitbit", "Fitbit Air")
        val access = ConnectStatus("Available", "Synthetic fixture only", 1, setOf("fixture.read"), setOf("fixture.read"))
        state.connect = access
        runBlocking { state.liveHealth.load(access) { fixtureSnapshot() } }
        return state
    }

    private fun fixtureSnapshot(): LiveSnapshot {
        val start = Instant.parse("2026-11-26T04:00:00Z")
        val middle = start.plusSeconds(3600)
        val end = middle.plusSeconds(900)
        val sleep =
            LiveSleep(
                start,
                end,
                "fixture.fitbit",
                listOf(
                    LiveStage(start, start.plusSeconds(1200), "Light"),
                    LiveStage(start.plusSeconds(1200), start.plusSeconds(2400), "Deep"),
                    LiveStage(start.plusSeconds(2400), middle, "REM"),
                    LiveStage(middle, end, "Awake"),
                ),
            )
        val metrics =
            LiveMetric.entries.associateWith { metric ->
                val value =
                    when (metric) {
                        LiveMetric.HEART_RATE -> 74.0
                        LiveMetric.RESTING_HR -> 62.0
                        LiveMetric.HRV -> 28.0
                        else -> 42.0
                    }
                val offsets =
                    if (metric == LiveMetric.HRV || metric == LiveMetric.RESTING_HR) 0L..6L else 0L..2L step 2
                val points =
                    offsets
                        .map { offset ->
                            LivePoint(
                                window.today.minusDays(offset),
                                value + offset,
                                window.now.minusSeconds(offset * 86400),
                                setOf(if (metric == LiveMetric.SPO2) "fixture.ring" else "fixture.fitbit"),
                            )
                        }.sortedBy { it.day }
                LiveSeries(LiveStatus.PARTIAL, points)
            } + (LiveMetric.SLEEP_DURATION to LiveSeries(LiveStatus.AVAILABLE, LiveHealthPolicy.sleepPoints(listOf(sleep), window)))
        return LiveSnapshot(window, metrics, listOf(sleep))
    }
}
