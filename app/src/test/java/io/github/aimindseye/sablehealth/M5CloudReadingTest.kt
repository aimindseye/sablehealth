package io.github.aimindseye.sablehealth

import android.content.Context
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import io.github.aimindseye.sablehealth.core.M5CloudRow
import io.github.aimindseye.sablehealth.core.M5CloudSteps
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class M5CloudReadingTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun providerReadingIncludesSourceAndRefreshTime() {
        val now = Instant.parse("2026-12-03T19:00:00Z")
        val row =
            M5CloudRow(
                1,
                "steps",
                LocalDate.parse("2026-12-03"),
                "UTC",
                "GOOGLE_DEFAULT_RECONCILED",
                "count",
                now,
                42L,
                "FRESH",
                "COMPLETE",
                now.toEpochMilli(),
            )
        compose.setContent { MaterialTheme { Column { M5CloudReading(row) } } }
        compose.onNodeWithTag("m5-cloud-steps-value").assertIsDisplayed()
        compose.onNodeWithText("Google Health · reconciled").assertIsDisplayed()
        compose.onNodeWithText("Updated", substring = true).assertIsDisplayed()
    }

    @Test
    fun explicitLocalScopeHidesCloudProjection() {
        val preferences = compose.activity.getSharedPreferences("m5-cloud-reading", Context.MODE_PRIVATE)
        preferences.edit().clear().commit()
        val state = SableAppState(preferences)
        val zone = ZoneId.systemDefault()
        val now = Instant.now()
        val row =
            M5CloudRow(
                1,
                "steps",
                now.atZone(zone).toLocalDate(),
                zone.id,
                "GOOGLE_DEFAULT_RECONCILED",
                "count",
                now,
                42L,
                "FRESH",
                "COMPLETE",
                now.toEpochMilli(),
            )
        compose.setContent {
            MaterialTheme {
                CompositionLocalProvider(LocalM5CloudSteps provides M5CloudSteps(listOf(row))) {
                    Column {
                        m5TodaySteps(state)?.let { M5CloudReading(it) }
                        M5CloudHistory(state)
                    }
                }
            }
        }
        compose.onNodeWithTag("m5-cloud-steps-value").assertIsDisplayed()
        compose.onNodeWithText("Google Health · reconciled steps").assertIsDisplayed()
        compose.runOnIdle { state.chooseSourceScope(setOf("com.sec.android.app.shealth")) }
        compose.onNodeWithTag("m5-cloud-steps-value").assertDoesNotExist()
        compose.onNodeWithText("Google Health · reconciled steps").assertDoesNotExist()
    }
}
