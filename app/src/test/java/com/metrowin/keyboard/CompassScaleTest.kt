package com.metrowin.keyboard

import com.metrowin.keyboard.theme.Accents
import com.metrowin.keyboard.theme.ColorMath
import com.metrowin.keyboard.ui.CompassScale
import org.junit.Assert.*
import org.junit.Test
import kotlin.math.abs

class CompassScaleTest {
    @Test fun northCrossingKeepsTicksAndDegreesContinuous() {
        val scale = CompassScale(360f, 46f)
        assertEquals(3f, scale.offset(0, 359f), 0f)
        assertEquals(-3f, scale.offset(0, 1f), 0f)
        assertEquals("000°", CompassScale.bearing(359.8f))
        assertEquals("009°", CompassScale.bearing(9f))
        assertEquals("N", CompassScale.direction(359.8f))
        assertEquals("NW", CompassScale.direction(312f))
        assertEquals("NE", CompassScale.label(45))
        assertEquals("075", CompassScale.label(75))
    }

    @Test fun railStaysInsideBothEdgesAndFillsSymmetrically() {
        for (w in listOf(160f, 320f, 360f, 720f, 1400f)) {
            val s = CompassScale(w, 46f)
            assertEquals(0f, s.extent(-1f), 0f)
            assertEquals(s.rail / 2f, s.extent(0.5f), 0f)
            assertEquals(s.rail, s.extent(1.5f), 0f)
            assertTrue(s.cx - s.rail > 0f && s.cx + s.rail < w)
        }
    }

    @Test fun compactModeFitsCollapsedBar() {
        assertTrue(CompassScale(320f, 16f).compact)
        assertFalse(CompassScale(320f, 46f).compact)
    }

    @Test fun tapeLeavesTheReadoutAndEdgesClearThroughEveryHeading() {
        for (w in listOf(240f, 360f, 720f, 1400f)) {
            val s = CompassScale(w, 46f)
            for (angle in 0..359) {
                var visible = 0
                for (tick in 0 until 360 step 15) {
                    val distance = abs(s.offset(tick, angle.toFloat()))
                    val opacity = s.opacity(distance, 13f)
                    assertTrue(opacity in 0f..1f)
                    if (opacity > 0f) {
                        assertTrue(distance > s.halfWindow + 13f && distance < s.cx - 13f)
                        visible++
                    }
                }
                assertTrue(visible >= 2)
            }
        }
    }

    @Test fun lightAndDarkAccentsRemainLegible() {
        for (bg in listOf(0xFF111820.toInt(), 0xFFEAF0F8.toInt())) {
            val ink = ColorMath.onColor(bg)
            for (color in Accents.metro + intArrayOf(bg, -1, 0xFF000000.toInt())) {
                val a = ColorMath.luminance(CompassScale.accent(color, bg, ink))
                val b = ColorMath.luminance(bg)
                assertTrue((maxOf(a,b) + 0.05) / (minOf(a,b) + 0.05) >= 4.5)
            }
        }
    }

    @Test fun fullTapePassesThroughTheDiamondAndCompactTapeKeepsTextClear() {
        val full = CompassScale(360f, 46f)
        val compact = CompassScale(360f, 16f)
        assertEquals(1f, full.edgeFade(0f, 12f), 0f)
        assertEquals(0f, full.edgeFade(174f, 12f), 0f)
        assertEquals(0f, compact.opacity(36f, 15f), 0f)
        assertEquals(1f, compact.opacity(65f, 15f), 0f)
    }
}
