package io.github.aimindseye.sablehealth

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import io.github.aimindseye.sablehealth.core.LiveMetric
import io.github.aimindseye.sablehealth.core.LivePoint
import java.time.LocalDate
import java.time.ZoneId

private const val HISTORY_MIN_WIDTH = 320
private const val HISTORY_MAX_FONT = 1.3f
private const val HISTORY_PAGE_SIZE = 4
private const val EXPANDED_HISTORY_PAGE_SIZE = 6

internal data class HistoryReading(
    val day: LocalDate,
    val point: LivePoint?,
)

@Composable
internal fun HistoryReadingPages(
    metric: LiveMetric,
    readings: List<HistoryReading>,
    zone: ZoneId,
    kind: String,
    controls: (@Composable () -> Unit)? = null,
) {
    if (readings.isEmpty()) return
    var selected by remember(metric, readings) { mutableStateOf<HistoryReading?>(null) }
    val expanded = d1ExpandedSquare()
    BoxWithConstraints {
        val compact = maxWidth >= HISTORY_MIN_WIDTH.dp && LocalConfiguration.current.fontScale <= HISTORY_MAX_FONT
        val pageSize = if (expanded) EXPANDED_HISTORY_PAGE_SIZE else HISTORY_PAGE_SIZE
        val pages = if (compact) readings.chunked(pageSize) else listOf(readings)
        var index by remember(metric, readings.map { it.day }, compact, expanded) { mutableIntStateOf(0) }
        val page = index.coerceIn(pages.indices)
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            if (pages.size > 1 || controls != null) {
                HistoryPageControls(page, pages.size, controls) { index = it }
            }
            ReadingRows(metric, pages[page], if (compact) 2 else 1, kind) { selected = it }
        }
    }
    selected?.let { ReadingDetails(metric, it, zone) { selected = null } }
}

@Composable
private fun HistoryPageControls(
    page: Int,
    count: Int,
    controls: (@Composable () -> Unit)?,
    choose: (Int) -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().testTag("r10-history-page-controls"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        controls?.invoke()
        if (count > 1) {
            R6IconButton("Previous observations", R.drawable.ic_r6_back, { choose((page - 1).coerceAtLeast(0)) })
            Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                Text("Page ${page + 1}/$count", style = MaterialTheme.typography.labelMedium)
            }
            R6IconButton("Next observations", R.drawable.ic_r6_next, { choose((page + 1).coerceAtMost(count - 1)) })
        }
    }
}

@Composable
private fun ReadingRows(
    metric: LiveMetric,
    readings: List<HistoryReading>,
    columns: Int,
    kind: String,
    choose: (HistoryReading) -> Unit,
) {
    readings.chunked(columns).forEach { pair ->
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            pair.forEach { reading ->
                val value =
                    reading.point?.let {
                        val source = m3SourceLabel(it.writers, it.deviceLabel)
                        "${displayValue(metric, it)} · $source"
                    } ?: "No record"
                FocusButton(
                    "${reading.day}\n$value",
                    { choose(reading) },
                    modifier = Modifier.weight(1f).testTag("r10-$kind-${reading.day}"),
                )
            }
            if (pair.size < columns) Box(Modifier.weight(1f))
        }
    }
}

@Composable
private fun ReadingDetails(
    metric: LiveMetric,
    reading: HistoryReading,
    zone: ZoneId,
    close: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = close,
        title = { Text("${metric.label} · ${reading.day}") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                val point = reading.point
                if (point == null) {
                    R7aNote("No record")
                } else {
                    Text(displayValue(metric, point), style = MaterialTheme.typography.titleMedium)
                    R7aNote("Source: ${m3SourceLabel(point.writers, point.deviceLabel)}")
                    point.deviceLabel?.let { R7aNote("Reported device: $it") }
                    R7aNote(observation(point, zone))
                    R7aNote("Timestamp: ${point.observedAt?.atZone(zone) ?: "Not recorded"}")
                }
            }
        },
        confirmButton = { TextButton(onClick = close) { Text("Close") } },
    )
}
