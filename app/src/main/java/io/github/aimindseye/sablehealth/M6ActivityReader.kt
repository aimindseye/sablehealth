package io.github.aimindseye.sablehealth

import android.content.Context
import android.content.pm.PackageManager
import android.database.Cursor
import android.net.Uri
import io.github.aimindseye.sablehealth.core.M6ActivityMetric
import io.github.aimindseye.sablehealth.core.M6ActivityRow
import io.github.aimindseye.sablehealth.core.M6_CLOUD_POLICY
import io.github.aimindseye.sablehealth.core.M6_MAX_ROWS
import io.github.aimindseye.sablehealth.core.m6ValidateActivity
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.LocalDate

private const val ACTIVITY_SCHEMA = 2L

/** Existing signed Bridge authority, fixed versioned path. Old Bridge versions safely return no summaries. */
internal suspend fun readM6Activity(context: Context): List<M6ActivityRow> =
    withContext(Dispatchers.IO) {
        try {
            val pm = context.packageManager
            val provider = pm.resolveContentProvider(SUMMARY_AUTHORITY, 0)
            if (provider?.packageName != BRIDGE_PACKAGE ||
                pm.checkSignatures(context.packageName, BRIDGE_PACKAGE) != PackageManager.SIGNATURE_MATCH
            ) {
                emptyList()
            } else {
                val uri = Uri.parse("content://$SUMMARY_AUTHORITY/v2/activity")
                context.contentResolver
                    .query(uri, null, null, null, null)
                    ?.use(::decodeM6Activity)
                    .orEmpty()
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            emptyList()
        }
    }

internal fun decodeM6Activity(cursor: Cursor): List<M6ActivityRow> {
    require(cursor.columnNames.toList() == summaryColumns && cursor.count in 0..M6_MAX_ROWS)
    val rows = mutableListOf<M6ActivityRow>()
    while (cursor.moveToNext()) {
        require(rows.size < M6_MAX_ROWS)
        rows.add(m6ActivityRow(cursor))
    }
    m6ValidateActivity(rows)
    return rows
}

private fun m6ActivityRow(cursor: Cursor): M6ActivityRow {
    require(
        cursor.getType(COLUMN_SCHEMA) == Cursor.FIELD_TYPE_INTEGER &&
            cursor.getLong(COLUMN_SCHEMA) == ACTIVITY_SCHEMA,
    )
    require(cursor.getType(COLUMN_VALUE) in setOf(Cursor.FIELD_TYPE_INTEGER, Cursor.FIELD_TYPE_FLOAT))
    require(cursor.getType(COLUMN_LAST_SUCCESS) == Cursor.FIELD_TYPE_INTEGER)
    val wire = cursor.m5String(COLUMN_METRIC)
    val metric = M6ActivityMetric.entries.first { it.wire == wire }
    require(cursor.m5String(COLUMN_POLICY) == M6_CLOUD_POLICY && cursor.m5String(COLUMN_UNIT) == metric.unit)
    require(cursor.m5String(COLUMN_FRESHNESS) == "FRESH" && cursor.m5String(COLUMN_STATUS) == "COMPLETE")
    return M6ActivityRow(
        metric,
        LocalDate.parse(cursor.m5String(COLUMN_DATE)),
        cursor.m5String(COLUMN_ZONE),
        cursor.getDouble(COLUMN_VALUE),
        Instant.parse(cursor.m5String(COLUMN_RETRIEVED)),
        cursor.getLong(COLUMN_LAST_SUCCESS),
    )
}
