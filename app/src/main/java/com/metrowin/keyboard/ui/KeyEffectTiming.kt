package com.metrowin.keyboard.ui

/** All keys sample one clock. Randomness is fixed for the duration of an entrance. */
internal object KeyEffectTiming {
    const val RIPPLE_MS = 300L

    fun tile(seed: Int, index: Int): Int {
        var n = seed + index * 0x9e3779b9.toInt()
        n = (n xor (n ushr 16)) * 0x7feb352d
        n = (n xor (n ushr 15)) * 0x846ca68b.toInt()
        return n xor (n ushr 16)
    }

    fun hinge(tile: Int) = tile and 3

    private fun progress(tile: Int, elapsed: Long, duration: Long): Float {
        val delay = ((tile ushr 2) and 255) / 255f * 0.18f
        return ((elapsed.toFloat() / duration - delay) / (1f - delay)).coerceIn(0f, 1f)
    }

    /** Four hinges, a short stagger and a small variation in opening angle. Never edge-on. */
    fun angle(tile: Int, elapsed: Long, duration: Long): Float {
        if (elapsed >= duration || duration <= 0) return 0f
        val t = progress(tile, elapsed, duration)
        val remaining = 1f - t
        return (50f + ((tile ushr 10) and 15)) * remaining * remaining * (1f + 0.6f * t)
    }

    /** Share the turnstile seed so each key keeps one direction and delay throughout a slide. */
    fun slide(tile: Int, elapsed: Long, duration: Long): Float {
        if (duration <= 0L || elapsed >= duration) return 0f
        val t = progress(tile, elapsed, duration)
        val distance = 0.66f + ((tile ushr 10) and 15) * 0.016f
        val remaining = 1f - t
        return distance * remaining * remaining * (1f + 0.35f * t)
    }

    /** One easing curve for the entire panel, with a little of the top visible on frame one. */
    fun panelSlide(elapsed: Long, duration: Long): Float {
        if (duration <= 0L || elapsed >= duration) return 0f
        val remaining = 1f - elapsed.coerceAtLeast(0L).toFloat() / duration
        return 0.90f * remaining * remaining * remaining
    }

    fun fade(elapsed: Long, duration: Long): Float {
        if (duration <= 0 || elapsed < 0 || elapsed >= duration) return 0f
        val t = 1f - elapsed.toFloat() / duration
        return t * t * (3f - 2f * t)
    }

    fun hue(x: Float, y: Float, now: Long, period: Int): Int {
        val phase = if (period > 0) (now % period) * 360f / period else 0f
        return (x * 300f + y * 60f - phase).toInt().mod(360)
    }
}
