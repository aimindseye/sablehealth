package io.github.aimindseye.sablehealth

import android.content.Context
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.aggregate.AggregateMetric
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.ActiveCaloriesBurnedRecord
import androidx.health.connect.client.records.BodyTemperatureRecord
import androidx.health.connect.client.records.DistanceRecord
import androidx.health.connect.client.records.ExerciseSessionRecord
import androidx.health.connect.client.records.HeartRateRecord
import androidx.health.connect.client.records.HeartRateVariabilityRmssdRecord
import androidx.health.connect.client.records.OxygenSaturationRecord
import androidx.health.connect.client.records.Record
import androidx.health.connect.client.records.RespiratoryRateRecord
import androidx.health.connect.client.records.RestingHeartRateRecord
import androidx.health.connect.client.records.SkinTemperatureRecord
import androidx.health.connect.client.records.SleepSessionRecord
import androidx.health.connect.client.records.StepsRecord
import androidx.health.connect.client.records.TotalCaloriesBurnedRecord
import androidx.health.connect.client.records.metadata.DataOrigin
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.time.TimeRangeFilter
import io.github.aimindseye.sablehealth.core.LiveHealthPolicy
import io.github.aimindseye.sablehealth.core.LiveHour
import io.github.aimindseye.sablehealth.core.LiveMetric
import io.github.aimindseye.sablehealth.core.LivePoint
import io.github.aimindseye.sablehealth.core.LiveSeries
import io.github.aimindseye.sablehealth.core.LiveSleep
import io.github.aimindseye.sablehealth.core.LiveSnapshot
import io.github.aimindseye.sablehealth.core.LiveStage
import io.github.aimindseye.sablehealth.core.LiveStatus
import io.github.aimindseye.sablehealth.core.LiveWindow
import io.github.aimindseye.sablehealth.core.M3ReadPlan
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withTimeoutOrNull
import java.time.Instant
import java.time.ZoneId
import kotlin.reflect.KClass

private const val PAGE_SIZE = 200
private const val MAX_PAGES = 20
private const val METRIC_TIMEOUT_MS = 20_000L
private const val DISCOVERY_TIMEOUT_MS = 3_000L

