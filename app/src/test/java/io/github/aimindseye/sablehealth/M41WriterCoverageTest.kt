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
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import io.github.aimindseye.sablehealth.core.CoverageState
import io.github.aimindseye.sablehealth.core.HealthMetricCoverage
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Instant

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class M41WriterCoverageTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val permission = M1HealthConnectProbe.metrics.first().permission

    @Test
    fun fitbitWriterIsObservedOnBothScreens() = review(listOf("com.fitbit.FitbitMobile"), true)

    @Test
    fun googleWriterIsObservedOnBothScreens() = review(listOf("com.google.fitbit"), true)

    @Test
    fun bridgeAndSamsungDoNotProveGoogleExport() =
        review(listOf("io.github.aimindseye.sablehealthbridge", "com.sec.android.app.shealth"), false)

    @Test
    fun lookalikeWriterDoesNotProveGoogleExport() = review(listOf("com.google.fitbit.other"), false)

    @Test
    fun noWriterDoesNotProveGoogleExport() = review(emptyList(), false)

    private fun review(
        writers: List<String>,
        observed: Boolean,
    ) {
        val preferences = compose.activity.getSharedPreferences("m41-writer-coverage", Context.MODE_PRIVATE)
        preferences.edit().clear().commit()
        val state = SableAppState(preferences)
        state.connect = ConnectStatus("Available", "Synthetic", 1, setOf(permission), setOf(permission))
        state.discovery.results =
            if (writers.isEmpty()) {
                emptyList()
            } else {
                listOf(
                    HealthMetricCoverage(
                        "Steps",
                        permission,
                        CoverageState.RECORDS_FOUND,
                        recordCount = 1,
                        lastObservedUtc = Instant.now().toString(),
                        originPackages = writers,
                    ),
                )
            }
        state.discovery.scannedAt = Instant.now().toString()
        state.page = Page.SOURCES
        compose.setContent {
            MaterialTheme {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    if (state.page == Page.SOURCE_COMPANION) {
                        R7aCompanionPage(state)
                    } else {
                        SourcesPage(state)
                    }
                }
            }
        }
        checkStatus(observed)
        compose.runOnIdle { state.page = Page.SOURCE_COMPANION }
        checkStatus(observed)
    }

    private fun checkStatus(observed: Boolean) {
        val positive = compose.onNodeWithText("writer observed", substring = true, ignoreCase = true)
        if (observed) {
            positive.performScrollTo().assertIsDisplayed()
        } else {
            positive.assertDoesNotExist()
            assertTrue(
                compose
                    .onAllNodesWithText("unverified", substring = true, ignoreCase = true)
                    .fetchSemanticsNodes()
                    .isNotEmpty(),
            )
        }
    }
}
