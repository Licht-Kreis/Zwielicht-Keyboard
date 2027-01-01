package com.metrowin.keyboard.ui

import android.animation.ValueAnimator
import android.graphics.*
import android.graphics.drawable.Drawable
import android.os.SystemClock
import android.view.View
import android.view.animation.PathInterpolator
import com.metrowin.keyboard.theme.BackdropMode
import com.metrowin.keyboard.theme.KeyboardColors

/** The two ambient scenes at licht-kreis.github.io/archive/, in native Canvas coordinates.
 * No browser, network, sensors or perpetual animator. A frame requests its successor only
 * while the surface is drawn. A hidden panel or detached preview cannot keep a timer alive.
 */
internal class ArchiveBackdrop(
    val palette: KeyboardColors,
    val mode: BackdropMode,
    private val density: Float,
    private val inputHost: View? = null
) : Drawable() {
    private val ease = PathInterpolator(.42f, 0f, .58f, 1f)
    private var scene: Scene? = null
    private val visible = Rect()
    private var origin = -1L
    private var pending = false
    private val tick = Runnable {
        pending = false
        if (isVisible && (inputHost == null || inputHost.visibility == View.VISIBLE)) invalidateSelf()
    }

    override fun onBoundsChange(bounds: Rect) {
        scene = if (bounds.isEmpty) null else {
            val w = bounds.width().toFloat()
            val h = bounds.height().toFloat()
            if (palette.fluent) ArchiveLight(w, h, palette.dark, density, inputHost != null)
            else TilePanorama(w, h, palette.dark, density)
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
        if (!isVisible || inputHost != null && inputHost.visibility != View.VISIBLE) return
        val moves = mode == BackdropMode.ANIMATED && ValueAnimator.areAnimatorsEnabled()
        val now = SystemClock.uptimeMillis()
        if (origin < 0 && moves) origin = now
        val elapsed = if (moves) now - origin else STILL
        drawAt(canvas, elapsed)
        val host = callback as? View ?: return
        if (moves && !pending && host.isAttachedToWindow && host.isShown && host.getLocalVisibleRect(visible)) {
            pending = true
            val gap = scene?.pauseMs(elapsed) ?: 0L
            scheduleSelf(tick, now + maxOf(gap, if (inputHost != null) 50L else 33L))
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
        const val STILL = -1L
    }
}

internal interface Scene {
    fun pauseMs(time: Long): Long = 0L
    fun draw(canvas: Canvas, time: Long, ease: PathInterpolator)
}
