package io.github.aimindseye.sablehealth

import io.github.aimindseye.sablehealth.core.LiveMetric
import org.junit.Test
import java.time.Instant
import java.time.ZoneOffset
import java.util.Locale
import kotlin.math.abs

class M71RegionalUnitsTest {
    @Test
    fun distanceAndTemperatureAreConvertedOnlyForPresentation() {
        val us = M71RegionalUnits(Locale.US)
        val metric = M71RegionalUnits(Locale.GERMANY)
        val uk = M71RegionalUnits(Locale.UK)
        check(us.reading(LiveMetric.DISTANCE, 1.609344) == "1 mi")
        check(metric.reading(LiveMetric.DISTANCE, 1.609344) == "1,6 km")
        check(uk.reading(LiveMetric.DISTANCE, 1.609344) == "1 mi")
        check(us.reading(LiveMetric.BODY_TEMPERATURE, 37.0) == "98.6 °F")
        check(uk.reading(LiveMetric.BODY_TEMPERATURE, 37.0) == "37 °C")
        check(metric.reading(LiveMetric.BODY_TEMPERATURE, 37.0) == "37 °C")
        check(us.reading(LiveMetric.SKIN_TEMPERATURE, -1.0) == "-1.8 °F")
        check(metric.reading(LiveMetric.SKIN_TEMPERATURE, -1.0) == "-1 °C")
        check(uk.reading(LiveMetric.SKIN_TEMPERATURE, 1.0) == "1 °C")
        check(us.reading(LiveMetric.STEPS, 100.0) == "100")
        check(us.reading(LiveMetric.HRV, 42.5) == "42.5 ms")
    }

    @Test
    fun overridesAndRegionWithoutLanguageAssumptions() {
        val usMetric = M71RegionalUnits(Locale.forLanguageTag("en-US-u-ms-metric"))
        val frUs = M71RegionalUnits(Locale.forLanguageTag("fr-FR-u-ms-ussystem"))
        val frUk = M71RegionalUnits(Locale.forLanguageTag("fr-FR-u-ms-uksystem"))
        val region = M71RegionalUnits(Locale.forLanguageTag("en-DE-u-rg-uszzzz"))
        check(usMetric.unit(LiveMetric.DISTANCE) == "km")
        check(usMetric.unit(LiveMetric.SKIN_TEMPERATURE) == "°C")
        check(frUs.unit(LiveMetric.DISTANCE) == "mi")
        check(frUs.unit(LiveMetric.BODY_TEMPERATURE) == "°F")
        check(frUk.unit(LiveMetric.DISTANCE) == "mi")
        check(frUk.unit(LiveMetric.BODY_TEMPERATURE) == "°C")
        check(region.unit(LiveMetric.DISTANCE) == "mi")
        check(M71RegionalUnits(Locale.forLanguageTag("en-US-u-mu-celsius")).unit(LiveMetric.BODY_TEMPERATURE) == "°C")
        check(M71RegionalUnits(Locale.forLanguageTag("en-GB-u-mu-fahrenhe")).unit(LiveMetric.SKIN_TEMPERATURE) == "°F")
        check(M71RegionalUnits(Locale.CANADA).unit(LiveMetric.DISTANCE) == "km")
        check(M71RegionalUnits(Locale.ROOT).unit(LiveMetric.BODY_TEMPERATURE) == "°C")
    }

    @Test
    fun signedZeroAndChartValueAndMeanStayConsistent() {
        val units = M71RegionalUnits(Locale.US)
        check(units.number(-0.0) == "0")
        check(units.number(-0.049) == "0")
        check(units.number(0.049) == "0")
        check(units.number(-0.06) == "-0.1")
        check(units.reading(LiveMetric.SKIN_TEMPERATURE, -0.01) == "0 °F")
        val values = listOf(1.609344, 3.218688)
        check(abs(units.value(LiveMetric.DISTANCE, values.average()) - 1.5) < 0.000001)
        check(units.reading(LiveMetric.DISTANCE, values.average()) == "1.5 mi")
        check(units.value(LiveMetric.SKIN_TEMPERATURE, 0.0) == 0.0)
    }

    @Test
    fun sleepRangeUsesLocalDateTimeWithoutRawZoneIdentifier() {
        val start = Instant.parse("2026-12-04T23:00:00Z")
        val end = Instant.parse("2026-12-05T06:00:00Z")
        val us = M71RegionalUnits(Locale.US).sleepRange(start, end, ZoneOffset.UTC)
        val de = M71RegionalUnits(Locale.GERMANY).sleepRange(start, end, ZoneOffset.UTC)
        check(us.contains("12/4/26") && us.contains("12/5/26"))
        check(de.contains("04.12.26") && de.contains("05.12.26"))
        check(!us.contains("T23:00") && !de.contains("T23:00"))
    }
}
