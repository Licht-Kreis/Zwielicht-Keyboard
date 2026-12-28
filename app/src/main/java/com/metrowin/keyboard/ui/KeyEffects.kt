package com.metrowin.keyboard.ui

import android.animation.ValueAnimator
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.os.SystemClock
import android.view.View
import com.metrowin.keyboard.KeyEntrance
import com.metrowin.keyboard.layout.Key
import com.metrowin.keyboard.theme.ColorMath
import com.metrowin.keyboard.theme.KeyboardColors
import kotlin.math.hypot
import kotlin.random.Random

internal data class KeyLighting(
    val ripple: Boolean = false,
    val glow: Boolean = false,
    val rgb: String = "off",
    val intensity: Int = 65,
    val fadeMs: Int = 420,
    val waveMs: Int = 6000
)

/** Visual state only. Never change key geometry or create an animator per key. */
internal class KeyEffects(private val view: View) {
    private class Flash(val x: Float, val y: Float, val down: Long, val hue: Int) {
        var up = -1L
    }
    private val flashes = HashMap<Key, Flash>()
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val clip = Path()
    private val projection = FloatArray(9).apply { this[8] = 1f }
    private val matrix = Matrix()
    private val dp = view.resources.displayMetrics.density
    private var config = KeyLighting()
    private var entrance = KeyEntrance.TILES
    private var pending = false
    private var start = -1L
    private var duration = 0L
    private var seed = 0
    private var now = 0L
    private var dynamic = false
    private var animated = false
    private var wavePending = false
    // A hidden IME window may drop the next vsync. Retire the transform independently
    // of drawing and invalidate the cached display list even if no frame followed.
    private val finishEntrance = Runnable { stopTurn() }
    private val waveFrame = Runnable {
        wavePending = false
        if (view.isShown && view.windowVisibility == View.VISIBLE && config.rgb == "wave") view.invalidate()
    }
    private val palette by lazy(LazyThreadSafetyMode.NONE) {
        IntArray(360) { ColorMath.hsvToArgb(it.toFloat(), 0.86f, 1f) }
    }

    fun configure(next: KeyLighting) {
        if (config == next) return
        config = next
        clear()
        view.invalidate()
    }

    val turning get() = pending || start >= 0

    fun startEntrance(ms: Long, style: KeyEntrance) {
        stopTurn()
        if (ms <= 0L || !ValueAnimator.areAnimatorsEnabled()) return
        entrance = style
        seed = Random.nextInt()
        duration = ms
        // A cold input view can spend longer than the entrance itself in layout.
        pending = true
        view.invalidate()
    }

    fun stopTurn() {
        if (!turning) return
        view.removeCallbacks(finishEntrance)
        view.invalidate()
        pending = false
        start = -1L
    }

    fun clear() {
        stopTurn()
        flashes.clear()
        if (wavePending) view.removeCallbacks(waveFrame)
        wavePending = false
    }

    fun press(key: Key, x: Float, y: Float) {
        if (config.intensity == 0 || !config.ripple && !config.glow && config.rgb != "reactive") return
        if (!ValueAnimator.areAnimatorsEnabled()) return
        flashes[key] = Flash(x, y, SystemClock.uptimeMillis(), Random.nextInt(360))
    }

    fun release(key: Key, cancel: Boolean) {
        if (cancel) flashes.remove(key) else flashes[key]?.up = SystemClock.uptimeMillis()
    }

    fun frame() {
        now = SystemClock.uptimeMillis()
        animated = ValueAnimator.areAnimatorsEnabled()
        if (!animated) clear()
        if (pending) {
            start = now
            view.postDelayed(finishEntrance, duration)
            pending = false
        }
        if (start >= 0 && now - start >= duration) stopTurn()
        dynamic = start >= 0
    }

    fun schedule() {
        if (!view.isShown || view.windowVisibility != View.VISIBLE || !animated) return
        if (dynamic) view.postInvalidateOnAnimation()
        else if (config.rgb == "wave" && config.intensity > 0 && !wavePending) {
            // Ambient lighting does not require a full-rate render loop.
            wavePending = view.postDelayed(waveFrame, 33L)
        }
    }

