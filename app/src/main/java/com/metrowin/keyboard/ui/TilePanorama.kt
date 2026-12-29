package com.metrowin.keyboard.ui

import android.graphics.*
import android.view.animation.PathInterpolator
import kotlin.math.*
import kotlin.random.Random

/** Fixed archive panorama with up to 24 rotating tile faces. */
internal class TilePanorama(private val w: Float, private val h: Float, dark: Boolean, dp: Float) : Scene {
    private val side = (max(w,h)/12).coerceIn(54*dp,144*dp)
    private val cols = ceil(w/side).toInt()
    private val rows = ceil(h/side).toInt()
    private val base = Paint().apply {
        val span = .883f*w+.469f*h
        shader = LinearGradient(w/2-.4415f*span,h/2-.2345f*span,w/2+.4415f*span,h/2+.2345f*span,
            intArrayOf(0xff00121f.toInt(),0xff002338.toInt(),0xff003e59.toInt()),
            floatArrayOf(.08f,.47f,1f), Shader.TileMode.CLAMP)
    }
    private val sky = Paint().apply {
        shader = RadialGradient(0f,0f,.58f*sqrt(2f),0xff00698c.toInt(),0x0000698c,Shader.TileMode.CLAMP).apply {
            setLocalMatrix(Matrix().apply { setScale(.96f*w,.68f*h); postTranslate(.96f*w,.32f*h) })
        }
    }
    private val veil = Paint().apply {
        val span = .891f*w+.454f*h
        shader = LinearGradient(w/2-.4455f*span,h/2-.227f*span,w/2+.241f*span,h/2+.123f*span,
            if (dark) 0x94010915.toInt() else 0xe9f4fbff.toInt(),
            if (dark) 0x20020820 else 0xb4cfedff.toInt(),Shader.TileMode.CLAMP)
    }
    private fun plane(a: Long, b: Long, vararg xy: Float): Pair<Path, Paint> {
        val path = Path()
        path.moveTo(w*xy[0], h*xy[1])
        for (i in 2 until xy.size step 2) path.lineTo(w*xy[i], h*xy[i+1])
        path.close()
        return path to Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(.26f*w,h,.88f*w,0f,a.toInt(),b.toInt(),Shader.TileMode.CLAMP)
        }
    }
    private val planes = arrayOf(
        plane(0x55022f57,0x540091ce,0f,.86f,.88f,0f,1f,0f,1f,.34f,.2f,1f,0f,1f),
        plane(0x330559ba,0x4225d0df,.08f,0f,.42f,0f,1f,.81f,1f,1f,.72f,1f),
        plane(0x3800a5d3,0x2242ffe5,.31f,1f,.75f,0f,.97f,0f,.63f,1f),
        plane(0x99000c1d,0x88021b36,0f,.9f,1f,.37f,1f,.56f,.62f,1f,0f,1f),
        plane(0x440078be,0x3817dbdf,.24f,1f,.63f,.79f,.88f,1f)
    )
    private val shade = Paint()
    private val grid = IntArray(cols*rows) {
        val seed = sin((it%cols+1)*31.0+it/cols*17)
        val alpha = ((.018+seed.pow(4)*.067)*255).roundToInt()
        (alpha shl 24) or (if (seed > 0) 0x45daff else 0x000813)
    }
    private val gap = dp
    private val r = side/2-gap
    private val camera = Camera().apply { setLocation(0f,0f,-side*3/72) }
    private val transform = Matrix()
    private val faces = arrayOf(0x8cfaff,0x39bbff,0x00172b).mapIndexed { i, start ->
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            val end = intArrayOf(0x1997ec,0x006ee0,0x00101d)[i]
            shader = LinearGradient(-r,-r,r,r,Color.BLACK or start,Color.BLACK or end,Shader.TileMode.CLAMP)
        }
    }
    private val borders = intArrayOf(0x87faff,0x3aceff,0x075b84)
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = dp }
    private val stops = floatArrayOf(0f,.18f,.36f,.55f,.68f,1f)
    private val angles = floatArrayOf(0f,36f,90f,164f,180f,180f)
    private val opacity = floatArrayOf(0f,.55f,1f,1f,.66f,0f)
    private class Tile(val col: Int, val row: Int, val vertical: Boolean, val sign: Int,
                       val delay: Int, val strength: Float)
    private val tiles = ArrayList<Tile>(24)
    private var cycle = -1L
    private val period = 3170L

    private fun cascade(index: Long) {
        cycle = index
        tiles.clear()
        if (index == 0L) {
            val across = min(cols, if (w > h) 8 else 4)
            val down = min(rows, 24/across)
            for (i in 0 until across) for (j in 0 until down) {
                val x = ((i+.25+.5*(j%2))*cols/across).toInt()
                val y = ((j+.25+.5*(i%2))*rows/down).toInt()
                tiles.add(Tile(x,y,(i+j)%2 == 1,1,760*x/cols+400*y/rows,.35f))
            }
            return
        }
        val rand = Random(index)
        val vertical = rand.nextBoolean()
        val length = min(6,if (vertical) rows else cols)
        val span = min(4,if (vertical) cols else rows)
        val left = rand.nextInt(cols-(if (vertical) span else length)+1)
        val top = rand.nextInt(rows-(if (vertical) length else span)+1)
        val dx = if (rand.nextBoolean()) 1 else -1
        val dy = if (rand.nextBoolean()) 1 else -1
        val radial = rand.nextInt(3) == 0
        for (i in 0 until length) for (j in 0 until span) {
            if ((i+j)%2 != 0 && rand.nextInt(4) != 0) continue
            val x = if (dx > 0) i else length-i-1
            val y = if (dy > 0) j else span-j-1
            val axis = (i+j)%3 != 0
            val delay = if (radial) (240*hypot(i-length/2.0,j-span/2.0)).toInt() else i*158+j*93
            tiles.add(Tile(left+(if (vertical) y else x),top+(if (vertical) x else y),
                axis,if (axis) dx else dy,delay,.17f+.12f*rand.nextFloat()))
        }
    }

    override fun pauseMs(time: Long): Long {
        val elapsed = time%period
        return if (elapsed >= (if (time < period) 2200 else 2620)) period-elapsed else 0
    }

    override fun draw(canvas: Canvas, time: Long, ease: PathInterpolator) {
        canvas.drawRect(0f,0f,w,h,base)
        canvas.drawRect(0f,0f,w,h,sky)
        for ((path, paint) in planes) canvas.drawPath(path,paint)
        for (i in grid.indices) {
            val x = i%cols*side
            val y = i/cols*side
            shade.color = grid[i]
            canvas.drawRect(x,y,x+side-gap,y+side-gap,shade)
        }
        if (time >= 0) {
            if (cycle != time/period) cascade(time/period)
            for (i in tiles.indices) {
                val tile = tiles[i]
                val progress = (time%period-tile.delay)/(if (cycle == 0L) 1040f else 1550f)
                if (progress <= 0f || progress >= 1f) continue
                val t = ease.getInterpolation(progress)
                var j = 0
                while (j < 4 && t > stops[j+1]) j++
                val f = (t-stops[j])/(stops[j+1]-stops[j])
                val angle = tile.sign*(angles[j]+(angles[j+1]-angles[j])*f)
                val alpha = (255*.75f*tile.strength*(opacity[j]+(opacity[j+1]-opacity[j])*f)).roundToInt()
                val kind = when { (i+2)%4 == 0 -> 2; (i+2)%3 == 0 -> 1; else -> 0 }
                val paint = faces[kind]
                paint.alpha = alpha
                stroke.color = borders[kind] or (alpha shl 24)
                canvas.save()
                canvas.translate(tile.col*side+r,tile.row*side+r)
                camera.save()
                if (tile.vertical) camera.rotateY(angle) else camera.rotateX(angle)
                camera.getMatrix(transform)
                camera.restore()
                canvas.concat(transform)
                canvas.drawRect(-r,-r,r,r,paint)
                canvas.drawRect(-r,-r,r,r,stroke)
                canvas.restore()
            }
        }
        canvas.drawRect(0f,0f,w,h,veil)
    }
}
