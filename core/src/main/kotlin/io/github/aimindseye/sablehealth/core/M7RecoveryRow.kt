package io.github.aimindseye.sablehealth.core

import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

const val M7_RECOVERY_POLICY = "GOOGLE_DEFAULT_RECONCILED"
const val M7_RECOVERY_SOURCE = "Google Health · daily"
const val M7_RECOVERY_MAX_ROWS = 35
private const val M7_DAYS = 7L
private const val M7_FRESH_MINUTES = 120L
private const val MAX_RHR = 300.0
private const val MAX_HRV = 2000.0
private const val MAX_PERCENT = 100.0
private const val MAX_RESPIRATION = 120.0
private const val MAX_DELTA = 50.0

enum class M7RecoveryMetric(
    val wire: String,
    val metric: LiveMetric,
    val unit: String,
    val bounds: ClosedFloatingPointRange<Double>,
) {
    RESTING_HR("daily-resting-heart-rate", LiveMetric.RESTING_HR, "bpm", 1.0..MAX_RHR),
    HRV("daily-heart-rate-variability", LiveMetric.HRV, "ms", 0.0..MAX_HRV),
    SPO2("daily-oxygen-saturation", LiveMetric.SPO2, "percent", 0.0..MAX_PERCENT),
    RESPIRATORY_RATE("daily-respiratory-rate", LiveMetric.RESPIRATORY_RATE, "breaths/min", 0.0..MAX_RESPIRATION),
    SKIN_DELTA(
        "daily-sleep-temperature-derivations",
        LiveMetric.SKIN_TEMPERATURE,
        "celsius-delta",
        -MAX_DELTA..MAX_DELTA,
    ),
}

data class M7RecoveryRow(
    val type: M7RecoveryMetric,
    val day: LocalDate,
    val zone: String,
    val value: Double,
    val retrieved: Instant,
    val lastSuccess: Long,
) {
    init {
        ZoneId.of(zone)
        require(value.isFinite() && value in type.bounds)
        require(type != M7RecoveryMetric.RESTING_HR || value == value.toLong().toDouble())
        require(lastSuccess > 0 && lastSuccess >= retrieved.toEpochMilli())
    }

    fun eligible(window: LiveWindow): Boolean =
        zone == window.zone.id &&
            day in window.today.minusDays(M7_DAYS - 1)..window.today &&
            retrieved <= window.now &&
            lastSuccess <= window.now.toEpochMilli() &&
            Duration.between(retrieved, window.now) <= Duration.ofMinutes(M7_FRESH_MINUTES)
}

fun m7ValidateRecovery(rows: List<M7RecoveryRow>) {
    require(rows.size <= M7_RECOVERY_MAX_ROWS)
    require(rows.map { it.type to it.day }.distinct().size == rows.size)
}

/** Daily aggregates are selected as a whole series, never combined with local instantaneous observations. */
fun m7ProjectRecovery(
    snapshot: LiveSnapshot,
    rows: List<M7RecoveryRow>,
    plan: M3ReadPlan,
    window: LiveWindow,
): LiveSnapshot {
    m7ValidateRecovery(rows)
    if (snapshot.window.today != window.today || snapshot.window.zone != window.zone) return snapshot
    val replacement =
        rows
            .filter { it.eligible(window) && plan.origins(it.type.metric).isEmpty() }
            .groupBy { it.type.metric }
            .filterValues { values -> values.any { it.day >= window.today.minusDays(1) } }
            .mapValues { (_, values) -> m7Series(values) }
    return snapshot.copy(metrics = snapshot.metrics + replacement)
}

private fun m7Series(rows: List<M7RecoveryRow>): LiveSeries =
    LiveSeries(
        status = LiveStatus.AVAILABLE,
        points =
            rows.sortedBy { it.day }.map { row ->
                LivePoint(row.day, row.value, null, emptySet(), summaryLabel = M7_RECOVERY_SOURCE)
            },
    )

fun m7LatestDaily(
    series: LiveSeries,
    today: LocalDate,
): LivePoint? =
    series.points.lastOrNull { point ->
        point.summaryLabel == M7_RECOVERY_SOURCE && point.day in today.minusDays(1)..today
    }
