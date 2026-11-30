package io.github.aimindseye.sablehealth

import android.content.Context
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import io.github.aimindseye.sablehealth.core.DeviceProfile
import io.github.aimindseye.sablehealth.core.LiveMetric
import io.github.aimindseye.sablehealth.core.LivePoint
import io.github.aimindseye.sablehealth.core.LiveSeries
import io.github.aimindseye.sablehealth.core.LiveSleep
import io.github.aimindseye.sablehealth.core.LiveSnapshot
import io.github.aimindseye.sablehealth.core.LiveStage
import io.github.aimindseye.sablehealth.core.LiveStatus
import io.github.aimindseye.sablehealth.core.LiveWindow
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.Instant
import java.time.ZoneOffset

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class M3InteractionCoverageTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()
    private val window = LiveWindow(Instant.parse("2026-11-30T13:00:00Z"), ZoneOffset.UTC)
    private val access = ConnectStatus("Available", "fixture", 0)
    private val fitbit = "com.fitbit.FitbitMobile"
    private val ring = "nodomain.freeyourgadget.gadgetbridge"

    @Test
    fun coverageDistinguishesTimestampDailyTotalCandidateAndMissing() {
        val state = fixture()
        val timestamp = window.now.minusSeconds(60)
        val steps = LivePoint(window.today, 500.0, null, setOf(fitbit))
        val pulse = LivePoint(window.today, 72.0, timestamp, setOf(fitbit))
        val metrics =
            mapOf(
                LiveMetric.STEPS to LiveSeries(LiveStatus.AVAILABLE, listOf(steps)),
                LiveMetric.HEART_RATE to LiveSeries(LiveStatus.AVAILABLE, listOf(pulse)),
                LiveMetric.SPO2 to LiveSeries(LiveStatus.NO_RECORDS, candidateWriters = setOf(fitbit)),
            )
        runBlocking {
            state.liveHealth.load(access) { LiveSnapshot(window, metrics, emptyList(), writerPackages = setOf(ring)) }
        }
        state.m3.map(fitbit, "Fitbit Air")
        show {
            CompositionLocalProvider(LocalM3Mappings provides state.m3.mappings) {
                M3CoverageDialog(state) {}
            }
        }
        clickRow("Fitbit Air")
        verifyRow(LiveMetric.STEPS.label, "Daily total · ${window.today}")
        verifyRow(LiveMetric.HEART_RATE.label, localTime(timestamp, window.zone))
        verifyRow(LiveMetric.SPO2.label, "Candidate · no selected reading")
        verifyRow(LiveMetric.HRV.label, "Not observed in current view")
        clickRow("All writer apps")
        clickRow("Gadgetbridge")
        verifyRow(LiveMetric.STEPS.label, "Not observed in current view")
        compose.runOnIdle { state.liveHealth.clear(keepWriters = true) }
        visible("No measurements loaded in the current view.")
        clickRow("All writer apps")
        visible("Fitbit Air")
    }

    @Test
    fun emptySourceScopeAndSingleWriterComparisonDoNotOfferInvalidRead() {
        val state = fixture()
        show { M3SourcesPanel(state) }
        clickRow("Viewing source")
        visible("No writer apps observed yet. Refresh or scan record coverage.")
        clickRow("All sources")
        clickRow("Compare measurements")
        visible("At least two writer apps are required. Refresh or scan record coverage.")
        compose.onNodeWithText("Compare", substring = false).assertDoesNotExist()
        compose.onNodeWithText("Close").performClick()
        compose.runOnIdle { state.m3.map(fitbit, "Fitbit Air") }
        clickRow("Compare measurements")
        visible("At least two writer apps are required. Refresh or scan record coverage.")
        compose.onNodeWithText("Close").performClick()
    }

    @Test
    fun mappingRemovalAndIndividualWriterScopePreserveWriterIdentity() {
        val state = fixture()
        state.m3.map(fitbit, "Fitbit Air")
        state.m3.map(ring, "COLMI R02")
        show { M3SourcesPanel(state) }
        clickRow("Identify wearables")
        clickRow("Google Health")
        clickRow("App label only")
        compose.runOnIdle {
            check(fitbit !in state.m3.mappings)
            check(state.knownWriters() == setOf(ring))
        }
        compose.onNodeWithText("Close").performClick()
        clickRow("Viewing source")
        clickRow("Gadgetbridge")
        compose.runOnIdle { check(state.m3.selected == setOf(ring)) }
        clickRow("Viewing source")
        clickRow("All sources")
        compose.runOnIdle { check(state.m3.selected.isEmpty()) }
    }

    @Test
    fun comparisonSelectionInvalidatesStaleResultsAndRejectsSameWriter() {
        val ready = CompletableDeferred<Unit>()
        val requested = mutableListOf<Pair<LiveMetric, String>>()
        show {
            ComparisonForm(listOf(fitbit, ring), access) { plan, at ->
                val metric = requireNotNull(plan.target)
                val writer = plan.global.single()
                requested.add(metric to writer)
                ready.await()
                val series =
                    if (writer == fitbit) {
                        LiveSeries(LiveStatus.AVAILABLE, listOf(LivePoint(at.today, 50.0, null, setOf(writer))))
                    } else {
                        LiveSeries(LiveStatus.NO_RECORDS)
                    }
                LiveSnapshot(at, mapOf(metric to series), emptyList())
            }
        }
        compose.onNodeWithText("Compare", substring = false).performScrollTo().performClick()
        visible("Reading selected sources…")
        compose.runOnIdle { ready.complete(Unit) }
        visible("50")
        visible("No observation today")
        verifyRow("Google Health", "Available · Daily total or unavailable")
        compose.runOnIdle {
            assertEquals(listOf(LiveMetric.STEPS to fitbit, LiveMetric.STEPS to ring), requested.toList())
            requested.clear()
        }
        choose("First writer", ring)
        visible("Choose two different writer apps.")
        compose.onNodeWithText("Compare", substring = false).assertDoesNotExist()
        compose.onNodeWithText("50").assertDoesNotExist()
        choose("Second writer", fitbit)
        compose.onNodeWithTag("r7-choice-First writer").assert(hasText("Gadgetbridge"))
        compose.onNodeWithTag("r7-choice-Second writer").assert(hasText("Google Health"))
        choose("Compare metric", LiveMetric.DISTANCE.label)
        compose.onNodeWithTag("r7-choice-Compare metric").assert(hasText(LiveMetric.DISTANCE.label))
        compose.onNodeWithText("No observation today").assertDoesNotExist()
        compose.runOnIdle { assertEquals(emptyList<Pair<LiveMetric, String>>(), requested.toList()) }
        compose.onNodeWithText("Compare", substring = false).performScrollTo().performClick()
        visible("No observation today")
        compose.onNodeWithText("Distance · ", substring = true).performScrollTo().assertIsDisplayed()
        compose.runOnIdle {
            assertEquals(listOf(LiveMetric.DISTANCE to ring, LiveMetric.DISTANCE to fitbit), requested.toList())
        }
    }

    @Test
    fun globalSelectorClosesWhenBackgroundedAndUpdatesScopeOnReturn() {
        val state = fixture()
        state.m3.map(ring, "COLMI R02")
        val foreground = mutableStateOf(true)
        compose.setContent {
            MaterialTheme { HealthAppContent(state, DeviceProfile.Q25, foreground.value) }
        }
        compose.onNodeWithTag("m3-source-selector").performClick()
        compose.onNodeWithText("Viewing source").assertIsDisplayed()
        compose.runOnIdle { foreground.value = false }
        compose.onNodeWithText("Viewing source").assertDoesNotExist()
        compose.runOnIdle { foreground.value = true }
        clickRow("COLMI R02")
        compose.runOnIdle {
            check(state.m3.selected == setOf(ring))
            check(state.liveRefreshVersion == 1)
        }
        compose.onNodeWithTag("m3-source-selector").assert(hasText("COLMI R02", substring = true))
        compose.onNodeWithTag("m3-source-selector").performClick()
        clickRow("All sources")
        compose.runOnIdle { check(state.liveRefreshVersion == 2) }
    }

    @Test
    fun overviewMethodsAreReachableInBothModesAndRetainCurrentScope() {
        val state = fixture()
        state.m3.map(ring, "COLMI R02")
        state.m3.select(setOf(ring))
        val snapshot = LiveSnapshot(window, emptyMap(), emptyList())
        runBlocking { state.liveHealth.load(access) { snapshot } }
        show { LiveHealthPage(state, showRefresh = false) }
        listOf(Section.SLEEP, Section.MOVE, Section.VITALS, Section.TRENDS).forEach { section ->
            ViewMode.entries.forEach { mode ->
                compose.runOnIdle {
                    state.section = section
                    state.chooseViewMode(section, mode)
                }
                compose
                    .onNodeWithTag("r7-icon-Methods & sources", useUnmergedTree = true)
                    .performScrollTo()
                    .performClick()
                visible("Current source: COLMI R02")
                compose.onNodeWithText("Close").performClick()
                compose.runOnIdle { assertEquals(mode, state.modeFor(section)) }
            }
        }
    }

    @Test
    fun metricMethodsSelectExistingObservationsWithoutChangingScope() {
        val state = fixture()
        state.section = Section.TRENDS
        val point = LivePoint(window.today, 500.0, null, setOf(fitbit))
        val snapshot =
            LiveSnapshot(
                window,
                mapOf(LiveMetric.STEPS to LiveSeries(LiveStatus.AVAILABLE, listOf(point))),
                emptyList(),
            )
        show { M31MetricMethodsDialog(state, snapshot, listOf(LiveMetric.STEPS, LiveMetric.DISTANCE)) {} }
        visible("Observed means exclude today.")
        visible(historyMethod(LiveMetric.STEPS))
        compose
            .onNodeWithTag("r10-method-${window.today}")
            .performScrollTo()
            .assert(hasText("Google Health", substring = true))
        choose("Methods metric", LiveMetric.DISTANCE.label)
        visible("No observations in this period.")
        compose.runOnIdle { assertEquals(emptySet<String>(), state.m3.selected) }
    }

    @Test
    fun sleepMethodsShareSelectionAndHandleMissingSessions() {
        val state = fixture()
        state.section = Section.SLEEP
        val first = LiveSleep(window.now.minusSeconds(7200), window.now.minusSeconds(3600), fitbit, emptyList())
        val second = LiveSleep(window.now.minusSeconds(1800), window.now, ring, emptyList())
        val sessions = mutableStateOf(listOf(first, second))
        val selection = mutableIntStateOf(1)
        val snapshot = LiveSnapshot(window, emptyMap(), listOf(first, second))
        show { M31SleepMethodsDialog(state, snapshot, sessions.value, selection) {} }
        visible("Source: Gadgetbridge")
        choose("Sleep session", "Session 1")
        visible("Source: Google Health")
        compose.runOnIdle {
            assertEquals(0, selection.intValue)
            selection.intValue = 99
            sessions.value = listOf(second)
        }
        visible("Source: Gadgetbridge")
        compose.runOnIdle { sessions.value = emptyList() }
        visible("No sleep session in the selected view.")
    }

    @Test
    fun sleepOverviewUsesCurrentSessionInMethods() {
        val state = fixture()
        state.section = Section.SLEEP
        state.chooseViewMode(Section.SLEEP, ViewMode.TEXT)
        val first = LiveSleep(window.now.minusSeconds(7200), window.now.minusSeconds(3600), fitbit, emptyList())
        val second = LiveSleep(window.now.minusSeconds(1800), window.now, ring, emptyList())
        val snapshot = LiveSnapshot(window, emptyMap(), listOf(first, second))
        show { LiveSleepPage(state, snapshot) }
        choose("Sleep session", "Session 2")
        compose.onNodeWithTag("r7-icon-Methods & sources", useUnmergedTree = true).performScrollTo().performClick()
        visible("Source: Gadgetbridge")
        compose.onNodeWithText("Close").performClick()
        compose.onNodeWithTag("r7-choice-Sleep session").assert(hasText("Session 2"))
    }

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun sleepMethodsRemainAvailableForAllGraphTypesWithRecordedStages() {
        val state = fixture()
        state.section = Section.SLEEP
        state.chooseViewMode(Section.SLEEP, ViewMode.GRAPHS)
        val start = window.now.minusSeconds(3600)
        val session = LiveSleep(start, window.now, fitbit, listOf(LiveStage(start, window.now, "Light")))
        val snapshot = LiveSnapshot(window, emptyMap(), listOf(session))
        state.r6.chooseSleepGraph("Timeline")
        show { LiveSleepPage(state, snapshot) }
        listOf("Timeline", "Donut", "Stacked").forEach { graph ->
            choose("Sleep graph type", graph)
            compose
                .onNodeWithTag("r7-icon-Methods & sources", useUnmergedTree = true)
                .performScrollTo()
                .performClick()
            visible("Source: Google Health")
            visible("Recorded stages (if exported)")
            clickRow("Sleep efficiency")
            visible("Calculate & verify · sleep v1")
            compose.onNodeWithText("Close").performClick()
            compose.runOnIdle { assertEquals(graph, state.r6.sleepGraph) }
        }
    }

    @Test
    fun labeledAndCompactMethodsButtonsInvokeSameAction() {
        var clicks = 0
        val expanded = mutableStateOf(true)
        show { M31MethodsButton({ clicks++ }, expanded.value) }
        compose.onNodeWithTag("r7-icon-Methods & sources", useUnmergedTree = true).performClick()
        compose.runOnIdle {
            assertEquals(1, clicks)
            expanded.value = false
        }
        compose.onNodeWithTag("r7-icon-Methods & sources", useUnmergedTree = true).performClick()
        compose.runOnIdle { assertEquals(2, clicks) }
    }

    private fun fixture(): SableAppState {
        val prefs = compose.activity.getSharedPreferences("m3-interactions", Context.MODE_PRIVATE)
        prefs.edit().clear().commit()
        return SableAppState(prefs).apply {
            chooseDataMode("real")
            connect = access
        }
    }

    private fun show(content: @Composable () -> Unit) {
        compose.setContent {
            MaterialTheme { Column(Modifier.verticalScroll(rememberScrollState())) { content() } }
        }
    }

    private fun clickRow(label: String) {
        compose.onNodeWithTag("r7a-row-$label", useUnmergedTree = true).performScrollTo().performClick()
    }

    private fun verifyRow(
        label: String,
        detail: String,
    ) {
        compose.onNodeWithTag("r7a-row-$label").performScrollTo().assert(hasText(detail))
    }

    private fun visible(value: String) {
        compose.onNodeWithText(value).performScrollTo().assertIsDisplayed()
    }

    private fun choose(
        label: String,
        option: String,
    ) {
        compose.onNodeWithTag("r7-choice-$label", useUnmergedTree = true).performScrollTo().performClick()
        compose.onNodeWithText(option).performClick()
    }
}
