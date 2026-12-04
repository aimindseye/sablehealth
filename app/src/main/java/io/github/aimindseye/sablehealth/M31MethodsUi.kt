package io.github.aimindseye.sablehealth

import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableIntState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import io.github.aimindseye.sablehealth.core.LiveMetric
import io.github.aimindseye.sablehealth.core.LiveSleep
import io.github.aimindseye.sablehealth.core.LiveSnapshot

private const val METHODS_LABEL = "Methods & sources"
private const val METHODS_WIDTH = 124

/** Same action and semantics tag on compact and expanded layouts; no extra chart row. */
@Composable
internal fun M31MethodsButton(
    open: () -> Unit,
    expanded: Boolean = d1ExpandedSquare(),
) {
    if (expanded) {
        FocusButton(
            METHODS_LABEL,
            open,
            modifier = Modifier.width(METHODS_WIDTH.dp).testTag("r7-icon-$METHODS_LABEL"),
        )
    } else {
        R6IconButton(METHODS_LABEL, R.drawable.ic_r6_sources, open)
    }
}

@Composable
internal fun M31MetricMethodsDialog(
    state: SableAppState,
    snapshot: LiveSnapshot,
    metrics: List<LiveMetric>,
    close: () -> Unit,
) {
    var metric by remember(metrics) { mutableStateOf(metrics.first()) }
    M3Dialog(METHODS_LABEL, close) {
        R7aNote("Current source: ${state.m3.scopeLabel()}")
        R7aNote("History · ${state.r6.period(state.section)} days. Gaps remain missing.")
        if (state.section == Section.TRENDS) R7aNote("Observed means exclude today.")
        R6Choice("Methods metric", metric.label, metrics.map { it.label }, {
            metric = metrics.first { candidate -> candidate.label == it }
        })
        CompactHistoryMethods(state, snapshot, metric)
    }
}

/** Shared selection between the sleep graph/text page and the evidence dialog. */
@Composable
internal fun m31SleepSessionChoice(
    sessions: List<LiveSleep>,
    selection: MutableIntState,
): LiveSleep? {
    if (sessions.isEmpty()) return null
    val selected = selection.intValue.coerceIn(sessions.indices)
    if (sessions.size > 1) {
        val options = sessions.indices.map { "Session ${it + 1}" }
        R6Choice("Sleep session", options[selected], options, { selection.intValue = options.indexOf(it) })
    }
    return sessions[selected]
}

@Composable
internal fun M31SleepMethodsDialog(
    state: SableAppState,
    snapshot: LiveSnapshot,
    sessions: List<LiveSleep>,
    selection: MutableIntState,
    close: () -> Unit,
) {
    M3Dialog(METHODS_LABEL, close) {
        R7aNote("Current source: ${state.m3.scopeLabel()}")
        val session = m31SleepSessionChoice(sessions, selection)
        if (session == null) {
            R7aNote("No sleep session in the selected view.")
        } else {
            R7aNote("Source: ${m3SourceLabel(setOf(session.writer), session.deviceLabel)}")
            R7aNote("${session.start.atZone(snapshot.window.zone)} – ${session.end.atZone(snapshot.window.zone)}")
            M2SleepDetails(session)
            R7aNote("Recorded stages (if exported)")
            R6SleepJournal(session, snapshot.window.zone)
            M7SleepRecovery(snapshot, snapshot.window.day(session.end))
        }
        R7aNote("Sleep history · ${state.r6.period(Section.SLEEP)} days")
        CompactHistoryMethods(state, snapshot, LiveMetric.SLEEP_DURATION)
    }
}
