package io.github.aimindseye.sablehealth.core

import org.junit.Test
import java.time.Instant
import java.time.ZoneId

class M53StepsTest {
    private val now = Instant.parse("2026-12-04T17:30:00Z")
    private val zone = ZoneId.of("America/New_York")
    private val today = now.atZone(zone).toLocalDate()
    private val row =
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

    @Test
    fun selectsOneSeriesAndLeavesMissingDaysEmpty() {
        val summary = M5CloudSteps(listOf(row, row.copy(day = today.minusDays(2), count = 0L)))
        val view = requireNotNull(m53SelectSteps(summary, now, zone, true))
        check(view.current == row)
        val points = view.points(listOf(today.minusDays(2), today.minusDays(1), today))
        check(points.map { it?.value } == listOf(0.0, null, 42.0))
        check(points.filterNotNull().all { it.writers.isEmpty() && it.observedAt == null })
    }

    @Test
    fun strictScopeMissingTodayStaleAndZoneDriftUseLocalFallback() {
        check(m53SelectSteps(null, now, zone, true) == null)
        check(m53SelectSteps(M5CloudSteps(listOf(row)), now, zone, false) == null)
        check(m53SelectSteps(M5CloudSteps(listOf(row.copy(day = today.minusDays(1)))), now, zone, true) == null)
        check(m53SelectSteps(M5CloudSteps(listOf(row)), now.plusSeconds(7201), zone, true) == null)
        check(m53SelectSteps(M5CloudSteps(listOf(row)), now, ZoneId.of("UTC"), true) == null)
    }

    @Test
    fun deviceNamesDoNotDuplicateManufacturerOrInventMetadata() {
        check(m53DeviceLabel("Fitbit", "Fitbit Air") == "Fitbit Air")
        check(m53DeviceLabel("FITBIT", "Fitbit Air") == "Fitbit Air")
        check(m53DeviceLabel("Fitbit", "Air") == "Fitbit Air")
        check(m53DeviceLabel("COLMI", "COLMI") == "COLMI")
        check(m53DeviceLabel(" Samsung ", null) == "Samsung")
        check(m53DeviceLabel(null, " R02 ") == "R02")
        check(m53DeviceLabel(null, " ") == null)
    }
}
