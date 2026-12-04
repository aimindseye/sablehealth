package io.github.aimindseye.sablehealth

import android.content.Context
import android.content.pm.PackageManager
import android.database.Cursor
import android.net.Uri
import io.github.aimindseye.sablehealth.core.M5CloudRow
import io.github.aimindseye.sablehealth.core.M5CloudSteps
import io.github.aimindseye.sablehealth.core.m5QualifiedSteps
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

private const val BRIDGE_PACKAGE = "io.github.aimindseye.sablehealthbridge"
private const val SUMMARY_AUTHORITY = "$BRIDGE_PACKAGE.cloudsummary"
private const val SUMMARY_URI = "content://$SUMMARY_AUTHORITY/v1/steps"
private const val MAX_ROWS = 7
private val summaryColumns =
    listOf(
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

/** Read only the fixed, signature-protected provider. No network, raw data, logs or disk cache. */
internal suspend fun readM5CloudSteps(context: Context): M5CloudSteps? =
    withContext(Dispatchers.IO) {
        try {
            val pm = context.packageManager
            val provider = pm.resolveContentProvider(SUMMARY_AUTHORITY, 0)
            if (provider?.packageName != BRIDGE_PACKAGE ||
                pm.checkSignatures(context.packageName, BRIDGE_PACKAGE) != PackageManager.SIGNATURE_MATCH
            ) {
                null
            } else {
                context.contentResolver.query(Uri.parse(SUMMARY_URI), null, null, null, null)?.use { cursor ->
                    decodeM5CloudCursor(cursor, Instant.now(), ZoneId.systemDefault())
                }
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            null
        }
    }

internal fun decodeM5CloudCursor(
    cursor: Cursor,
    now: Instant,
    zone: ZoneId,
): M5CloudSteps {
    require(cursor.columnNames.toList() == summaryColumns && cursor.count in 0..MAX_ROWS)
    val rows = mutableListOf<M5CloudRow>()
    while (cursor.moveToNext()) {
        check(rows.size < MAX_ROWS)
        rows.add(m5CloudRow(cursor))
    }
    return m5QualifiedSteps(rows, now, zone)
}

private fun m5CloudRow(cursor: Cursor): M5CloudRow {
    require(cursor.getType(0) == Cursor.FIELD_TYPE_INTEGER && cursor.getLong(0) == 1L)
    require(cursor.getType(7) in setOf(Cursor.FIELD_TYPE_NULL, Cursor.FIELD_TYPE_INTEGER))
    require(cursor.getType(10) == Cursor.FIELD_TYPE_INTEGER)
    return M5CloudRow(
        schema = 1,
        metric = cursor.m5String(1),
        day = LocalDate.parse(cursor.m5String(2)),
        zone = cursor.m5String(3),
        policy = cursor.m5String(4),
        unit = cursor.m5String(5),
        retrieved = Instant.parse(cursor.m5String(6)),
        count = if (cursor.isNull(7)) null else cursor.getLong(7),
        freshness = cursor.m5String(8),
        status = cursor.m5String(9),
        lastSuccess = cursor.getLong(10),
    )
}

private fun Cursor.m5String(index: Int): String {
    require(getType(index) == Cursor.FIELD_TYPE_STRING)
    return getString(index)
}
