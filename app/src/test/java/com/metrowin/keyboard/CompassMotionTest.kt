package com.metrowin.keyboard

import com.metrowin.keyboard.ui.CompassMotion
import org.junit.Assert.*
import org.junit.Test
import kotlin.math.cos
import kotlin.math.sin

class CompassMotionTest {
    private fun CompassMotion.aim(degrees: Double, time: Long) {
        val r = Math.toRadians(degrees)
        pull(sin(r).toFloat(), -cos(r).toFloat(), time)
    }

    @Test fun firstPullIsImmediateEvenWhereCursorLocksToAnAxis() {
        for (degrees in 0 until 360) {
            val c = CompassMotion()
            c.aim(degrees.toDouble(), 0)
            assertEquals(degrees.toFloat(), c.heading, 0.001f)
        }
    }

    @Test fun speedRailTracksPullWithoutChangingBearing() {
        val c = CompassMotion()
        var last = 0f
        for (i in 1..10) {
            c.pull(i / 10f, 0f, i * 1_000_000_000L)
            c.advance(i * 1_000_000_000L + 500_000_000L)
            assertTrue(c.intensity >= last)
            if (i > 1) assertEquals(90f, c.heading, 0.001f)
            assertFalse(c.moving)
            last = c.intensity
        }
        assertEquals(1f, last, 0f)
    }

    @Test fun centreDimsWithoutInventingANorthBearing() {
        val c = CompassMotion()
        c.pull(0.08f, 0.08f, 0)
        assertFalse(c.moving)
        c.aim(225.0, 1)
        c.advance(500_000_000)
        assertEquals(1f, c.intensity, 0.001f)
        c.pull(0.03f, -0.04f, 500_000_000)
        c.advance(1_000_000_000)
        assertEquals(225f, c.heading, 0.001f)
        assertEquals(0f, c.intensity, 0f)
        assertFalse(c.moving)
    }

    @Test fun crossesNorthInBothDirectionsByTheShortArc() {
        for (start in listOf(359.0, 1.0)) {
            val c = CompassMotion()
            c.aim(start, 0)
            c.aim(360 - start, 1)
            c.advance(35_000_000)
            assertTrue(c.heading < 1f || c.heading > 359f)
            c.advance(500_000_000)
            assertEquals((360 - start).toFloat(), c.heading, 0.001f)
        }
    }

    @Test fun fastCirclesKeepTheirDirectionEvenWithDisplayLag() {
        for (sign in listOf(-1, 1)) {
            val c = CompassMotion()
            var travel = 0f
            var old = 0f
            for (i in 0..240) {
                if (i <= 144) c.aim(sign * i * 5.0, i * 5_000_000L)
                else c.advance(i * 5_000_000L)
                val step = ((c.heading - old + 540f) % 360f - 180f) * sign
                assertTrue(step in -0.001f..6f)
                travel += step
                old = c.heading
            }
            assertEquals(720f, travel, 0.01f)
            assertFalse(c.moving)
        }
    }

    @Test fun sixtyNinetyAndOneTwentyHertzAgreeDuringMotion() {
        fun trace(hz: Int): List<Float> {
            val c = CompassMotion()
            val samples = mutableListOf<Float>()
            c.aim(0.0, 0)
            for (i in 1..hz) {
                val time = i * 1_000_000_000L / hz
                c.advance(time)
                if (i % (hz / 30) == 0) {
                    val tick = i * 30 / hz
                    samples.addAll(listOf(c.heading, c.intensity))
                    c.aim(tick * 12.0, time)
                }
            }
            return samples
        }
        val reference = trace(60)
        for (hz in listOf(90, 120)) trace(hz).forEachIndexed { i, v -> assertEquals(reference[i], v, 0.001f) }
    }

    @Test fun retargetingPreservesMomentumThenSettlesAfterReversal() {
        val c = CompassMotion()
        c.aim(0.0, 0)
        c.aim(90.0, 1)
        c.advance(25_000_000)
        val before = c.heading
        c.aim(0.0, 25_000_000)
        c.advance(26_000_000)
        assertTrue(c.heading > before)
        c.advance(1_000_000_000)
        assertFalse(c.moving)
        assertEquals(0f, c.heading, 0f)
    }

    @Test fun noisyDiagonalAndInvalidSamplesDoNotRestartMotion() {
        val c = CompassMotion()
        c.aim(45.0, 0)
        c.finish()
        c.aim(45.1, 1)
        c.pull(Float.NaN, 0f, 2)
        c.advance(500_000_000)
        assertFalse(c.moving)
        assertEquals(45f, c.heading, 0.001f)
    }

    @Test fun rapidReengagementStartsFromAnEmptyState() {
        val c = CompassMotion()
        c.aim(90.0, 0)
        c.advance(30_000_000)
        c.reset()
        assertFalse(c.moving)
        assertEquals(0f, c.heading + c.intensity, 0f)
        c.aim(270.0, 40_000_000)
        assertEquals(270f, c.heading, 0f)
    }
}
