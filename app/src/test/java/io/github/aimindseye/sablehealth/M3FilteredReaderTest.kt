package io.github.aimindseye.sablehealth

import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.OxygenSaturationRecord
import androidx.health.connect.client.records.StepsRecord
import androidx.health.connect.client.records.metadata.Metadata
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.testing.FakeHealthConnectClient
import androidx.health.connect.client.time.TimeRangeFilter
import androidx.health.connect.client.units.Percentage
import io.github.aimindseye.sablehealth.core.LiveMetric
import io.github.aimindseye.sablehealth.core.LiveStatus
import io.github.aimindseye.sablehealth.core.LiveWindow
import io.github.aimindseye.sablehealth.core.M3ReadPlan
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Instant
import java.time.ZoneOffset

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class M3FilteredReaderTest {
    @Test
    fun originFilterPrecedesDailySelectionAndMissingSourceIsNotZero() =
        runBlocking {
            val window = LiveWindow(Instant.parse("2026-11-30T13:00:00Z"), ZoneOffset.UTC)
            val fake = FakeHealthConnectClient()
            val record =
                OxygenSaturationRecord(
                    time = window.now.minusSeconds(60),
                    zoneOffset = ZoneOffset.UTC,
                    percentage = Percentage(97.0),
                    metadata = Metadata.manualEntry(),
                )
            fake.insertRecords(listOf(record))
            val queries = PlatformLiveQueries(fake)
            val request =
                ReadRecordsRequest(
                    OxygenSaturationRecord::class,
                    TimeRangeFilter.between(window.start, window.now),
                )
            val observed = queries.readPage(request).records.single()
            val writer = observed.metadata.dataOrigin.packageName
            check(writer.isNotBlank())
            check(queries.discoverWriters(OxygenSaturationRecord::class, window) == setOf(writer))
            val permission = HealthPermission.getReadPermission(OxygenSaturationRecord::class)
            val access = ConnectStatus("Available", "fixture", 1, setOf(permission), setOf(permission))
            val plan = M3ReadPlan(global = setOf(writer), target = LiveMetric.SPO2)
            val selected = LiveHealthReader(queries, access, window, plan).load()
            val series = selected.metrics.getValue(LiveMetric.SPO2)
            check(series.on(window.today)?.value == 97.0)
            check(series.originFilter == setOf(writer) && series.candidateWriters == setOf(writer))
            check(selected.metrics.size == 1 && selected.stepHours.isEmpty())
            check(selected.writerPackages == setOf(writer))
            val missing =
                LiveHealthReader(
                    queries,
                    access,
                    window,
                    plan.copy(global = setOf("missing.writer")),
                ).load()
            val missingSeries = missing.metrics.getValue(LiveMetric.SPO2)
            check(missingSeries.status == LiveStatus.NO_RECORDS)
            check(missingSeries.points.isEmpty())
            check(missing.sleeps.isEmpty())
            check(deviceLabel(record) == null)
            check(queries.discoverWriters(StepsRecord::class, window).isEmpty())
        }
}
