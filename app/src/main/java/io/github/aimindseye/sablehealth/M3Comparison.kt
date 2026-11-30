package io.github.aimindseye.sablehealth

import io.github.aimindseye.sablehealth.core.LiveMetric
import io.github.aimindseye.sablehealth.core.LivePoint
import io.github.aimindseye.sablehealth.core.LiveSnapshot
import io.github.aimindseye.sablehealth.core.LiveStatus
import io.github.aimindseye.sablehealth.core.LiveWindow
import io.github.aimindseye.sablehealth.core.M3ReadPlan
import io.github.aimindseye.sablehealth.core.M3SourcePolicy
import kotlinx.coroutines.CancellationException

internal data class M3ComparisonRequest(
    val metric: LiveMetric,
    val first: String,
    val second: String,
    val window: LiveWindow,
) {
    init {
        require(first.isNotBlank() && second.isNotBlank() && first != second)
    }
}

internal data class M3ComparisonRow(
    val writer: String,
    val point: LivePoint?,
    val status: LiveStatus,
)

internal suspend fun compareSources(
    request: M3ComparisonRequest,
    read: suspend (M3ReadPlan, LiveWindow) -> LiveSnapshot,
): List<M3ComparisonRow> =
    listOf(request.first, request.second).map { writer ->
        try {
            val snapshot = read(M3ReadPlan(global = setOf(writer), target = request.metric), request.window)
            val series = snapshot.metrics[request.metric]
            val point = series?.on(request.window.today)
            val wrongWriter = point != null && !M3SourcePolicy.accepts(setOf(writer), point.writers)
            if (snapshot.window != request.window || wrongWriter) {
                M3ComparisonRow(writer, null, LiveStatus.ERROR)
            } else {
                M3ComparisonRow(writer, point, series?.status ?: LiveStatus.ERROR)
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: SecurityException) {
            M3ComparisonRow(writer, null, LiveStatus.DENIED)
        } catch (_: Exception) {
            M3ComparisonRow(writer, null, LiveStatus.ERROR)
        }
    }
