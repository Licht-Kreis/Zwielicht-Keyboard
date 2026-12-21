package com.metrowin.keyboard.ui

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.os.SystemClock
import android.view.MotionEvent
import android.widget.LinearLayout

/** Slide the strip, keys and pointing stick as one surface without moving their input targets. */
internal class KeyboardPanel(context: Context) : LinearLayout(context) {
    init { orientation = VERTICAL }

    private var duration = 0L
    private var startedAt = -1L
    private var touching = false

    fun slideUp(ms: Long) {
        finishSlide()
        if (ms <= 0 || touching || !ValueAnimator.areAnimatorsEnabled()) return
        duration = ms
        invalidate()
    }

    fun finishSlide() {
        if (duration == 0L) return
        duration = 0L
        startedAt = -1L
        invalidate()
    }

    override fun dispatchTouchEvent(event: MotionEvent): Boolean {
        // A page switch on ACTION_UP may immediately start a new entrance.
        touching = event.actionMasked != MotionEvent.ACTION_UP && event.actionMasked != MotionEvent.ACTION_CANCEL
        if (touching) finishSlide()
        val handled = super.dispatchTouchEvent(event)
        if (!handled && event.actionMasked == MotionEvent.ACTION_DOWN) touching = false
        return handled
    }

    override fun dispatchDraw(canvas: Canvas) {
        if (duration == 0L) return super.dispatchDraw(canvas)
        val now = SystemClock.uptimeMillis()
        if (startedAt < 0L) startedAt = now
        val elapsed = now - startedAt
        if (elapsed >= duration || !ValueAnimator.areAnimatorsEnabled()) {
            finishSlide()
            return super.dispatchDraw(canvas)
        }
        // Leave the navigation inset stationary. Never move the window or change its alpha.
        val bottom = height - paddingBottom
        val saved = canvas.save()
        canvas.clipRect(0, 0, width, bottom)
        canvas.translate(0f, bottom * KeyEffectTiming.panelSlide(elapsed, duration))
        super.dispatchDraw(canvas)
        canvas.restoreToCount(saved)
        postInvalidateOnAnimation()
    }

    override fun onDetachedFromWindow() {
        finishSlide()
        touching = false
        super.onDetachedFromWindow()
    }
}
