package com.metrowin.keyboard.ui

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.view.accessibility.AccessibilityNodeInfo
import com.metrowin.keyboard.theme.ColorMath
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import com.metrowin.keyboard.R
import com.metrowin.keyboard.theme.KeyboardColors

/** One button of the panel: [id] is what the keyboard is told, [label] what is written on it, [repeat] whether holding it repeats it. */
class PanelAction(val id: String, val label: String, val repeat: Boolean = false)

/**
 * The editing panel: two pages of big flat buttons. "Edit" has what a text needs (undo, select, cut and paste, arrows, words, case);
 * "Quick" has the switches that are wanted while typing (autocorrect, private typing, one hand, what applies to this app only).
 */
class EditPanel(context: Context) : LinearLayout(context) {
    interface Listener {
        fun onBack()
        fun onAction(id: String)
        /** Whether a switch is on; null for a plain button. */
        fun stateOf(id: String): Boolean?
        /** The text a button should show now (for buttons that cycle), or null for its own label. */
        fun labelOf(id: String): String?
    }

    var listener: Listener? = null
    private var colors: KeyboardColors? = null
    private var page = 0
    private val back = IconButton(context, null, "ABC")
    private val clips = IconButton(context, Icon.CLIPBOARD).apply {
        contentDescription = context.getString(R.string.screen_clipboard)
        tooltipText = contentDescription
        onClick = { listener?.onAction("clipboard") }
    }
    private val tabEdit = IconButton(context, null, context.getString(R.string.edit_tab_edit))
    private val tabQuick = IconButton(context, null, context.getString(R.string.edit_tab_quick))
    private val body = LinearLayout(context).apply { orientation = VERTICAL }
    private val scroll = ScrollView(context).apply {
        isVerticalFadingEdgeEnabled = false
        isVerticalScrollBarEnabled = true
        addView(body)
    }
    private var available = 0f
    private val tiles = ArrayList<Pair<PanelAction, Tile>>()

    private val editActions = listOf(
        PanelAction("undo", s(R.string.ed_undo)), PanelAction("redo", s(R.string.ed_redo)), PanelAction("selectAll", s(R.string.ed_select_all)), PanelAction("selectWord", s(R.string.ed_select_word)),
        PanelAction("selectLine", s(R.string.ed_select_line)), PanelAction("cut", s(R.string.ed_cut)), PanelAction("copy", s(R.string.ed_copy)), PanelAction("paste", s(R.string.ed_paste)),
        PanelAction("pastePlain", s(R.string.ed_paste_plain)), PanelAction("case", s(R.string.ed_case)), PanelAction("delWord", s(R.string.ed_del_word), true), PanelAction("delLine", s(R.string.ed_del_line)),
        PanelAction("restore", s(R.string.edit_restore_short)), PanelAction("spell", s(R.string.edit_spell_short)), PanelAction("up", "▲", true), PanelAction("down", "▼", true),
        PanelAction("left", "◀", true), PanelAction("right", "▶", true), PanelAction("wordLeft", s(R.string.ed_word_left), true), PanelAction("wordRight", s(R.string.ed_word_right), true),
        PanelAction("home", s(R.string.ed_home)), PanelAction("end", s(R.string.ed_end)), PanelAction("docStart", s(R.string.ed_doc_start)), PanelAction("docEnd", s(R.string.ed_doc_end)),
        PanelAction("tab", "Tab"), PanelAction("esc", "Esc"), PanelAction("ctrl", "Ctrl"), PanelAction("alt", "Alt"),
    )
    private val quickActions = listOf(
        PanelAction("autocorrect", s(R.string.q_autocorrect)), PanelAction("suggestions", s(R.string.q_suggestions)), PanelAction("incognito", s(R.string.edit_incognito)), PanelAction("oneHand", s(R.string.q_one_hand)),
        PanelAction("translateLive", s(R.string.q_translate_live)), PanelAction("profile", s(R.string.q_profile)), PanelAction("appNoSuggest", s(R.string.q_app_no_suggest)),
        PanelAction("appNoAutocorrect", s(R.string.q_app_no_autocorrect)), PanelAction("appPrivate", s(R.string.q_app_private)), PanelAction("appNoClip", s(R.string.q_app_no_clip)), PanelAction("appGifLink", s(R.string.q_app_gif_link)),
        PanelAction("appHeight", s(R.string.q_app_height)), PanelAction("settings", s(R.string.st_settings)),
    )

    private fun s(id: Int) = context.getString(id)

