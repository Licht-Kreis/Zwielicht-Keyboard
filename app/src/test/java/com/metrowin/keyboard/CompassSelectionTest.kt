package com.metrowin.keyboard

import com.metrowin.keyboard.ui.CompassSelection
import com.metrowin.keyboard.ui.CompassMotion
import org.junit.Assert.*
import org.junit.Test

class CompassSelectionTest {
    @Test fun onlyEditorChangesConfirmMovement() {
        val s = CompassSelection()
        assertFalse(s.report(12, 12))
        assertFalse(s.report(12, 12))
        assertTrue(s.report(10, 10))
        assertEquals("", s.label)
        s.mode(true)
        assertEquals("SEL 0", s.label)
        assertFalse(s.report(10, 10))
    }

    @Test fun reverseAndContractAcrossTheAnchor() {
        val s = CompassSelection()
        s.mode(true)
        for (end in listOf(21, 13, 12, 8, 0)) {
            s.report(12, end)
            assertEquals("SEL " + kotlin.math.abs(12 - end), s.label)
        }
        s.mode(false)
        assertEquals("", s.label)
        s.mode(true)
        assertEquals("SEL 12", s.label)
    }

    @Test fun missingOffsetsNeverImplyAZeroLengthSelection() {
        val s = CompassSelection()
        s.mode(true)
        assertEquals("SEL", s.label)
        s.report(1, 7)
        assertFalse(s.report(-1, 7))
        assertNull(s.length)
        assertEquals("SEL", s.label)
        assertFalse(s.report(4, 4))
        assertEquals("SEL 0", s.label)
    }

    @Test fun largeRangesFitAndResetDoesNotLeakCounts() {
        val s = CompassSelection()
        s.mode(true)
        s.report(Int.MAX_VALUE, 0)
        assertEquals("SEL 9999+", s.label)
        assertEquals(Int.MAX_VALUE, s.length!!)
        s.reset()
        assertEquals("", s.label)
        assertFalse(s.selecting)
        assertNull(s.length)
    }

    @Test fun confirmedMovementPulseDecaysAndStopsAtAllRefreshRates() {
        for (hz in listOf(60, 90, 120)) {
            val m = CompassMotion()
            m.confirm(0L)
            assertEquals(1f, m.pulse, 0f)
            for (frame in 1..hz / 10) m.advance(frame * 1_000_000_000L / hz)
            assertEquals(2f / 7f, m.pulse, 0.001f)
            m.advance(200_000_000L)
            assertFalse(m.moving)
            m.confirm(210_000_000L)
            m.reset()
            assertEquals(0f, m.pulse, 0f)
        }
    }
}
