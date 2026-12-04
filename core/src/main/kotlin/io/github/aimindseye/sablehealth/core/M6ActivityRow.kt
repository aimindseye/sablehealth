package io.github.aimindseye.sablehealth.core

import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

const val M6_CLOUD_SOURCE = "Google Health · reconciled"
const val M6_CLOUD_POLICY = "GOOGLE_DEFAULT_RECONCILED"
const val M6_MAX_ROWS = 35
private const val M6_DAYS = 7L
private const val M6_FRESH_MINUTES = 120L
private const val DISTANCE_LIMIT_KM = 10_000.0
private const val ENERGY_LIMIT_KCAL = 1_000_000.0
private const val SESSION_LIMIT = 100.0
private const val DURATION_LIMIT_MINUTES = 2_880.0

enum class M6ActivityMetric(
    val wire: String,
    val metric: LiveMetric,
    val unit: String,
    val limit: Double,
) {
    DISTANCE("distance", LiveMetric.DISTANCE, "km", DISTANCE_LIMIT_KM),
    ACTIVE_CALORIES("active-energy-burned", LiveMetric.ACTIVE_CALORIES, "kcal", ENERGY_LIMIT_KCAL),
    TOTAL_CALORIES("total-calories", LiveMetric.CALORIES, "kcal", ENERGY_LIMIT_KCAL),
    EXERCISE_SESSIONS("exercise-sessions", LiveMetric.EXERCISE_SESSIONS, "count", SESSION_LIMIT),
    EXERCISE_DURATION("exercise-duration", LiveMetric.ACTIVE_MINUTES, "min", DURATION_LIMIT_MINUTES),
}

data class M6ActivityRow(
    val type: M6ActivityMetric,
    val day: LocalDate,
    val zone: String,
    val value: Double,
    val retrieved: Instant,
    val lastSuccess: Long,
) {
    init {
        ZoneId.of(zone)
        require(value.isFinite() && value in 0.0..type.limit)
        require(type != M6ActivityMetric.EXERCISE_SESSIONS || value == value.toLong().toDouble())
        require(lastSuccess > 0 && lastSuccess >= retrieved.toEpochMilli())
    }

    fun eligible(window: LiveWindow): Boolean =
        zone == window.zone.id &&
            day in window.today.minusDays(M6_DAYS - 1)..window.today &&
            retrieved <= window.now &&
            lastSuccess <= window.now.toEpochMilli() &&
            Duration.between(retrieved, window.now) <= Duration.ofMinutes(M6_FRESH_MINUTES)
}

fun m6ValidateActivity(rows: List<M6ActivityRow>) {
    require(rows.size <= M6_MAX_ROWS)
    require(rows.map { it.type to it.day }.distinct().size == rows.size)
}

/** A display-only projection. It never changes local records, writer provenance, or the underlying snapshot. */
fun m6ProjectActivity(
    snapshot: LiveSnapshot,
    rows: List<M6ActivityRow>,
    plan: M3ReadPlan,
    window: LiveWindow,
): LiveSnapshot {
    m6ValidateActivity(rows)
    if (window.today != snapshot.window.today || window.zone != snapshot.window.zone) return snapshot
    val replacement =
        rows
            .filter { it.eligible(window) && plan.origins(it.type.metric).isEmpty() }
            .groupBy { it.type.metric }
            .filterValues { values -> values.any { it.day == window.today } }
            .mapValues { (_, values) -> m6Series(values) }
    return snapshot.copy(metrics = snapshot.metrics + replacement)
}

private fun m6Series(rows: List<M6ActivityRow>): LiveSeries =
    LiveSeries(
        status = LiveStatus.AVAILABLE,
        points =
            rows.sortedBy { it.day }.map { row ->
                LivePoint(row.day, row.value, null, emptySet(), summaryLabel = M6_CLOUD_SOURCE)
            },
    )
