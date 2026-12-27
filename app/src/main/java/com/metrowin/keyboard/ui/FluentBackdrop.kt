package com.metrowin.keyboard.ui

import android.graphics.*
import android.graphics.drawable.Drawable
import com.metrowin.keyboard.theme.ColorMath
import com.metrowin.keyboard.theme.KeyboardColors

/** Static folds of light inspired by the Licht Kreis ribbon. Geometry and shaders are built only on resize. */
internal class FluentBackdrop(private val c: KeyboardColors) : Drawable() {
    private val layers = ArrayList<Pair<Path, Paint>>()
    private val base = Paint()

    override fun onBoundsChange(bounds: Rect) {
        layers.clear()
        val w = bounds.width().toFloat()
        val h = bounds.height().toFloat()
        if (w <= 0 || h <= 0) return
        val tone = if (c.dark) 0xff5b6ab8.toInt() else 0xff889bd9.toInt()
        base.shader = LinearGradient(0f, 0f, w, h, c.background,
            ColorMath.mix(c.background, tone, 0.18f), Shader.TileMode.CLAMP)
        for (i in 0..2) {
            val d = i * 0.095f
            val path = Path().apply {
                moveTo(-0.1f*w, (0.38f+d)*h)
                cubicTo(0.43f*w, (1.32f+d)*h, 0.49f*w, (-0.30f+d)*h, 1.15f*w, (0.08f+d)*h)
                cubicTo(0.55f*w, (-0.14f+d)*h, 0.48f*w, (1.5f+d)*h, -0.1f*w, (0.38f+d)*h)
                close()
            }
            val tint = if (i == 1) c.accent else tone
            layers += path to Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(0f, h, w, 0f, intArrayOf(
                    ColorMath.withAlpha(tint, 0x08), ColorMath.withAlpha(tint, 0x52),
                    ColorMath.withAlpha(tint, 0x11), ColorMath.withAlpha(tint, 0x68)
                ), null, Shader.TileMode.CLAMP)
            }
        }
    }

    override fun draw(canvas: Canvas) {
        canvas.drawRect(bounds, base)
        val save = canvas.save()
        canvas.translate(bounds.left.toFloat(), bounds.top.toFloat())
        for (i in layers.indices) canvas.drawPath(layers[i].first, layers[i].second)
        canvas.restoreToCount(save)
    }

    override fun setAlpha(alpha: Int) { base.alpha = alpha; layers.forEach { it.second.alpha = alpha }; invalidateSelf() }
    override fun setColorFilter(filter: ColorFilter?) { base.colorFilter = filter; invalidateSelf() }
    @Deprecated("Only used by older Android versions")
    override fun getOpacity() = PixelFormat.TRANSLUCENT
}
