package io.github.aimindseye.sablehealth

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import io.github.aimindseye.sablehealth.core.LiveMetric
import io.github.aimindseye.sablehealth.core.M3SourcePolicy
import io.github.aimindseye.sablehealth.core.SourceOverview

internal val LocalM3Mappings = compositionLocalOf<Map<String, String>> { emptyMap() }
internal val LocalM3Foreground = compositionLocalOf { true }

@Composable
internal fun m3SourceLabel(
    writers: Set<String>,
    deviceLabel: String? = null,
): String = M3SourcePolicy.label(writers, LocalM3Mappings.current, deviceLabel)

internal fun SableAppState.knownWriters(): Set<String> {
    val scanned = SourceOverview.writerApps(SourceOverview.visibleRows(discovery.results, connect.granted))
    return m3.writers(liveHealth.observedWriters + scanned)
}

@Composable
internal fun M3SourcesPanel(state: SableAppState) {
    var dialog by remember { mutableStateOf("") }
    R7aGroup("Wearable sources") {
        R7aRow("Viewing source", state.m3.scopeLabel(), action = { dialog = "scope" })
        R7aRule()
        R7aRow("Identify wearables", detail = "${state.knownWriters().size} writer apps", action = { dialog = "map" })
        R7aRule()
        R7aRow("Preferred sources", action = { dialog = "prefer" })
        R7aRule()
        R7aRow("Compare measurements", action = { dialog = "compare" })
        R7aRule()
        R7aRow("Source coverage", action = { dialog = "coverage" })
        R7aNote("Writer apps are discovered during reads or a record coverage scan.")
    }
    if (LocalM3Foreground.current) {
        when (dialog) {
            "scope" -> M3ScopeDialog(state) { dialog = "" }
            "map" -> M3MappingDialog(state) { dialog = "" }
            "prefer" -> M3PreferredDialog(state) { dialog = "" }
            "compare" -> M3ComparisonDialog(state) { dialog = "" }
            "coverage" -> M3CoverageDialog(state) { dialog = "" }
        }
    }
}

@Composable
internal fun M3ScopeDialog(
    state: SableAppState,
    close: () -> Unit,
) {
    val writers = state.knownWriters()
    M3Dialog("Viewing source", close) {
        R7aNote("All sources uses qualified Google activity in Automatic mode; explicit writer preferences stay local.")
        R7aRow("All sources", chosen = state.m3.selected.isEmpty(), action = {
            state.chooseSourceScope(emptySet())
            close()
        })
        state.m3.mappings.entries.groupBy({ it.value }, { it.key }).toSortedMap().forEach { (name, members) ->
            val scope = members.toSet()
            R7aRow(
                name,
                detail = "User mapped · ${scope.size} writer apps",
                chosen = scope == state.m3.selected,
                action = {
                    state.chooseSourceScope(scope)
                    close()
                },
            )
        }
        writers.forEach { writer ->
            val scope = setOf(writer)
            R7aRow(
                M3SourcePolicy.writerName(writer),
                detail = writer,
                chosen = scope == state.m3.selected,
                action = {
                    state.chooseSourceScope(scope)
                    close()
                },
            )
        }
        if (writers.isEmpty()) R7aNote("No writer apps observed yet. Refresh or scan record coverage.")
    }
}

@Composable
private fun M3MappingDialog(
    state: SableAppState,
    close: () -> Unit,
) {
    var selected by remember { mutableStateOf<String?>(null) }
    M3Dialog("Identify wearables", close) {
        val writer = selected
        R7aNote("Only map an app if it represents one known wearable. An app name alone is not device proof.")
        R7aNote("Reported device metadata takes priority. A mapping never verifies a physical device.")
        if (writer == null) {
            state.knownWriters().forEach { candidate ->
                R7aRow(
                    M3SourcePolicy.writerName(candidate),
                    detail = state.m3.mappings[candidate] ?: candidate,
                    action = { selected = candidate },
                )
            }
        } else {
            R7aNote(writer)
            R7aRow("App label only", chosen = state.m3.mappings[writer] == null, action = {
                state.m3.map(writer, null)
                selected = null
            })
            M3SourcePolicy.wearableNames.forEach { name ->
                R7aRow(name, chosen = state.m3.mappings[writer] == name, action = {
                    state.m3.map(writer, name)
                    selected = null
                })
            }
        }
    }
}

@Composable
private fun M3PreferredDialog(
    state: SableAppState,
    close: () -> Unit,
) {
    var selected by remember { mutableStateOf<LiveMetric?>(null) }
    M3Dialog("Preferred sources", close) {
        val metric = selected
        R7aNote("Strict writer preference in All sources mode. Missing records stay missing; no silent fallback.")
        if (metric == null) {
            LiveMetric.entries.forEach { candidate ->
                val writer = state.m3.preferred[candidate]
                R7aRow(
                    candidate.label,
                    detail = writer?.let(M3SourcePolicy::writerName) ?: "Automatic",
                    action = { selected = candidate },
                )
            }
        } else {
            R7aNote(metric.label)
            R7aRow("Automatic", chosen = state.m3.preferred[metric] == null, action = {
                state.choosePreferredSource(metric, null)
                selected = null
            })
            state.knownWriters().forEach { writer ->
                R7aRow(
                    M3SourcePolicy.writerName(writer),
                    detail = writer,
                    chosen = state.m3.preferred[metric] == writer,
                    action = {
                        state.choosePreferredSource(metric, writer)
                        selected = null
                    },
                )
            }
        }
    }
}

@Composable
internal fun M3Dialog(
    title: String,
    close: () -> Unit,
    content: @Composable () -> Unit,
) {
    AlertDialog(
        onDismissRequest = close,
        title = { Text(title) },
        text = { Column(Modifier.verticalScroll(rememberScrollState())) { content() } },
        confirmButton = { TextButton(onClick = close) { Text("Close") } },
    )
}
