package io.github.aimindseye.sablehealth

import android.content.Context
import android.database.Cursor
import io.github.aimindseye.sablehealth.core.M7RecoveryMetric
import io.github.aimindseye.sablehealth.core.M7RecoveryRow
import io.github.aimindseye.sablehealth.core.M7_RECOVERY_MAX_ROWS
import io.github.aimindseye.sablehealth.core.M7_RECOVERY_POLICY
import io.github.aimindseye.sablehealth.core.m7ValidateRecovery
import java.time.Instant
import java.time.LocalDate

private const val RECOVERY_SCHEMA = 3L

internal suspend fun readM7Recovery(context: Context): List<M7RecoveryRow> =
    readSignedSummary(context, CloudSummaryRoute.RECOVERY, ::decodeM7Recovery)

internal fun decodeM7Recovery(cursor: Cursor): List<M7RecoveryRow> {
    require(cursor.columnNames.toList() == summaryColumns && cursor.count in 0..M7_RECOVERY_MAX_ROWS)
    val rows = mutableListOf<M7RecoveryRow>()
    while (cursor.moveToNext()) {
        require(rows.size < M7_RECOVERY_MAX_ROWS)
        rows.add(m7RecoveryRow(cursor))
    }
    m7ValidateRecovery(rows)
    return rows
}

private fun m7RecoveryRow(cursor: Cursor): M7RecoveryRow {
    require(
        cursor.getType(COLUMN_SCHEMA) == Cursor.FIELD_TYPE_INTEGER &&
            cursor.getLong(COLUMN_SCHEMA) == RECOVERY_SCHEMA,
    )
    require(cursor.getType(COLUMN_VALUE) in setOf(Cursor.FIELD_TYPE_INTEGER, Cursor.FIELD_TYPE_FLOAT))
    require(cursor.getType(COLUMN_LAST_SUCCESS) == Cursor.FIELD_TYPE_INTEGER)
    val wire = cursor.m5String(COLUMN_METRIC)
    val metric = M7RecoveryMetric.entries.first { it.wire == wire }
    require(cursor.m5String(COLUMN_POLICY) == M7_RECOVERY_POLICY && cursor.m5String(COLUMN_UNIT) == metric.unit)
    require(cursor.m5String(COLUMN_FRESHNESS) == "FRESH" && cursor.m5String(COLUMN_STATUS) == "COMPLETE")
    return M7RecoveryRow(
        metric,
        LocalDate.parse(cursor.m5String(COLUMN_DATE)),
        cursor.m5String(COLUMN_ZONE),
        cursor.getDouble(COLUMN_VALUE),
        Instant.parse(cursor.m5String(COLUMN_RETRIEVED)),
        cursor.getLong(COLUMN_LAST_SUCCESS),
    )
}
