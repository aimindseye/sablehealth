package io.github.aimindseye.sablehealth

import android.content.Context
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import io.github.aimindseye.sablehealth.core.DashboardWidget
import io.github.aimindseye.sablehealth.core.LiveMetric
import io.github.aimindseye.sablehealth.core.LivePoint
import io.github.aimindseye.sablehealth.core.LiveSeries
import io.github.aimindseye.sablehealth.core.LiveSnapshot
import io.github.aimindseye.sablehealth.core.LiveStatus
import io.github.aimindseye.sablehealth.core.LiveWindow
import io.github.aimindseye.sablehealth.core.M5CloudRow
import io.github.aimindseye.sablehealth.core.M5CloudSteps
import io.github.aimindseye.sablehealth.core.WidgetStyle
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Instant
import java.time.ZoneId

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h800dp")
class M5DashboardIntegrationTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val now = Instant.now()
    private val zone = ZoneId.systemDefault()
    private val window = LiveWindow(now, zone)
    private val access = ConnectStatus("Available", "fixture", 1, setOf("read.steps"), setOf("read.steps"))

    @Test
    fun dashboardUsesCloudThenFallsBackWithoutAddingLocalSteps() {
        val state = newState()
        val summary = mutableStateOf<M5CloudSteps?>(cloudSteps())
        loadLocal(state)
        state.r6.chooseStepGoal(9000)
        compose.setContent {
            MaterialTheme {
                CompositionLocalProvider(
                    LocalM5CloudSteps provides summary.value,
                    LocalM5CloudActive provides true,
                ) {
                    Column(Modifier.verticalScroll(rememberScrollState())) {
                        LiveHealthPage(state, showRefresh = false)
                    }
                }
            }
        }
        cloudVisible()
        compose.onNodeWithText("321").assertDoesNotExist()
        compose.runOnIdle {
            state.dashboard.save(state.dashboard.widgets, mapOf(DashboardWidget.STEPS to WidgetStyle.TEXT))
        }
        cloudVisible()
        compose.runOnIdle { summary.value = null }
        compose.onNodeWithTag("m5-cloud-steps-value").assertDoesNotExist()
        compose
            .onNode(hasText("Local · cloud summary unavailable") and hasAnyAncestor(hasTestTag("r7-widget-STEPS")))
            .performScrollTo()
            .assertIsDisplayed()
        compose.runOnIdle { summary.value = cloudSteps() }
        cloudVisible()
    }

    @Test
    fun loadingScreenShowsCloudEvenBeforeLocalSnapshotAndRespectsSection() {
        val state = newState()
        compose.setContent {
            MaterialTheme {
                CompositionLocalProvider(LocalM5CloudSteps provides cloudSteps()) {
                    Column(Modifier.verticalScroll(rememberScrollState())) {
                        LiveHealthPage(state, showRefresh = false)
                    }
                }
            }
        }
        cloudVisible()
        compose.runOnIdle { state.section = Section.MOVE }
        cloudVisible()
        compose.runOnIdle { state.section = Section.VITALS }
        compose.onNodeWithTag("m5-cloud-steps-value").assertDoesNotExist()
        compose.runOnIdle { state.section = Section.DASHBOARD }
        cloudVisible()
        compose.runOnIdle { state.chooseSourceScope(setOf("com.sec.android.app.shealth")) }
        compose.onNodeWithTag("m5-cloud-steps-value").assertDoesNotExist()
    }

    @Test
    fun foregroundCloudContentDoesNotExposeCloudInDemoOrBackground() {
        val state = newState()
        val foreground = mutableStateOf(false)
        compose.setContent {
            MaterialTheme {
                M5CloudContent(state, foreground.value) {
                    Column {
                        Text(if (LocalM5CloudActive.current) "Cloud active" else "Cloud inactive")
                        Text(if (LocalM5CloudSteps.current == null) "No summary" else "Summary available")
                    }
                }
            }
        }
        compose.onNodeWithText("Cloud inactive").assertIsDisplayed()
        compose.runOnIdle { foreground.value = true }
        compose.onNodeWithText("Cloud active").assertIsDisplayed()
        compose.onNodeWithText("No summary").assertIsDisplayed()
        compose.runOnIdle { state.chooseDataMode("demo") }
        compose.onNodeWithText("Cloud inactive").assertIsDisplayed()
        compose.runOnIdle {
            state.chooseDataMode("real")
            foreground.value = false
        }
        compose.onNodeWithText("Cloud inactive").assertIsDisplayed()
        compose.onNodeWithText("No summary").assertIsDisplayed()
    }

    @Test
    fun moveUsesQualifiedStepsAndHistoryDoesNotUseLocalCounts() {
        val state = newState()
        loadLocal(state)
        state.section = Section.MOVE
        state.chooseViewMode(Section.MOVE, ViewMode.GRAPHS)
        val summary = mutableStateOf<M5CloudSteps?>(cloudSteps())
        compose.setContent {
            MaterialTheme {
                CompositionLocalProvider(
                    LocalM5CloudSteps provides summary.value,
                    LocalM5CloudActive provides true,
                ) {
                    Column(Modifier.verticalScroll(rememberScrollState())) {
                        LiveHealthPage(state, showRefresh = false)
                    }
                }
            }
        }
        val steps = compose.onNodeWithTag("r7-metric-STEPS")
        steps.performScrollTo().assertIsDisplayed().assert(hasText("42"))
        steps.assert(hasText("Google Health · reconciled"))
        compose.onNodeWithText("321").assertDoesNotExist()
        compose.runOnIdle { state.chooseViewMode(Section.MOVE, ViewMode.TEXT) }
        steps.assert(hasText("42"))
        compose.onNodeWithTag("r7-metric-STEPS").performScrollTo().performClick()
        compose.onNodeWithText("Google Health · reconciled steps").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("1/7 days observed").performScrollTo().assertIsDisplayed()
        compose.runOnIdle { state.chooseViewMode(Section.MOVE, ViewMode.GRAPHS) }
        compose.onNodeWithText("1/7 days observed").performScrollTo().assertIsDisplayed()
        compose.runOnIdle { state.r6.choosePeriod(Section.MOVE, 30) }
        compose.onNodeWithText("1/30 days observed").performScrollTo().assertIsDisplayed()
        compose.runOnIdle { summary.value = null }
        compose.onNodeWithText("Local · cloud summary unavailable").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun trendsUsesOnlyCompletedCloudDaysAndSourcesDistinguishesExport() {
        val state = newState()
        loadLocal(state)
        state.section = Section.TRENDS
        state.chooseViewMode(Section.TRENDS, ViewMode.TEXT)
        val today = cloudSteps().rows.single()
        val summary =
            mutableStateOf<M5CloudSteps?>(
                M5CloudSteps(listOf(today, today.copy(day = today.day.minusDays(1), count = 99L))),
            )
        compose.setContent {
            MaterialTheme {
                CompositionLocalProvider(LocalM5CloudSteps provides summary.value, LocalM5CloudActive provides true) {
                    Column(Modifier.verticalScroll(rememberScrollState())) {
                        LiveHealthPage(state, showRefresh = false)
                        M53CloudSourceStatus()
                    }
                }
            }
        }
        compose.onNodeWithText("99").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Mean · excl. today · n=1").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Fresh reconciled steps available").performScrollTo().assertIsDisplayed()
        compose
            .onNodeWithText("Cloud summary availability is separate from Fitbit export to Health Connect.")
            .performScrollTo()
            .assertIsDisplayed()
        compose.runOnIdle { state.chooseSourceScope(setOf("com.sec.android.app.shealth")) }
        compose.onNodeWithText("99").assertDoesNotExist()
        compose.runOnIdle { summary.value = null }
        compose.onNodeWithText("No fresh daily step summary").performScrollTo().assertIsDisplayed()
    }

    private fun newState(): SableAppState {
        val store = compose.activity.getSharedPreferences("m5-dashboard-integration", Context.MODE_PRIVATE)
        store.edit().clear().commit()
        return SableAppState(store).apply {
            chooseDataMode("real")
            connect = access
        }
    }

    private fun loadLocal(state: SableAppState) {
        val point = LivePoint(window.today, 321.0, now, setOf("fixture.writer"))
        val series = LiveSeries(LiveStatus.AVAILABLE, listOf(point))
        val snapshot = LiveSnapshot(window, mapOf(LiveMetric.STEPS to series), emptyList())
        runBlocking { state.liveHealth.load(access) { snapshot } }
    }

    private fun cloudSteps(): M5CloudSteps =
        M5CloudSteps(
            listOf(
                M5CloudRow(
                    1,
                    "steps",
                    window.today,
                    zone.id,
                    "GOOGLE_DEFAULT_RECONCILED",
                    "count",
                    now,
                    42L,
                    "FRESH",
                    "COMPLETE",
                    now.toEpochMilli(),
                ),
            ),
        )

    private fun cloudVisible() {
        compose.onNodeWithTag("m5-cloud-steps-value").performScrollTo().assertIsDisplayed()
    }
}
