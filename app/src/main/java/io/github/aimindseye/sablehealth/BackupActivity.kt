package io.github.aimindseye.sablehealth

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext

/** Not exported. The storage picker grants access to only the owner-selected document. */
class BackupActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        val store = healthBackupStore(this)
        val files = BackupFiles(contentResolver, packageName, store)
        val appearance =
            getSharedPreferences("sable_health_m0", MODE_PRIVATE).getString("appearance", "system") ?: "system"
        setContent {
            val session = remember { BackupSession(store) }
            SableHealthTheme(appearance) {
                BackupScreen(session, files, "sablehealth.sablebackup", { setResult(RESULT_OK) }, ::finish)
            }
        }
    }
}

@Composable
internal fun backupLauncher(): () -> Unit {
    val context = LocalContext.current
    val activity = LocalActivity.current
    val launch =
        rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            if (result.resultCode == Activity.RESULT_OK) activity?.recreate()
        }
    return { launch.launch(Intent(context, BackupActivity::class.java)) }
}
