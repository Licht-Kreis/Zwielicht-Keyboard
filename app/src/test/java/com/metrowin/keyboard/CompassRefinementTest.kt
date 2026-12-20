package com.metrowin.keyboard

import com.metrowin.keyboard.theme.*
import com.metrowin.keyboard.ui.*
import kotlin.math.abs
import org.junit.Assert.*
import org.junit.Test

class CompassRefinementTest {
    private fun theme(style: ThemeStyle, dark: Boolean, bar: Int, accent: Int) =
        KeyboardColors(style, dark, bar, bar, 0, 0, 0, if (dark) -1 else 0xff000000.toInt(),
            0, accent, 0, 0, 0, 0f, 0f, style == ThemeStyle.GLASS)

    private fun contrast(a: Int, b: Int): Double {
        val x = ColorMath.luminance(a)
        val y = ColorMath.luminance(b)
        return (maxOf(x,y) + 0.05) / (minOf(x,y) + 0.05)
    }

    @Test fun allStylesAndAccentsUseOpaqueLegibleColours() {
        for (style in ThemeStyle.entries) for (bar in listOf(0x30001020, 0x30777777, 0x30fafafa)) {
            for (accent in Accents.metro) {
                val p = CompassPalette(theme(style, ColorMath.isDark(bar), bar, accent), 0, false)
                for (tone in listOf(p.background, p.accent, p.ink)) assertEquals(255, ColorMath.alpha(tone))
                assertTrue(contrast(p.ink, p.background) >= 4.5)
                assertTrue(contrast(p.accent, p.background) >= 4.5)
            }
        }
    }

    @Test fun customStickColourOverridesTheThemeAndCanReturnToSync() {
        val c = theme(ThemeStyle.CLASSIC, true, 0xff000000.toInt(), 0xff00ffff.toInt())
        assertEquals(0xffffff00.toInt(), CompassPalette(c, 0x80ffff00.toInt(), false).accent)
        assertEquals(c.accent, CompassPalette(c, 0, false).accent)
        assertEquals(c.bar, CompassPalette(c, 0, false).background)
    }

    @Test fun highContrastUsesPureBlackAndWhite() {
        for (dark in listOf(true,false)) for (style in ThemeStyle.entries) {
            val p = CompassPalette(theme(style, dark, 0x30303030, -1), 0xffff0000.toInt(), true)
            assertEquals(if (dark) 0xff000000.toInt() else -1, p.background)
            assertEquals(21.0, contrast(p.background, p.ink), 0.001)
            assertEquals(p.ink, p.accent)
        }
    }

    @Test fun reducedTickLoopCoversEveryVisibleMarkIncludingAtNorth() {
        for (width in listOf(160f, 320f, 360f, 720f, 1400f)) {
            val s = CompassScale(width, 46f)
            assertTrue(s.tickCount < 72)
            for (i in 0..359) {
                val heading = i + 0.75f
                val marks = (0 until s.tickCount).map { (s.firstTick(heading) + it * 5).mod(360) }
                assertEquals(marks.size, marks.distinct().size)
                for (tick in 0 until 360 step 5) {
                    if (abs(s.offset(tick, heading)) < s.cx) assertTrue(tick in marks)
                }
            }
        }
    }

    @Test fun duplicateSelectionDoesNotRebuildTheLabel() {
        val s = CompassSelection()
        s.mode(true)
        s.report(7, 50)
        val saved = s.label
        assertTrue(s.matches(7, 50))
        assertFalse(s.report(7, 50))
        assertSame(saved, s.label)
        s.reset()
        assertFalse(s.matches(7, 50))
    }
}
