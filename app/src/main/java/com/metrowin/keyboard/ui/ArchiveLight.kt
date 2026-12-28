package com.metrowin.keyboard.ui

import android.graphics.*
import android.view.animation.PathInterpolator
import androidx.core.graphics.PathParser
import kotlin.math.roundToInt
import kotlin.math.sqrt

/** The archive’s ribbon.svg, cropped to its 1600 × 500 view box. Bound the
 * artwork separately from the window so a tall cover screen keeps a shallow arc. */
internal class ArchiveLight(
    private val w: Float, private val h: Float, private val dark: Boolean, density: Float, keyboard: Boolean
) : Scene {
    private val rw = 1.16f * w
    private val rh = minOf(if (keyboard) .94f * h else .66f * h, .63f * w, 720f * density)
    private val center = if (keyboard) .49f * h else .39f * h
    private val ground = Paint().apply {
        shader = RadialGradient(0f, 0f, sqrt(2f),
            if (dark) intArrayOf(0xff272f49.toInt(), 0xff151925.toInt(), 0xff080a10.toInt())
            else intArrayOf(0xffd4e0f8.toInt(), 0xffe6ecf8.toInt(), 0xfff6f7fc.toInt()),
            floatArrayOf(0f, .32f, .75f), Shader.TileMode.CLAMP).apply {
            setLocalMatrix(Matrix().apply { setScale(.7f*w, .66f*h); postTranslate(.7f*w, .34f*h) })
        }
    }
    // One filtered texture per size. Cap the backing allocation at 2.25 MiB,
    // including on tablets. No shader masks, path tessellation or grain per frame.
    private val ribbon by lazy(LazyThreadSafetyMode.NONE) { renderRibbon() }
    private val ink = Paint(Paint.FILTER_BITMAP_FLAG).apply {
        alpha = if (keyboard) 135 else if (w / density < 600) 175 else 215
    }
    private val dest = RectF()

    override fun draw(canvas: Canvas, time: Long, ease: PathInterpolator) {
        canvas.drawRect(0f, 0f, w, h, ground)
        val t = phase(time, 12, ease)
        val x = (w - rw) / 2 + (-.03f + .07f * t) * rw
        val y = center - rh / 2 + (.02f - .07f * t) * rh
        dest.set(x, y, x + rw, y + rh)
        canvas.drawBitmap(ribbon, null, dest, ink)
    }

    private fun renderRibbon(): Bitmap {
        val width = rw.roundToInt().coerceIn(1, 1344)
        val height = (width / 3.2f).roundToInt().coerceAtLeast(1)
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.scale(width / 1600f, height / 500f)
        canvas.translate(0f, -80f)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val silk = LinearGradient(0f, 260f, 1600f, 360f,
            if (dark) intArrayOf(0x8c869bc8.toInt(), 0x08252733, 0x45858eaa, 0x73bac8e3, 0xa67383a5.toInt(), 0xbfd5e2fa.toInt())
            else intArrayOf(0x884573b4.toInt(), 0x10112c52, 0x603463ad, 0x803766ac.toInt(), 0x997681b4.toInt(), 0xb0326096.toInt()),
            floatArrayOf(0f, .32f, .55f, .72f, .87f, 1f), Shader.TileMode.CLAMP)
        fun path(data: String) = PathParser.createPathFromPathData(data)
        val fold = "M-80 261C300 194 408 630 813 452S1205 85 1710 231"
        paint.shader = LinearGradient(0f, 170f, 240f, 550f,
            if (dark) 0x36adc4ec else 0x303d61ab, 0x00465378, Shader.TileMode.CLAMP)
        canvas.drawPath(path(fold + "L1710 347C1200 215 1053 383 811 464S284 187-80 261Z"), paint)
        paint.shader = silk
        paint.alpha = 60
        canvas.drawPath(path("M-80 242C270 246 408 604 813 452S1205 125 1710 242C1200 98 1130 317 813 452S304 182-80 242Z"), paint)
        paint.alpha = 72
        canvas.drawPath(path("M-60 157C230 170 514 603 843 441S1362 547 1690 215C1340 440 1180 203 843 441S112 232-60 157Z"), paint)
        paint.style = Paint.Style.STROKE
        val line = path(fold)
        fun bundle(offset: Float, scale: Float, opacity: Int) {
            canvas.save()
            canvas.translate(0f, offset)
            canvas.scale(1f, scale)
            paint.strokeWidth = 1.1f
            paint.alpha = opacity
            var last = 0
            for (dy in intArrayOf(0, 4, 9, 15, 22, 30, 39, 49)) {
                canvas.translate(0f, (dy - last).toFloat())
                canvas.drawPath(line, paint)
                last = dy
            }
            canvas.restore()
        }
        bundle(0f, 1f, 140)
        bundle(48f, .89f, 120)
        bundle(-90f, 1.17f, 102)
        paint.alpha = 255
        paint.strokeWidth = 2f
        canvas.drawPath(line, paint)
        canvas.drawPath(path("M-80 169C274 232 430 576 820 428S1200 195 1710 297"), paint)
        paint.shader = null
        paint.color = if (dark) 0xa6efce8b.toInt() else 0xa68d601a.toInt()
        canvas.drawPath(path("M-80 291C237 94 544 697 868 453S1250 304 1700 105"), paint)
        return bitmap
    }
}
