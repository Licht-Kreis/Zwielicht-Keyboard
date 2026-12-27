package com.metrowin.keyboard.ui

import android.graphics.*
import android.view.animation.PathInterpolator
import androidx.core.graphics.PathParser
import com.metrowin.keyboard.theme.ColorMath
import kotlin.math.sqrt

/** Geometry from the archive's two 1600×900 wave groups and /ui/ribbon.svg (1600×680).
 * Keep the curves, dots and gradients in local coordinates. Only the layer transforms move.
 */
internal class ArchiveLight(
    private val w: Float, private val h: Float, private val dark: Boolean, density: Float, keyboard: Boolean
) : Scene {
    private val compact = w / density <= 760
    // Fit the entire scene in the much shorter input window.
    private val rh = if (keyboard) h else (.83f*h).coerceIn(570*density, 980*density)
    private val rw = 1.18f*w
    private val ground = Paint().apply {
        val radius = sqrt(2f)
        shader = RadialGradient(0f, 0f, radius,
            if (dark) intArrayOf(0xff1d2335.toInt(), 0xff0e111a.toInt(), 0xff080a0f.toInt())
            else intArrayOf(0xffd4e0f8.toInt(), 0xffe6ecf8.toInt(), 0xfff6f7fc.toInt()),
            floatArrayOf(0f, .38f, .75f), Shader.TileMode.CLAMP).apply {
            setLocalMatrix(Matrix().apply { setScale(.7f*w, .66f*h); postTranslate(.7f*w, .34f*h) })
        }
    }
    private val glow = Paint().apply {
        shader = RadialGradient(0f, 0f, .29f*w, if (dark) 0x1b829ae6 else 0x82ffffff.toInt(),
            0x00829ae6, Shader.TileMode.CLAMP)
    }

    private fun mask(height: Float) = if (compact)
        LinearGradient(0f, .95f*height, 0f, .40f*height, -1, 0x44000000, Shader.TileMode.CLAMP)
    else LinearGradient(0f, 0f, 1600f, 0f, intArrayOf(0xaa000000.toInt(), 0x22000000, 0x44000000, -1),
        floatArrayOf(0f,.22f,.45f,.65f), Shader.TileMode.CLAMP)

    private class Shape(val path: Path, val paint: Paint)
    private val strands = ArrayList<Shape>()
    private val waves = ArrayList<Shape>()
    private val points = Path()
    private val gold = Path()
    private val starlight = Paint(Paint.ANTI_ALIAS_FLAG)
    private val spark = Paint(Paint.ANTI_ALIAS_FLAG)
    private val grain = Paint()

    private fun curve(data: String): Path = PathParser.createPathFromPathData(data)
    private fun material(path: Path, opacity: Float, line: Float = 0f, shade: Boolean = false) {
        val box = RectF()
        @Suppress("DEPRECATION")
        path.computeBounds(box, true)
        val silk = if (shade) {
            LinearGradient(box.left, box.top, box.left + box.width()*.15f, box.bottom,
                intArrayOf(0x0f94b4e0, 0x2ea6b3d4, 0x00465378), floatArrayOf(0f,.6f,1f), Shader.TileMode.CLAMP)
        } else {
            LinearGradient(box.left, box.top+.4f*box.height(), box.right, box.top+.6f*box.height(),
                intArrayOf(0x8c869bc8.toInt(), 0x08252733, 0x45858eaa, 0x73bac8e3, 0xa67383a5.toInt(), 0xbfd5e2fa.toInt()),
                floatArrayOf(0f,.32f,.55f,.72f,.87f,1f), Shader.TileMode.CLAMP)
        }
        strands += Shape(path, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = ComposeShader(silk, mask(680f), PorterDuff.Mode.DST_IN)
            if (line > 0f) { style = Paint.Style.STROKE; strokeWidth = line }
            alpha = (199*opacity).toInt()
        })
    }

    private fun stroke(data: String, color: Int, width: Float, outer: Boolean = false) {
        val target = if (outer) waves else strands
        val length = if (outer) 900f else 680f
        target += Shape(curve(data), Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = width
            shader = ComposeShader(LinearGradient(0f,0f,1f,0f,color,color,Shader.TileMode.CLAMP),
                mask(length), PorterDuff.Mode.DST_IN)
        })
    }

    init {
        val fold = "M-80 261C300 194 408 630 813 452S1205 85 1710 231"
        val edge = "M-80 169C274 232 430 576 820 428S1200 195 1710 297"
        material(curve(fold+"L1710 347C1200 215 1053 383 811 464S284 187 -80 261"), 1f, shade = true)
        material(curve("M-80 242C270 246 408 604 813 452S1205 125 1710 242C1200 98 1130 317 813 452S304 182 -80 242"), .23f)
        material(curve("M-60 157C230 170 514 603 843 441S1362 547 1690 215C1340 440 1180 203 843 441S112 232 -60 157"), .28f)
        val thread = curve(fold)
        // Batch each bundle into one stroke, including the offsets of the SVG use elements.
        fun bundle(dy: Float, scale: Float, opacity: Float) {
            val path = Path()
            for (offset in intArrayOf(0,4,9,15,22,30,39,49)) path.addPath(thread, 0f, offset.toFloat())
            path.transform(Matrix().apply { setScale(1f, scale); postTranslate(0f, dy) })
            material(path, opacity, .7f*scale)
        }
        bundle(0f, 1f, .55f)
        bundle(48f, .89f, .47f)
        bundle(-90f, 1.17f, .4f)
        material(curve(edge), 1f, 1f)
        material(curve(edge).apply { offset(0f, 6f) }, .5f, 1f)
        material(curve(edge).apply { offset(0f, -8f) }, .5f, 1f)
        material(thread, 1f, 2f)
        stroke("M-80 291C237 94 544 697 868 453S1250 304 1700 105", if (dark) 0x81efce8b.toInt() else 0x81896521.toInt(), 1f)

        val blue = if (dark) 0x36dce1f0 else 0x364366aa
        val amber = if (dark) 0x34b69a5b else 0x3494702b
        stroke("M-100 610 C180 520 300 250 610 330 S1050 740 1320 520 S1580 260 1750 350", blue, 1.8f, true)
        stroke("M-100 680 C190 580 340 330 620 400 S1040 800 1330 590 S1570 350 1750 430", blue, 1.8f, true)
        stroke("M-100 260 C180 390 350 610 630 520 S1050 140 1310 330 S1580 630 1750 520", amber, 1.8f, true)
        stroke("M-100 330 C180 460 350 680 630 590 S1050 210 1310 400 S1580 700 1750 590", amber, 1.8f, true)

        fun stars(path: Path, x: Float, y: Float, dx: Int, dy: Int, size: Float) {
            var px = x * dx * density
            while (px < rw) {
                var py = y * dy * density
                while (py < rh) {
                    path.addCircle(px, py, size*density, Path.Direction.CW)
                    py += dy*density
                }
                px += dx*density
            }
        }
        stars(points, .26f, .74f, 173, 173, .75f)
        stars(points, .08f, .36f, 99, 124, .65f)
        stars(gold, .65f, .22f, 277, 194, 1.2f)
        fun starMask(rgb: Int) = LinearGradient(0f, 0f, rw, 0f,
            intArrayOf(ColorMath.withAlpha(rgb, 16), ColorMath.withAlpha(rgb, 0), rgb),
            floatArrayOf(.15f, .40f, .74f), Shader.TileMode.CLAMP)
        starlight.shader = starMask(if (dark) 0x55ffffff else 0x4490a0c4)
        spark.shader = starMask(if (dark) 0x8feacd8c.toInt() else 0x77987540)
        // The web page uses fractal noise. Tile a small, deterministic texture on Android.
        grain.shader = BitmapShader(noise, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT)
    }

    override fun draw(canvas: Canvas, time: Long, ease: PathInterpolator) {
        canvas.drawRect(0f, 0f, w, h, ground)
        val t = phase(time, 14, ease)
        val save = canvas.save()
        canvas.translate(w*(.74f+.62f*(-.04f+.09f*t)), -.08f*h+w*(.30f+.024f*t))
        val scale = .9f+.22f*t
        canvas.scale(scale, .968f*scale)
        canvas.drawCircle(0f, 0f, .29f*w, glow)
        canvas.restoreToCount(save)
        for (i in 0..2) {
            val frame = canvas.save()
            val silk = i == 2
            val ww = if (silk) rw else w*1.2f
            val hh = if (silk) rh else h
            val pos = when (i) { 0 -> t; 1 -> phase(time, 18, ease, true); else -> phase(time, 12, ease) }
            val y = when (i) { 0 -> -.09f*h; 1 -> .06f*h; else -> 0f }
            canvas.translate((w-ww)/2 + ww*(-.03f+.07f*pos), y + hh*(.01f-.04f*pos))
            val zoom = 1f + .08f*pos
            canvas.scale(zoom, zoom, ww/2, hh/2)
            canvas.clipRect(0f, 0f, ww, hh)
            if (silk) {
                canvas.drawPath(points, starlight)
                canvas.drawPath(gold, spark)
            }
            canvas.scale(ww/1600, hh/if (silk) 680f else 900f)
            val group = if (silk) strands else waves
            val first = if (silk) 0 else i*2
            val last = if (silk) group.size else first+2
            for (index in first until last) {
                val layer = group[index]
                canvas.drawPath(layer.path, layer.paint)
            }
            canvas.restoreToCount(frame)
        }
        canvas.drawRect(0f, 0f, w, h, grain)
    }

    companion object {
        private val noise by lazy {
            val random = java.util.Random(76L)
            val pixels = IntArray(96*96) { if (random.nextBoolean()) 0x03ffffff else 0x03000000 }
            Bitmap.createBitmap(pixels, 96, 96, Bitmap.Config.ARGB_8888)
        }
    }
}
