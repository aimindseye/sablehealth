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

internal const val BRIDGE_PACKAGE = "io.github.aimindseye.sablehealthbridge"
internal const val SUMMARY_AUTHORITY = "$BRIDGE_PACKAGE.cloudsummary"
private const val SUMMARY_URI = "content://$SUMMARY_AUTHORITY/v1/steps"
private const val MAX_ROWS = 7
internal const val COLUMN_SCHEMA = 0
internal const val COLUMN_METRIC = 1
internal const val COLUMN_DATE = 2
internal const val COLUMN_ZONE = 3
internal const val COLUMN_POLICY = 4
internal const val COLUMN_UNIT = 5
internal const val COLUMN_RETRIEVED = 6
internal const val COLUMN_VALUE = 7
internal const val COLUMN_FRESHNESS = 8
internal const val COLUMN_STATUS = 9
internal const val COLUMN_LAST_SUCCESS = 10
internal val summaryColumns =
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
    require(cursor.getType(COLUMN_SCHEMA) == Cursor.FIELD_TYPE_INTEGER && cursor.getLong(COLUMN_SCHEMA) == 1L)
    require(cursor.getType(COLUMN_VALUE) in setOf(Cursor.FIELD_TYPE_NULL, Cursor.FIELD_TYPE_INTEGER))
    require(cursor.getType(COLUMN_LAST_SUCCESS) == Cursor.FIELD_TYPE_INTEGER)
    return M5CloudRow(
        schema = 1,
        metric = cursor.m5String(COLUMN_METRIC),
        day = LocalDate.parse(cursor.m5String(COLUMN_DATE)),
        zone = cursor.m5String(COLUMN_ZONE),
        policy = cursor.m5String(COLUMN_POLICY),
        unit = cursor.m5String(COLUMN_UNIT),
        retrieved = Instant.parse(cursor.m5String(COLUMN_RETRIEVED)),
        count = if (cursor.isNull(COLUMN_VALUE)) null else cursor.getLong(COLUMN_VALUE),
        freshness = cursor.m5String(COLUMN_FRESHNESS),
        status = cursor.m5String(COLUMN_STATUS),
        lastSuccess = cursor.getLong(COLUMN_LAST_SUCCESS),
    )
}

internal fun Cursor.m5String(index: Int): String {
    require(getType(index) == Cursor.FIELD_TYPE_STRING)
    return getString(index)
}
