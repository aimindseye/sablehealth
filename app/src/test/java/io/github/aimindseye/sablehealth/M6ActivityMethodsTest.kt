package io.github.aimindseye.sablehealth

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.mutableStateOf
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
import io.github.aimindseye.sablehealth.core.LiveStatus
import io.github.aimindseye.sablehealth.core.M6_CLOUD_SOURCE
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate
import java.time.ZoneOffset

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h800dp")
class M6ActivityMethodsTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()
    private val day = LocalDate.parse("2026-12-04")
    private val point = LivePoint(day, 30.0, null, emptySet(), summaryLabel = M6_CLOUD_SOURCE)
    private val series = LiveSeries(LiveStatus.AVAILABLE, listOf(point))

    @Test
    fun methodsDistinguishCloudExerciseDurationCountsAndDailyTotals() {
        val metric = mutableStateOf(LiveMetric.ACTIVE_MINUTES)
        compose.setContent {
            MaterialTheme {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    HistoryEvidenceBody(metric.value, series.status, listOf(point), ZoneOffset.UTC, series)
                }
            }
        }
        visible("Elapsed completed exercise session minutes, including pauses, by start day.")
        visible("Coverage: Available · cloud summary v2")
        visible("Up to seven qualified days; missing days stay missing. Means exclude today.")
        compose.onNodeWithTag("r10-method-$day").performScrollTo().performClick()
        compose.onNodeWithText("Source: $M6_CLOUD_SOURCE").assertIsDisplayed()
        compose.onNodeWithText("Close").performClick()
        compose.runOnIdle { metric.value = LiveMetric.EXERCISE_SESSIONS }
        visible("Completed reconciled sessions by start day. Zero means no returned sessions.")
        compose.runOnIdle { metric.value = LiveMetric.DISTANCE }
        visible("Google Health provider-reconciled daily totals. No local totals are added.")
    }

    @Test
    fun unobservedLocalSeriesRetainsLocalMethodAndMissingState() {
        compose.setContent {
            MaterialTheme {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    HistoryEvidenceBody(LiveMetric.DISTANCE, null, emptyList(), ZoneOffset.UTC)
                }
            }
        }
        visible("Coverage: Not loaded · method v1")
        visible("No observations in this period.")
        visible("Health Connect aggregate; current device day and provider-local historical days.")
    }

    private fun visible(label: String) {
        compose.onNodeWithText(label).performScrollTo().assertIsDisplayed()
    }
}
