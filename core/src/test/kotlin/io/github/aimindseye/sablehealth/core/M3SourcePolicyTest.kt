package io.github.aimindseye.sablehealth.core

import org.junit.Test
import java.time.Instant
import java.time.ZoneOffset

class M3SourcePolicyTest {
    @Test
    fun globalScopeOverridesStrictMetricPreference() {
        val preferred = mapOf(LiveMetric.SPO2 to "ring", LiveMetric.HEART_RATE to "fitbit")
        val all = M3ReadPlan(preferred = preferred)
        check(all.origins(LiveMetric.SPO2) == setOf("ring"))
        check(all.origins(LiveMetric.STEPS).isEmpty())
        check(all.includes(LiveMetric.HRV))
        val scoped = all.copy(global = setOf("fitbit", "bridge"), target = LiveMetric.STEPS)
        check(scoped.origins(LiveMetric.SPO2) == setOf("fitbit", "bridge"))
        check(scoped.includes(LiveMetric.STEPS))
        check(!scoped.includes(LiveMetric.SPO2))
        check(runCatching { M3ReadPlan(global = setOf("")) }.isFailure)
        check(runCatching { M3ReadPlan(preferred = mapOf(LiveMetric.HRV to "")) }.isFailure)
    }

    @Test
    fun writerIsNotAutomaticallyWearable() {
        val ring = "nodomain.freeyourgadget.gadgetbridge"
        val fitbit = "com.fitbit.FitbitMobile"
        val bridge = "io.github.aimindseye.sablehealthbridge"
        val mapping = mapOf(ring to "COLMI R02", fitbit to "Fitbit Air", bridge to "Fitbit Air")
        check(M3SourcePolicy.wearableNames.containsAll(mapping.values))
        check(M3SourcePolicy.label(emptySet(), mapping) == "Writer unknown")
        check(M3SourcePolicy.label(setOf(ring), emptyMap()) == "Gadgetbridge")
        check(M3SourcePolicy.label(setOf(ring), mapping) == "COLMI R02")
        check(M3SourcePolicy.label(setOf(ring), emptyMap(), "COLMI R02") == "COLMI R02")
        check(M3SourcePolicy.label(setOf(ring), mapping, "Other metadata") == "Other metadata")
        check(M3SourcePolicy.label(setOf(ring), emptyMap(), " ") == "Gadgetbridge")
        check(M3SourcePolicy.label(setOf(fitbit, bridge), mapping) == "Multiple sources")
        check(M3SourcePolicy.label(setOf(ring, bridge), mapping) == "Multiple sources")
        check(M3SourcePolicy.writerName("com.espruino.gadgetbridge.banglejs") == "Gadgetbridge")
        check(M3SourcePolicy.writerName(fitbit) == "Google Health")
        check(M3SourcePolicy.writerName("com.google.fitbit") == "Google Health")
        check(M3SourcePolicy.label(setOf(bridge), mapping, "COLMI R02") == "COLMI R02")
        check(M3SourcePolicy.label(setOf(fitbit, bridge), mapping, "Fitbit Air") == "Multiple sources")
        check(M3SourcePolicy.label(emptySet(), mapping, "COLMI R02") == "Writer unknown")
        check(M3SourcePolicy.label(setOf(ring), mapping, " ") == "COLMI R02")
        check(M3SourcePolicy.writerName(bridge) == "Sable Health Bridge")
        check(M3SourcePolicy.writerName("com.sec.android.app.shealth") == "Samsung Health")
        check(M3SourcePolicy.writerName("") == "Writer unknown")
        check(M3SourcePolicy.writerName("new.writer") == "new.writer")
    }

    @Test
    fun googleWriterDetectionDoesNotConfuseBridgeWithGoogleExport() {
        check(M3SourcePolicy.googleWriterObserved(setOf("com.fitbit.FitbitMobile")))
        check(M3SourcePolicy.googleWriterObserved(setOf("com.google.fitbit")))
        check(M3SourcePolicy.googleWriterObserved(listOf("com.google.fitbit")))
        check(M3SourcePolicy.googleWriterObserved(listOf("com.fitbit.FitbitMobile")))
        check(!M3SourcePolicy.googleWriterObserved(emptyList()))
        check(!M3SourcePolicy.googleWriterObserved(listOf("io.github.aimindseye.sablehealthbridge")))
        check(!M3SourcePolicy.googleWriterObserved(setOf("io.github.aimindseye.sablehealthbridge")))
        check(!M3SourcePolicy.googleWriterObserved(emptySet()))
        check(!M3SourcePolicy.googleWriterObserved(setOf("com.sec.android.app.shealth")))
    }

    @Test
    fun filteredAggregatesRejectUnattributedOrForeignValues() {
        check(M3SourcePolicy.accepts(emptySet(), emptySet()))
        check(M3SourcePolicy.accepts(setOf("a", "b"), setOf("a")))
        check(!M3SourcePolicy.accepts(setOf("a"), emptySet()))
        check(!M3SourcePolicy.accepts(setOf("a"), setOf("a", "b")))
    }

    @Test
    fun discoverWritersIncludingNonwinningObservations() {
        val window = LiveWindow(Instant.parse("2026-11-30T13:00:00Z"), ZoneOffset.UTC)
        val point = LivePoint(window.today, 97.0, window.now, setOf("ring"))
        val sleep = LiveSleep(window.now.minusSeconds(60), window.now, "bridge", emptyList())
        val snapshot =
            LiveSnapshot(
                window,
                mapOf(LiveMetric.SPO2 to LiveSeries(LiveStatus.AVAILABLE, listOf(point))),
                listOf(sleep),
                writerPackages = setOf("fitbit", ""),
            )
        check(M3SourcePolicy.observed(snapshot) == setOf("ring", "bridge", "fitbit"))
    }
}
