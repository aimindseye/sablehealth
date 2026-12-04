package io.github.aimindseye.sablehealth.core

/** Empty global set means provider-priority mode. A nonempty set overrides metric preferences. */
data class M3ReadPlan(
    val global: Set<String> = emptySet(),
    val preferred: Map<LiveMetric, String> = emptyMap(),
    val target: LiveMetric? = null,
) {
    init {
        require(global.none(String::isBlank) && preferred.values.none(String::isBlank))
    }

    fun origins(metric: LiveMetric): Set<String> = global.ifEmpty { preferred[metric]?.let(::setOf).orEmpty() }

    fun includes(metric: LiveMetric): Boolean = target == null || target == metric
}

/** A writer is an app, never automatic evidence of the physical wearable. */
object M3SourcePolicy {
    val wearableNames = listOf("Fitbit Air", "COLMI R02", "Galaxy Watch Ultra", "Galaxy Watch7")

    private val googleWriters = setOf("com.fitbit.FitbitMobile", "com.google.fitbit")

    fun googleWriterObserved(writers: Collection<String>): Boolean = writers.any { it in googleWriters }

    fun writerName(writer: String): String =
        when (writer) {
            "nodomain.freeyourgadget.gadgetbridge", "com.espruino.gadgetbridge.banglejs" -> "Gadgetbridge"
            "com.fitbit.FitbitMobile", "com.google.fitbit" -> "Google Health"
            "io.github.aimindseye.sablehealthbridge" -> "Sable Health Bridge"
            "com.sec.android.app.shealth" -> "Samsung Health"
            "" -> "Writer unknown"
            else -> writer
        }

    fun label(
        writers: Set<String>,
        mappings: Map<String, String>,
        deviceLabel: String? = null,
    ): String =
        when (writers.size) {
            0 -> "Writer unknown"
            1 -> {
                val writer = writers.single()
                // Record-level metadata takes precedence over app-wide owner mappings.
                deviceLabel?.takeIf { it.isNotBlank() } ?: mappings[writer] ?: writerName(writer)
            }
            else -> "Multiple sources"
        }

    fun accepts(
        expected: Set<String>,
        actual: Set<String>,
    ): Boolean = expected.isEmpty() || (actual.isNotEmpty() && expected.containsAll(actual))

    fun observed(snapshot: LiveSnapshot): Set<String> {
        val metricWriters = snapshot.metrics.values.flatMap { series -> series.points.flatMap { it.writers } }
        val writers = snapshot.writerPackages + metricWriters + snapshot.sleeps.map { it.writer }
        return writers.filter(String::isNotBlank).toSet()
    }
}
