package io.github.aimindseye.sablehealth

import io.github.aimindseye.sablehealth.core.LiveMetric
import io.github.aimindseye.sablehealth.core.LivePoint
import io.github.aimindseye.sablehealth.core.LiveSeries
import io.github.aimindseye.sablehealth.core.LiveSnapshot
import io.github.aimindseye.sablehealth.core.LiveStatus
import io.github.aimindseye.sablehealth.core.LiveWindow
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import org.junit.Test
import java.time.Instant
import java.time.ZoneOffset

class M3ComparisonTest {
    private val window = LiveWindow(Instant.parse("2026-11-30T13:00:00Z"), ZoneOffset.UTC)
    private val request = M3ComparisonRequest(LiveMetric.STEPS, "writer.a", "writer.b", window)

    @Test
    fun compareUsesIndependentScopesSameWindowAndKeepsRealZero() =
        runBlocking {
            val rows =
                compareSources(request) { plan, at ->
                    check(at == window && plan.target == LiveMetric.STEPS)
                    val writer = plan.global.single()
                    val points = if (writer == "writer.a") listOf(point(writer, 0.0)) else emptyList()
                    val status = if (points.isEmpty()) LiveStatus.NO_RECORDS else LiveStatus.AVAILABLE
                    snapshot(LiveSeries(status, points))
                }
            check(rows.map { it.writer } == listOf("writer.a", "writer.b"))
            check(rows[0].point?.value == 0.0)
            check(rows[1].point == null && rows[1].status == LiveStatus.NO_RECORDS)
        }

    @Test
    fun failuresAndWrongWriterNeverBecomeMeasurements() =
        runBlocking {
            val rows =
                compareSources(request) { plan, _ ->
                    if (plan.global == setOf("writer.a")) throw SecurityException("fixture")
                    snapshot(LiveSeries(LiveStatus.AVAILABLE, listOf(point("foreign", 42.0))))
                }
            check(rows[0].status == LiveStatus.DENIED && rows[0].point == null)
            check(rows[1].status == LiveStatus.ERROR && rows[1].point == null)
            val failed = compareSources(request) { _, _ -> error("fixture") }
            check(failed.all { it.status == LiveStatus.ERROR })
            val mismatched =
                compareSources(request) { _, _ ->
                    val stale = window.copy(now = window.now.minusSeconds(1))
                    snapshot(LiveSeries(LiveStatus.NO_RECORDS)).copy(window = stale)
                }
            check(mismatched.all { it.status == LiveStatus.ERROR })
            val cancelled = runCatching { compareSources(request) { _, _ -> throw CancellationException() } }
            check(cancelled.exceptionOrNull() is CancellationException)
            check(runCatching { request.copy(second = request.first) }.isFailure)
        }

    private fun point(
        writer: String,
        value: Double,
    ): LivePoint = LivePoint(window.today, value, null, setOf(writer))

    private fun snapshot(series: LiveSeries): LiveSnapshot =
        LiveSnapshot(window, mapOf(LiveMetric.STEPS to series), emptyList())
}
