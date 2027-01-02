package com.metrowin.keyboard.ui

import android.graphics.*
import android.view.animation.PathInterpolator
import kotlin.math.*

/** Three archive silk surfaces. Sample once per fold, then reuse for every band and contour. */
internal class ArchiveLight(
    private val w: Float, private val h: Float, dark: Boolean, density: Float, keyboard: Boolean
) : Scene {
    private val ground = Paint().apply {
        shader = RadialGradient(0f, 0f, sqrt(2f),
            if (dark) intArrayOf(0xff252e52.toInt(), 0xff10172c.toInt(), 0xff080c19.toInt())
            else intArrayOf(0xffccdafa.toInt(), 0xffe6edff.toInt(), 0xfff8f9ff.toInt()),
            floatArrayOf(0f, .45f, 1f), Shader.TileMode.CLAMP).apply {
            setLocalMatrix(Matrix().apply { setScale(.77f*w, .61f*h); postTranslate(.77f*w, .39f*h) })
        }
    }
    private val colors = if (dark) intArrayOf(0x978fff, 0x76bdff, 0xffcf8e)
        else intArrayOf(0x6356ce, 0x187dcd, 0xb07121)
    private val span = if (w <= 740*density) 4.2 else 6.8
    private val weight = density * if (keyboard) .76f else 1f
    private val energy = if (keyboard) .43 else .57
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val bands = floatArrayOf(1f,.58f,.31f,.12f,.035f)
    private val lines = floatArrayOf(0f,.18f,.48f,.9f)
    private val paths = Array(27) { Path() }
    // Short keyboard surfaces need fewer path segments. Keep full detail in Settings.
    private val steps = if (!keyboard) 96 else if (w <= 480 * density) 48 else 72
    private val xs = FloatArray(steps + 1) { w * it / steps }
    private val edge = FloatArray(steps + 1)
    private val fold = FloatArray(steps + 1)
    private var last = Long.MIN_VALUE

    private fun smooth(v: Double): Double {
        val f = v.coerceIn(0.0, 1.0)
        return f*f*(3-2*f)
    }

    private fun build(time: Long, open: Double) {
        val t = time.coerceAtLeast(0) * .0004
        for (k in 0..2) {
            val crest = t*(.45+.08*k)+2.1*k
            val motion = sin(.31*t+k)
            val offset = .48*k+.55*sin(crest)
            for (i in 0..steps) {
                val u = i.toDouble()/steps
                val x = u*span
                val bend = .65*sin(.8*x-crest)+.36*motion
                val y = .43+.04*k+.15*sin(x+offset+bend)+.04*sin(1.55*x-crest)+.03*cos(.77*x+t*.48)
                val spread = if (open >= 1) 1.0 else smooth((open-u*.27-k*.04)/.65)
                edge[i] = (h*(.49+(y-.49)*spread)).toFloat()
                fold[i] = (h*spread*((.16+.017*k)*cos(.79*x+.67*crest+.9*k)+
                    .067*sin(1.46*x-.4*t)+.04*motion)).toFloat()
            }
            for (j in 0..8) {
                val path = paths[k*9+j]
                path.rewind()
                val ratio = if (j < 5) -.08f*bands[j] else lines[j-5]
                path.moveTo(0f, edge[0]+fold[0]*ratio)
                for (i in 1..steps) path.lineTo(xs[i], edge[i]+fold[i]*ratio)
                if (j < 5) {
                    for (i in steps downTo 0) path.lineTo(xs[i], edge[i]+fold[i]*bands[j])
                    path.close()
                }
            }
        }
    }

    override fun draw(canvas: Canvas, time: Long, ease: PathInterpolator) {
        canvas.drawRect(0f, 0f, w, h, ground)
        val open = if (time == ArchiveBackdrop.STILL) 1.0 else time/2100.0
        if (last != time) {
            build(time, open)
            last = time
        }
        for (k in 0..2) {
            val intensity = 255*energy*(if (k == 2) .62 else 1.0)*smooth(open*3.1-.17*k)
            paint.color = colors[k] or Color.BLACK
            paint.style = Paint.Style.FILL
            paint.alpha = (intensity*.104).roundToInt()
            for (j in 0..4) canvas.drawPath(paths[9*k+j], paint)
            paint.style = Paint.Style.STROKE
            for (j in lines.indices) {
                paint.alpha = (intensity*if (j == 0) .68 else .23-.11*lines[j]).roundToInt()
                paint.strokeWidth = weight * if (j == 0) 1.25f else .68f
                canvas.drawPath(paths[9*k+5+j], paint)
            }
        }
    }
}
