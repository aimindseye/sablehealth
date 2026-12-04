package io.github.aimindseye.sablehealth

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import io.github.aimindseye.sablehealth.core.DashboardWidget
import io.github.aimindseye.sablehealth.core.LiveMetric
import io.github.aimindseye.sablehealth.core.LivePoint
import io.github.aimindseye.sablehealth.core.LiveSnapshot
import io.github.aimindseye.sablehealth.core.LiveWindow
import io.github.aimindseye.sablehealth.core.M7RecoveryMetric
import io.github.aimindseye.sablehealth.core.M7RecoveryRow
import io.github.aimindseye.sablehealth.core.M7_RECOVERY_SOURCE
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

internal val LocalM7Recovery = compositionLocalOf<List<M7RecoveryRow>> { emptyList() }

internal fun m7IsRecoveryMetric(metric: LiveMetric): Boolean = M7RecoveryMetric.entries.any { it.metric == metric }

internal fun m7Label(metric: LiveMetric): String =
    when (metric) {
        LiveMetric.RESTING_HR -> "Daily resting HR"
        LiveMetric.HRV -> "Daily HRV (RMSSD)"
        LiveMetric.SPO2 -> "Daily SpO₂ mean"
        LiveMetric.RESPIRATORY_RATE -> "Sleep breathing mean"
        LiveMetric.SKIN_TEMPERATURE -> "Nightly skin temp delta"
        else -> metric.label
    }

internal fun m7MetricTitle(
    snapshot: LiveSnapshot,
    metric: LiveMetric,
): String = if (m6SeriesSource(snapshot.metrics[metric]) == M7_RECOVERY_SOURCE) m7Label(metric) else metric.label

internal fun m7WidgetTitle(
    snapshot: LiveSnapshot,
    widget: DashboardWidget,
): String {
    val metric = widgetMetric(widget)
    return if (metric != null && m7IsRecoveryMetric(metric)) m7MetricTitle(snapshot, metric) else widgetTitle(widget)
}

@Composable
internal fun m7ReadingDetail(
    point: LivePoint,
    detail: String,
): String =
    if (point.summaryLabel == M7_RECOVERY_SOURCE) {
        "Google Health · ${point.day.format(DateTimeFormatter.ofPattern("MMM d"))}"
    } else {
        "${m6ReadingSource(point)} · $detail"
    }

internal fun m7HistoryMethod(metric: LiveMetric): String =
    when (metric) {
        LiveMetric.RESTING_HR -> "Provider-calculated daily resting heart rate, not the lowest BPM sample."
        LiveMetric.HRV -> "Provider daily mean RMSSD, not instantaneous HRV or SDNN."
        LiveMetric.SPO2 -> "Provider daily mean oxygen saturation, not a current spot reading."
        LiveMetric.RESPIRATORY_RATE -> "Provider mean breathing rate during main sleep, not a live sample."
        LiveMetric.SKIN_TEMPERATURE -> "Nightly mean skin temperature minus provider baseline, not core temperature."
        else -> historyMethod(metric)
    }

@Composable
internal fun M7RecoveryDetail(
    snapshot: LiveSnapshot,
    metric: LiveMetric,
) {
    if (m6SeriesSource(snapshot.metrics[metric]) == M7_RECOVERY_SOURCE) {
        Text("${m7Label(metric)} · Google Health", style = MaterialTheme.typography.labelSmall)
    }
}

@Composable
internal fun M7RecoverySourceStatus() {
    val window = LiveWindow(Instant.now(), ZoneId.systemDefault())
    val recent =
        LocalM7Recovery.current
            .filter { it.eligible(window) && it.day >= window.today.minusDays(1) }
            .map { it.type }
            .distinct()
    R7aRow("Google Health recovery", detail = "${recent.size}/${M7RecoveryMetric.entries.size} fresh daily metrics")
    R7aNote("Provider-reconciled daily values; individual wearable attribution is not verified.")
}

/** Context for the selected wake date, not an assertion that every metric came from this sleep session. */
@Composable
internal fun M7SleepRecovery(
    snapshot: LiveSnapshot,
    day: LocalDate,
) {
    val rows =
        M7RecoveryMetric.entries.mapNotNull { type ->
            val point = snapshot.metrics[type.metric]?.on(day)
            point?.takeIf { it.summaryLabel == M7_RECOVERY_SOURCE }?.let { type.metric to it }
        }
    if (rows.isNotEmpty()) {
        R7aNote("Google Health daily recovery · $day")
        rows.forEach { (metric, point) -> R7aRow(m7Label(metric), detail = displayValue(metric, point)) }
        R7aNote("Daily values may represent different sources from this sleep session.")
    }
}
