package io.github.aimindseye.sablehealth

import android.content.Context
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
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
import io.github.aimindseye.sablehealth.core.LiveMetric
import io.github.aimindseye.sablehealth.core.LivePoint
import io.github.aimindseye.sablehealth.core.LiveSeries
import io.github.aimindseye.sablehealth.core.LiveSnapshot
import io.github.aimindseye.sablehealth.core.LiveStatus
import io.github.aimindseye.sablehealth.core.LiveWindow
import io.github.aimindseye.sablehealth.core.M7RecoveryMetric
import io.github.aimindseye.sablehealth.core.M7RecoveryRow
import io.github.aimindseye.sablehealth.core.M7_RECOVERY_SOURCE
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h800dp")
class M7RecoveryPresentationTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()
    private val now = Instant.now()
    private val zone = ZoneId.systemDefault()
    private val window = LiveWindow(now, zone)

    @Test
    fun yesterdayRecoveryIsDatedAndFallbackRemainsLocal() {
        val preferences = compose.activity.getSharedPreferences("m7-ui", Context.MODE_PRIVATE)
        preferences.edit().clear().commit()
        val state = SableAppState(preferences)
        state.chooseDataMode("real")
        state.section = Section.VITALS
        state.chooseViewMode(Section.VITALS, ViewMode.TEXT)
        val access = ConnectStatus("Available", "fixture", 1, setOf("read.hrv"), setOf("read.hrv"))
        state.connect = access
        val localPoint = LivePoint(window.today, 11.0, now, setOf("fixture.writer"))
        val local = LiveSeries(LiveStatus.AVAILABLE, listOf(localPoint))
        val snapshot = LiveSnapshot(window, mapOf(LiveMetric.HRV to local), emptyList())
        runBlocking { state.liveHealth.load(access) { snapshot } }
        val day = window.today.minusDays(1)
        val row = M7RecoveryRow(M7RecoveryMetric.HRV, day, zone.id, 42.5, now, now.toEpochMilli())
        val rows = mutableStateOf(listOf(row))
        compose.setContent {
            MaterialTheme {
                CompositionLocalProvider(LocalM7Recovery provides rows.value, LocalM5CloudActive provides true) {
                    Column(Modifier.verticalScroll(rememberScrollState())) {
                        LiveHealthPage(state, showRefresh = false)
                        M7RecoverySourceStatus()
                    }
                }
            }
        }
        val hrv = compose.onNodeWithTag("r7-metric-HRV")
        hrv.performScrollTo().assertIsDisplayed().assert(hasText("42.5 ms"))
        hrv.assert(hasText("Daily HRV (RMSSD)"))
        val shortDate = day.format(DateTimeFormatter.ofPattern("MMM d"))
        hrv.assert(hasText("Google Health · $shortDate"))
        compose.onNodeWithText("1/5 fresh daily metrics").performScrollTo().assertIsDisplayed()
        compose.runOnIdle { state.section = Section.DASHBOARD }
        compose.onNodeWithTag("r7-widget-HRV").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Daily HRV (RMSSD)").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("42.5 ms").performScrollTo().assertIsDisplayed()
        compose.runOnIdle { state.section = Section.VITALS }
        hrv.performScrollTo().performClick()
        compose.onNodeWithText("Daily HRV (RMSSD) · Google Health").performScrollTo().assertIsDisplayed()
        compose.runOnIdle { state.r6.chooseMetric(Section.VITALS, null) }
        compose.runOnIdle { rows.value = emptyList() }
        hrv.performScrollTo().assertIsDisplayed().assert(hasText("11 ms"))
        hrv.assert(hasText("Local · cloud summary unavailable"))
    }

    @Test
    fun sleepContextAndMethodsKeepDailyRecoverySeparateFromSessionAndRawSamples() {
        val day = window.today.minusDays(1)
        val point = LivePoint(day, 96.5, null, emptySet(), summaryLabel = M7_RECOVERY_SOURCE)
        val series = LiveSeries(LiveStatus.AVAILABLE, listOf(point))
        val snapshot = LiveSnapshot(window, mapOf(LiveMetric.SPO2 to series), emptyList())
        val selected = mutableStateOf(day)
        compose.setContent {
            MaterialTheme {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    M7SleepRecovery(snapshot, selected.value)
                    HistoryEvidenceBody(LiveMetric.SPO2, series.status, listOf(point), zone, series)
                }
            }
        }
        compose.onNodeWithText("Google Health daily recovery · $day").performScrollTo().assertIsDisplayed()
        compose
            .onNodeWithText("Daily values may represent different sources from this sleep session.")
            .performScrollTo()
            .assertIsDisplayed()
        val disclaimer = compose.onNodeWithText("Daily values may represent different sources from this sleep session.")
        val metric = compose.onNodeWithText("Daily SpO₂ mean")
        check(disclaimer.fetchSemanticsNode().boundsInRoot.top < metric.fetchSemanticsNode().boundsInRoot.top)
        metric.performScrollTo().assertIsDisplayed()
        compose
            .onNodeWithText("Provider daily mean oxygen saturation, not a current spot reading.")
            .performScrollTo()
            .assertIsDisplayed()
        compose.onNodeWithText("Coverage: Available · cloud summary v3").performScrollTo().assertIsDisplayed()
        compose.runOnIdle { selected.value = day.minusDays(1) }
        compose.onNodeWithText("Google Health daily recovery · $day").assertDoesNotExist()
    }
}
