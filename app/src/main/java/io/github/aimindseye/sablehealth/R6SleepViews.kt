package io.github.aimindseye.sablehealth

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableIntState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.aimindseye.sablehealth.core.LiveMetric
import io.github.aimindseye.sablehealth.core.LiveSleep
import io.github.aimindseye.sablehealth.core.LiveSnapshot
import io.github.aimindseye.sablehealth.core.SleepPlotPolicy
import io.github.aimindseye.sablehealth.core.sleepEfficiency
import java.time.Duration
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private const val SECONDS_PER_MINUTE = 60L
private const val STAGE_COLUMN_MIN_WIDTH = 320
private const val STAGE_MAX_FONT_SCALE = 1.3f
private val asleepStageNames = setOf("Asleep (unspecified)", "Light", "Deep", "REM")

@Composable
internal fun LiveSleepPage(
    state: SableAppState,
    snapshot: LiveSnapshot,
) {
    val days =
        snapshot.sleeps
            .map { snapshot.window.day(it.end) }
            .distinct()
            .sortedDescending()
    var dayName by rememberSaveable { mutableStateOf("") }
    val day = days.firstOrNull { it.toString() == dayName } ?: days.firstOrNull()
    val sessions = snapshot.sleeps.filter { snapshot.window.day(it.end) == day }
    val selection = rememberSaveable(day) { mutableIntStateOf(0) }
    var showMethods by rememberSaveable { mutableStateOf(false) }
    val graph = state.modeFor(Section.SLEEP) == ViewMode.GRAPHS
    var details by rememberSaveable(dayName) { mutableStateOf(false) }
    val stacked = graph && state.r6.sleepGraph == "Stacked"
    val showDetails = !graph || details
    var historyExpanded by rememberSaveable { mutableStateOf(false) }
    R6ModeHeading(
        state,
        titleContent = { SleepDateChoice(day, days) { dayName = it } },
        period = {
            if (graph && day != null) {
                SleepGraphControls(state.r6, details) { details = !details }
            }
        },
        methods = { showMethods = true },
    )
    if (day == null) {
        R6EmptyCard(
            state,
            "No sleep sessions yet",
            "If Health Connect has no sessions for the selected source, check the companion export and permissions.",
        )
        R7aGroup("") { SleepHistoryAction(historyExpanded) { historyExpanded = !historyExpanded } }
    } else if (stacked) {
        StackedSleepHistory(state, snapshot)
    } else {
        SelectedSleepSession(sessions, selection) { session ->
            SleepSessionCard(session, snapshot.window.zone, !showDetails, state.r6) {
                SleepHistoryAction(historyExpanded) { historyExpanded = !historyExpanded }
            }
        }
    }
    val historyAvailable = day == null || (showDetails && !stacked)
    if (historyExpanded && historyAvailable) {
        HistoryPanel(state, snapshot, listOf(LiveMetric.SLEEP_DURATION), LiveMetric.SLEEP_DURATION)
    }
    if (showMethods && LocalM3Foreground.current) {
        M31SleepMethodsDialog(state, snapshot, sessions, selection) { showMethods = false }
    }
}

@Composable
private fun SleepDateChoice(
    day: LocalDate?,
    days: List<LocalDate>,
    choose: (String) -> Unit,
) {
    if (day != null) {
        val label = day.format(DateTimeFormatter.ofPattern("MMM d"))
        R6Choice("Sleep date", label, days.map(LocalDate::toString), choose)
    } else {
        Text("Sleep", style = MaterialTheme.typography.titleLarge)
    }
}

@Composable
private fun StackedSleepHistory(
    state: SableAppState,
    snapshot: LiveSnapshot,
) {
    val period = state.r6.period(Section.SLEEP)
    PeriodChoice(period) { state.r6.choosePeriod(Section.SLEEP, it) }
    R6SleepHistoryBars(snapshot, period)
    val series = snapshot.metrics[LiveMetric.SLEEP_DURATION]
    val points = calendar(snapshot, period).map { series?.on(it) }
    M2HistoryEvidence(LiveMetric.SLEEP_DURATION, series, points, snapshot.window.zone)
}

@Composable
private fun SleepGraphControls(
    preferences: R6Preferences,
    details: Boolean,
    toggle: () -> Unit,
) {
    SleepGraphChoice(preferences)
    if (preferences.sleepGraph != "Stacked") {
        R6IconButton(
            "Sleep details",
            if (details) R.drawable.ic_r6_back else R.drawable.ic_r6_next,
            toggle,
            active = details,
        )
    }
}

@Composable
private fun SelectedSleepSession(
    sessions: List<LiveSleep>,
    selection: MutableIntState,
    content: @Composable (LiveSleep) -> Unit,
) {
    val session = m31SleepSessionChoice(sessions, selection) ?: return
    content(session)
}

