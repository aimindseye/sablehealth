package io.github.aimindseye.sablehealth.core

import java.time.Instant
import java.time.ZoneId

internal fun m5CloudContractChecks() {
    val now = Instant.parse("2026-12-03T19:00:00Z")
    val zone = ZoneId.of("America/New_York")
    val today = now.atZone(zone).toLocalDate()
    val row =
        M5CloudRow(
            1,
            "steps",
            today,
            zone.id,
            "GOOGLE_DEFAULT_RECONCILED",
            "count",
            now,
            42L,
            "FRESH",
            "COMPLETE",
            now.toEpochMilli(),
        )

    fun qualify(vararg rows: M5CloudRow) = m5QualifiedSteps(rows.toList(), now, zone)

    check(qualify(row).today(today)?.count == 42L)
    check(qualify(row.copy(count = 0)).today(today)?.count == 0L)
    check(qualify().rows.isEmpty())
    check(qualify(row.copy(day = today.minusDays(1)), row).rows.first() == row)
    check(qualify(row.copy(day = today.minusDays(1))).today(today) == null)
    val held =
        listOf(
            row.copy(count = null),
            row.copy(zone = "UTC"),
            row.copy(day = today.plusDays(1)),
            row.copy(day = today.minusDays(7)),
            row.copy(retrieved = now.plusSeconds(1)),
            row.copy(retrieved = now.minusSeconds(7201)),
            row.copy(status = "RUNNING"),
            row.copy(status = "AUTH_REQUIRED"),
            row.copy(freshness = "STALE"),
            row.copy(freshness = "EMPTY"),
            row.copy(lastSuccess = 0),
            row.copy(lastSuccess = now.plusSeconds(1).toEpochMilli()),
            row.copy(lastSuccess = now.minusSeconds(1).toEpochMilli()),
        )
    held.forEach { check(qualify(it).rows.isEmpty()) }
    val malformed =
        listOf(
            row.copy(schema = 2),
            row.copy(metric = "distance"),
            row.copy(policy = "RAW_SUM"),
            row.copy(unit = "km"),
            row.copy(count = -1),
            row.copy(count = Long.MAX_VALUE),
        )
    malformed.forEach { check(runCatching { qualify(it) }.isFailure) }
    check(runCatching { qualify(row, row) }.isFailure)
    check(runCatching { qualify(*(0L..7L).map { row.copy(day = today.minusDays(it)) }.toTypedArray()) }.isFailure)
    check(qualify(row.copy(retrieved = now.minusSeconds(7200))).rows.size == 1)
}
