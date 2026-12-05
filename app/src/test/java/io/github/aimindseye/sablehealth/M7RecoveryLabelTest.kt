package io.github.aimindseye.sablehealth

import io.github.aimindseye.sablehealth.core.DashboardWidget
import io.github.aimindseye.sablehealth.core.LiveMetric
import io.github.aimindseye.sablehealth.core.LivePoint
import io.github.aimindseye.sablehealth.core.LiveSeries
import io.github.aimindseye.sablehealth.core.LiveSnapshot
import io.github.aimindseye.sablehealth.core.LiveStatus
import io.github.aimindseye.sablehealth.core.LiveWindow
import io.github.aimindseye.sablehealth.core.M7RecoveryMetric
import io.github.aimindseye.sablehealth.core.M7_RECOVERY_SOURCE
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Instant
import java.time.ZoneOffset

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class M7RecoveryLabelTest {
    private val window = LiveWindow(Instant.parse("2026-01-02T12:00:00Z"), ZoneOffset.UTC)
    private val localPoint = LivePoint(window.today, 1.0, window.now, setOf("fixture"))
    private val cloudPoint = localPoint.copy(observedAt = null, writers = emptySet(), summaryLabel = M7_RECOVERY_SOURCE)

    @Test
    fun everyDailyLabelAndMethodIsDistinctFromLocalSamples() {
        val expected =
            mapOf(
                LiveMetric.RESTING_HR to "Daily resting HR",
                LiveMetric.HRV to "Daily HRV (RMSSD)",
                LiveMetric.SPO2 to "Daily SpO₂ mean",
                LiveMetric.RESPIRATORY_RATE to "Sleep breathing mean",
                LiveMetric.SKIN_TEMPERATURE to "Nightly skin temp delta",
            )
        val methods =
            mapOf(
                LiveMetric.RESTING_HR to "not the lowest BPM sample",
                LiveMetric.HRV to "not instantaneous HRV or SDNN",
                LiveMetric.SPO2 to "not a current spot reading",
                LiveMetric.RESPIRATORY_RATE to "not a live sample",
                LiveMetric.SKIN_TEMPERATURE to "not core temperature",
            )
        M7RecoveryMetric.entries.forEach { type ->
            val metric = type.metric
            val widget = DashboardWidget.valueOf(metric.name)
            val daily = snapshot(metric, cloudPoint)
            val local = snapshot(metric, localPoint)
            check(m7IsRecoveryMetric(metric))
            check(m7MetricTitle(daily, metric) == expected[metric])
            check(m7MetricTitle(local, metric) == metric.label)
            check(m7WidgetTitle(daily, widget) == expected[metric])
            check(m7WidgetTitle(local, widget) == metric.label)
            check(m7HistoryMethod(metric).contains(requireNotNull(methods[metric])))
        }
        val empty = LiveSnapshot(window, emptyMap(), emptyList())
        check(!m7IsRecoveryMetric(LiveMetric.STEPS))
        check(m7Label(LiveMetric.STEPS) == "Steps")
        check(m7WidgetTitle(empty, DashboardWidget.STEPS) == "Steps")
        check(m7WidgetTitle(empty, DashboardWidget.DATA_FRESHNESS) == DashboardWidget.DATA_FRESHNESS.label)
        check(m7HistoryMethod(LiveMetric.STEPS) == historyMethod(LiveMetric.STEPS))
        check(observation(cloudPoint, window.zone) == "${window.today} · $M7_RECOVERY_SOURCE")
        check(observation(localPoint, window.zone).endsWith(" · fixture"))
    }

    private fun snapshot(
        metric: LiveMetric,
        point: LivePoint,
    ): LiveSnapshot {
        val series = LiveSeries(LiveStatus.AVAILABLE, listOf(point))
        return LiveSnapshot(window, mapOf(metric to series), emptyList())
    }
}
