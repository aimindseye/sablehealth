package io.github.aimindseye.sablehealth

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import io.github.aimindseye.sablehealth.core.LiveMetric
import io.github.aimindseye.sablehealth.core.LiveSnapshot
import io.github.aimindseye.sablehealth.core.LiveWindow
import io.github.aimindseye.sablehealth.core.M3ReadPlan
import io.github.aimindseye.sablehealth.core.M3SourcePolicy
import java.time.Instant
import java.time.ZoneId

@Composable
internal fun M3ComparisonDialog(
    state: SableAppState,
    close: () -> Unit,
) {
    val context = LocalContext.current
    val writers = state.knownWriters().toList()
    M3Dialog("Compare measurements", close) {
        if (writers.size < 2) {
            R7aNote("At least two writer apps are required. Refresh or scan record coverage.")
        } else {
            ComparisonForm(writers, state.connect) { plan, window ->
                loadLiveHealth(context, state.connect, plan, window)
            }
        }
    }
}

@Composable
internal fun ComparisonForm(
    writers: List<String>,
    access: ConnectStatus,
    read: suspend (M3ReadPlan, LiveWindow) -> LiveSnapshot,
) {
    var metric by remember { mutableStateOf(LiveMetric.STEPS) }
    var first by remember(writers) { mutableStateOf(writers.first()) }
    var second by remember(writers) { mutableStateOf(writers[1]) }
    var request by remember(access, writers) { mutableStateOf<M3ComparisonRequest?>(null) }
    var results by remember(access, writers) { mutableStateOf<List<M3ComparisonRow>?>(null) }
    LaunchedEffect(request) {
        val current = request
        results = if (current == null) null else compareSources(current, read)
    }
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        R7aNote("Today only · independent writer totals or latest readings. No cross-writer addition.")
        R6Choice("Compare metric", metric.label, LiveMetric.entries.map { it.label }, {
            metric = LiveMetric.entries.first { candidate -> candidate.label == it }
            request = null
            results = null
        })
        R6Choice("First writer", M3SourcePolicy.writerName(first), writers, {
            first = it
            request = null
            results = null
        })
        R6Choice("Second writer", M3SourcePolicy.writerName(second), writers, {
            second = it
            request = null
            results = null
        })
        if (first == second) {
            R7aNote("Choose two different writer apps.")
        } else {
            R7aAction("Compare", {
                results = null
                request = M3ComparisonRequest(metric, first, second, LiveWindow(Instant.now(), ZoneId.systemDefault()))
            })
        }
        val current = request
        if (current != null) ComparisonResults(current, results)
    }
}

@Composable
private fun ComparisonResults(
    request: M3ComparisonRequest,
    results: List<M3ComparisonRow>?,
) {
    if (results == null) {
        R7aNote("Reading selected sources…")
    } else {
        R7aNote("${request.metric.label} · ${request.window.today}")
        results.forEach { row ->
            val point = row.point
            val value = point?.let { displayValue(request.metric, it) } ?: "No observation today"
            val time = point?.observedAt?.let { localTime(it, request.window.zone) } ?: "Daily total or unavailable"
            R7aRow(m3SourceLabel(setOf(row.writer)), value, detail = "${row.status.label} · $time")
            R7aNote(M3SourcePolicy.writerName(row.writer))
        }
    }
}