    init {
        orientation = VERTICAL
        val top = LinearLayout(context).apply { orientation = HORIZONTAL }
        back.contentDescription = s(R.string.edit_keyboard)
        tabEdit.contentDescription = tabEdit.text
        tabQuick.contentDescription = tabQuick.text
        top.addView(back, LayoutParams(dp(64f).toInt(), ViewGroup.LayoutParams.MATCH_PARENT))
        top.addView(tabEdit, LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f))
        top.addView(tabQuick, LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f))
        top.addView(clips, LayoutParams(dp(48f).toInt(), ViewGroup.LayoutParams.MATCH_PARENT))
        addView(top, LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(44f).toInt()))
        addView(scroll, LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))
        back.onClick = { listener?.onBack() }
        tabEdit.onClick = { show(0) }
        tabQuick.onClick = { show(1) }
    }

    fun setColors(c: KeyboardColors) {
        if (colors == c) return
        colors = c
        setBackgroundColor(c.panelTint)
        getChildAt(0).background = c.surface(c.stripTint)
        listOf(back, clips, tabEdit, tabQuick).forEach { it.colors = c; it.invalidate() }
        build()
    }

    fun open() { show(0) }

    fun refresh() = tiles.forEach { (a, v) -> style(a, v) }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        // Fold/unfold and one-handed mode can change width without changing the configuration.
        val room = (MeasureSpec.getSize(widthMeasureSpec) / dp(1) - 16f) /
            resources.configuration.fontScale.coerceAtLeast(1f)
        if (available != room) {
            available = room
            build()
        }
        super.onMeasure(widthMeasureSpec, heightMeasureSpec)
    }

    private fun show(p: Int) {
        page = p
        scroll.scrollTo(0, 0)
        build()
    }

    private val symbols = mapOf("undo" to Icon.UNDO, "redo" to Icon.REDO, "cut" to Icon.CUT,
        "copy" to Icon.COPY, "paste" to Icon.PASTE)
    private val directions = mapOf("left" to R.string.edit_left, "right" to R.string.edit_right,
        "up" to R.string.edit_up, "down" to R.string.edit_down)
    private val cycles = setOf("profile", "appHeight", "oneHand")

    private inner class Tile(val action: PanelAction) : androidx.appcompat.widget.AppCompatTextView(this@EditPanel.context) {
        private val ink = Paint(Paint.ANTI_ALIAS_FLAG)
        private val symbol = symbols[action.id]
        private val cycle = action.id in cycles
        var checked: Boolean? = null

        init {
            val quick = page == 1
            gravity = if (quick) Gravity.START or Gravity.CENTER_VERTICAL else Gravity.CENTER
            typeface = Fonts.regular(context)
            textSize = when {
                action.id in directions -> 17f
                symbol != null -> 12f
                else -> 14f
            }
            minHeight = dp(if (quick) 54 else 48).toInt()
            val side = dp(if (quick) 10 else 4).toInt()
            setPaddingRelative(side, dp(if (symbol != null) 29 else 8).toInt(),
                if (quick) dp(if (cycle || action.id == "settings") 29 else 43).toInt() else side,
                dp(if (symbol != null) 5 else 8).toInt())
            quickBreaks()
            isFocusable = true
        }

        override fun onInitializeAccessibilityNodeInfo(info: AccessibilityNodeInfo) {
            super.onInitializeAccessibilityNodeInfo(info)
            checked?.let {
                info.className = "android.widget.Switch"
                info.isCheckable = true
                info.isChecked = it
            }
        }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val c = colors ?: return
            ink.color = currentTextColor
            if (symbol != null) Icons.draw(canvas, symbol, width / 2f,
                (height - layout.height + dp(5)) / 2f, dp(19), ink)
            if (page != 1) return
            val rtl = layoutDirection == LAYOUT_DIRECTION_RTL
            val y = height / 2f
            val on = checked
            if (on == null) {
                val x = if (rtl) dp(15) else width - dp(15)
                Icons.draw(canvas, if (rtl) Icon.CHEVRON_LEFT else Icon.CHEVRON_RIGHT, x, y, dp(14), ink)
                return
            }
            val x = if (rtl) dp(23) else width - dp(23)
            val r = if (c.fluent) dp(8) else 0f
            ink.color = if (on) c.accent else ColorMath.withAlpha(c.text, if (c.highContrast) 145 else 60)
            canvas.drawRoundRect(x-dp(14), y-dp(8), x+dp(14), y+dp(8), r, r, ink)
            val knob = x + if (on != rtl) dp(6) else -dp(6)
            ink.color = if (on) c.onAccent else c.text
            canvas.drawRoundRect(knob-dp(5), y-dp(5), knob+dp(5), y+dp(5), r, r, ink)
        }
    }

    private fun style(a: PanelAction, v: Tile) {
        val c = colors ?: return
        val on = listener?.stateOf(a.id)
        val active = on == true && page == 0
        v.checked = if (a.id in cycles) null else on
        v.text = listener?.labelOf(a.id) ?: a.label
        v.contentDescription = when (a.id) {
            "incognito" -> s(R.string.q_incognito)
            "spell" -> s(R.string.ed_spell)
            "restore" -> s(R.string.ed_restore)
            else -> directions[a.id]?.let(::s) ?: v.text
        }
        if (v.contentDescription != v.text) v.tooltipText = v.contentDescription
        v.background = c.surface(if (active) c.accent else c.tileTint).apply {
            cornerRadius = if (c.fluent) dp(9) else dp(1)
            if (c.highContrast || c.fluent || on == true) setStroke(dp(1).toInt().coerceAtLeast(1),
                when { c.highContrast -> c.text; on == true -> c.accentInk; else -> c.stroke })
        }
        v.setTextColor(if (active) c.onAccent else c.text)
    }

    private fun build() {
        val c = colors ?: return
        tabEdit.highlighted = page == 0
        tabQuick.highlighted = page == 1
        for (tab in listOf(tabEdit, tabQuick)) {
            tab.isSelected = tab.highlighted
            tab.invalidate()
        }
        body.removeAllViews()
        tiles.clear()
        val gap = dp(3).toInt()
        body.setPadding(dp(5).toInt(), gap, dp(8).toInt(), dp(8).toInt())
        val actions = (if (page == 0) editActions else quickActions).associateBy { it.id }
        fun heading(res: Int) {
            body.addView(TextView(context).apply {
                text = s(res)
                typeface = Fonts.semibold(context)
                textSize = 13f
                setTextColor(c.accentInk)
                setPaddingRelative(dp(6).toInt(), dp(10).toInt(), dp(6).toInt(), dp(4).toInt())
                if (android.os.Build.VERSION.SDK_INT >= 28) isAccessibilityHeading = true
            }, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))
        }
        fun group(minWidth: Int, vararg ids: String) {
            val capacity = (available / minWidth).toInt().coerceIn(1, ids.size)
            val count = if (ids.size == 4 && capacity == 3) 2 else capacity
            // Balance the last two rows instead of leaving one orphaned control.
            val rows = (ids.size + count - 1) / count
            var at = 0
            for (remaining in rows downTo 1) {
                val row = LinearLayout(context).apply { isBaselineAligned = false }
                repeat((ids.size - at + remaining - 1) / remaining) {
                    val a = actions.getValue(ids[at++])
                    val v = Tile(a)
                    style(a, v)
                    attach(v, a)
                    tiles += a to v
                    row.addView(v, LayoutParams(0, LayoutParams.MATCH_PARENT, 1f).apply {
                        setMargins(gap, gap, gap, gap)
                    })
                }
                body.addView(row, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))
            }
        }
        if (page == 0) {
            group(57, "undo", "redo", "cut", "copy", "paste")
            group(94, "selectAll", "selectWord", "selectLine")
            group(94, "pastePlain", "case", "spell")
            group(94, "delWord", "delLine", "restore")
            heading(R.string.edit_movement)
            group(52, "left", "up", "down", "right")
            group(96, "wordLeft", "wordRight")
            group(82, "home", "end", "docStart", "docEnd")
            group(56, "tab", "esc", "ctrl", "alt")
        } else {
            group(150, "autocorrect", "suggestions", "incognito", "translateLive", "oneHand", "profile")
            heading(R.string.q_this_app)
            group(150, "appNoSuggest", "appNoAutocorrect", "appPrivate", "appNoClip", "appGifLink", "appHeight")
            group(150, "settings")
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun attach(v: Tile, a: PanelAction) {
        v.setOnClickListener { listener?.onAction(a.id); refresh() }
        if (!a.repeat) {
            v.setOnTouchListener { _, e ->
                v.alpha = if (e.actionMasked == MotionEvent.ACTION_DOWN) .72f else 1f
                false
            }
            return
        }
        var repeated = false
        val again = object : Runnable {
            override fun run() {
                if (!v.isPressed || !v.isShown) return
                repeated = true
                listener?.onAction(a.id)
                v.postDelayed(this, 60)
            }
        }
        fun stop() {
            v.removeCallbacks(again)
            v.isPressed = false
            v.alpha = 1f
        }
        v.addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener {
            override fun onViewAttachedToWindow(view: View) = Unit
            override fun onViewDetachedFromWindow(view: View) = stop()
        })
        v.setOnTouchListener { _, e ->
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    repeated = false
                    v.isPressed = true
                    v.alpha = .72f
                    v.postDelayed(again, 380)
                }
                MotionEvent.ACTION_MOVE -> if (e.x !in 0f..v.width.toFloat() || e.y !in 0f..v.height.toFloat()) stop()
                MotionEvent.ACTION_UP -> {
                    val tap = v.isPressed && !repeated
                    stop()
                    if (tap) v.performClick()
                }
                MotionEvent.ACTION_CANCEL -> stop()
            }
            true
        }
    }
}
