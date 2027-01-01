package com.metrowin.keyboard.ui

import android.os.Handler
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.TextView
import com.metrowin.keyboard.R
import com.metrowin.keyboard.engine.JaCandidate
import com.metrowin.keyboard.engine.JaPhrases
import com.metrowin.keyboard.theme.KeyboardColors
import java.util.concurrent.Executor
import kotlin.math.roundToInt

/** A draft stays in this preview until the user explicitly accepts the entire sentence. */
internal class JapanesePhraseEditor(
    private val row: LinearLayout,
    private val host: FrameLayout,
    private val keys: View,
    private val palette: KeyboardColors,
    private val worker: Executor,
    private val main: Handler,
    private val current: () -> Boolean,
    private val cancel: () -> Unit,
    private val commit: (JaPhrases) -> Unit
) {
    private val ctx = row.context
    private val parent = row.parent as LinearLayout
    private val full = ViewGroup.LayoutParams.MATCH_PARENT
    private val wrap = ViewGroup.LayoutParams.WRAP_CONTENT
    private val touch = ctx.dp(48f).roundToInt()
    private val pad = ctx.dp(12f).roundToInt()
    private val chips = LinearLayout(ctx)
    private val preview = HorizontalScrollView(ctx).apply {
        setBackgroundColor(palette.stripTint)
        addView(chips, FrameLayout.LayoutParams(wrap, full))
        isHorizontalScrollBarEnabled = false
    }
    private val body = object : LinearLayout(ctx) {
        override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
            super.onMeasure(widthMeasureSpec, MeasureSpec.makeMeasureSpec(keys.measuredHeight, MeasureSpec.EXACTLY))
        }
    }
    private val controls = LinearLayout(ctx)
    private val reading = TextView(ctx).apply {
        gravity = Gravity.CENTER
        setTextColor(palette.text)
        textSize = 16f
        setSingleLine()
        ellipsize = android.text.TextUtils.TruncateAt.END
    }
    private fun control(label: String, description: Int, action: () -> Unit): TextView {
        val button = TextView(ctx).apply {
            text = label
            gravity = Gravity.CENTER
            textSize = 17f
            setTextColor(palette.text)
            contentDescription = ctx.getString(description)
            setOnClickListener { if (current()) action() }
        }
        controls.addView(button, LinearLayout.LayoutParams(touch, full))
        return button
    }

    internal val discard = control(ctx.getString(R.string.ja_cancel_phrases), R.string.ja_cancel_description, cancel)
    internal val shorter = control("−", R.string.ja_shorten) { move(-1) }
    init { controls.addView(reading, LinearLayout.LayoutParams(0, full, 1f)) }
    internal val longer = control("+", R.string.ja_extend) { move(1) }
    internal val confirm = control(ctx.getString(R.string.ja_confirm_phrases), R.string.ja_confirm_description) {
        if (!busy) draft?.let(commit)
    }
    internal var draft: JaPhrases? = null
        private set
    internal var choices: JapaneseCandidatePanel? = null
        private set
    @Volatile private var revision = 0
    private var busy = false

    fun open(initial: () -> JaPhrases?) {
        val height = row.height.takeIf { it > 0 } ?: touch
        row.visibility = View.GONE
        parent.addView(preview, 0, LinearLayout.LayoutParams(full, height))
        body.orientation = LinearLayout.VERTICAL
        body.setBackgroundColor(palette.panelTint)
        body.isClickable = true
        controls.setBackgroundColor(palette.stripTint)
        confirm.setBackgroundColor(palette.accent)
        confirm.setTextColor(palette.onAccent)
        body.addView(controls, LinearLayout.LayoutParams(full, touch))
        host.addView(body, FrameLayout.LayoutParams(full, full))
        request(initial)
    }

    fun close() {
        revision++
        parent.removeView(preview)
        row.visibility = View.VISIBLE
        host.removeView(body)
        draft = null
        choices = null
    }

    internal fun select(index: Int) {
        val old = draft ?: return
        if (!busy && current() && index in old.parts.indices && index != old.selected) request { old.select(index) }
    }

    private fun move(delta: Int) {
        val old = draft ?: return
        if (!busy && old.canMove(delta)) request { old.move(delta) }
    }

    private fun enable(v: View, on: Boolean) {
        v.isEnabled = on
        v.alpha = if (on) 1f else 0.35f
    }

    private fun request(next: () -> JaPhrases?) {
        val id = ++revision
        busy = true
        enable(shorter, false)
        enable(longer, false)
        enable(confirm, false)
        reading.setText(R.string.ja_phrase_loading)
        choices?.let { body.removeView(it) }
        choices = null
        worker.execute {
            if (id != revision) return@execute
            val state = next()
            val options = state?.choices().orEmpty()
            main.post {
                if (id != revision || !current()) return@post
                if (state == null) { cancel(); return@post }
                busy = false
                render(state, options)
            }
        }
    }

    private fun render(state: JaPhrases, options: List<String>) {
        draft = state
        reading.text = state.kana
        enable(shorter, state.canMove(-1))
        enable(longer, state.canMove(1))
        enable(confirm, true)
        chips.removeAllViews()
        state.parts.forEachIndexed { i, part ->
            val selected = i == state.selected
            val chip = TextView(ctx).apply {
                text = part.text
                textSize = 18f
                gravity = Gravity.CENTER
                minimumWidth = touch
                setSingleLine()
                setPadding(pad, 0, pad, 0)
                isSelected = selected
                background = android.graphics.drawable.GradientDrawable().apply {
                    setColor(if (selected) palette.accent else palette.key)
                    cornerRadius = ctx.dp(palette.cornerDp)
                }
                setTextColor(if (selected) palette.onAccent else palette.text)
                setOnClickListener { if (draft === state) select(i) }
            }
            chips.addView(chip, LinearLayout.LayoutParams(wrap, full).apply { rightMargin = 2 })
            if (selected) chip.post {
                if (draft === state) preview.scrollTo((chip.left - (preview.width - chip.width).coerceAtLeast(0) / 2).coerceAtLeast(0), 0)
            }
        }
        choices?.let { body.removeView(it) }
        val grid = JapaneseCandidatePanel(ctx, null, palette) { option ->
            if (!busy && current() && draft === state && option.text != state.active.text) {
                val changed = state.choose(option.text)
                render(changed, listOf(option.text) + options.filterNot { it == option.text })
            }
        }
        grid.append(options.map { JaCandidate(it, state.kana.length) })
        choices = grid
        body.addView(grid, LinearLayout.LayoutParams(full, 0, 1f))
    }
}
