package com.metrowin.keyboard.ui

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import com.metrowin.keyboard.R
import com.metrowin.keyboard.theme.KeyboardColors

/** A chooser in the key area. It never opens a second window or changes the editor's insets. */
internal class LanguagePicker(
    context: Context, private val keys: View, c: KeyboardColors, title: String,
    choices: List<Pair<String, String>>, current: String, onClose: () -> Unit,
    onChoose: (String) -> Unit
) : LinearLayout(context) {
    private fun px(value: Int) = context.dp(value.toFloat()).toInt()

    init {
        orientation = VERTICAL
        isClickable = true
        setBackgroundColor(c.panelTint)
        val header = LinearLayout(context)
        header.addView(TextView(context).apply {
            text = title
            gravity = Gravity.CENTER_VERTICAL
            setPaddingRelative(px(16), 0, 0, 0)
            setTextColor(c.text)
            textSize = if (c.fluent) 17f else 20f
            typeface = Fonts.regular(context)
            isSingleLine = true
        }, LayoutParams(0, MATCH_PARENT, 1f))
        header.addView(IconButton(context, Icon.CLOSE).apply {
            colors = c
            contentDescription = context.getString(android.R.string.cancel)
            onClick = onClose
        }, LayoutParams(px(48), MATCH_PARENT))
        addView(header, LayoutParams(MATCH_PARENT, px(48)))
        val list = LinearLayout(context).apply { orientation = VERTICAL }
        val scroll = ScrollView(context).apply { addView(list) }
        addView(scroll, LayoutParams(MATCH_PARENT, 0, 1f))
        for ((id, name) in choices) {
            val selected = id == current
            val item = object : androidx.appcompat.widget.AppCompatTextView(context) {
                private val ink = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                    color = if (c.fluent) c.accentInk else c.onAccent
                }
                override fun onDraw(canvas: android.graphics.Canvas) {
                    super.onDraw(canvas)
                    if (!isSelected) return
                    val inset = context.dp(24f)
                    val x = if (layoutDirection == LAYOUT_DIRECTION_RTL) inset else width - inset
                    Icons.draw(canvas, Icon.CHECK, x, height / 2f, context.dp(18f), ink)
                }
            }.apply {
                text = name
                textSize = 16f
                typeface = Fonts.regular(context)
                isSelected = selected
                isFocusable = true
                gravity = Gravity.CENTER_VERTICAL
                minHeight = px(48)
                setPaddingRelative(px(14), px(6), px(if (selected) 48 else 14), px(6))
                setTextColor(if (selected && !c.fluent) c.onAccent else c.text)
                val base = GradientDrawable().apply {
                    cornerRadius = if (c.fluent) context.dp(9f) else 0f
                    setColor(if (selected && !c.fluent) c.accent else if (selected) c.special else c.key)
                    if (selected && c.fluent) setStroke(px(1), c.accentInk)
                }
                background = android.graphics.drawable.RippleDrawable(
                    android.content.res.ColorStateList.valueOf((c.text and 0xffffff) or 0x30000000), base, null)
                setOnClickListener { onChoose(id) }
            }
            list.addView(item, LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply {
                setMargins(px(8), 0, px(8), px(4))
            })
            if (selected) scroll.post { scroll.scrollTo(0, (item.bottom - scroll.height).coerceAtLeast(0)) }
        }
        if (!c.highContrast && ValueAnimator.areAnimatorsEnabled()) {
            list.translationY = context.dp(10f)
            list.animate().translationY(0f).setDuration(150).start()
        }
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        // The keyboard is measured first by the parent FrameLayout.
        super.onMeasure(widthMeasureSpec, MeasureSpec.makeMeasureSpec(keys.measuredHeight, MeasureSpec.EXACTLY))
    }
}
