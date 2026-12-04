package io.github.aimindseye.sablehealth

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import io.github.aimindseye.sablehealth.core.ChartPolicy
import io.github.aimindseye.sablehealth.core.LiveMetric
import io.github.aimindseye.sablehealth.core.LivePoint
import io.github.aimindseye.sablehealth.core.M53StepHistory
import io.github.aimindseye.sablehealth.core.m53SelectSteps
import java.text.NumberFormat
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

private const val CLOUD_LABEL = "Google Health · reconciled"

private fun cloudCalendar(
    history: M53StepHistory,
    days: Int,
): List<LocalDate> = (days - 1 downTo 0).map { history.current.day.minusDays(it.toLong()) }

@Composable
internal fun M53CloudOverview(
    state: SableAppState,
    history: M53StepHistory,
    rowHeight: Dp,
) {
    val days = cloudCalendar(history, state.r6.period(state.section))
    val points = history.points(days)
    Text("Steps", style = MaterialTheme.typography.labelMedium)
    if (state.section == Section.TRENDS) {
        CloudMean(points)
        Text(CLOUD_LABEL, style = MaterialTheme.typography.labelSmall)
    } else {
        Text(
            NumberFormat.getIntegerInstance().format(requireNotNull(history.current.count)),
            Modifier.testTag("m5-cloud-steps-value"),
            style = MaterialTheme.typography.titleMedium,
        )
        Text(CLOUD_LABEL, style = MaterialTheme.typography.labelSmall)
    }
    if (state.modeFor(state.section) == ViewMode.GRAPHS) {
        R6Plot(
            PlotData(days, points.map { it?.value }, LiveMetric.STEPS, state.r6.chart(LiveMetric.STEPS)),
            compact = true,
            minimumHeight = d1OverviewPlotHeight(rowHeight),
        )
    }
}

@Composable
private fun CloudMean(points: List<LivePoint?>) {
    val completed = points.dropLast(1).mapNotNull { it?.value }
    Text(
        if (completed.isEmpty()) "—" else formatNumber(completed.average()),
        style = MaterialTheme.typography.titleMedium,
    )
    Text("Mean · excl. today · n=${completed.size}", style = MaterialTheme.typography.labelSmall)
}

@Composable
internal fun M53CloudDetail(
    state: SableAppState,
    history: M53StepHistory,
) {
    val days = cloudCalendar(history, state.r6.period(state.section))
    val points = history.points(days)
    val metric = LiveMetric.STEPS
    R6Card {
        PeriodChoice(days.size) { state.r6.choosePeriod(state.section, it) }
        Text(CLOUD_LABEL, style = MaterialTheme.typography.titleSmall)
        if (state.modeFor(state.section) == ViewMode.GRAPHS) {
            val options = ChartPolicy.options(metric)
            R6Choice("Graph type", state.r6.chart(metric).label, options.map { it.label }, { label ->
                state.r6.chooseChart(metric, options.first { it.label == label })
            })
            R6HistoryChart(days, points, metric, state.r6.chart(metric), sourceLabel = CLOUD_LABEL)
        } else {
            M5CloudHistory(state)
        }
        Text("${points.count { it != null }}/${days.size} days observed", style = MaterialTheme.typography.labelSmall)
        M53CloudMethod()
    }
}

@Composable
internal fun M53CloudMethod() {
    R7aNote("Google Health reconciled daily steps via Bridge. No Health Connect step records are added.")
    R7aNote("Up to seven qualified days; missing days stay missing. Means exclude today.")
}

@Composable
internal fun M53CloudSourceStatus() {
    val cloud = m53SelectSteps(LocalM5CloudSteps.current, Instant.now(), ZoneId.systemDefault(), true)
    R7aRow(
        "Google Health cloud",
        detail = if (cloud == null) "No fresh daily step summary" else "Fresh reconciled steps available",
    )
    R7aNote("Cloud summary availability is separate from Fitbit export to Health Connect.")
}

@Composable
internal fun M53LocalStepNote(
    state: SableAppState,
    metric: LiveMetric,
) {
    if (metric == LiveMetric.STEPS && LocalM5CloudActive.current && m5AutomaticSteps(state)) {
        Text("Local · cloud summary unavailable", style = MaterialTheme.typography.labelSmall)
    }
}
