package com.metrowin.keyboard.ui

import com.metrowin.keyboard.theme.ColorMath
import kotlin.math.roundToInt

/** Dimensions in dp. A wide keyboard reveals more of the horizon. */
internal class CompassScale(val width: Float, val height: Float) {
    val compact = height < 30f
    val cx = width / 2f
    val unit = minOf(height / 46f, 1.25f, width / 112f)
    val spacing = maxOf(width / 240f, (width / 120f).coerceIn(2.25f, 4.5f))
    // Include a guard tick on either side of the viewport for fractional headings.
    private val radius = kotlin.math.ceil(cx / (spacing * 5f)).toInt() + 1
    val tickCount = minOf(72, 2 * radius + 1)
    fun firstTick(angle: Float) = (angle.toInt() / 5 - radius) * 5
    val halfWindow = if (compact) 22f else 39f * unit
    val rail = (cx - minOf(width * 0.06f, 24f)).coerceAtLeast(0f)
    fun extent(level: Float) = rail * level.coerceIn(0f, 1f)
    fun offset(tick: Int, heading: Float) = ((tick - heading + 540f) % 360f - 180f) * spacing

    fun edgeFade(distance: Float, margin: Float) =
        ((cx - distance - margin) / minOf(48f, cx * 0.25f).coerceAtLeast(1f)).coerceIn(0f, 1f)

    fun opacity(distance: Float, margin: Float): Float {
        val inner = ((distance - halfWindow - margin) / 9f).coerceIn(0f, 1f)
        return minOf(inner, edgeFade(distance, margin))
    }

    companion object {
        private val points = arrayOf("N", "NE", "E", "SE", "S", "SW", "W", "NW")
        private val labels = Array(360) { it.toString().padStart(3, '0') }
        private val bearings = Array(360) { labels[it] + "°" }
        fun bearing(angle: Float) = bearings[angle.roundToInt().mod(360)]
        fun direction(angle: Float) = points[((angle + 22.5f) / 45f).toInt().mod(8)]
        fun label(tick: Int) = if (tick % 45 == 0) points[tick / 45] else labels[tick]

        fun accent(color: Int, background: Int, ink: Int): Int {
            val bg = ColorMath.luminance(background)
            var tone = color
            repeat(10) {
                val l = ColorMath.luminance(tone)
                if ((maxOf(l, bg) + 0.05) >= 4.5 * (minOf(l, bg) + 0.05)) return tone
                tone = ColorMath.mix(tone, ink, 0.18f)
            }
            return ink
        }
    }
}
