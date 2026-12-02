package io.github.aimindseye.sablehealth

import androidx.activity.ComponentActivity
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ProvenanceMetricCardsTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun expandsOneMetricAndClosesIt() {
        compose.setContent {
            MaterialTheme {
                ProvenanceMetricCards("Sleep: COMPLETE\nNO_RECORDS\n\nSteps: PARTIAL\nmetadata")
            }
        }
        compose.onNodeWithText("No records returned").assertDoesNotExist()
        compose.onNodeWithText("Sleep · Checked").performClick()
        compose.onNodeWithText("No records returned").assertExists()
        compose.onNodeWithText("Steps · Partial (page limit)").performClick()
        compose.onNodeWithText("No records returned").assertDoesNotExist()
        compose.onNodeWithText("metadata").assertExists()
        compose.onNodeWithText("Steps · Partial (page limit)").performClick()
        compose.onNodeWithText("metadata").assertDoesNotExist()
    }
}
