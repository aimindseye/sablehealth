package io.github.aimindseye.sablehealth

import io.github.aimindseye.sablehealth.core.LiveMetric
import java.text.NumberFormat
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

private const val KM_PER_MILE = 1.609344
private const val FAHRENHEIT_SCALE = 1.8
private const val FAHRENHEIT_OFFSET = 32.0
private const val NEGATIVE_ZERO = -0.0

/** Display-only policy. The canonical Health Connect and Bridge values never change. */
internal class M71RegionalUnits(
    private val locale: Locale = Locale.getDefault(Locale.Category.FORMAT),
) {
    private val region = locale.getUnicodeLocaleType("rg")?.take(2)?.uppercase(Locale.ROOT) ?: locale.country
    private val system = locale.getUnicodeLocaleType("ms")
    private val miles =
        when (system) {
            "ussystem", "uksystem" -> true
            "metric" -> false
            else -> region == "US" || region == "GB"
        }
    private val fahrenheit =
        when (locale.getUnicodeLocaleType("mu")) {
            "fahrenhe" -> true
            "celsius" -> false
            else -> system == "ussystem" || (system != "metric" && system != "uksystem" && region == "US")
        }

    fun value(
        metric: LiveMetric,
        canonical: Double,
    ): Double =
        when (metric) {
            LiveMetric.DISTANCE -> if (miles) canonical / KM_PER_MILE else canonical
            LiveMetric.BODY_TEMPERATURE ->
                if (fahrenheit) canonical * FAHRENHEIT_SCALE + FAHRENHEIT_OFFSET else canonical
            LiveMetric.SKIN_TEMPERATURE -> if (fahrenheit) canonical * FAHRENHEIT_SCALE else canonical
            else -> canonical
        }

    fun unit(metric: LiveMetric): String =
        when (metric) {
            LiveMetric.DISTANCE -> if (miles) "mi" else "km"
            LiveMetric.BODY_TEMPERATURE, LiveMetric.SKIN_TEMPERATURE -> if (fahrenheit) "°F" else "°C"
            else -> metric.unit
        }

    fun number(value: Double): String {
        val formatter = NumberFormat.getNumberInstance(locale)
        formatter.maximumFractionDigits = 1
        val formatted = formatter.format(value)
        return if (formatted == formatter.format(NEGATIVE_ZERO)) formatter.format(0.0) else formatted
    }

    fun reading(
        metric: LiveMetric,
        canonical: Double,
    ): String = "${number(value(metric, canonical))} ${unit(metric)}".trim()

    fun sleepRange(
        start: Instant,
        end: Instant,
        zone: ZoneId,
    ): String {
        val formatter = DateTimeFormatter.ofLocalizedDateTime(FormatStyle.SHORT).withLocale(locale).withZone(zone)
        return "${formatter.format(start)} – ${formatter.format(end)}"
    }
}
