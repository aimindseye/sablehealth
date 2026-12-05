package io.github.aimindseye.sablehealth

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.aimindseye.sablehealth.core.LiveMetric
import io.github.aimindseye.sablehealth.core.LivePoint
import io.github.aimindseye.sablehealth.core.LiveSeries
import io.github.aimindseye.sablehealth.core.LiveSnapshot
import io.github.aimindseye.sablehealth.core.LiveStatus
import io.github.aimindseye.sablehealth.core.M7_RECOVERY_SOURCE
import java.time.ZoneId

private const val METHOD_COVERAGE_WIDTH = 160

@Composable
internal fun M2HistoryEvidence(
    metric: LiveMetric,
    series: LiveSeries?,
    points: List<LivePoint?>,
    zone: ZoneId,
    summary: (@Composable () -> Unit)? = null,
) {
    var expanded by remember(metric) { mutableStateOf(false) }
    Column {
        summary?.invoke()
        R7aRow("Method and sources", action = { expanded = !expanded })
    }
    if (expanded) HistoryEvidenceBody(metric, series?.status, points, zone, series)
}

@Composable
internal fun HistoryEvidenceBody(
    metric: LiveMetric,
    status: LiveStatus?,
    points: List<LivePoint?>,
    zone: ZoneId,
    series: LiveSeries? = null,
) {
    val source = m6SeriesSource(series)
    if (source == null) {
        R7aNote(historyMethod(metric))
        M3DecisionNotes(series)
    } else {
        R7aNote(source)
        R7aNote(if (source == M7_RECOVERY_SOURCE) m7HistoryMethod(metric) else m6HistoryMethod(metric))
        R7aNote("Up to seven qualified days; missing days stay missing. Means exclude today.")
    }
    val version =
        when (source) {
            null -> "method v1"
            M7_RECOVERY_SOURCE -> "cloud summary v3"
            else -> "cloud summary v2"
        }
    val coverage = "Coverage: ${status?.label ?: "Not loaded"} · $version"
    val observed = points.filterNotNull()
    if (observed.isEmpty()) {
        R7aNote(coverage)
        R7aNote("No observations in this period.")
    } else {
        HistoryReadingPages(
            metric,
            observed.asReversed().map { HistoryReading(it.day, it) },
            zone,
            "method",
            controls = {
                Box(Modifier.widthIn(max = METHOD_COVERAGE_WIDTH.dp)) { R7aNote(coverage) }
            },
        )
    }
}

@Composable
internal fun CompactHistoryMethods(
    state: SableAppState,
    snapshot: LiveSnapshot,
    metric: LiveMetric,
) {
    val cloud = if (metric == LiveMetric.STEPS) m53SelectedSteps(state) else null
    if (cloud != null) {
        R6Card { M53CloudMethod() }
    } else {
        val days = state.r6.period(state.section)
        val series = snapshot.metrics[metric]
        val points = calendar(snapshot, days).map { series?.on(it) }
        R6Card(verticalPadding = 2.dp) {
            HistoryEvidenceBody(metric, series?.status, points, snapshot.window.zone, series)
        }
    }
}

internal fun historyMethod(metric: LiveMetric): String =
    when (metric) {
        LiveMetric.HRV -> "Latest reported RMSSD (ms) per day. Not inferred from BPM or mixed with SDNN."
        LiveMetric.RESTING_HR -> "Latest reported resting HR per day, not the lowest heart-rate sample."
        LiveMetric.HEART_RATE -> "Latest observed heart-rate sample per day, not a daily average."
        LiveMetric.SLEEP_DURATION -> "Completed session spans by wake day after overlap selection; not time asleep."
        LiveMetric.EXERCISE_SESSIONS -> "Count of selected nonoverlapping completed exercise sessions by end day."
        LiveMetric.STEPS,
        LiveMetric.DISTANCE,
        LiveMetric.ACTIVE_CALORIES,
        LiveMetric.CALORIES,
        LiveMetric.ACTIVE_MINUTES,
        -> "Health Connect aggregate; current device day and provider-local historical days."
        else -> "Latest reported observation per day. Gaps are not interpolated."
    }
