package io.github.aimindseye.sablehealth.core

import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

private const val MAX_CLOUD_DAYS = 7L
private const val CLOUD_FRESH_MINUTES = 120L
private const val EXACT_COUNT_LIMIT = 9_007_199_254_740_991L

/** Contract of Bridge's v1/steps provider, not a Health Connect record or wearable identity. */
data class M5CloudRow(
    val schema: Int,
    val metric: String,
    val day: LocalDate,
    val zone: String,
    val policy: String,
    val unit: String,
    val retrieved: Instant,
    val count: Long?,
    val freshness: String,
    val status: String,
    val lastSuccess: Long,
)

data class M5CloudSteps(
    val rows: List<M5CloudRow>,
) {
    fun today(day: LocalDate): M5CloudRow? = rows.firstOrNull { it.day == day }
}

/** Reject malformed batches; do not mix partial, stale or unknown summaries with local records. */
fun m5QualifiedSteps(
    rows: List<M5CloudRow>,
    now: Instant,
    zone: ZoneId,
): M5CloudSteps {
    val today = now.atZone(zone).toLocalDate()
    val earliest = today.minusDays(MAX_CLOUD_DAYS - 1)
    require(rows.size <= MAX_CLOUD_DAYS && rows.map { it.day }.distinct().size == rows.size)
    require(rows.all { m5ValidCloudRow(it) })
    val eligible =
        rows.filter { row ->
            row.zone == zone.id &&
                row.day in earliest..today &&
                row.retrieved <= now &&
                Duration.between(row.retrieved, now) <= Duration.ofMinutes(CLOUD_FRESH_MINUTES) &&
                row.status == "COMPLETE" &&
                row.freshness == "FRESH" &&
                row.count != null &&
                row.lastSuccess > 0 &&
                row.lastSuccess <= now.toEpochMilli() &&
                row.lastSuccess >= row.retrieved.toEpochMilli()
        }
    return M5CloudSteps(eligible.sortedByDescending { it.day })
}

private fun m5ValidCloudRow(row: M5CloudRow): Boolean =
    row.schema == 1 &&
        row.metric == "steps" &&
        row.policy == "GOOGLE_DEFAULT_RECONCILED" &&
        row.unit == "count" &&
        (row.count == null || row.count in 0L..EXACT_COUNT_LIMIT)
