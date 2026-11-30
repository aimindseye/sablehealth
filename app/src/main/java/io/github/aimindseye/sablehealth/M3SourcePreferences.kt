package io.github.aimindseye.sablehealth

import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import io.github.aimindseye.sablehealth.core.LiveMetric
import io.github.aimindseye.sablehealth.core.M3ReadPlan
import io.github.aimindseye.sablehealth.core.M3SourcePolicy

private const val SCOPE_PREFERENCE = "m3.scope"
private const val MAPPING_PREFIX = "m3.mapping."
private const val PREFERRED_PREFIX = "m3.preferred."

/** Only explicit user configuration is persisted; observed writers and measurements remain transient. */
internal class M3SourcePreferences(
    private val preferences: SharedPreferences,
) {
    var selected by mutableStateOf(
        preferences
            .getStringSet(SCOPE_PREFERENCE, emptySet())
            .orEmpty()
            .filter(String::isNotBlank)
            .toSet(),
    )
        private set
    var mappings by mutableStateOf(restoreMappings(preferences.all))
        private set
    var preferred by mutableStateOf(restorePreferred(preferences))
        private set

    fun plan(): M3ReadPlan = M3ReadPlan(selected, preferred)

    fun writers(observed: Set<String>): Set<String> =
        (observed + mappings.keys + selected + preferred.values).filter(String::isNotBlank).toSortedSet()

    fun select(writers: Set<String>): Boolean {
        require(writers.none(String::isBlank))
        if (selected == writers) return false
        selected = writers.toSet()
        preferences.edit().putStringSet(SCOPE_PREFERENCE, selected).apply()
        return true
    }

    fun map(
        writer: String,
        wearable: String?,
    ) {
        require(writer.isNotBlank())
        require(wearable == null || wearable in M3SourcePolicy.wearableNames)
        mappings = if (wearable == null) mappings - writer else mappings + (writer to wearable)
        preferences.edit().putString(MAPPING_PREFIX + writer, wearable).apply()
    }

    fun prefer(
        metric: LiveMetric,
        writer: String?,
    ): Boolean {
        require(writer == null || writer.isNotBlank())
        if (preferred[metric] == writer) return false
        preferred = if (writer == null) preferred - metric else preferred + (metric to writer)
        preferences.edit().putString(PREFERRED_PREFIX + metric.name, writer).apply()
        return true
    }

    fun scopeLabel(): String = if (selected.isEmpty()) "All sources" else M3SourcePolicy.label(selected, mappings)
}

private fun restoreMappings(entries: Map<String, *>): Map<String, String> =
    entries
        .mapNotNull { (key, value) ->
            val writer = key.removePrefix(MAPPING_PREFIX)
            val wearable = value as? String ?: return@mapNotNull null
            if (key.startsWith(MAPPING_PREFIX) && writer.isNotBlank() && wearable in M3SourcePolicy.wearableNames) {
                writer to wearable
            } else {
                null
            }
        }.toMap()

private fun restorePreferred(preferences: SharedPreferences): Map<LiveMetric, String> =
    LiveMetric.entries
        .mapNotNull { metric ->
            preferences
                .getString(PREFERRED_PREFIX + metric.name, null)
                ?.takeIf(String::isNotBlank)
                ?.let { metric to it }
        }.toMap()
