package io.github.aimindseye.sablehealth

import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@Composable
internal fun ProvenancePanel(read: suspend (android.content.Context) -> String = ::localProvenance) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var report by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    R7aGroup("Wearable provenance") {
        R7aNote("Read-only, last 7 days. Writer is not proof of wearable identity.")
        R7aRow("Inspect device metadata", detail = if (busy) "Reading…" else "Local only", action = {
            if (!busy) {
                busy = true
                report = ""
                scope.launch {
                    try {
                        report = read(context)
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (_: Exception) {
                        report = "Health Connect unavailable or access not granted"
                    } finally {
                        busy = false
                    }
                }
            }
        })
        if (report.isNotEmpty()) SelectionContainer { Text(report) }
    }
}
