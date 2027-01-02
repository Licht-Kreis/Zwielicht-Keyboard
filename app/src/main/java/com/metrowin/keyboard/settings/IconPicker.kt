package com.metrowin.keyboard.settings

import android.app.Dialog
import android.os.Bundle
import android.view.Gravity
import android.view.ViewGroup.LayoutParams.*
import android.widget.*
import androidx.appcompat.app.AlertDialog
import androidx.fragment.app.DialogFragment
import com.metrowin.keyboard.R
import com.metrowin.keyboard.ui.Fonts
import com.metrowin.keyboard.ui.dp

class IconPicker : DialogFragment() {
    private var choice = ""

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putString("choice", choice)
        super.onSaveInstanceState(outState)
    }

    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        val c = requireContext()
        val icons = LauncherIcons(c)
        val palette = SurfaceUi.palette(c)
        val saved = savedInstanceState?.getString("choice")
        var selected = launcherIcons.find { it.alias == saved } ?: icons.current()
        choice = selected.alias
        fun px(n: Int) = c.dp(n.toFloat()).toInt()
        val gap = px(4)
        val body = LinearLayout(c).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(px(12), gap, px(12), px(12))
        }
        val scroll = ScrollView(c).apply { addView(body) }
        val cards = mutableMapOf<LauncherIcon, LinearLayout>()
        fun update() {
            for ((icon, card) in cards) {
                card.isSelected = icon == selected
                card.background = SurfaceUi.card(c, palette, radius = if (palette.fluent) 12f else 0f, active = card.isSelected)
                (card.getChildAt(1) as TextView).apply {
                    text = (if (card.isSelected) "✓ " else "") + getString(icon.title)
                    setTextColor(if (card.isSelected) palette.accentInk else palette.text)
                }
            }
        }
        fun populate(columns: Int) {
            body.removeAllViews()
            cards.clear()
            body.addView(TextView(c).apply {
                setText(R.string.launcher_hint)
                setTextColor(palette.subtle)
                setPadding(gap, gap, gap, gap)
                textSize = 13f
            })
            for ((group, items) in launcherIcons.groupBy { it.group }) {
                body.addView(TextView(c).apply {
                    setText(group)
                    typeface = Fonts.semibold(c)
                    setTextColor(palette.accentInk)
                    textSize = 15f
                    setPadding(gap, px(12), gap, gap)
                    isFocusable = false
                    androidx.core.view.ViewCompat.setAccessibilityHeading(this, true)
                })
                for (chunk in items.chunked(columns)) {
                    val row = LinearLayout(c).apply {
                        weightSum = columns.toFloat()
                        isBaselineAligned = false
                    }
                    body.addView(row, MATCH_PARENT, WRAP_CONTENT)
                    for (icon in chunk) {
                        val card = LinearLayout(c).apply {
                            orientation = LinearLayout.VERTICAL
                            gravity = Gravity.CENTER
                            setPadding(gap, px(10), gap, px(8))
                            contentDescription = icon.description(c)
                            isFocusable = true
                            addView(ImageView(c).apply { setImageResource(icon.image) }, px(52), px(52))
                            addView(TextView(c).apply {
                                gravity = Gravity.CENTER
                                textSize = 13f
                                setPadding(0, gap, 0, 0)
                            }, MATCH_PARENT, WRAP_CONTENT)
                            setOnClickListener {
                                selected = icon
                                choice = icon.alias
                                update()
                            }
                        }
                        cards[icon] = card
                        row.addView(card, LinearLayout.LayoutParams(0, MATCH_PARENT, 1f).apply {
                            setMargins(gap, gap, gap, gap)
                        })
                    }
                }
            }
            update()
        }
        var columns = 3
        populate(columns)
        scroll.addOnLayoutChangeListener { _, left, _, right, _, _, _, _, _ ->
            val minWidth = px(90) * resources.configuration.fontScale.coerceAtLeast(1f)
            val count = ((right - left - px(24)) / minWidth).toInt().coerceIn(1, 5)
            if (count != columns) {
                columns = count
                scroll.post { if (isAdded) populate(columns) }
            }
        }
        return AlertDialog.Builder(c).setTitle(R.string.launcher_title).setView(scroll)
            .setNegativeButton(android.R.string.cancel, null)
            .setPositiveButton(R.string.launcher_apply) { _, _ ->
                if (!icons.select(selected)) Toast.makeText(c, R.string.launcher_failed, Toast.LENGTH_LONG).show()
                (parentFragment as? AppearanceFragment)?.refreshIcon()
            }.create()
    }
}
