package com.metrowin.keyboard.ui

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import com.metrowin.keyboard.theme.ColorMath
import com.metrowin.keyboard.theme.KeyboardColors
import kotlin.math.abs
import kotlin.math.roundToInt

/** Fixed bearing window with a moving scale and a symmetric pull-strength rail. */
internal class CompassHud {
    private val pen = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER }
    private val digits = Typeface.create("sans-serif-monospace", Typeface.BOLD)
    private val bold = Typeface.DEFAULT_BOLD
    private var scale = CompassScale(0f, 0f)
    private var theme: KeyboardColors? = null
    private var custom = 0
    private var contrast = false
    private var background = 0
    private var ink = 0
    private var accent = 0

    fun draw(canvas: Canvas, colors: KeyboardColors, w: Float, h: Float, angle: Float, power: Float, selection: String, pulse: Float, customColor: Int = 0, highContrast: Boolean = false, fontScale: Float = 1f) {
        if (w <= 0f || h <= 0f) return
        if (scale.width != w || scale.height != h) scale = CompassScale(w, h)
        if (theme !== colors || customColor != custom || highContrast != contrast) {
            theme = colors
            custom = customColor
            contrast = highContrast
            val palette = CompassPalette(colors, custom, contrast)
            background = palette.background
            ink = palette.ink
            accent = palette.accent
        }
        canvas.drawColor(background)
        val s = scale
        val cx = s.cx
        val u = s.unit
        val selecting = selection.isNotEmpty()
        val railY = if (s.compact) h - 1.5f else h * 0.85f
        val base = if (s.compact) railY - 2f else h * 0.68f
        val zoom = fontScale.coerceIn(1f, 1.15f)
        val size = minOf(10.5f * u * zoom, s.spacing * 3.6f)
        val compactGap = if (selecting) 37f else 22f
        // The scale passes continuously beneath a stationary diamond, including at north.
        val first = s.firstTick(angle)
        for (i in 0 until s.tickCount) {
            val tick = (first + i * 5).mod(360)
            val offset = s.offset(tick, angle)
            val distance = abs(offset)
            val fade = if (s.compact) s.opacity(distance, compactGap - 22f) else s.edgeFade(distance, 0f)
            if (fade <= 0f) continue
            val x = cx + offset
            val point = tick % 45 == 0
            val major = tick % 15 == 0
            val length = if (point) 13f else if (major) 9f else 5f
            pen.color = ColorMath.withAlpha(if (point) accent else ink,
                (fade * (if (point || contrast) 255 else if (major) 175 else 96)).roundToInt())
            pen.strokeWidth = if (point) 1.8f else if (contrast) 1.4f else 1f
            val foot = if (s.compact) base else base - 13f * u
            canvas.drawLine(x, foot - length * u, x, foot, pen)
            if (!major || s.compact) continue
            val textFade = s.edgeFade(distance, size * 1.1f)
            if (textFade <= 0f) continue
            pen.typeface = if (point || contrast) bold else Typeface.DEFAULT
            pen.textSize = if (point) size * 1.15f else size
            pen.color = ColorMath.withAlpha(if (point) accent else ink,
                (textFade * (if (point || contrast) 255 else 216)).roundToInt())
            canvas.drawText(CompassScale.label(tick), x, base - 2f * u, pen)
        }

        // Both halves show pull strength. A confirmed editor move briefly brightens the marker.
        val gap = if (s.compact) 0f else minOf(s.rail, (if (selecting) 55f else 23f) * u)
        val extent = gap + (s.rail - gap) * power.coerceIn(0f, 1f)
        for (side in -1..1 step 2) {
            val start = cx + side * gap
            pen.strokeWidth = if (s.compact) 1f else 1.5f * u
            pen.color = ColorMath.withAlpha(ink, if (contrast) 110 else 48)
            canvas.drawLine(start, railY, cx + side * s.rail, railY, pen)
            if (extent > gap) {
                val finish = cx + side * extent
                pen.strokeWidth = if (s.compact) 2f else 7f * u
                pen.color = ColorMath.withAlpha(accent, (power * 46 + pulse * 38).roundToInt())
                canvas.drawLine(start, railY, finish, railY, pen)
                pen.strokeWidth = if (s.compact) 1.5f else (if (selecting) 3.5f else 2.5f) * u
                pen.color = accent
                canvas.drawLine(start, railY, finish, railY, pen)
                if (selecting && !s.compact) {
                    pen.strokeWidth = 2f * u
                    canvas.drawLine(finish, railY - 3.5f*u, finish, railY + 3.5f*u, pen)
                }
            }
        }

        if (!s.compact) {
            pen.color = accent
            pen.strokeWidth = (if (selecting) 2.1f else 1.25f) * u
            canvas.drawLine(cx, 5f*u, cx, base - 13f*u, pen)
            val r = (3.5f + pulse * 1.3f) * u
            val cy = 5f * u
            // A thick diagonal stroke forms a diamond with square corners.
            pen.strokeWidth = r * 1.4142f
            canvas.drawLine(cx - r/2, cy - r/2, cx + r/2, cy + r/2, pen)
            if (selecting) {
                pen.color = background
                pen.strokeWidth = r * 0.6f
                canvas.drawLine(cx - r/5, cy - r/5, cx + r/5, cy + r/5, pen)
            }
        }
        pen.typeface = digits
        pen.textSize = if (s.compact) minOf(11f * zoom, h * 0.68f, w / 6f) else 13f * u * zoom
        pen.color = ink
        val baseline = if (s.compact) h * 0.71f else railY + 4.4f*u
        if (s.compact && selecting) {
            pen.color = accent
            canvas.drawText(selection, cx, baseline, pen)
        } else {
            canvas.drawText(CompassScale.bearing(angle), if (selecting) cx - 30f*u else cx, baseline, pen)
            if (selecting) {
                pen.typeface = bold
                pen.textSize = 10.5f * u * minOf(zoom, 1.08f)
                pen.color = accent
                canvas.drawText(selection, cx + 19f*u, baseline - u, pen)
            }
        }
    }
}