    /** Move only the painted face. Hit testing and accessibility use the final layout throughout. */
    fun transform(canvas: Canvas, key: Key, index: Int): Int {
        if (start < 0) return 0
        val tile = KeyEffectTiming.tile(seed, index)
        val side = KeyEffectTiming.hinge(tile)
        if (entrance == KeyEntrance.SLIDE) {
            val distance = KeyEffectTiming.slide(tile, now - start, duration)
            val save = canvas.save()
            // A face arriving from a neighbouring cell must never obscure that key.
            canvas.clipRect(key.left, key.top, key.right, key.bottom)
            when (side) {
                0 -> canvas.translate(-key.width * distance, 0f)
                1 -> canvas.translate(key.width * distance, 0f)
                2 -> canvas.translate(0f, -key.height * distance)
                else -> canvas.translate(0f, key.height * distance)
            }
            return save
        }
        val angle = KeyEffectTiming.angle(tile, now - start, duration)
        if (angle == 0f) return 0
        val x = when (side) { 0 -> key.left; 1 -> key.right; else -> key.centerX }
        val y = when (side) { 2 -> key.top; 3 -> key.bottom; else -> key.centerY }
        val save = canvas.save()
        canvas.clipRect(key.left, key.top, key.right, key.bottom)
        // Rotate around the hinge in local coordinates and project the far edge
        // away from the viewer. Only the axis perpendicular to the hinge foreshortens.
        val radians = Math.toRadians(angle.toDouble())
        val scale = kotlin.math.cos(radians).toFloat()
        val depth = kotlin.math.sin(radians).toFloat() / (800f * dp) * if (side % 2 == 0) 1f else -1f
        projection[Matrix.MSCALE_X] = if (side < 2) scale else 1f
        projection[Matrix.MSCALE_Y] = if (side < 2) 1f else scale
        projection[Matrix.MPERSP_0] = if (side < 2) depth else 0f
        projection[Matrix.MPERSP_1] = if (side < 2) 0f else depth
        matrix.setValues(projection)
        matrix.preTranslate(-x, -y)
        matrix.postTranslate(x, y)
        canvas.concat(matrix)
        return save
    }

    /** Paint below the legends. Ripple and border paths stay within the rounded face. */
    fun face(canvas: Canvas, key: Key, bounds: RectF, corner: Float, theme: KeyboardColors, pressed: Boolean) {
        val flash = if (flashes.isEmpty()) null else flashes[key]
        val spectrum = config.rgb == "rainbow" || config.rgb == "wave"
        if (!spectrum && flash == null) return
        val strength = config.intensity / 100f
        val color = when {
            spectrum -> palette[KeyEffectTiming.hue(key.centerX / view.width.coerceAtLeast(1),
                key.centerY / view.height.coerceAtLeast(1), now, if (animated && config.rgb == "wave") config.waveMs else 0)]
            config.rgb == "reactive" && flash != null -> palette[flash.hue]
            else -> theme.accent
        }
        var light = 0f
        if (flash != null) {
            val age = now - flash.down
            val ripple = config.ripple && age < KeyEffectTiming.RIPPLE_MS
            if (config.glow || config.rgb == "reactive") {
                light = if (flash.up < 0) 1f else KeyEffectTiming.fade(now - flash.up, config.fadeMs.toLong())
            }
            if (ripple || (light > 0f && flash.up >= 0)) dynamic = true
            else if (flash.up >= 0 || light == 0f) flashes.remove(key)
            if (ripple) {
                val t = age.toFloat() / KeyEffectTiming.RIPPLE_MS
                val save = canvas.save()
                clip.rewind()
                clip.addRoundRect(bounds, corner, corner, Path.Direction.CW)
                canvas.clipPath(clip)
                paint.style = Paint.Style.FILL
                paint.color = ColorMath.withAlpha(if (pressed) theme.onAccent else color,
                    (150f * strength * (1f - t)).toInt())
                canvas.drawCircle(flash.x, flash.y, hypot(key.width, key.height) * (0.07f + 1.4f*t - 0.47f*t*t), paint)
                canvas.restoreToCount(save)
            }
        }
        if (spectrum || light > 0f) {
            paint.style = Paint.Style.FILL
            paint.color = ColorMath.withAlpha(color, ((if (spectrum) 38f else 0f) * strength + light * 92f * strength).toInt())
            canvas.drawRoundRect(bounds, corner, corner, paint)
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = dp * (1.3f + light * 0.6f)
            paint.color = ColorMath.withAlpha(color, (255f * strength * maxOf(if (spectrum) 0.82f else 0f, light)).toInt())
            val d = paint.strokeWidth / 2f
            canvas.drawRoundRect(bounds.left + d, bounds.top + d, bounds.right - d, bounds.bottom - d, corner, corner, paint)
        }
    }
}
