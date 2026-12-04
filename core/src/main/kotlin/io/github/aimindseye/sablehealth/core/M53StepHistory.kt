package io.github.aimindseye.sablehealth.core

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** A transient view of one qualified provider series, never a Health Connect record. */
data class M53StepHistory(
    val current: M5CloudRow,
    val rows: List<M5CloudRow>,
) {
    fun points(days: List<LocalDate>): List<LivePoint?> =
        days.map { day ->
            rows.firstOrNull { it.day == day }?.let { row ->
                LivePoint(
                    day,
                    requireNotNull(row.count).toDouble(),
                    null,
                    emptySet(),
                    summaryLabel = "Google Health · reconciled",
                )
            }
        }
}

/** Select one series for the whole steps view. No cross-source averages or invented missing days. */
fun m53SelectSteps(
    summary: M5CloudSteps?,
    now: Instant,
    zone: ZoneId,
    automatic: Boolean,
): M53StepHistory? {
    if (!automatic || summary == null) return null
    val qualified = m5QualifiedSteps(summary.rows, now, zone)
    val current = qualified.today(now.atZone(zone).toLocalDate())
    return current?.let { M53StepHistory(it, qualified.rows) }
}

fun m53DeviceLabel(
    manufacturer: String?,
    model: String?,
): String? {
    val brand = manufacturer.orEmpty().trim()
    val name = model.orEmpty().trim()
    return when {
        brand.isEmpty() -> name.ifEmpty { null }
        name.isEmpty() -> brand
        name.equals(brand, ignoreCase = true) -> name
        name.startsWith("$brand ", ignoreCase = true) -> name
        else -> "$brand $name"
    }
}
