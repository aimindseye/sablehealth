package io.github.aimindseye.sablehealth.core

import org.junit.Test
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset

class M7RecoveryRowTest {
    private val now = Instant.parse("2026-01-02T12:00:00Z")
    private val window = LiveWindow(now, ZoneOffset.UTC)
    private val day = window.today
    private val row = M7RecoveryRow(M7RecoveryMetric.HRV, day.minusDays(1), "Z", 42.5, now, now.toEpochMilli())
    private val localPoint = LivePoint(day, 11.0, now, setOf("local"))
    private val local = LiveSeries(LiveStatus.AVAILABLE, listOf(localPoint))
    private val snapshot =
        LiveSnapshot(window, mapOf(LiveMetric.HRV to local, LiveMetric.HEART_RATE to local), emptyList())

    @Test
    fun recentDailySeriesReplacesLocalOnlyInAutomaticMode() {
        val rows = listOf(row, row.copy(day = day.minusDays(3), value = 30.0))
        val display = m7ProjectRecovery(snapshot, rows, M3ReadPlan(), window)
        val selected = requireNotNull(display.metrics[LiveMetric.HRV])
        check(selected.on(day) == null && selected.on(day.minusDays(2)) == null)
        check(selected.points.size == 2 && selected.points.all { it.writers.isEmpty() && it.observedAt == null })
        check(selected.points.all { it.summaryLabel == M7_RECOVERY_SOURCE })
        check(LiveHealthPolicy.dashboardPoint(display, LiveMetric.HRV)?.value == 42.5)
        check(display.metrics[LiveMetric.HEART_RATE] == local && snapshot.metrics[LiveMetric.HRV] == local)
        val current = row.copy(day = day, value = 55.0)
        val withToday = m7ProjectRecovery(snapshot, rows + current, M3ReadPlan(), window)
        check(LiveHealthPolicy.dashboardPoint(withToday, LiveMetric.HRV)?.value == 55.0)
        val explicit = M3ReadPlan(global = setOf("local"))
        check(m7ProjectRecovery(snapshot, rows, explicit, window) == snapshot)
        val preferred = M3ReadPlan(preferred = mapOf(LiveMetric.HRV to "local"))
        check(m7ProjectRecovery(snapshot, rows, preferred, window) == snapshot)
        check(m7ProjectRecovery(snapshot, rows.drop(1), M3ReadPlan(), window) == snapshot)
        check(m7ProjectRecovery(snapshot, rows, M3ReadPlan(), window.copy(now = now.plusSeconds(7201))) == snapshot)
        check(m7ProjectRecovery(snapshot, rows, M3ReadPlan(), window.copy(zone = ZoneId.of("UTC"))) == snapshot)
        check(m7ProjectRecovery(snapshot, rows, M3ReadPlan(), window.copy(now = now.plusSeconds(86400))) == snapshot)
    }

    @Test
    fun validatesAllWireTypesAndDates() {
        check(row.eligible(window))
        check(!row.copy(zone = "UTC").eligible(window))
        check(!row.copy(day = day.plusDays(1)).eligible(window))
        check(!row.copy(day = day.minusDays(7)).eligible(window))
        val future = now.plusSeconds(1)
        check(!row.copy(retrieved = future, lastSuccess = future.toEpochMilli()).eligible(window))
        check(!row.copy(lastSuccess = future.toEpochMilli()).eligible(window))
        check(runCatching { row.copy(value = Double.NaN) }.isFailure)
        check(runCatching { row.copy(value = -1.0) }.isFailure)
        check(runCatching { row.copy(value = 2001.0) }.isFailure)
        check(runCatching { row.copy(type = M7RecoveryMetric.RESTING_HR) }.isFailure)
        check(runCatching { row.copy(lastSuccess = 0L) }.isFailure)
        check(runCatching { row.copy(lastSuccess = now.toEpochMilli() - 1) }.isFailure)
        check(runCatching { m7ValidateRecovery(listOf(row, row)) }.isFailure)
        check(runCatching { m7ValidateRecovery(List(36) { row }) }.isFailure)
        check(row.copy(type = M7RecoveryMetric.SKIN_DELTA, value = -0.2).value == -0.2)
        check(m7LatestDaily(local, day) == null)
    }
}
