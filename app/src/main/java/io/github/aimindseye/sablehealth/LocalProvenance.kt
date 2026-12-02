package io.github.aimindseye.sablehealth

import android.content.Context
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.HeartRateRecord
import androidx.health.connect.client.records.HeartRateVariabilityRmssdRecord
import androidx.health.connect.client.records.OxygenSaturationRecord
import androidx.health.connect.client.records.Record
import androidx.health.connect.client.records.RestingHeartRateRecord
import androidx.health.connect.client.records.SleepSessionRecord
import androidx.health.connect.client.records.StepsRecord
import androidx.health.connect.client.records.metadata.Metadata
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.time.TimeRangeFilter
import kotlinx.coroutines.CancellationException
import java.time.Instant
import java.time.temporal.ChronoUnit
import kotlin.reflect.KClass

private const val LOCAL_DAYS = 7L
private const val LOCAL_PAGE_SIZE = 100
private const val LOCAL_PAGE_LIMIT = 4

internal fun localProvenanceLabel(metadata: Metadata): String {
    val device = metadata.device
    val writer = Provenance.writer(metadata.dataOrigin.packageName)
    val name = Provenance.device(device?.manufacturer, device?.model)
    val type = provenanceDeviceType(device?.type)
    val method = provenanceRecordingMethod(metadata.recordingMethod)
    return "writer=$writer device=$name type=$type method=$method"
}

internal suspend fun localProvenance(context: Context): String {
    check(HealthConnectClient.getSdkStatus(context) == HealthConnectClient.SDK_AVAILABLE)
    val client = HealthConnectClient.getOrCreate(context)
    val granted = client.permissionController.getGrantedPermissions()
    val queries = PlatformLiveQueries(client)
    return localProvenance(queries, granted, Instant.now())
}

internal suspend fun localProvenance(
    queries: LiveQueries,
    granted: Set<String>,
    now: Instant,
): String {
    val metrics =
        listOf(
            "Sleep" to SleepSessionRecord::class,
            "Steps" to StepsRecord::class,
            "Heart rate" to HeartRateRecord::class,
            "HRV (RMSSD)" to HeartRateVariabilityRmssdRecord::class,
            "SpO2" to OxygenSaturationRecord::class,
            "Resting HR" to RestingHeartRateRecord::class,
        )
    return metrics.joinToStringSuspend { (label, type) ->
        if (HealthPermission.getReadPermission(type) !in granted) {
            "$label: NOT_GRANTED"
        } else {
            try {
                "$label: ${readLocalProvenance(queries, type, now)}"
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                "$label: READ_ERROR"
            }
        }
    }
}

private suspend fun <T> List<T>.joinToStringSuspend(transform: suspend (T) -> String): String {
    val lines = mutableListOf<String>()
    for (item in this) lines.add(transform(item))
    return lines.joinToString("\n\n")
}

private suspend fun <T : Record> readLocalProvenance(
    queries: LiveQueries,
    type: KClass<T>,
    now: Instant,
): String {
    val labels = sortedSetOf<String>()
    val seen = mutableSetOf<String>()
    var cursor: String? = null
    repeat(LOCAL_PAGE_LIMIT) {
        val response =
            queries.readPage(
                ReadRecordsRequest(
                    recordType = type,
                    timeRangeFilter = TimeRangeFilter.between(now.minus(LOCAL_DAYS, ChronoUnit.DAYS), now),
                    ascendingOrder = false,
                    pageSize = LOCAL_PAGE_SIZE,
                    pageToken = cursor,
                ),
            )
        check(response.records.size <= LOCAL_PAGE_SIZE)
        response.records.forEach { labels.add(localProvenanceLabel(it.metadata)) }
        val next = response.pageToken
        if (next.isNullOrEmpty()) return "COMPLETE\n" + labels.joinToString("\n").ifEmpty { "NO_RECORDS" }
        check(seen.add(next))
        cursor = next
    }
    return "PARTIAL\n" + labels.joinToString("\n").ifEmpty { "NO_RECORDS" }
}
