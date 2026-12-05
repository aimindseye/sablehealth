package io.github.aimindseye.sablehealth

import android.content.Context
import android.content.pm.PackageManager
import android.database.Cursor
import android.net.Uri
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal enum class CloudSummaryRoute(
    val path: String,
) {
    ACTIVITY("v2/activity"),
    RECOVERY("v3/recovery"),
}

/** Existing signed Bridge authority, fixed versioned paths. Old Bridge versions safely return no summaries. */
internal suspend fun <T> readSignedSummary(
    context: Context,
    route: CloudSummaryRoute,
    decode: (Cursor) -> List<T>,
): List<T> =
    withContext(Dispatchers.IO) {
        try {
            val pm = context.packageManager
            val provider = pm.resolveContentProvider(SUMMARY_AUTHORITY, 0)
            if (provider?.packageName != BRIDGE_PACKAGE ||
                pm.checkSignatures(context.packageName, BRIDGE_PACKAGE) != PackageManager.SIGNATURE_MATCH
            ) {
                emptyList()
            } else {
                val uri = Uri.parse("content://$SUMMARY_AUTHORITY/${route.path}")
                context.contentResolver
                    .query(uri, null, null, null, null)
                    ?.use(decode)
                    .orEmpty()
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            emptyList()
        }
    }
