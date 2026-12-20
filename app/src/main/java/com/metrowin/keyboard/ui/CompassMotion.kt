package com.metrowin.keyboard.ui

import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.exp

/** One clock for the heading tape and speed rail. North is up. */
internal class CompassMotion {
    // Exact critically damped solution over dt. Retargeting keeps the current velocity.
    private class Spring(val rate: Double, val tolerance: Double) {
        var target = 0.0
        var value = 0.0
        var velocity = 0.0
        val moving get() = value != target || velocity != 0.0

        fun snap(to: Double = target) {
            target = to
            value = to
            velocity = 0.0
        }

        fun advance(dt: Double) {
            if (!moving) return
            val offset = value - target
            val drift = (velocity + rate * offset) * dt
            val decay = exp(-rate * dt)
            value = target + (offset + drift) * decay
            velocity = (velocity - rate * drift) * decay
            if (abs(value - target) < tolerance && abs(velocity) < rate * tolerance) snap()
        }
    }

    private val angle = Spring(46.0, 0.025)
    private var feedback = 0f
    val pulse get() = feedback
    fun confirm(nowNanos: Long) {
        advance(nowNanos)
        feedback = 1f
    }
    private val light = Spring(32.0, 0.001)
    private var lastTime = Long.MIN_VALUE
    private var acquired = false
    val heading get() = ((angle.value % 360.0 + 360.0) % 360.0).toFloat() % 360f
    val intensity get() = light.value.toFloat().coerceIn(0f, 1f)

    val moving get() = angle.moving || light.moving || feedback > 0f

    fun reset() {
        angle.snap(0.0)
        light.snap(0.0)
        feedback = 0f
        acquired = false
        lastTime = Long.MIN_VALUE
    }

    fun finish() {
        angle.snap()
        light.snap()
        feedback = 0f
    }

    fun advance(nowNanos: Long) {
        val before = lastTime
        if (nowNanos <= before) return
        lastTime = nowNanos
        if (before == Long.MIN_VALUE || !moving) return
        val dt = (nowNanos - before) * 1e-9
        angle.advance(dt)
        light.advance(dt)
        feedback = (feedback - dt.toFloat() / 0.14f).coerceAtLeast(0f)
    }

    fun pull(nx: Float, ny: Float, nowNanos: Long) {
        if (!nx.isFinite() || !ny.isFinite()) return
        advance(nowNanos)
        val level = StickMath.level(StickMath.length(nx, ny))
        light.target = level.toDouble()
        if (level == 0f) return // Hold the last meaningful bearing while centred.
        val bearing = Math.toDegrees(atan2(nx.toDouble(), -ny.toDouble()))
        if (!acquired) {
            angle.snap(bearing)
            acquired = true
            return
        }
        // Unwrap against consecutive input samples, even when the display trails a fast circle.
        var delta = (bearing - angle.target) % 360.0
        if (delta > 180.0) delta -= 360.0
        if (delta < -180.0) delta += 360.0
        // Small angular hysteresis suppresses noise, especially near the centre.
        if (abs(delta) >= 0.15 + 0.85 * (1.0 - level)) angle.target += delta
    }
}
