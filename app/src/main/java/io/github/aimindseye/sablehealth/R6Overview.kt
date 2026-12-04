package io.github.aimindseye.sablehealth

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.aimindseye.sablehealth.core.LiveHealthPolicy
import io.github.aimindseye.sablehealth.core.LiveMetric
import io.github.aimindseye.sablehealth.core.LivePoint
import io.github.aimindseye.sablehealth.core.LiveSnapshot
import io.github.aimindseye.sablehealth.core.LiveStatus
import java.time.LocalDate

private const val TWO_COLUMN_WIDTH = 320
private const val MAX_COMPACT_FONT = 1.3f
private const val COMPACT_SCREEN_HEIGHT = 500
private const val METRICS_PER_PAGE = 4
private const val EXPANDED_METRICS_PER_PAGE = 6
private const val LARGE_READING_MIN_ROW_DP = 110

@Composable
internal fun MetricOverview(
    state: SableAppState,
    snapshot: LiveSnapshot,
    metrics: List<LiveMetric>,
    choose: (LiveMetric) -> Unit,
) {
    val days = state.r6.period(state.section)
    val calendar = calendar(snapshot, days)
    val configuration = LocalConfiguration.current
    val windowHeight =
        with(LocalDensity.current) {
            LocalWindowInfo.current.containerSize.height
                .toDp()
        }
    val expanded = d1ExpandedSquare()
    var pageIndex by rememberSaveable(state.section) { mutableIntStateOf(0) }
    var showMethods by remember(state.section) { mutableStateOf(false) }
    BoxWithConstraints {
        val twoColumns = maxWidth >= TWO_COLUMN_WIDTH.dp && configuration.fontScale <= MAX_COMPACT_FONT
        val pages = metricPages(metrics, twoColumns, expanded, windowHeight)
        val current = pageIndex.coerceIn(pages.indices)
        val layout = MetricOverviewLayout(calendar, overviewRowHeight(expanded && twoColumns, state.section))
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            R6ModeHeading(
                state,
                period = {
                    if (pages.size > 1) {
                        MetricPageNavigation(current, pages.size) { pageIndex = it }
                    } else {
                        PeriodChoice(days) { state.r6.choosePeriod(state.section, it) }
                    }
                },
                methods = { showMethods = true },
            )
            pages[current].chunked(if (twoColumns) 2 else 1).forEach { pair ->
                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    pair.forEach { metric ->
                        Box(Modifier.weight(1f)) {
                            MetricOverviewCard(state, snapshot, metric, layout, choose)
                        }
                    }
                    if (twoColumns && pair.size == 1) Box(Modifier.weight(1f))
                }
            }
            if (state.section == Section.MOVE && current == pages.lastIndex) M2HeartRateCalculator()
        }
    }
    if (showMethods && LocalM3Foreground.current) {
        M31MetricMethodsDialog(state, snapshot, metrics) { showMethods = false }
    }
}

@Composable
private fun overviewRowHeight(
    adaptive: Boolean,
    section: Section,
): Dp = if (adaptive) d1OverviewHeight(LocalD1BodyHeight.current, section == Section.MOVE) else 0.dp

private fun metricPages(
    metrics: List<LiveMetric>,
    twoColumns: Boolean,
    expanded: Boolean,
    windowHeight: Dp,
): List<List<LiveMetric>> {
    val paged = twoColumns && (expanded || windowHeight <= COMPACT_SCREEN_HEIGHT.dp)
    val pageSize = if (expanded) EXPANDED_METRICS_PER_PAGE else METRICS_PER_PAGE
    return if (paged) metrics.chunked(pageSize) else listOf(metrics)
}

@Composable
private fun MetricPageNavigation(
    current: Int,
    count: Int,
    choose: (Int) -> Unit,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        R6IconButton("Previous metrics", R.drawable.ic_r6_back, { choose((current - 1).coerceAtLeast(0)) })
        Text("Metrics ${current + 1}/$count", style = MaterialTheme.typography.labelMedium)
        R6IconButton("Next metrics", R.drawable.ic_r6_next, { choose((current + 1).coerceAtMost(count - 1)) })
    }
}

