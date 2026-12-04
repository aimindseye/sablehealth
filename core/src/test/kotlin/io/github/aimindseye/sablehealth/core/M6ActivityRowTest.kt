package io.github.aimindseye.sablehealth.core

import org.junit.Test
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset

class M6ActivityRowTest {
    private val now = Instant.parse("2026-12-04T12:00:00Z")
    private val window = LiveWindow(now, ZoneOffset.UTC)
    private val today = window.today
    private val row = M6ActivityRow(M6ActivityMetric.DISTANCE, today, "Z", 1.25, now, now.toEpochMilli())
    private val localPoint = LivePoint(today, 9.0, now, setOf("local"))
    private val local = LiveSeries(LiveStatus.AVAILABLE, listOf(localPoint))
    private val snapshot =
        LiveSnapshot(window, mapOf(LiveMetric.DISTANCE to local, LiveMetric.HEART_RATE to local), emptyList())

    @Test
    fun projectsOnlyFreshAutomaticMetricsAndNeverAddsOrFillsGaps() {
        val rows = listOf(row, row.copy(day = today.minusDays(2), value = 2.5))
        val display = m6ProjectActivity(snapshot, rows, M3ReadPlan(), window)
        val series = requireNotNull(display.metrics[LiveMetric.DISTANCE])
        check(series.on(today)?.value == 1.25 && series.on(today.minusDays(1)) == null)
        check(series.on(today.minusDays(2))?.value == 2.5)
        check(series.points.all { it.summaryLabel == M6_CLOUD_SOURCE && it.writers.isEmpty() && it.observedAt == null })
        check(display.metrics[LiveMetric.HEART_RATE] == local && snapshot.metrics[LiveMetric.DISTANCE] == local)
        val scoped = M3ReadPlan(global = setOf("local"))
        check(m6ProjectActivity(snapshot, rows, scoped, window) == snapshot)
        val preferred = M3ReadPlan(preferred = mapOf(LiveMetric.DISTANCE to "local"))
        check(m6ProjectActivity(snapshot, rows, preferred, window) == snapshot)
        check(m6ProjectActivity(snapshot, rows.drop(1), M3ReadPlan(), window) == snapshot)
        check(m6ProjectActivity(snapshot, rows, M3ReadPlan(), window.copy(now = now.plusSeconds(7201))) == snapshot)
        check(m6ProjectActivity(snapshot, rows, M3ReadPlan(), window.copy(zone = ZoneId.of("UTC"))) == snapshot)
        check(m6ProjectActivity(snapshot, rows, M3ReadPlan(), window.copy(now = now.plusSeconds(86400))) == snapshot)
    }

    @Test
    fun strictTypesTimeAndUniqueness() {
        check(row.eligible(window))
        check(!row.copy(zone = "UTC").eligible(window))
        check(!row.copy(day = today.plusDays(1)).eligible(window))
        check(!row.copy(day = today.minusDays(7)).eligible(window))
        val future = now.plusSeconds(1)
        check(!row.copy(retrieved = future, lastSuccess = future.toEpochMilli()).eligible(window))
        check(!row.copy(lastSuccess = now.plusSeconds(1).toEpochMilli()).eligible(window))
        check(runCatching { row.copy(value = Double.NaN) }.isFailure)
        check(runCatching { row.copy(value = -1.0) }.isFailure)
        check(runCatching { row.copy(value = 10001.0) }.isFailure)
        check(runCatching { row.copy(type = M6ActivityMetric.EXERCISE_SESSIONS) }.isFailure)
        check(runCatching { row.copy(lastSuccess = 0L) }.isFailure)
        check(runCatching { row.copy(lastSuccess = now.toEpochMilli() - 1L) }.isFailure)
        check(runCatching { m6ValidateActivity(listOf(row, row)) }.isFailure)
        check(runCatching { m6ValidateActivity(List(36) { row }) }.isFailure)
        check(row.copy(type = M6ActivityMetric.EXERCISE_SESSIONS, value = 0.0).value == 0.0)
    }
}
