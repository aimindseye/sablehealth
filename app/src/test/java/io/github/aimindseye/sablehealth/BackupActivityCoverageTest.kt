package io.github.aimindseye.sablehealth

import android.app.Activity
import android.content.Intent
import android.view.WindowManager
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.util.UUID

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class BackupActivityCoverageTest {
    @get:Rule
    val compose = createAndroidComposeRule<BackupActivity>()

    @Test
    fun actualBackupActivityIsSecureAndPickerCancellationClearsInput() {
        compose.onNodeWithText("Backup & restore").assertIsDisplayed()
        compose.runOnIdle {
            val flags = compose.activity.window.attributes.flags
            check(flags and WindowManager.LayoutParams.FLAG_SECURE != 0)
        }
        val phrase = UUID.randomUUID().toString()
        compose.onNodeWithTag("backup-password").performScrollTo().performTextInput(phrase)
        compose.onNodeWithText("Open encrypted backup").performScrollTo().performClick()
        cancelPicker(Intent.ACTION_OPEN_DOCUMENT)
        compose.onNodeWithText("Open encrypted backup").performScrollTo().assertIsNotEnabled()
        compose.onNodeWithTag("backup-password").performScrollTo().performTextInput(phrase)
        compose.onNodeWithTag("backup-confirmation").performScrollTo().performTextInput(phrase)
        compose.onNodeWithText("Create encrypted backup").performScrollTo().performClick()
        cancelPicker(Intent.ACTION_CREATE_DOCUMENT)
        compose.onNodeWithText("Create encrypted backup").performScrollTo().assertIsNotEnabled()
        compose.onNodeWithText("Open encrypted backup").performScrollTo().assertIsNotEnabled()
    }

    private fun cancelPicker(action: String) {
        compose.runOnIdle {
            val shadow = shadowOf(compose.activity)
            val request = requireNotNull(shadow.nextStartedActivityForResult)
            check(request.intent.action == action)
            shadow.receiveResult(request.intent, Activity.RESULT_CANCELED, Intent())
        }
        compose.waitForIdle()
    }
}
