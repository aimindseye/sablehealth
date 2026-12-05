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
import androidx.compose.ui.test.performScrollTo
import io.github.aimindseye.sablehealth.core.LiveMetric
import io.github.aimindseye.sablehealth.core.LivePoint
import io.github.aimindseye.sablehealth.core.LiveSeries
import io.github.aimindseye.sablehealth.core.LiveSnapshot
import io.github.aimindseye.sablehealth.core.LiveStatus
import io.github.aimindseye.sablehealth.core.LiveWindow
import io.github.aimindseye.sablehealth.core.M6ActivityMetric
import io.github.aimindseye.sablehealth.core.M6ActivityRow
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Instant
import java.time.ZoneId
import java.util.Locale

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h800dp")
class M6ActivityPresentationTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()
    private val now = Instant.now()
    private val zone = ZoneId.systemDefault()
    private val window = LiveWindow(now, zone)

    private lateinit var originalLocale: Locale

    @Before
    fun useUsRegion() {
        originalLocale = Locale.getDefault(Locale.Category.FORMAT)
        Locale.setDefault(Locale.Category.FORMAT, Locale.US)
    }

    @After
    fun restoreRegion() {
        Locale.setDefault(Locale.Category.FORMAT, originalLocale)
    }

    @Test
    fun moveAndTrendsUseProjectedMetricAndReturnToLocalWhenMissing() {
        val preferences = compose.activity.getSharedPreferences("m6-ui", Context.MODE_PRIVATE)
        preferences.edit().clear().commit()
        val state = SableAppState(preferences)
        state.chooseDataMode("real")
        state.section = Section.MOVE
        state.chooseViewMode(Section.MOVE, ViewMode.TEXT)
        val access = ConnectStatus("Available", "fixture", 1, setOf("read.distance"), setOf("read.distance"))
        state.connect = access
        val localPoint = LivePoint(window.today, 9.0, now, setOf("fixture.writer"))
        val local = LiveSeries(LiveStatus.AVAILABLE, listOf(localPoint))
        val snapshot = LiveSnapshot(window, mapOf(LiveMetric.DISTANCE to local), emptyList())
        runBlocking { state.liveHealth.load(access) { snapshot } }
        val today = M6ActivityRow(M6ActivityMetric.DISTANCE, window.today, zone.id, 2.0, now, now.toEpochMilli())
        val rows = mutableStateOf(listOf(today, today.copy(day = window.today.minusDays(1), value = 4.0)))
        compose.setContent {
            MaterialTheme {
                CompositionLocalProvider(LocalM6Activity provides rows.value, LocalM5CloudActive provides true) {
                    Column(Modifier.verticalScroll(rememberScrollState())) {
                        LiveHealthPage(state, showRefresh = false)
                        M6ActivitySourceStatus()
                    }
                }
            }
        }
        val distance = compose.onNodeWithTag("r7-metric-DISTANCE")
        distance.performScrollTo().assertIsDisplayed().assert(hasText("1.2 mi"))
        distance.assert(hasText("Google Health · reconciled", substring = true))
        compose.onNodeWithText("1/5 fresh daily metrics").performScrollTo().assertIsDisplayed()
        compose.runOnIdle { state.section = Section.TRENDS }
        distance.performScrollTo().assertIsDisplayed().assert(hasText("2.5 mi"))
        compose.runOnIdle {
            state.section = Section.MOVE
            rows.value = emptyList()
        }
        distance.performScrollTo().assertIsDisplayed().assert(hasText("5.6 mi"))
        distance.assert(hasText("Local · cloud summary unavailable"))
    }
}