/** Dedicated read-only boundary for live projections. No record persistence or logs. */
internal class LiveHealthReader(
    private val queries: LiveQueries,
    private val access: ConnectStatus,
    private val window: LiveWindow,
    private val plan: M3ReadPlan = M3ReadPlan(),
    private val scopedQueries: (LiveMetric) -> LiveQueries = { queries },
) {
    private val observed = mutableMapOf<LiveMetric, MutableSet<String>>()
    private val results = mutableMapOf<LiveMetric, LiveSeries>()

    suspend fun load(): LiveSnapshot {
        observed.clear()
        results.clear()
        activity()
        vitals()
        val sleeps = sleep()
        exerciseSessions()
        val hours = if (plan.target == null) readStepHours(access, window, scopedQueries) else emptyList()
        return LiveSnapshot(window, results.toMap(), sleeps, hours, observed.values.flatten().toSet())
    }

    private suspend fun activity() {
        aggregate(LiveMetric.STEPS, StepsRecord::class, StepsRecord.COUNT_TOTAL) { it.toDouble() }
        aggregate(LiveMetric.DISTANCE, DistanceRecord::class, DistanceRecord.DISTANCE_TOTAL) { it.inKilometers }
        aggregate(
            LiveMetric.ACTIVE_CALORIES,
            ActiveCaloriesBurnedRecord::class,
            ActiveCaloriesBurnedRecord.ACTIVE_CALORIES_TOTAL,
        ) { it.inKilocalories }
        aggregate(LiveMetric.CALORIES, TotalCaloriesBurnedRecord::class, TotalCaloriesBurnedRecord.ENERGY_TOTAL) {
            it.inKilocalories
        }
        aggregate(
            LiveMetric.ACTIVE_MINUTES,
            ExerciseSessionRecord::class,
            ExerciseSessionRecord.EXERCISE_DURATION_TOTAL,
        ) { it.toMinutes().toDouble() }
    }

    private suspend fun vitals() {
        samples(LiveMetric.HEART_RATE, HeartRateRecord::class) { record ->
            record.samples.map { it.time to it.beatsPerMinute.toDouble() }
        }
        samples(LiveMetric.RESTING_HR, RestingHeartRateRecord::class) {
            listOf(it.time to it.beatsPerMinute.toDouble())
        }
        samples(LiveMetric.HRV, HeartRateVariabilityRmssdRecord::class) {
            listOf(it.time to it.heartRateVariabilityMillis)
        }
        samples(LiveMetric.RESPIRATORY_RATE, RespiratoryRateRecord::class) { listOf(it.time to it.rate) }
        samples(LiveMetric.SPO2, OxygenSaturationRecord::class) { listOf(it.time to it.percentage.value) }
        samples(LiveMetric.BODY_TEMPERATURE, BodyTemperatureRecord::class) {
            listOf(it.time to it.temperature.inCelsius)
        }
        samples(LiveMetric.SKIN_TEMPERATURE, SkinTemperatureRecord::class) { record ->
            record.deltas.map { it.time to it.delta.inCelsius }
        }
    }

    private suspend fun series(
        metric: LiveMetric,
        type: KClass<out Record>,
        read: suspend () -> LiveSeries,
    ) {
        if (!plan.includes(metric)) return
        val result =
            access.unavailable(type)?.let { LiveSeries(it) } ?: try {
                withTimeoutOrNull(METRIC_TIMEOUT_MS) { read() } ?: LiveSeries(LiveStatus.ERROR)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: SecurityException) {
                LiveSeries(LiveStatus.DENIED)
            } catch (_: Exception) {
                LiveSeries(LiveStatus.ERROR)
            }
        results[metric] = result.withSourceEvidence(metric, observed[metric].orEmpty(), plan)
    }

    private suspend fun <T : Any> aggregate(
        metric: LiveMetric,
        type: KClass<out Record>,
        key: AggregateMetric<T>,
        convert: (T) -> Double,
    ) {
        series(metric, type) { scopedQueries(metric).daily(key, window, convert) }
        if (plan.target == null && plan.origins(metric).isEmpty() && access.unavailable(type) == null) {
            discoverAggregateWriters(metric, type)
        }
    }

    private suspend fun discoverAggregateWriters(
        metric: LiveMetric,
        type: KClass<out Record>,
    ) {
        val writers =
            try {
                withTimeoutOrNull(DISCOVERY_TIMEOUT_MS) { queries.discoverWriters(type, window) }.orEmpty()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                emptySet()
            }
        observed.getOrPut(metric) { mutableSetOf() }.addAll(writers)
        results[metric]?.let { results[metric] = it.withSourceEvidence(metric, observed[metric].orEmpty(), plan) }
    }

    private suspend fun <T : Record> samples(
        metric: LiveMetric,
        type: KClass<T>,
        values: (T) -> List<Pair<Instant, Double>>,
    ) = series(metric, type) {
        val points = mutableMapOf<java.time.LocalDate, LivePoint>()
        val partial =
            readMetricPages(metric, type) { record ->
                values(record)
                    .filter { (at, value) -> at >= window.start && at < window.now && value.isFinite() }
                    .forEach { (at, value) ->
                        val day = window.day(at)
                        val point =
                            LivePoint(
                                day,
                                value,
                                at,
                                setOf(record.metadata.dataOrigin.packageName),
                                deviceLabel(record),
                            )
                        points[day] = LiveHealthPolicy.latestPerDay(listOfNotNull(points[day], point)).first()
                    }
            }
        val latest = points.values.sortedBy { it.day }
        LiveSeries(LiveHealthPolicy.status(latest.isNotEmpty(), partial), latest)
    }

    private suspend fun exerciseSessions() =
        series(LiveMetric.EXERCISE_SESSIONS, ExerciseSessionRecord::class) {
            val sessions = mutableListOf<LiveSleep>()
            val partial =
                readMetricPages(LiveMetric.EXERCISE_SESSIONS, ExerciseSessionRecord::class) {
                    sessions.add(LiveSleep(it.startTime, it.endTime, it.metadata.dataOrigin.packageName, emptyList()))
                }
            val selected = LiveHealthPolicy.reconcileSleep(sessions, window)
            val points =
                selected
                    .groupBy { window.day(it.end) }
                    .map { (day, records) ->
                        LivePoint(
                            day,
                            records.size.toDouble(),
                            records.maxOf { it.end },
                            records.map { it.writer }.toSet(),
                        )
                    }
            LiveSeries(
                LiveHealthPolicy.status(points.isNotEmpty(), partial),
                points,
                excludedOverlaps = sessions.count { LiveHealthPolicy.validSession(it, window) } - selected.size,
            )
        }

    private suspend fun <T : Record> readMetricPages(
        metric: LiveMetric,
        type: KClass<T>,
        consume: (T) -> Unit,
    ): Boolean =
        readPages(queries, window, type, plan.origins(metric)) { record ->
            observed.getOrPut(metric) { mutableSetOf() }.add(record.metadata.dataOrigin.packageName)
            consume(record)
        }

    private suspend fun sleep(): List<LiveSleep> {
        var selected = emptyList<LiveSleep>()
        series(LiveMetric.SLEEP_DURATION, SleepSessionRecord::class) {
            val sessions = mutableListOf<LiveSleep>()
            val partial =
                readMetricPages(LiveMetric.SLEEP_DURATION, SleepSessionRecord::class) { record ->
                    val stages = record.stages.map { LiveStage(it.startTime, it.endTime, stageName(it.stage)) }
                    sessions.add(
                        LiveSleep(
                            record.startTime,
                            record.endTime,
                            record.metadata.dataOrigin.packageName,
                            stages,
                            deviceLabel(record),
                        ),
                    )
                }
            selected = LiveHealthPolicy.reconcileSleep(sessions, window)
            val points = LiveHealthPolicy.sleepPoints(selected, window)
            LiveSeries(
                LiveHealthPolicy.status(points.isNotEmpty(), partial),
                points,
                excludedOverlaps = sessions.count { LiveHealthPolicy.validSession(it, window) } - selected.size,
            )
        }
        return selected
    }
}

