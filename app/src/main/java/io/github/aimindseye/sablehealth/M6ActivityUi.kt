package io.github.aimindseye.sablehealth

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import io.github.aimindseye.sablehealth.core.LiveMetric
import io.github.aimindseye.sablehealth.core.LivePoint
import io.github.aimindseye.sablehealth.core.LiveSeries
import io.github.aimindseye.sablehealth.core.LiveSnapshot
import io.github.aimindseye.sablehealth.core.LiveWindow
import io.github.aimindseye.sablehealth.core.M6ActivityMetric
import io.github.aimindseye.sablehealth.core.m6ProjectActivity
import io.github.aimindseye.sablehealth.core.m7ProjectRecovery
import java.time.Instant
import java.time.ZoneId

@Composable
internal fun m6DisplaySnapshot(state: SableAppState): LiveSnapshot? {
    val local = state.liveHealth.snapshot ?: return null
    val window = LiveWindow(Instant.now(), ZoneId.systemDefault())
    val plan = state.m3.plan()
    val activity = m6ProjectActivity(local, LocalM6Activity.current, plan, window)
    return m7ProjectRecovery(activity, LocalM7Recovery.current, plan, window)
}

@Composable
internal fun m6ReadingSource(point: LivePoint) = point.summaryLabel ?: m3SourceLabel(point.writers, point.deviceLabel)

internal fun m6SeriesSource(series: LiveSeries?): String? = series?.points?.firstOrNull()?.summaryLabel

@Composable
internal fun m6TrendSource(
    series: LiveSeries?,
    writers: Set<String>,
): String = m6SeriesSource(series) ?: m3SourceLabel(writers)

internal fun m6HistoryMethod(metric: LiveMetric): String =
    when (metric) {
        LiveMetric.EXERCISE_SESSIONS -> "Completed reconciled sessions by start day. Zero means no returned sessions."
        LiveMetric.ACTIVE_MINUTES -> "Elapsed completed exercise session minutes, including pauses, by start day."
        else -> "Google Health provider-reconciled daily totals. No local totals are added."
    }

@Composable
internal fun M6LocalNote(
    state: SableAppState,
    snapshot: LiveSnapshot,
    metric: LiveMetric,
) {
    val supported = M6ActivityMetric.entries.any { it.metric == metric } || m7IsRecoveryMetric(metric)
    val plan = state.m3.plan()
    val eligible = supported && plan.origins(metric).isEmpty()
    if (LocalM5CloudActive.current && eligible && m6SeriesSource(snapshot.metrics[metric]) == null) {
        Text("Local · cloud summary unavailable", style = MaterialTheme.typography.labelSmall)
    }
}

@Composable
internal fun M6ActivitySourceStatus() {
    val window = LiveWindow(Instant.now(), ZoneId.systemDefault())
    val today = LocalM6Activity.current.filter { it.day == window.today && it.eligible(window) }
    R7aRow("Google Health activity", detail = "${today.size}/${M6ActivityMetric.entries.size} fresh daily metrics")
}
