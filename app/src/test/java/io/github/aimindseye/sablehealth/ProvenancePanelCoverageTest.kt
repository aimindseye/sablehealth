package io.github.aimindseye.sablehealth

import androidx.activity.ComponentActivity
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import kotlinx.coroutines.CompletableDeferred
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ProvenancePanelCoverageTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun successThenFailureAndBusyGuard() {
        val pending = CompletableDeferred<Unit>()
        var reads = 0
        compose.setContent {
            MaterialTheme {
                ProvenancePanel {
                    reads++
                    if (reads == 1) {
                        pending.await()
                        "Steps: COMPLETE"
                    } else {
                        error("fixture")
                    }
                }
            }
        }
        compose.onNodeWithText("Inspect device metadata").performClick()
        compose.onNodeWithText("Inspect device metadata").performClick()
        compose.runOnIdle {
            check(reads == 1)
            pending.complete(Unit)
        }
        compose.waitForIdle()
        compose.onNodeWithText("Steps: COMPLETE").assertExists()
        compose.onNodeWithText("Inspect device metadata").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Health Connect unavailable or access not granted").assertExists()
    }
}
