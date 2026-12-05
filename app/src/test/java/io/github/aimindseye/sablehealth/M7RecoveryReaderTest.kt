package io.github.aimindseye.sablehealth

import android.content.Context
import android.database.MatrixCursor
import androidx.test.core.app.ApplicationProvider
import io.github.aimindseye.sablehealth.core.M7RecoveryMetric
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Instant

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class M7RecoveryReaderTest {
    private val now = Instant.parse("2026-01-02T12:00:00Z")

    private fun row(metric: M7RecoveryMetric): Array<Any?> =
        arrayOf(
            3,
            metric.wire,
            "2026-01-02",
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
            decodeM7Recovery(cursor)
        }

    @Test
    fun olderOrMissingBridgeCannotExposeRecoveryRows() =
        runBlocking {
            val context = ApplicationProvider.getApplicationContext<Context>()
            check(readM7Recovery(context).isEmpty())
        }

    @Test
    fun exactContractAndSignedTemperatureDelta() {
        val result = decode(*M7RecoveryMetric.entries.map(::row).toTypedArray())
        check(result.size == 5 && result.all { it.value == 1.0 })
        check(decode().isEmpty())
        val negative = row(M7RecoveryMetric.SKIN_DELTA).apply { this[7] = -0.4 }
        check(decode(negative).single().value == -0.4)
        val integer = row(M7RecoveryMetric.RESTING_HR).apply { this[7] = 62L }
        check(decode(integer).single().value == 62.0)
    }

    @Test
    fun malformedRowsAndWrongSchemaAreRejected() {
        val base = row(M7RecoveryMetric.SPO2)
        val invalid =
            listOf(
                0 to 2,
                0 to "3",
                1 to "steps",
                2 to "wrong",
                4 to "other",
                5 to "fraction",
                7 to "96.0",
                7 to null,
                7 to 101.0,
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
            check(runCatching { decodeM7Recovery(cursor) }.isFailure)
        }
    }
}
