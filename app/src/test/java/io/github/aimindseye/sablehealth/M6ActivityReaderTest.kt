package io.github.aimindseye.sablehealth

import android.content.Context
import android.database.MatrixCursor
import androidx.test.core.app.ApplicationProvider
import io.github.aimindseye.sablehealth.core.M6ActivityMetric
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Instant

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class M6ActivityReaderTest {
    private val now = Instant.parse("2026-12-04T12:00:00Z")

    private fun row(metric: M6ActivityMetric): Array<Any?> =
        arrayOf(
            2,
            metric.wire,
            "2026-12-04",
            "UTC",
            "GOOGLE_DEFAULT_RECONCILED",
            metric.unit,
            now.toString(),
            1.0,
            "FRESH",
            "COMPLETE",
            now.toEpochMilli(),
        )

    private fun decode(vararg rows: Array<Any?>) =
        MatrixCursor(summaryColumns.toTypedArray()).use { cursor ->
            rows.forEach { cursor.addRow(it) }
            decodeM6Activity(cursor)
        }

    @Test
    fun missingBridgeReturnsNoCloudActivity() =
        runBlocking {
            val context = ApplicationProvider.getApplicationContext<Context>()
            check(readM6Activity(context).isEmpty())
        }

    @Test
    fun allMetricsUseExactVersionedTypedColumns() {
        val result = decode(*M6ActivityMetric.entries.map(::row).toTypedArray())
        check(result.size == M6ActivityMetric.entries.size && result.all { it.value == 1.0 })
        check(decode().isEmpty())
        val integer = row(M6ActivityMetric.EXERCISE_SESSIONS).apply { this[7] = 0L }
        check(decode(integer).single().value == 0.0)
    }

    @Test
    fun rejectsMalformedWrongUnitsAndDuplicateRows() {
        val base = row(M6ActivityMetric.DISTANCE)
        val invalid =
            listOf(
                0 to 1,
                0 to "2",
                1 to "unknown",
                2 to "wrong",
                4 to "other",
                5 to "meters",
                7 to "1.0",
                7 to null,
                7 to -1.0,
                8 to "STALE",
                9 to "RUNNING",
                10 to "123",
            )
        invalid.forEach { (index, value) ->
            check(runCatching { decode(base.copyOf().apply { this[index] = value }) }.isFailure)
        }
        check(runCatching { decode(base, base) }.isFailure)
        check(runCatching { decode(*Array(36) { base }) }.isFailure)
        MatrixCursor(arrayOf("value")).use { cursor ->
            check(runCatching { decodeM6Activity(cursor) }.isFailure)
        }
    }
}
