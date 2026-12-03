package io.github.aimindseye.sablehealth

import android.content.Context
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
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
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Instant
import java.time.ZoneOffset

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class M3UiTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()
    private val ring = "nodomain.freeyourgadget.gadgetbridge"
    private val fitbit = "com.fitbit.FitbitMobile"

    @Test
    fun sourcePanelMapsFiltersAndSetsStrictMetricPreference() {
        val state = fixture()
        compose.setContent {
            MaterialTheme {
                Column(Modifier.verticalScroll(rememberScrollState())) { M3SourcesPanel(state) }
            }
        }
        row("Identify wearables")
        compose
            .onNodeWithText("Reported device metadata takes priority.", substring = true)
            .performScrollTo()
            .assertIsDisplayed()
        row("Gadgetbridge")
        row("COLMI R02")
        row("Google Health")
        row("Fitbit Air")
        compose.onNodeWithText("Close").performClick()
        row("Viewing source")
        row("COLMI R02")
        compose.runOnIdle { check(state.m3.selected == setOf(ring)) }
        row("Viewing source")
        row("All sources")
        row("Preferred sources")
        row("SpO₂")
        row("Gadgetbridge")
        compose.runOnIdle { check(state.m3.preferred[LiveMetric.SPO2] == ring) }
        row("SpO₂")
        row("Automatic")
        compose.onNodeWithText("Close").performClick()
        row("Source coverage")
        compose.onNodeWithText("Wearable source coverage").assertIsDisplayed()
        compose.onNodeWithText("Close").performClick()
        row("Compare measurements")
        compose.onNodeWithTag("r7-choice-Compare metric", useUnmergedTree = true).assertIsDisplayed()
        compose.onNodeWithText("Close").performClick()
    }

    @Test
    fun comparisonDisplaysIndependentTodayValues() {
        compose.setContent {
            MaterialTheme {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    ComparisonForm(listOf(fitbit, ring), ConnectStatus("Available", "fixture", 0)) { plan, window ->
                        val source = plan.global.single()
                        val value = if (source == fitbit) 72.0 else 97.0
                        val point = LivePoint(window.today, value, window.now, setOf(source))
                        val series = LiveSeries(LiveStatus.AVAILABLE, listOf(point))
                        LiveSnapshot(window, mapOf(requireNotNull(plan.target) to series), emptyList())
                    }
                }
            }
        }
        compose.onNodeWithText("Compare", substring = false).performScrollTo().performClick()
        compose.onNodeWithText("72").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("97").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun methodTraceShowsScopeCandidatesAndExcludedOverlaps() {
        compose.setContent {
            MaterialTheme {
                M3DecisionNotes(
                    LiveSeries(
                        LiveStatus.AVAILABLE,
                        candidateWriters = setOf(fitbit, ring),
                        originFilter = setOf(ring),
                        excludedOverlaps = 1,
                    ),
                )
            }
        }
        compose.onNodeWithText("Selected source: Gadgetbridge").assertIsDisplayed()
        compose.onNodeWithText("Candidate writer apps: 2", substring = true).assertIsDisplayed()
        compose.onNodeWithText("Overlapping sessions excluded: 1").assertIsDisplayed()
    }

    @Test
    fun companionExplainsAuthorizationBoundary() {
        val state = fixture()
        compose.setContent {
            MaterialTheme {
                Column(Modifier.verticalScroll(rememberScrollState())) { R7aCompanionPage(state) }
            }
        }
        compose
            .onNodeWithText("Manage Google cloud authorization in Sable Health Bridge.", substring = true)
            .performScrollTo()
            .assertIsDisplayed()
    }

    private fun fixture(): SableAppState {
        val prefs = compose.activity.getSharedPreferences("m3-ui", Context.MODE_PRIVATE)
        prefs.edit().clear().commit()
        val state = SableAppState(prefs)
        state.chooseDataMode("real")
        val access = ConnectStatus("Available", "fixture", 0)
        state.connect = access
        val window = LiveWindow(Instant.parse("2026-11-30T13:00:00Z"), ZoneOffset.UTC)
        runBlocking {
            state.liveHealth.load(access) {
                LiveSnapshot(window, emptyMap(), emptyList(), writerPackages = setOf(fitbit, ring))
            }
        }
        return state
    }

    private fun row(label: String) {
        compose.onNodeWithTag("r7a-row-$label", useUnmergedTree = true).performScrollTo().performClick()
    }
}
