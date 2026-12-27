package com.metrowin.keyboard.ui

import android.animation.ValueAnimator
import android.graphics.*
import android.graphics.drawable.Drawable
import android.os.SystemClock
import android.view.View
import android.view.animation.PathInterpolator
import com.metrowin.keyboard.theme.BackdropMode
import com.metrowin.keyboard.theme.KeyboardColors
import kotlin.math.abs

/** The two ambient scenes at licht-kreis.github.io/archive/, in native Canvas coordinates.
 * No browser, network, sensors or perpetual animator. A frame requests its successor only
 * while the surface is drawn. A hidden panel or detached preview cannot keep a timer alive.
 */
internal class ArchiveBackdrop(
    val palette: KeyboardColors,
    val mode: BackdropMode,
    private val density: Float,
    private val keys: View? = null
) : Drawable() {
    private val ease = PathInterpolator(.42f, 0f, .58f, 1f)
    private var scene: Scene? = null
    private val visible = Rect()
    private var pending = false
    private val tick = Runnable {
        pending = false
        if (isVisible && (keys == null || keys.visibility == View.VISIBLE)) invalidateSelf()
    }

    override fun onBoundsChange(bounds: Rect) {
        scene = if (bounds.isEmpty) null else {
            val w = bounds.width().toFloat()
            val h = bounds.height().toFloat()
            if (palette.fluent) ArchiveLight(w, h, palette.dark, density, keys != null)
            else Panorama(w, h, palette.dark)
        }
    }

    override fun setVisible(visible: Boolean, restart: Boolean): Boolean {
        if (!visible) {
            unscheduleSelf(tick)
            pending = false
        }
        val changed = super.setVisible(visible, restart)
        if (visible && changed) invalidateSelf()
        return changed
    }

    override fun draw(canvas: Canvas) {
        if (!isVisible || keys != null && keys.visibility != View.VISIBLE) return
        val moves = mode == BackdropMode.ANIMATED && ValueAnimator.areAnimatorsEnabled()
        val now = SystemClock.uptimeMillis()
        drawAt(canvas, if (moves) now else STILL)
        val host = callback as? View ?: return
        if (moves && !pending && host.isAttachedToWindow && host.isShown && host.getLocalVisibleRect(visible)) {
            pending = true
            scheduleSelf(tick, now + 33L)
        }
    }

    internal fun drawAt(canvas: Canvas, timeMs: Long) {
        val layer = scene ?: return
        val saved = canvas.save()
        canvas.clipRect(bounds)
        canvas.translate(bounds.left.toFloat(), bounds.top.toFloat())
        layer.draw(canvas, timeMs, ease)
        canvas.restoreToCount(saved)
    }

    override fun setAlpha(alpha: Int) = Unit
    override fun setColorFilter(colorFilter: ColorFilter?) = Unit
    @Deprecated("Legacy Drawable API")
    override fun getOpacity() = PixelFormat.OPAQUE

    companion object {
        const val STILL = 6200L
    }
}

internal interface Scene {
    fun draw(canvas: Canvas, time: Long, ease: PathInterpolator)
}

/** CSS ease-in-out, alternating direction on each pass. */
internal fun phase(time: Long, seconds: Int, ease: PathInterpolator, reverse: Boolean = false): Float {
    val duration = seconds * 1000L
    val unit = 1f - abs((time % (duration * 2)) / duration.toFloat() - 1f)
    return ease.getInterpolation(if (reverse) 1f - unit else unit)
}

private class Panorama(private val w: Float, private val h: Float, private val dark: Boolean) : Scene {
    private val pw = w * 1.24f
    private val ph = h * 1.24f
    // CSS 120deg gradient, including the final stop outside the viewport.
    private val span = .8660254f * w + .5f * h
    private val ground = Paint().apply {
        shader = LinearGradient(w/2 - .35f*span*.8660254f, h/2 - .35f*span*.5f,
            w/2 + .85f*span*.8660254f, h/2 + .85f*span*.5f,
            if (dark) intArrayOf(0xff041019.toInt(), 0xff063149.toInt(), 0xff01808e.toInt())
            else intArrayOf(0xfff2f8fb.toInt(), 0xffd5ebf8.toInt(), 0xff90d9e6.toInt()),
            floatArrayOf(0f, .475f, 1f), Shader.TileMode.CLAMP)
    }
    private val band = Paint().apply { color = if (dark) 0x0e36dbff else 0x140088bb }
    private fun polygon(vararg p: Float) = Path().apply {
        moveTo(p[0]*pw, p[1]*ph)
        for (i in 2 until p.size step 2) lineTo(p[i]*pw, p[i+1]*ph)
        close()
    }
    private val planes = arrayOf(
        polygon(.23f,1f, .70f,0f, .84f,0f, .66f,1f),
        polygon(.05f,0f, .35f,0f, 1f,.86f, 1f,1f, .85f,1f),
        polygon(0f,.68f, .90f,.32f, .52f,1f, 0f,1f)
    )
    private fun gradient(a: Int, b: Int, up: Boolean = false) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader = LinearGradient(0f, if (up) ph else 0f, if (up) 0f else pw, 0f, a, b, Shader.TileMode.CLAMP)
        if (!dark) alpha = 94
    }
    private val fills = arrayOf(gradient(0x3d016da7, 0x2e0db9ee), gradient(0x1f0063d4, 0x5500b2bf),
        gradient(0x92010a1b.toInt(), 0x22041426, true))
    private val durations = intArrayOf(16, 22, 12)

    override fun draw(canvas: Canvas, time: Long, ease: PathInterpolator) {
        canvas.drawRect(0f, 0f, w, h, ground)
        canvas.translate(w/2, h/2)
        canvas.skew(-.44522868f, 0f)
        canvas.translate(-pw/2, -ph/2)
        canvas.drawRect(.55f*pw, 0f, .78f*pw, ph, band)
        for (i in planes.indices) {
            val t = phase(time, durations[i], ease, i == 1)
            val save = canvas.save()
            canvas.translate((-.08f + .17f*t)*pw, 0f)
            val scale = 1.02f + .18f*t
            canvas.scale(scale, scale, pw/2, ph/2)
            canvas.drawPath(planes[i], fills[i])
            canvas.restoreToCount(save)
        }
    }
}
