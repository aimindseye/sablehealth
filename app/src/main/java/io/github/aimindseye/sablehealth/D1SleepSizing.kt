package io.github.aimindseye.sablehealth

import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.aimindseye.sablehealth.core.LiveSleep
import io.github.aimindseye.sablehealth.core.SleepPlotPolicy
import io.github.aimindseye.sablehealth.core.sleepEfficiency
import java.time.Duration

private const val TIMELINE_HEIGHT_DP = 124
private const val SLEEP_EXTRA_ROW_DP = 16

@Composable
internal fun sleepPlotHeight(
    session: LiveSleep,
    timeline: Boolean,
    allTimes: Boolean = false,
): Dp {
    if (!d1ExpandedSquare()) return if (timeline) TIMELINE_HEIGHT_DP.dp else 104.dp
    val seconds = SleepPlotPolicy.secondsByStage(session)
    val missing = Duration.between(session.start, session.end).seconds > seconds.values.sum()
    val extra = sleepSummaryReserve(seconds.size, missing, sleepEfficiency(session).sessionPercent == null, allTimes)
    return d1SleepPlotHeight(LocalD1BodyHeight.current, timeline, extra)
}

internal fun sleepSummaryReserve(
    stageCount: Int,
    missing: Boolean,
    incomplete: Boolean,
    allTimes: Boolean,
): Dp {
    val extraStageRows = ((stageCount + 1) / 2 - 2).coerceAtLeast(0)
    val extraLines = listOf(missing, incomplete, allTimes).count { it }
    return ((extraStageRows + extraLines) * SLEEP_EXTRA_ROW_DP).dp
}
