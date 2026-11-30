package io.github.aimindseye.sablehealth

import io.github.aimindseye.sablehealth.core.LiveMetric
import io.github.aimindseye.sablehealth.core.M3SourcePolicy

private const val MAX_WRITERS = 64
private const val MAX_PACKAGE = 200

private fun writerId(value: String): Boolean {
    val pattern = Regex("[A-Za-z0-9_]+(\\.[A-Za-z0-9_]+)+")
    return value.length <= MAX_PACKAGE && value.matches(pattern)
}

internal fun healthSourceField(key: String): BackupField? =
    when {
        key == "m3.scope" ->
            BackupField(BackupKind.STRING_SET) { value ->
                value.isEmpty() ||
                    value.lines().let {
                        it.size <= MAX_WRITERS && it.distinct().size == it.size && it.all(::writerId)
                    }
            }
        key.startsWith("m3.mapping.") && writerId(key.removePrefix("m3.mapping.")) ->
            backupString { it in M3SourcePolicy.wearableNames }
        key.startsWith("m3.preferred.") && LiveMetric.entries.any { it.name == key.removePrefix("m3.preferred.") } ->
            backupString(::writerId)
        else -> null
    }
