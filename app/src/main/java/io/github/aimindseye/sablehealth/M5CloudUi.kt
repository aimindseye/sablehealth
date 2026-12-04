package io.github.aimindseye.sablehealth

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import io.github.aimindseye.sablehealth.core.LiveMetric
import io.github.aimindseye.sablehealth.core.M53StepHistory
import io.github.aimindseye.sablehealth.core.M5CloudRow
import io.github.aimindseye.sablehealth.core.M5CloudSteps
import io.github.aimindseye.sablehealth.core.M6ActivityRow
import io.github.aimindseye.sablehealth.core.M7RecoveryRow
import io.github.aimindseye.sablehealth.core.m53SelectSteps
import kotlinx.coroutines.delay
import java.text.NumberFormat
import java.time.Instant
import java.time.ZoneId

private const val SUMMARY_POLL_MS = 30_000L
internal val LocalM5CloudSteps = compositionLocalOf<M5CloudSteps?> { null }
internal val LocalM5CloudActive = compositionLocalOf { false }
internal val LocalM6Activity = compositionLocalOf<List<M6ActivityRow>> { emptyList() }

/** Real foreground entry point only; synthetic UI fixtures use the composition-local default. */
@Composable
internal fun M5CloudContent(
    state: SableAppState,
    foreground: Boolean,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val allowed = foreground && state.live
    var steps by remember(allowed, context) { mutableStateOf<M5CloudSteps?>(null) }
    var activity by remember(allowed, context) { mutableStateOf<List<M6ActivityRow>>(emptyList()) }
    var recovery by remember(allowed, context) { mutableStateOf<List<M7RecoveryRow>>(emptyList()) }
    LaunchedEffect(allowed, context, state.liveRefreshVersion) {
        steps = null
        activity = emptyList()
        recovery = emptyList()
        while (allowed) {
            steps = readM5CloudSteps(context)
            activity = readM6Activity(context)
            recovery = readM7Recovery(context)
            delay(SUMMARY_POLL_MS)
        }
    }
    CompositionLocalProvider(
        LocalM5CloudSteps provides if (allowed) steps else null,
        LocalM5CloudActive provides allowed,
        LocalM6Activity provides if (allowed) activity else emptyList(),
        LocalM7Recovery provides if (allowed) recovery else emptyList(),
        content = content,
    )
}

internal fun m5AutomaticSteps(state: SableAppState): Boolean {
    val plan = state.m3.plan()
    return plan.origins(LiveMetric.STEPS).isEmpty()
}

@Composable
internal fun m53SelectedSteps(state: SableAppState): M53StepHistory? =
    m53SelectSteps(LocalM5CloudSteps.current, Instant.now(), ZoneId.systemDefault(), m5AutomaticSteps(state))

@Composable
internal fun m5TodaySteps(state: SableAppState): M5CloudRow? = m53SelectedSteps(state)?.current

@Composable
internal fun M5CloudReading(row: M5CloudRow) {
    Text(
        NumberFormat.getIntegerInstance().format(requireNotNull(row.count)),
        Modifier.testTag("m5-cloud-steps-value"),
        style = MaterialTheme.typography.headlineSmall,
    )
    Text("Google Health · reconciled", style = MaterialTheme.typography.labelSmall)
    Text("Updated ${localTime(row.retrieved, ZoneId.of(row.zone))}", style = MaterialTheme.typography.labelSmall)
}

/** Cloud history uses the same selection as the current reading. Missing days are not local totals. */
@Composable
internal fun M5CloudHistory(state: SableAppState) {
    val rows = m53SelectedSteps(state)?.rows.orEmpty()
    if (rows.isNotEmpty()) {
        Text("Google Health · reconciled steps", style = MaterialTheme.typography.titleSmall)
        rows.forEach { row ->
            val value = NumberFormat.getIntegerInstance().format(requireNotNull(row.count))
            Text("${row.day}: $value", style = MaterialTheme.typography.bodySmall)
        }
        Text("Cloud days only · gaps are missing", style = MaterialTheme.typography.labelSmall)
    }
}

@Composable
internal fun M5LoadingLocalHealth(state: SableAppState) {
    val message =
        when {
            state.connect.label == "Checking" -> "Checking Health Connect access"
            state.connect.grantedCount == null -> state.connect.detail
            state.connect.granted.isEmpty() -> "Grant read permissions in Sources"
            state.liveHealth.failed -> "Refresh failed. Retry when ready."
            else -> "Loading local measurements"
        }
    if (state.section == Section.DASHBOARD || state.section == Section.MOVE) {
        m5TodaySteps(state)?.let { row ->
            R6Card {
                Text("Steps", style = MaterialTheme.typography.titleSmall)
                M5CloudReading(row)
            }
        }
    }
    Notice("Real data", message)
    if (state.section == Section.MOVE) M2HeartRateCalculator()
}