@Composable
private fun SleepHistoryAction(
    expanded: Boolean,
    toggle: () -> Unit,
) {
    R7aRow("Sleep history", if (expanded) "Hide" else "Open", action = toggle)
}

@Composable
private fun SleepGraphChoice(preferences: R6Preferences) {
    R6Choice(
        "Sleep graph type",
        preferences.sleepGraph,
        listOf("Timeline", "Donut", "Stacked"),
        preferences::chooseSleepGraph,
    )
}

@Composable
private fun SleepSessionCard(
    session: LiveSleep,
    zone: ZoneId,
    graph: Boolean,
    preferences: R6Preferences,
    historyAction: @Composable () -> Unit,
) {
    val seconds = SleepPlotPolicy.secondsByStage(session)
    val asleep = seconds.filterKeys { it in asleepStageNames }.values.sum()
    R6Card(
        modifier = Modifier.testTag("d1-sleep-card"),
        color = r7MetricSurface(LiveMetric.SLEEP_DURATION),
        verticalPadding = 2.dp,
    ) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 32.dp).testTag("r7-sleep-summary"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            val title =
                if (seconds.keys.any { it in asleepStageNames }) {
                    "${r7HoursMinutes(asleep)} asleep"
                } else {
                    "${r7HoursMinutes(Duration.between(session.start, session.end).seconds)} session"
                }
            Text(
                title,
                modifier = Modifier.weight(1f),
                style =
                    if (d1ExpandedSquare()) {
                        MaterialTheme.typography.headlineMedium
                    } else {
                        MaterialTheme.typography.headlineSmall
                    },
            )
            Text(
                "${m3SourceLabel(setOf(session.writer), session.deviceLabel)} · ${sleepRange(session, zone)}",
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.labelSmall,
                textAlign = TextAlign.End,
            )
        }
        if (graph) {
            R6SleepSessionGraph(session, zone, preferences)
        } else if (seconds.isEmpty()) {
            Text("No stages exported")
        }
        if (!graph || d1ExpandedSquare()) {
            SleepTotals(session, seconds, asleep)
        }
        if (!graph) {
            M2SleepDetails(session)
            SleepTextActions(session, zone, seconds.isNotEmpty(), historyAction)
        }
    }
}

@Composable
private fun SleepTextActions(
    session: LiveSleep,
    zone: ZoneId,
    hasStages: Boolean,
    historyAction: @Composable () -> Unit,
) {
    var journal by rememberSaveable(session.start.toString(), session.end.toString()) {
        mutableStateOf(false)
    }
    val recorded: @Composable () -> Unit = {
        if (hasStages) {
            R7aRow("Recorded stages", if (journal) "Hide" else "Open", action = { journal = !journal })
        }
    }
    BoxWithConstraints {
        if (maxWidth >= STAGE_COLUMN_MIN_WIDTH.dp && LocalConfiguration.current.fontScale <= STAGE_MAX_FONT_SCALE) {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Box(Modifier.weight(1f)) { recorded() }
                Box(Modifier.weight(1f)) { historyAction() }
            }
        } else {
            Column {
                recorded()
                historyAction()
            }
        }
    }
    if (hasStages && journal) R6SleepJournal(session, zone)
}

@Composable
private fun SleepTotals(
    session: LiveSleep,
    seconds: Map<String, Long>,
    asleep: Long,
) {
    val duration = Duration.between(session.start, session.end).seconds
    Text("Session: ${r7HoursMinutes(duration)}", style = MaterialTheme.typography.labelMedium)
    if (seconds.isNotEmpty()) {
        if (sleepEfficiency(session).sessionPercent == null && seconds.keys.any { it in asleepStageNames }) {
            Text(
                "Recorded asleep: ${asleep / SECONDS_PER_MINUTE} min · incomplete stages",
                style = MaterialTheme.typography.labelSmall,
            )
        }
        val gap = (duration - seconds.values.sum()).coerceAtLeast(0)
        if (gap > 0) Text("Unrecorded: ${r7HoursMinutes(gap)}", style = MaterialTheme.typography.labelSmall)
        StageTotalRows(seconds)
    }
}

@Composable
private fun StageTotalRows(seconds: Map<String, Long>) {
    BoxWithConstraints {
        val columns =
            if (maxWidth >= STAGE_COLUMN_MIN_WIDTH.dp && LocalConfiguration.current.fontScale <= STAGE_MAX_FONT_SCALE) {
                2
            } else {
                1
            }
        Column {
            seconds.entries.chunked(columns).forEach { pair ->
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    pair.forEach { (name, stageSeconds) ->
                        Text(
                            "$name · ${stageSeconds / SECONDS_PER_MINUTE} min",
                            Modifier.weight(1f),
                            style =
                                if (d1ExpandedSquare()) {
                                    MaterialTheme.typography.bodyMedium
                                } else {
                                    MaterialTheme.typography.bodySmall
                                },
                        )
                    }
                    if (pair.size < columns) Box(Modifier.weight(1f))
                }
            }
        }
    }
}
