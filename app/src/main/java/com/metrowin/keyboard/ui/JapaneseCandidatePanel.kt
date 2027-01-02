package com.metrowin.keyboard.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.StateListDrawable
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.ScrollView
import android.widget.TextView
import com.metrowin.keyboard.engine.JaCandidate
import com.metrowin.keyboard.theme.KeyboardColors
import kotlin.math.roundToInt

/** A separate accessible button keeps the user's quick action available. */
internal class JapaneseExpandButton(context: Context) : View(context) {
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeCap = Paint.Cap.ROUND }
    var colors: KeyboardColors? = null
        set(value) { field = value; invalidate() }

    override fun onDraw(canvas: Canvas) {
        val c = colors ?: return
        canvas.drawColor(if (isPressed) c.keyPressed else c.stripTint)
        line.color = if (isSelected) c.accentInk else c.text
        line.strokeWidth = 2f * resources.displayMetrics.density
        val x = width / 2f
        val y = height / 2f
        val r = minOf(width, height) * 0.16f
        val d = if (isSelected) -r / 2 else r / 2
        canvas.drawLine(x - r, y - d, x, y + d, line)
        canvas.drawLine(x, y + d, x + r, y - d, line)
    }
}

/** Only created on demand. The invisible keyboard still determines the IME window height. */
internal class JapaneseCandidatePanel(
    context: Context,
    private val keys: View?,
    private val colors: KeyboardColors,
    private val pick: (JaCandidate) -> Unit
) : ScrollView(context) {
    // Resolve panel dimensions outside the nested View and Drawable receivers.
    private val cellHeightPx = dp(48).roundToInt()
    private val horizontalPaddingPx = dp(10).roundToInt()
    private val verticalPaddingPx = dp(6).roundToInt()
    private val tileRadiusPx = dp(colors.cornerDp)
    private val grid = CandidateGrid(context)
    private val seen = HashSet<Pair<String, Int>>()

    init {
        setBackgroundColor(colors.panelTint)
        addView(grid, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))
        isClickable = true
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val height = keys?.let { MeasureSpec.makeMeasureSpec(it.measuredHeight, MeasureSpec.EXACTLY) }
        super.onMeasure(widthMeasureSpec, height ?: heightMeasureSpec)
    }

    /** Append without replacing the targets already under a finger. */
    fun append(items: List<JaCandidate>) {
        for (item in items) {
            if (seen.size >= LIMIT || !seen.add(item.text to item.span)) continue
            val first = seen.size == 1
            val cell = TextView(context).apply {
                text = item.text
                textSize = 18f
                gravity = Gravity.CENTER
                minimumHeight = cellHeightPx
                setPadding(horizontalPaddingPx, verticalPaddingPx, horizontalPaddingPx, verticalPaddingPx)
                setTextColor(if (first) colors.onAccent else colors.text)
                fun tile(color: Int) = GradientDrawable().apply {
                    setColor(color)
                    setCornerRadius(tileRadiusPx)
                }
                background = StateListDrawable().apply {
                    addState(intArrayOf(android.R.attr.state_pressed), tile(if (first) colors.accent else colors.keyPressed))
                    addState(intArrayOf(), tile(if (first) colors.accent else colors.key))
                }
                setOnClickListener { pick(item) }
            }
            grid.addView(cell, ViewGroup.LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT))
        }
    }

    companion object {
        const val LIMIT = 48
    }
}

/** Short readings share a row. Longer candidates take multiple columns and wrap at the viewport. */
internal class CandidateGrid(context: Context) : ViewGroup(context) {
    private val gap = (3 * resources.displayMetrics.density).roundToInt().coerceAtLeast(1)
    private val cellWidth = (90 * resources.displayMetrics.density).roundToInt().coerceAtLeast(1)
    private var positions = IntArray(0)

    override fun onViewAdded(child: View) {
        super.onViewAdded(child)
        if (positions.size < childCount * 2) {
            positions = positions.copyOf(maxOf(16, positions.size * 2, childCount * 2))
        }
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val w = MeasureSpec.getSize(widthMeasureSpec)
        val usable = (w - gap).coerceAtLeast(1)
        val columns = (usable / cellWidth).coerceIn(1, 12)
        var col = 0
        var y = gap
        var rowHeight = 0
        val free = MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED)
        for (i in 0 until childCount) {
            val cell = getChildAt(i)
            cell.measure(MeasureSpec.makeMeasureSpec(usable, MeasureSpec.AT_MOST), free)
            val span = (((cell.measuredWidth + gap) * columns + usable - 1) / usable).coerceIn(1, columns)
            if (col + span > columns) {
                y += rowHeight + gap
                rowHeight = 0
                col = 0
            }
            val left = gap + col * usable / columns
            val right = (col + span) * usable / columns
            cell.measure(MeasureSpec.makeMeasureSpec((right - left).coerceAtLeast(1), MeasureSpec.EXACTLY), free)
            positions[i * 2] = left
            positions[i * 2 + 1] = y
            rowHeight = maxOf(rowHeight, cell.measuredHeight)
            col += span
        }
        setMeasuredDimension(w, resolveSize(y + rowHeight + gap, heightMeasureSpec))
    }

    override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) {
        for (i in 0 until childCount) {
            val cell = getChildAt(i)
            val x = positions[2 * i]
            val y = positions[2 * i + 1]
            cell.layout(x, y, x + cell.measuredWidth, y + cell.measuredHeight)
        }
    }
}
