package io.github.aimindseye.sablehealth

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class D1ViewportTest {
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
