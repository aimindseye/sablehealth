package io.github.aimindseye.sablehealth

import android.content.Context
import android.database.MatrixCursor
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Instant
import java.time.ZoneId

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class M5CloudReaderTest {
    private val now = Instant.parse("2026-12-03T19:00:00Z")
    private val zone = ZoneId.of("America/New_York")
    private val columns =
        arrayOf(
            "schema_version",
            "metric",
            "civil_date",
            "requested_zone",
            "source_policy",
            "unit",
            "retrieved_at",
            "value",
            "freshness",
            "sync_status",
            "last_success_at",
        )

    private fun row(value: Any? = 42L): Array<Any?> =
        arrayOf(
            1,
            "steps",
            "2026-12-03",
            zone.id,
            "GOOGLE_DEFAULT_RECONCILED",
            "count",
            now.toString(),
            value,
            "FRESH",
            "COMPLETE",
            now.toEpochMilli(),
        )

    @Test
    fun nativeCursorContract() {
        MatrixCursor(columns).use { cursor ->
            cursor.addRow(row())
            check(decodeM5CloudCursor(cursor, now, zone).rows.single().count == 42L)
        }
        MatrixCursor(columns).use { cursor ->
            cursor.addRow(row(null))
            check(decodeM5CloudCursor(cursor, now, zone).rows.isEmpty())
        }
        MatrixCursor(columns).use { cursor ->
            cursor.addRow(row("42"))
            check(runCatching { decodeM5CloudCursor(cursor, now, zone) }.isFailure)
        }
        MatrixCursor(arrayOf("value")).use { cursor ->
            check(runCatching { decodeM5CloudCursor(cursor, now, zone) }.isFailure)
        }
    }

    @Test
    fun invalidCursorRowsAreRejected() {
        MatrixCursor(columns).use { cursor ->
            cursor.addRow(row().also { it[0] = "1" })
            check(runCatching { decodeM5CloudCursor(cursor, now, zone) }.isFailure)
        }
        MatrixCursor(columns).use { cursor ->
            cursor.addRow(row().also { it[10] = "0" })
            check(runCatching { decodeM5CloudCursor(cursor, now, zone) }.isFailure)
        }
        MatrixCursor(columns).use { cursor ->
            cursor.addRow(row().also { it[2] = null })
            check(runCatching { decodeM5CloudCursor(cursor, now, zone) }.isFailure)
        }
        MatrixCursor(columns).use { cursor ->
            repeat(8) { cursor.addRow(row()) }
            check(runCatching { decodeM5CloudCursor(cursor, now, zone) }.isFailure)
        }
    }

    @Test
    fun missingProviderFallsBackLocally() =
        runBlocking {
            val context = ApplicationProvider.getApplicationContext<Context>()
            check(readM5CloudSteps(context) == null)
        }
}
