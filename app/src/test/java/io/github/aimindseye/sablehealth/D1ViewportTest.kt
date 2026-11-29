package io.github.aimindseye.sablehealth

import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class D1ViewportTest {
    @Test
    fun measuredBodyDistributesSpaceAndKeepsNaturalMinimums() {
        val compact = d1DashboardHeights(0.dp)
        assertEquals(140.dp, compact.hero)
        assertEquals(94.dp, compact.wide)
        assertEquals(68.dp, compact.compact)
        val small = d1DashboardHeights(400.dp)
        val large = d1DashboardHeights(450.dp)
        assertTrue(large.hero > small.hero && large.wide > small.wide && large.compact > small.compact)
        assertEquals(398f, (large.hero + large.wide + large.compact).value, .01f)
        assertEquals(112.dp, d1OverviewHeight(400.dp, false))
        assertTrue(d1OverviewHeight(400.dp, true) < d1OverviewHeight(400.dp, false))
        assertEquals(0.dp, d1OverviewHeight(0.dp, true))
        assertEquals(44.dp, d1OverviewPlotHeight(112.dp))
        assertEquals(0.dp, d1OverviewPlotHeight(0.dp))
        assertEquals(200.dp, d1SleepPlotHeight(415.dp, true))
        assertEquals(255.dp, d1SleepPlotHeight(415.dp, false))
        assertEquals(172.dp, d1SleepPlotHeight(415.dp, true, 48.dp))
        assertEquals(148.dp, d1SleepPlotHeight(0.dp, false))
    }

    @Test
    fun sleepReserveAllowsExtraRecordedRowsAndExplanations() {
        assertEquals(0.dp, sleepSummaryReserve(4, false, false, false))
        assertEquals(64.dp, sleepSummaryReserve(5, true, true, true))
        assertEquals(16.dp, sleepSummaryReserve(2, true, false, false))
    }

    @Test
    fun acceptsMeasuredTitanWindowAndRejectsLegacyOrConstrainedWindows() {
        assertTrue(expandedSquare(574.4f, 576f, 1f))
        assertTrue(expandedSquare(574.4f, 536f, 1.3f))
        assertFalse(expandedSquare(411f, 411f, 1f))
        assertFalse(expandedSquare(574f, 490f, 1f))
        assertFalse(expandedSquare(600f, 700f, 1f))
        assertFalse(expandedSquare(700f, 600f, 1f))
        assertFalse(expandedSquare(574f, 576f, 1.5f))
    }
}