private data class MetricOverviewLayout(
    val calendar: List<LocalDate>,
    val rowHeight: Dp,
)

@Composable
private fun MetricOverviewCard(
    state: SableAppState,
    snapshot: LiveSnapshot,
    metric: LiveMetric,
    layout: MetricOverviewLayout,
    choose: (LiveMetric) -> Unit,
) {
    val (calendar, rowHeight) = layout
    val points = calendar.map { snapshot.metrics[metric]?.on(it) }
    val history = if (state.section == Section.TRENDS) points else null
    var focused by remember { mutableStateOf(false) }
    Surface(
        modifier =
            Modifier
                .fillMaxWidth()
                .testTag("r7-metric-${metric.name}")
                .sizeIn(minHeight = maxOf(48.dp, rowHeight))
                .onFocusChanged { focused = it.isFocused }
                .then(r7FocusOutline(focused, MaterialTheme.colorScheme.primary, MaterialTheme.shapes.large))
                .clickable { choose(metric) },
        color = r7MetricSurface(metric),
        shape = MaterialTheme.shapes.large,
    ) {
        Column(
            Modifier.padding(horizontal = 5.dp, vertical = 2.dp),
            verticalArrangement = if (rowHeight > 0.dp) Arrangement.SpaceEvenly else Arrangement.Top,
        ) {
            val cloud = if (metric == LiveMetric.STEPS) m53SelectedSteps(state) else null
            if (cloud != null) {
                M53CloudOverview(state, cloud, rowHeight)
            } else {
                OverviewReading(snapshot, metric, history, rowHeight)
                M53LocalStepNote(state, metric)
                M6LocalNote(state, snapshot, metric)
                if (state.modeFor(state.section) == ViewMode.GRAPHS) {
                    OverviewPlot(state, metric, calendar, points, rowHeight)
                }
            }
        }
    }
}

@Composable
private fun OverviewReading(
    snapshot: LiveSnapshot,
    metric: LiveMetric,
    history: List<LivePoint?>?,
    rowHeight: Dp,
) {
    Text(
        metric.label,
        style = MaterialTheme.typography.labelMedium,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
    val readingStyle =
        if (rowHeight >= LARGE_READING_MIN_ROW_DP.dp) {
            MaterialTheme.typography.titleLarge
        } else {
            MaterialTheme.typography.titleMedium
        }
    if (history == null) {
        val point = LiveHealthPolicy.dashboardPoint(snapshot, metric)
        val series = snapshot.metrics[metric]
        Text(
            point?.let { displayValue(metric, it) } ?: "—",
            style = readingStyle,
        )
        val detail =
            when {
                point == null -> series?.status?.label ?: "Not loaded"
                series?.status == LiveStatus.PARTIAL -> "${point.day} · partial"
                else -> point.observedAt?.let { localTime(it, snapshot.window.zone) } ?: point.day.toString()
            }
        val sourceDetail = if (point == null) detail else "${m6ReadingSource(point)} · $detail"
        Text(sourceDetail, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
    } else {
        val values = history.dropLast(1).mapNotNull { it?.value }
        val mean = if (values.isEmpty()) "—" else "${formatNumber(values.average())} ${metric.unit}".trim()
        Text(mean, style = readingStyle)
        val writers =
            history
                .dropLast(1)
                .filterNotNull()
                .flatMap { it.writers }
                .toSet()
        val source = m6SeriesSource(snapshot.metrics[metric]) ?: m3SourceLabel(writers)
        val detail = if (values.isEmpty()) "Mean · excl. today" else "Mean · excl. today · $source"
        Text(detail, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun OverviewPlot(
    state: SableAppState,
    metric: LiveMetric,
    calendar: List<LocalDate>,
    points: List<LivePoint?>,
    rowHeight: Dp,
) {
    if (points.any { it != null }) {
        R6Plot(
            PlotData(calendar, points.map { it?.value }, metric, state.r6.chart(metric)),
            compact = true,
            minimumHeight = d1OverviewPlotHeight(rowHeight),
        )
    } else {
        Text("Open for details", style = MaterialTheme.typography.labelSmall)
    }
}
