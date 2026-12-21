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

    /** Four hinges, a short stagger and a small variation in opening angle. Never edge-on. */
    fun angle(tile: Int, elapsed: Long, duration: Long): Float {
        if (elapsed >= duration || duration <= 0) return 0f
        val delay = ((tile ushr 2) and 255) / 255f * 0.18f
        val t = ((elapsed.toFloat() / duration - delay) / (1f - delay)).coerceIn(0f, 1f)
        val remaining = 1f - t
        return (50f + ((tile ushr 10) and 15)) * remaining * remaining * (1f + 0.6f * t)
    }

    /** Fraction of a key height below rest. The top left leads a short wave across the rows. */
    fun slide(x: Float, y: Float, elapsed: Long, duration: Long): Float {
        if (duration <= 0L || elapsed >= duration) return 0f
        val delay = 0.13f * x.coerceIn(0f, 1f) + 0.23f * y.coerceIn(0f, 1f)
        val t = ((elapsed.toFloat() / duration - delay) / (1f - delay)).coerceIn(0f, 1f)
        val remaining = 1f - t
        return 0.86f * remaining * remaining * (1f + 0.35f * t)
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