private fun ConnectStatus.unavailable(type: KClass<out Record>): LiveStatus? {
    val permission = HealthPermission.getReadPermission(type)
    return when {
        permission !in supported -> LiveStatus.UNSUPPORTED
        permission !in granted -> LiveStatus.DENIED
        else -> null
    }
}

private fun LiveSeries.withSourceEvidence(
    metric: LiveMetric,
    observed: Set<String>,
    plan: M3ReadPlan,
): LiveSeries =
    copy(
        candidateWriters = observed + points.flatMap { it.writers },
        originFilter = plan.origins(metric),
    )

private suspend fun readStepHours(
    access: ConnectStatus,
    window: LiveWindow,
    scopedQueries: (LiveMetric) -> LiveQueries,
): List<LiveHour> =
    if (access.unavailable(StepsRecord::class) != null) {
        emptyList()
    } else {
        try {
            withTimeoutOrNull(METRIC_TIMEOUT_MS) { scopedQueries(LiveMetric.STEPS).stepHours(window) }.orEmpty()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            emptyList()
        }
    }

internal fun deviceLabel(record: Record): String? =
    record.metadata.device?.let { device ->
        listOfNotNull(device.manufacturer, device.model)
            .filter(String::isNotBlank)
            .distinct()
            .joinToString(" ")
            .ifBlank { null }
    }

private suspend fun <T : Record> readPages(
    queries: LiveQueries,
    window: LiveWindow,
    type: KClass<T>,
    origins: Set<String>,
    consume: (T) -> Unit,
): Boolean {
    var token: String? = null
    repeat(MAX_PAGES) {
        val response =
            queries.readPage(
                ReadRecordsRequest(
                    recordType = type,
                    timeRangeFilter = TimeRangeFilter.between(window.sleepStart, window.now),
                    dataOriginFilter = origins.map(::DataOrigin).toSet(),
                    ascendingOrder = false,
                    pageSize = PAGE_SIZE,
                    pageToken = token,
                ),
            )
        response.records.forEach { record ->
            if (origins.isEmpty() || record.metadata.dataOrigin.packageName in origins) consume(record)
        }
        token = response.pageToken
        if (token.isNullOrEmpty()) return false
    }
    return true
}

internal fun stageName(stage: Int): String =
    when (stage) {
        SleepSessionRecord.STAGE_TYPE_AWAKE -> "Awake"
        SleepSessionRecord.STAGE_TYPE_SLEEPING -> "Asleep (unspecified)"
        SleepSessionRecord.STAGE_TYPE_OUT_OF_BED -> "Out of bed"
        SleepSessionRecord.STAGE_TYPE_LIGHT -> "Light"
        SleepSessionRecord.STAGE_TYPE_DEEP -> "Deep"
        SleepSessionRecord.STAGE_TYPE_REM -> "REM"
        SleepSessionRecord.STAGE_TYPE_AWAKE_IN_BED -> "Awake in bed"
        else -> "Unknown"
    }

internal suspend fun loadLiveHealth(
    context: Context,
    access: ConnectStatus,
    plan: M3ReadPlan = M3ReadPlan(),
    window: LiveWindow = LiveWindow(Instant.now(), ZoneId.systemDefault()),
): LiveSnapshot {
    val client = HealthConnectClient.getOrCreate(context)
    val granted = client.permissionController.getGrantedPermissions().intersect(access.supported)
    val current = access.copy(granted = granted)
    val snapshot =
        LiveHealthReader(PlatformLiveQueries(client), current, window, plan) { metric ->
            PlatformLiveQueries(client, plan.origins(metric))
        }.load()
    check(client.permissionController.getGrantedPermissions().intersect(access.supported) == granted) {
        "Permissions changed during refresh"
    }
    return snapshot
}
