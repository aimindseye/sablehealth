package io.github.aimindseye.sablehealth

import androidx.health.connect.client.aggregate.AggregateMetric
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.Record
import androidx.health.connect.client.records.StepsRecord
import androidx.health.connect.client.records.metadata.Device
import androidx.health.connect.client.records.metadata.Metadata
import androidx.health.connect.client.request.ReadRecordsRequest
import io.github.aimindseye.sablehealth.core.LiveHour
import io.github.aimindseye.sablehealth.core.LiveSeries
import io.github.aimindseye.sablehealth.core.LiveWindow
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Instant
import java.time.ZoneOffset

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class LocalProvenanceCoverageTest {
    private val now = Instant.parse("2026-11-30T12:00:00Z")
    private val steps = HealthPermission.getReadPermission(StepsRecord::class)

    @Test
    fun deniedAndCompleteAndPartial() =
        runBlocking {
            val queries = Fixture()
            val denied = localProvenance(queries, emptySet(), now)
            check(denied.contains("Sleep: NOT_GRANTED") && queries.calls == 0)
            val empty = localProvenance(queries, setOf(steps), now)
            check(empty.contains("Steps: COMPLETE\nNO_RECORDS"))
            queries.records = listOf(record(Metadata.manualEntry()))
            queries.calls = 0
            val complete = localProvenance(queries, setOf(steps), now)
            check(complete.contains("device=MISSING") && queries.calls == 1)
            queries.calls = 0
            queries.paged = true
            val partial = localProvenance(queries, setOf(steps), now)
            check(partial.contains("Steps: PARTIAL") && queries.calls == 4)
            check(!partial.contains("cursor"))
            queries.records = emptyList()
            queries.calls = 0
            check(localProvenance(queries, setOf(steps), now).contains("Steps: PARTIAL\nNO_RECORDS"))
        }

    @Test
    fun rejectsRepeatedCursorOversizedPageAndPropagatesCancellation() =
        runBlocking {
            val queries = Fixture()
            queries.paged = true
            queries.repeated = true
            check(localProvenance(queries, setOf(steps), now).contains("Steps: READ_ERROR"))
            queries.repeated = false
            queries.records = List(101) { record(Metadata.manualEntry()) }
            check(localProvenance(queries, setOf(steps), now).contains("Steps: READ_ERROR"))
            queries.failure = SecurityException()
            check(localProvenance(queries, setOf(steps), now).contains("Steps: READ_ERROR"))
            val cancelled = CancellationException()
            queries.failure = cancelled
            check(runCatching { localProvenance(queries, setOf(steps), now) }.exceptionOrNull() === cancelled)
        }

    @Test
    fun metadataDoesNotExposeUnrecognizedDeviceNames() {
        val device = Device(manufacturer = "Samsung", model = "Galaxy Watch Ultra", type = Device.TYPE_WATCH)
        val label = localProvenanceLabel(Metadata.autoRecorded(device))
        check(label.contains("Galaxy Watch Ultra"))
        val unknown = Device(manufacturer = "fixture-private", model = "fixture-private", type = Device.TYPE_UNKNOWN)
        val sanitized = localProvenanceLabel(Metadata.autoRecorded(unknown))
        check(sanitized.contains("device=UNKNOWN") && !sanitized.contains("fixture-private"))
    }

    private fun record(metadata: Metadata) =
        StepsRecord(
            startTime = now.minusSeconds(120),
            startZoneOffset = ZoneOffset.UTC,
            endTime = now.minusSeconds(60),
            endZoneOffset = ZoneOffset.UTC,
            count = 12,
            metadata = metadata,
        )

    private class Fixture : LiveQueries {
        var calls = 0
        var records = emptyList<StepsRecord>()
        var paged = false
        var repeated = false
        var failure: Exception? = null

        override suspend fun <T : Record> readPage(request: ReadRecordsRequest<T>): LiveRecordPage<T> {
            calls++
            failure?.let { throw it }
            check(request.recordType == StepsRecord::class)
            @Suppress("UNCHECKED_CAST") // Exact record type verified above; fixture only.
            val data = records as List<T>
            val token = if (paged) "cursor-${if (repeated) 1 else calls}" else null
            return LiveRecordPage(data, token)
        }

        override suspend fun <T : Any> daily(
            key: AggregateMetric<T>,
            window: LiveWindow,
            convert: (T) -> Double,
        ): LiveSeries = error("Unexpected aggregate")

        override suspend fun stepHours(window: LiveWindow): List<LiveHour> = error("Unexpected aggregate")
    }
}
