package com.metrowin.keyboard.ui

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF

enum class Icon { SHIFT, SHIFT_LOCK, BACKSPACE, ENTER, SEARCH, SEND, ARROW_RIGHT, CHECK, EMOJI, GLOBE, MIC, CLIPBOARD, GIF, SETTINGS, GRID, CLOSE, PIN, PLUS, TRASH, IMAGE, ELLIPSIS, SWAP, HELP, TRANSLATE, COPY, CHEVRON_LEFT, CHEVRON_RIGHT, EDIT, STAR, HISTORY, FILTER, SHIELD, CODE, DOWNLOAD, PERSON, CHART, BACKUP, UNDO, REDO, SELECT_ALL, CUT, PASTE }

/** The icons of the keyboard, drawn with paths in a -1..1 square so they are crisp at any size and take the colour of the theme. */
object Icons {
    private val path = Path()
    private val rect = RectF()

    /** Draws [icon] centred at ([cx], [cy]), [size] px across, with [paint] (its colour is used; style and stroke are set here). */
    fun draw(c: Canvas, icon: Icon, cx: Float, cy: Float, size: Float, paint: Paint) {
        val s = size / 2f
        val oldStyle = paint.style
        val oldStroke = paint.strokeWidth
        val oldCap = paint.strokeCap
        val oldJoin = paint.strokeJoin
        c.save()
        c.translate(cx, cy)
        c.scale(s, s)
        paint.strokeWidth = (size * 0.09f).coerceAtLeast(1.5f) / s
        paint.strokeCap = Paint.Cap.ROUND
        paint.strokeJoin = Paint.Join.ROUND
        when (icon) {
            Icon.CHART -> {
                paint.style = Paint.Style.STROKE
                c.drawLine(-.65f, .72f, -.65f, .18f, paint)
                c.drawLine(0f, .72f, 0f, -.75f, paint)
                c.drawLine(.65f, .72f, .65f, -.22f, paint)
            }
            Icon.CODE -> {
                paint.style = Paint.Style.STROKE
                path.reset()
                path.moveTo(-.55f, -.42f); path.lineTo(-.95f, 0f); path.lineTo(-.55f, .42f)
                path.moveTo(.55f, -.42f); path.lineTo(.95f, 0f); path.lineTo(.55f, .42f)
                path.moveTo(.20f, -.72f); path.lineTo(-.20f, .72f)
                c.drawPath(path, paint)
            }
            Icon.DOWNLOAD, Icon.BACKUP -> {
                paint.style = Paint.Style.STROKE
                val up = icon == Icon.BACKUP
                val y = if (up) -.8f else .38f
                val head = if (up) y+.4f else y-.4f
                c.drawLine(0f, if (up) .38f else -.8f, 0f, y, paint)
                c.drawLine(-.42f, head, 0f, y, paint); c.drawLine(.42f, head, 0f, y, paint)
                path.reset(); path.moveTo(-.76f,.4f); path.lineTo(-.76f,.8f)
                path.lineTo(.76f,.8f); path.lineTo(.76f,.4f)
                c.drawPath(path, paint)
            }
            Icon.PERSON -> {
                paint.style = Paint.Style.STROKE
                c.drawCircle(0f, -.46f, .38f, paint)
                rect.set(-.74f, .18f, .74f, 1.43f)
                c.drawArc(rect, 180f, 180f, false, paint)
            }
            Icon.SHIELD -> {
                paint.style = Paint.Style.STROKE
                path.reset(); path.moveTo(0f,-.9f); path.lineTo(.76f,-.6f)
                path.cubicTo(.76f,.13f,.65f,.57f,0f,.94f)
                path.cubicTo(-.65f,.57f,-.76f,.13f,-.76f,-.6f)
                path.close()
                c.drawPath(path, paint)
            }
            Icon.SHIFT, Icon.SHIFT_LOCK -> {
                path.reset()
                path.moveTo(0f, -0.9f); path.lineTo(0.9f, 0.05f); path.lineTo(0.45f, 0.05f); path.lineTo(0.45f, 0.75f)
                path.lineTo(-0.45f, 0.75f); path.lineTo(-0.45f, 0.05f); path.lineTo(-0.9f, 0.05f); path.close()
                paint.style = if (icon == Icon.SHIFT_LOCK) Paint.Style.FILL else Paint.Style.STROKE
                c.drawPath(path, paint)
                if (icon == Icon.SHIFT_LOCK) {
                    paint.style = Paint.Style.FILL
                    c.drawRect(-0.45f, 0.88f, 0.45f, 1.0f, paint)
                }
            }
            Icon.BACKSPACE -> {
                path.reset()
                path.moveTo(-0.35f, -0.7f); path.lineTo(0.95f, -0.7f); path.lineTo(0.95f, 0.7f); path.lineTo(-0.35f, 0.7f); path.lineTo(-0.95f, 0f); path.close()
                paint.style = Paint.Style.STROKE
                c.drawPath(path, paint)
                c.drawLine(0.0f, -0.28f, 0.58f, 0.28f, paint)
                c.drawLine(0.58f, -0.28f, 0.0f, 0.28f, paint)
            }
            Icon.ENTER -> {
                paint.style = Paint.Style.STROKE
                path.reset(); path.moveTo(0.85f, -0.7f); path.lineTo(0.85f, 0.15f); path.lineTo(-0.7f, 0.15f)
                c.drawPath(path, paint)
                path.reset(); path.moveTo(-0.15f, -0.4f); path.lineTo(-0.75f, 0.15f); path.lineTo(-0.15f, 0.7f)
                c.drawPath(path, paint)
            }
            Icon.SEARCH -> {
                paint.style = Paint.Style.STROKE
                c.drawCircle(-0.15f, -0.15f, 0.58f, paint)
                c.drawLine(0.27f, 0.27f, 0.85f, 0.85f, paint)
            }
            Icon.SEND -> {
                paint.style = Paint.Style.FILL
                path.reset(); path.moveTo(-0.9f, -0.8f); path.lineTo(0.95f, 0f); path.lineTo(-0.9f, 0.8f); path.lineTo(-0.5f, 0f); path.close()
                c.drawPath(path, paint)
            }
            Icon.ARROW_RIGHT -> {
                paint.style = Paint.Style.STROKE
                c.drawLine(-0.85f, 0f, 0.8f, 0f, paint)
                path.reset(); path.moveTo(0.2f, -0.6f); path.lineTo(0.85f, 0f); path.lineTo(0.2f, 0.6f)
                c.drawPath(path, paint)
            }
            Icon.CHECK -> {
                paint.style = Paint.Style.STROKE
                path.reset(); path.moveTo(-0.8f, 0.05f); path.lineTo(-0.25f, 0.6f); path.lineTo(0.85f, -0.6f)
                c.drawPath(path, paint)
            }
            Icon.EMOJI -> {
                paint.style = Paint.Style.STROKE
                c.drawCircle(0f, 0f, 0.85f, paint)
                paint.style = Paint.Style.FILL
                c.drawCircle(-0.3f, -0.25f, 0.1f, paint); c.drawCircle(0.3f, -0.25f, 0.1f, paint)
                paint.style = Paint.Style.STROKE
                rect.set(-0.5f, -0.25f, 0.5f, 0.5f)
                c.drawArc(rect, 25f, 130f, false, paint)
            }
            Icon.GLOBE -> {
                paint.style = Paint.Style.STROKE
                c.drawCircle(0f, 0f, 0.85f, paint)
                rect.set(-0.4f, -0.85f, 0.4f, 0.85f); c.drawOval(rect, paint)
                c.drawLine(-0.85f, 0f, 0.85f, 0f, paint)
                c.drawLine(-0.72f, -0.42f, 0.72f, -0.42f, paint); c.drawLine(-0.72f, 0.42f, 0.72f, 0.42f, paint)
            }
            Icon.MIC -> {
                paint.style = Paint.Style.STROKE
                rect.set(-0.3f, -0.9f, 0.3f, 0.2f); c.drawRoundRect(rect, 0.3f, 0.3f, paint)
                rect.set(-0.62f, -0.45f, 0.62f, 0.55f); c.drawArc(rect, 0f, 180f, false, paint)
                c.drawLine(0f, 0.55f, 0f, 0.92f, paint)
            }
            Icon.CLIPBOARD -> {
                paint.style = Paint.Style.STROKE
                rect.set(-0.65f, -0.7f, 0.65f, 0.92f); c.drawRoundRect(rect, 0.15f, 0.15f, paint)
                paint.style = Paint.Style.FILL
                rect.set(-0.32f, -0.92f, 0.32f, -0.5f); c.drawRoundRect(rect, 0.12f, 0.12f, paint)
                paint.style = Paint.Style.STROKE
                c.drawLine(-0.33f, 0.0f, 0.33f, 0.0f, paint); c.drawLine(-0.33f, 0.4f, 0.2f, 0.4f, paint)
            }
            Icon.GIF -> {
                paint.style = Paint.Style.STROKE
                rect.set(-0.95f, -0.6f, 0.95f, 0.6f); c.drawRoundRect(rect, 0.25f, 0.25f, paint)
                // Fractional font sizes round differently on some GPUs. Use strokes throughout.
                paint.strokeWidth = .106f
                rect.set(-.68f, -.31f, -.18f, .31f)
                c.drawArc(rect, 310f, -310f, false, paint)
                c.drawLine(-.18f, 0f, -.38f, 0f, paint)
                c.drawLine(.04f, -.31f, .04f, .31f, paint)
                path.reset(); path.moveTo(.69f, -.31f); path.lineTo(.32f, -.31f); path.lineTo(.32f, .31f)
                path.moveTo(.32f, -.02f); path.lineTo(.6f, -.02f); c.drawPath(path, paint)
            }
            Icon.SETTINGS -> {
                paint.style = Paint.Style.STROKE
                c.drawCircle(0f, 0f, 0.3f, paint)
                c.drawCircle(0f, 0f, 0.6f, paint)
                for (i in 0 until 8) {
                    val a = Math.toRadians(i * 45.0)
                    c.drawLine((Math.cos(a) * 0.6).toFloat(), (Math.sin(a) * 0.6).toFloat(), (Math.cos(a) * 0.9).toFloat(), (Math.sin(a) * 0.9).toFloat(), paint)
                }
            }
            Icon.GRID -> {
                paint.style = Paint.Style.FILL
                for (x in listOf(-0.5f, 0.5f)) for (y in listOf(-0.5f, 0.5f)) { rect.set(x - 0.3f, y - 0.3f, x + 0.3f, y + 0.3f); c.drawRoundRect(rect, 0.12f, 0.12f, paint) }
            }
            Icon.CLOSE -> {
                paint.style = Paint.Style.STROKE
                c.drawLine(-0.65f, -0.65f, 0.65f, 0.65f, paint); c.drawLine(0.65f, -0.65f, -0.65f, 0.65f, paint)
            }
            Icon.PIN -> {
                paint.style = Paint.Style.STROKE
                path.reset(); path.moveTo(-0.45f, -0.85f); path.lineTo(0.45f, -0.85f); path.lineTo(0.3f, -0.1f); path.lineTo(0.7f, 0.25f)
                path.lineTo(-0.7f, 0.25f); path.lineTo(-0.3f, -0.1f); path.close()
                c.drawPath(path, paint); c.drawLine(0f, 0.25f, 0f, 0.95f, paint)
            }
            Icon.PLUS -> {
                paint.style = Paint.Style.STROKE
                c.drawLine(-0.7f, 0f, 0.7f, 0f, paint); c.drawLine(0f, -0.7f, 0f, 0.7f, paint)
            }
            Icon.TRASH -> {
                paint.style = Paint.Style.STROKE
                c.drawLine(-0.8f, -0.55f, 0.8f, -0.55f, paint); c.drawLine(-0.25f, -0.55f, -0.25f, -0.85f, paint); c.drawLine(0.25f, -0.55f, 0.25f, -0.85f, paint)
                c.drawLine(-0.25f, -0.85f, 0.25f, -0.85f, paint)
                path.reset(); path.moveTo(-0.6f, -0.55f); path.lineTo(-0.5f, 0.9f); path.lineTo(0.5f, 0.9f); path.lineTo(0.6f, -0.55f)
                c.drawPath(path, paint)
            }
            Icon.ELLIPSIS -> {
                // The three dots of the Windows Phone app bar.
                paint.style = Paint.Style.FILL
                for (x in listOf(-0.62f, 0f, 0.62f)) c.drawCircle(x, 0f, 0.19f, paint)
            }
            Icon.SWAP -> {
                paint.style = Paint.Style.STROKE
                c.drawLine(-0.8f, -0.35f, 0.8f, -0.35f, paint)
                path.reset(); path.moveTo(0.3f, -0.8f); path.lineTo(0.8f, -0.35f); path.lineTo(0.3f, 0.1f); c.drawPath(path, paint)
                c.drawLine(0.8f, 0.4f, -0.8f, 0.4f, paint)
                path.reset(); path.moveTo(-0.3f, -0.05f); path.lineTo(-0.8f, 0.4f); path.lineTo(-0.3f, 0.85f); c.drawPath(path, paint)
            }
            Icon.HELP -> {
                paint.style = Paint.Style.STROKE
                c.drawCircle(0f, 0f, .86f, paint)
                paint.strokeWidth = .14f
                path.reset(); path.moveTo(-.24f, -.24f)
                path.cubicTo(-.22f, -.55f, .25f, -.56f, .25f, -.24f)
                path.cubicTo(.25f, -.04f, 0f, -.06f, 0f, .13f)
                c.drawPath(path, paint)
                paint.style = Paint.Style.FILL
                c.drawCircle(0f, .44f, .09f, paint)
            }
            Icon.TRANSLATE -> {
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = .13f
                c.drawLine(-.9f, -.58f, .26f, -.58f, paint)
                c.drawLine(-.32f, -.85f, -.32f, -.58f, paint)
                path.reset(); path.moveTo(.05f, -.58f); path.quadTo(-.08f, .07f, -.83f, .49f)
                path.moveTo(-.65f, -.29f); path.quadTo(-.48f, .07f, -.14f, .25f)
                path.moveTo(.02f, .83f); path.lineTo(.46f, -.26f); path.lineTo(.9f, .83f)
                path.moveTo(.18f, .46f); path.lineTo(.74f, .46f); c.drawPath(path, paint)
            }
            Icon.UNDO, Icon.REDO -> {
                if (icon == Icon.REDO) c.scale(-1f, 1f)
                paint.style = Paint.Style.STROKE
                path.reset(); path.moveTo(-.32f, -.8f); path.lineTo(-.85f, -.29f); path.lineTo(-.32f, .22f)
                path.moveTo(-.8f, -.29f); path.lineTo(.32f, -.29f)
                path.cubicTo(1f, -.29f, 1f, .74f, .32f, .74f); path.lineTo(-.1f, .74f)
                c.drawPath(path, paint)
            }
            Icon.SELECT_ALL -> {
                paint.style = Paint.Style.STROKE
                c.drawRect(-.36f, -.36f, .36f, .36f, paint)
                repeat(4) {
                    c.drawLine(-.84f, -.57f, -.84f, -.84f, paint)
                    c.drawLine(-.84f, -.84f, -.57f, -.84f, paint)
                    c.drawLine(-.09f, -.84f, .09f, -.84f, paint)
                    c.rotate(90f)
                }
            }
            Icon.CUT -> {
                paint.style = Paint.Style.STROKE
                for (sign in intArrayOf(-1, 1)) {
                    c.drawCircle(sign * .47f, .56f, .28f, paint)
                    c.drawLine(sign * .29f, .34f, -sign * .72f, -.84f, paint)
                }
            }
            Icon.PASTE -> {
                paint.style = Paint.Style.STROKE
                rect.set(-.69f, -.72f, .69f, .88f)
                c.drawRoundRect(rect, .16f, .16f, paint)
                paint.style = Paint.Style.FILL
                rect.set(-.34f, -.92f, .34f, -.5f)
                c.drawRoundRect(rect, .1f, .1f, paint)
                c.drawLine(0f, -.18f, 0f, .49f, paint)
                c.drawLine(-.29f, .22f, 0f, .51f, paint); c.drawLine(.29f, .22f, 0f, .51f, paint)
            }
            Icon.COPY -> {
                paint.style = Paint.Style.STROKE
                rect.set(-0.35f, -0.35f, 0.85f, 0.85f); c.drawRoundRect(rect, 0.12f, 0.12f, paint)
                path.reset(); path.moveTo(-0.55f, 0.35f); path.lineTo(-0.85f, 0.35f); path.lineTo(-0.85f, -0.85f); path.lineTo(0.35f, -0.85f); path.lineTo(0.35f, -0.55f)
                c.drawPath(path, paint)
            }
            Icon.CHEVRON_LEFT -> {
                paint.style = Paint.Style.STROKE
                path.reset(); path.moveTo(0.35f, -0.75f); path.lineTo(-0.4f, 0f); path.lineTo(0.35f, 0.75f); c.drawPath(path, paint)
            }
            Icon.CHEVRON_RIGHT -> {
                paint.style = Paint.Style.STROKE
                path.reset(); path.moveTo(-0.35f, -0.75f); path.lineTo(0.4f, 0f); path.lineTo(-0.35f, 0.75f); c.drawPath(path, paint)
            }
            Icon.EDIT -> {
                paint.style = Paint.Style.STROKE
                path.reset(); path.moveTo(-0.8f, 0.85f); path.lineTo(-0.8f, 0.4f); path.lineTo(0.45f, -0.85f); path.lineTo(0.9f, -0.4f); path.lineTo(-0.35f, 0.85f); path.close()
                c.drawPath(path, paint)
                c.drawLine(0.1f, -0.5f, 0.55f, -0.05f, paint)
            }
            Icon.STAR -> {
                paint.style = Paint.Style.STROKE
                path.reset()
                for (i in 0 until 10) {
                    val r = if (i % 2 == 0) 0.92f else 0.4f
                    val a = Math.toRadians(-90.0 + i * 36.0)
                    val x = (Math.cos(a) * r).toFloat(); val y = (Math.sin(a) * r).toFloat()
                    if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                }
                path.close(); c.drawPath(path, paint)
            }
            Icon.HISTORY -> {
                paint.style = Paint.Style.STROKE
                c.drawCircle(0f, 0f, 0.82f, paint)
                path.reset(); path.moveTo(0f, -0.45f); path.lineTo(0f, 0f); path.lineTo(0.4f, 0.25f); c.drawPath(path, paint)
            }
            Icon.FILTER -> {
                paint.style = Paint.Style.STROKE
                c.drawLine(-0.85f, -0.5f, 0.85f, -0.5f, paint); c.drawLine(-0.55f, 0f, 0.55f, 0f, paint); c.drawLine(-0.25f, 0.5f, 0.25f, 0.5f, paint)
            }
            Icon.IMAGE -> {
                paint.style = Paint.Style.STROKE
                rect.set(-0.9f, -0.7f, 0.9f, 0.7f); c.drawRoundRect(rect, 0.15f, 0.15f, paint)
                path.reset(); path.moveTo(-0.9f, 0.5f); path.lineTo(-0.3f, -0.1f); path.lineTo(0.1f, 0.3f); path.lineTo(0.4f, 0f); path.lineTo(0.9f, 0.5f)
                c.drawPath(path, paint)
                c.drawCircle(0.45f, -0.35f, 0.12f, paint)
            }
        }
        c.restore()
        paint.style = oldStyle; paint.strokeWidth = oldStroke; paint.strokeCap = oldCap; paint.strokeJoin = oldJoin
    }
}
