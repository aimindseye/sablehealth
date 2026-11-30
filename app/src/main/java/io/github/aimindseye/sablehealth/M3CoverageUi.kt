package io.github.aimindseye.sablehealth

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import io.github.aimindseye.sablehealth.core.LiveMetric
import io.github.aimindseye.sablehealth.core.LiveSeries
import io.github.aimindseye.sablehealth.core.LiveSnapshot
import io.github.aimindseye.sablehealth.core.M3SourcePolicy

@Composable
internal fun M3DecisionNotes(series: LiveSeries?) {
    if (series == null) return
    if (series.originFilter.isNotEmpty()) {
        R7aNote("Selected source: ${m3SourceLabel(series.originFilter)}")
    }
    if (series.candidateWriters.size > 1) {
        R7aNote("Candidate writer apps: ${series.candidateWriters.size} · see Sources for coverage")
    }
    if (series.excludedOverlaps > 0) {
        R7aNote("Overlapping sessions excluded: ${series.excludedOverlaps}")
    }
}

@Composable
internal fun M3CoverageDialog(
    state: SableAppState,
    close: () -> Unit,
) {
    var selected by remember { mutableStateOf<String?>(null) }
    M3Dialog("Wearable source coverage", close) {
        R7aNote("Current view only · bounded local reads. A missing candidate is not proof of absence.")
        val writer = selected
        if (writer == null) {
            state.knownWriters().forEach { candidate ->
                R7aRow(
                    m3SourceLabel(setOf(candidate)),
                    detail = M3SourcePolicy.writerName(candidate),
                    action = { selected = candidate },
                )
            }
        } else {
            R7aRow("All writer apps", action = { selected = null })
            R7aNote(writer)
            val snapshot = state.liveHealth.snapshot
            if (snapshot == null) {
                R7aNote("No measurements loaded in the current view.")
            } else {
                M3WriterCoverage(snapshot, writer)
            }
        }
    }
}

@Composable
private fun M3WriterCoverage(
    snapshot: LiveSnapshot,
    writer: String,
) {
    LiveMetric.entries.forEach { metric ->
        val series = snapshot.metrics[metric]
        val selected = series?.points.orEmpty().filter { writer in it.writers }
        val last = selected.maxByOrNull { it.day }
        val candidate = writer in series?.candidateWriters.orEmpty()
        val detail =
            when {
                last != null ->
                    last.observedAt?.let { localTime(it, snapshot.window.zone) } ?: "Daily total · ${last.day}"
                candidate -> "Candidate · no selected reading"
                else -> "Not observed in current view"
            }
        R7aRow(metric.label, detail = detail)
    }
}
