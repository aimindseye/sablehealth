package io.github.aimindseye.sablehealth

import android.Manifest
import android.content.Context
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w574dp-h576dp")
class W1ReminderSettingsTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun settingsControlsPersistAndDeliverOnlyWithConsent() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        context
            .getSharedPreferences("w1_reminders", Context.MODE_PRIVATE)
            .edit()
            .clear()
            .commit()
        shadowOf(RuntimeEnvironment.getApplication()).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        val store = W1ReminderStore(context)
        compose.setContent {
            SableHealthTheme("dark") {
                Surface(Modifier.fillMaxSize()) {
                    Column(Modifier.verticalScroll(rememberScrollState())) {
                        W1ReminderSettings()
                    }
                }
            }
        }
        compose.onNodeWithText("Fitbit Air haptics").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("r7-choice-Interval").performScrollTo().performClick()
        compose.onNodeWithText("30 min").performClick()
        compose.runOnIdle { assertEquals(30, store.config().minutes) }
        compose.onNodeWithTag("r7-choice-Active from").performScrollTo().performClick()
        compose
            .onNodeWithText("07:00")
            .performScrollTo()
            .assertIsDisplayed()
            .performClick()
        compose.runOnIdle { assertEquals(7, store.config().startHour) }
        compose.onNodeWithTag("r7-choice-Quiet from").performScrollTo().performClick()
        compose
            .onNodeWithText("21:00")
            .performScrollTo()
            .assertIsDisplayed()
            .performClick()
        compose.runOnIdle { assertEquals(21, store.config().endHour) }
        compose.onNodeWithTag("r7a-row-Movement reminders").performScrollTo().performClick()
        compose.runOnIdle { assertTrue(store.config().enabled) }
        compose.onNodeWithTag("r7a-row-Test phone reminder").performScrollTo().performClick()
        compose.onNodeWithText("Test notification posted.").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("r7a-row-I moved").performScrollTo().performClick()
        compose.onNodeWithText("Timer restarted.").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("r7a-row-Movement reminders").performScrollTo().performClick()
        compose.runOnIdle { assertFalse(store.config().enabled) }
    }
}
