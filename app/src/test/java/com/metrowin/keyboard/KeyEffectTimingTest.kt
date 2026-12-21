package com.metrowin.keyboard

import com.metrowin.keyboard.ui.KeyEffectTiming as Timing
import org.junit.Assert.*
import org.junit.Test

class KeyEffectTimingTest {
    @Test fun hingesAreStableDuringAnEntranceAndVaryAcrossKeys() {
        val keys = (0..40).map { Timing.tile(63, it) }
        assertEquals((0..3).toSet(), keys.map(Timing::hinge).toSet())
        assertEquals(keys, (0..40).map { Timing.tile(63, it) })
        assertNotEquals(keys, (0..40).map { Timing.tile(64, it) })
    }

    @Test fun allKeysStayVisibleAndFinishTogether() {
        repeat(48) {
            val tile = Timing.tile(123, it)
            val angles = (0L..280L).map { ms -> Timing.angle(tile, ms, 280) }
            assertTrue(angles.first() in 50f..65f)
            assertTrue(angles.zipWithNext().all { (a,b) -> a >= b })
            assertEquals(0f, angles.last(), 0f)
            assertEquals(0f, Timing.angle(tile, 0, 0), 0f)
        }
    }

    @Test fun slideMovesUpInOrderWithoutOvershooting() {
        for (duration in listOf(120L, 190L, 280L, 500L)) {
            val offsets = (0L..duration).map { Timing.slide(.5f, .5f, it, duration) }
            assertTrue(offsets.first() in .5f..1f)
            assertTrue(offsets.zipWithNext().all { (a, b) -> a >= b })
            assertEquals(0f, offsets.last(), 0f)
            val middle = duration / 2
            assertTrue(Timing.slide(0f, 0f, middle, duration) < Timing.slide(1f, 0f, middle, duration))
            assertTrue(Timing.slide(.5f, 0f, middle, duration) < Timing.slide(.5f, 1f, middle, duration))
        }
        assertEquals(0f, Timing.slide(0f, 0f, 0, 0), 0f)
    }

    @Test fun afterglowFadesFromReleaseAndWaveRepeats() {
        assertEquals(1f, Timing.fade(0, 420), 0f)
        assertEquals(.5f, Timing.fade(210, 420), 0.001f)
        assertEquals(0f, Timing.fade(420, 420), 0f)
        assertEquals(0f, Timing.fade(1, 0), 0f)
        fun hue(ms: Long, period: Int = 6000) = Timing.hue(.25f, .5f, ms, period)
        assertEquals(hue(100), hue(6100))
        assertNotEquals(hue(0), hue(3000))
        assertEquals(hue(0, 0), hue(100, 0))
        assertTrue(hue(5900) in 0..359)
    }
}
