package com.metrowin.keyboard.settings

import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Paint
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.view.inputmethod.InputMethodManager
import android.widget.LinearLayout
import android.widget.LinearLayout.LayoutParams as LineParams
import android.widget.ScrollView
import android.widget.TextView
import com.metrowin.keyboard.K
import com.metrowin.keyboard.KeyboardApp
import com.metrowin.keyboard.R
import com.metrowin.keyboard.theme.ColorMath
import com.metrowin.keyboard.tutorial.Tutorial
import com.metrowin.keyboard.ui.*

/** A scrollable dashboard, with two independent columns of groups on a wide display. */
internal class FluentHome(private val c: Context, private val open: (String) -> Unit) : ScrollView(c) {
    private val colors = SurfaceUi.palette(c)
    private val prefs = KeyboardApp.of(c).prefs
    private val input = c.getSystemService(InputMethodManager::class.java)
    private fun px(n: Int) = c.dp(n.toFloat()).toInt()
    private fun column() = LinearLayout(c).apply { orientation = LinearLayout.VERTICAL }
    private val first = column()
    private val second = column()
    private val enable: TextView
    private val select: TextView
    private val tutorial: TextView
    private val updates = column()
    /** A heading owns a single group of rows in either layout. Only the containing column changes. */
    private fun section(group: LinearLayout, title: Int): LinearLayout {
        group.addView(MetroUi.label(c, c.getString(title), 15f, colors.text, Fonts.semibold(c)).apply {
            setPadding(px(2), px(18), 0, px(8))
            androidx.core.view.ViewCompat.setAccessibilityHeading(this, true)
        })
        return column().also {
            it.id = View.generateViewId()
            it.tag = title
            group.addView(it)
        }
    }

    private fun row(group: LinearLayout, icon: Icon, title: Int, detail: Int, action: () -> Unit): TextView {
        val hint = MetroUi.label(c, c.getString(detail), 13f, colors.subtle, Fonts.regular(c))
        val grouped = group.tag != null
        val index = group.childCount
        if (grouped && index > 0) {
            group.getChildAt(index - 1).background = SurfaceUi.card(c, colors, top = index == 1, bottom = false)
        }
        val line = LinearLayout(c).apply {
            gravity = Gravity.CENTER_VERTICAL
            minimumHeight = px(52)
            setPadding(px(10), px(11), px(10), px(11))
            background = SurfaceUi.card(c, colors, top = !grouped || index == 0)
            if (title == R.string.search_hint) background = SurfaceUi.card(c, colors, colors.popup, 9f)
            isFocusable = true
            addView(SurfaceUi.glyph(c, icon, colors.accentInk), LineParams(px(34), px(32)))
            addView(column().apply {
                setPadding(px(8), 0, px(8), 0)
                addView(MetroUi.label(c, c.getString(title), 15f, colors.text, Fonts.semibold(c)))
                if (detail != title) addView(hint)
            }, LineParams(0, WRAP_CONTENT, 1f))
            addView(SurfaceUi.glyph(c, Icon.CHEVRON_RIGHT, colors.subtle), LineParams(px(20), px(24)))
            setOnClickListener { action() }
        }
        group.addView(line, LineParams(MATCH_PARENT, WRAP_CONTENT).apply { bottomMargin = if (grouped) px(2) else px(4) })
        return hint
    }

    private fun screens(group: LinearLayout, items: List<Home.Screen>) {
        for (screen in items) {
            val icon = when (screen.title) {
                R.string.screen_appearance -> Icon.IMAGE
                R.string.screen_size -> Icon.GRID
                R.string.screen_languages -> Icon.GLOBE
                R.string.screen_feedback -> Icon.STAR
                R.string.screen_typing, R.string.screen_words -> Icon.EDIT
                R.string.screen_clipboard -> Icon.CLIPBOARD
                R.string.screen_translate, R.string.screen_japanese -> Icon.TRANSLATE
                R.string.screen_gif -> Icon.GIF
                R.string.screen_voice -> Icon.MIC
                R.string.screen_suggestions -> Icon.ELLIPSIS
                R.string.screen_stats -> Icon.CHART
                R.string.screen_backup -> Icon.BACKUP
                R.string.screen_update -> Icon.DOWNLOAD
                R.string.screen_profiles -> Icon.PERSON
                R.string.screen_apps -> Icon.GRID
                R.string.screen_about -> Icon.SHIELD
                R.string.screen_projects -> Icon.CODE
                else -> Icon.SETTINGS
            }
            row(group, icon, screen.title, screen.summary) { open(screen.fragment) }
        }
    }

    init {
        val wide = resources.configuration.screenWidthDp >= 700
        val content = column()
        addView(content, android.widget.FrameLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
        content.addView(SurfaceUi.header(c, c.getString(R.string.app_name), true))
        val columns = LinearLayout(c).apply {
            orientation = if (wide) LinearLayout.HORIZONTAL else LinearLayout.VERTICAL
            setPadding(px(16), 0, px(16), px(28))
        }
        content.addView(columns)
        for (group in listOf(first, second)) {
            columns.addView(group, if (wide) LineParams(0, WRAP_CONTENT, 1f) else LineParams(MATCH_PARENT, WRAP_CONTENT))
        }
        if (wide) second.setPadding(px(16), 0, 0, 0)
        first.addView(updates)
        row(first, Icon.SEARCH, R.string.search_hint, R.string.search_hint) { open(SearchFragment::class.java.name) }
        val themes = section(first, R.string.theme_intro)
        val options = LinearLayout(c)
        for (modern in listOf(false, true)) {
            val text = c.getString(if (modern) R.string.theme_fluent else R.string.theme_metro)
            val choice = column().apply {
                background = SurfaceUi.card(c, colors, if (modern) ColorMath.mix(colors.bar, colors.accentInk, 0.12f) else colors.key, 12f, modern)
                setPadding(px(11), px(11), px(11), px(11))
                addView(ThemeSample(c, modern), LineParams(MATCH_PARENT, px(50)))
                addView(MetroUi.label(c, text, 16f, if (modern) colors.accentInk else colors.text, Fonts.semibold(c)).apply {
                    setPadding(0, px(6), 0, 0)
                })
                addView(MetroUi.label(c, c.getString(if (modern) R.string.theme_fluent_sub else R.string.theme_metro_sub), 12f, colors.subtle, Fonts.regular(c)))
                isSelected = modern
                isFocusable = true
                contentDescription = if (modern) c.getString(R.string.theme_customize, text) else c.getString(R.string.theme_change, text)
                setOnClickListener {
                    if (modern) open(AppearanceFragment::class.java.name)
                    else prefs.putString(K.THEME_STYLE, "metro")
                }
            }
            options.addView(choice, LineParams(0, MATCH_PARENT, 1f).apply { if (modern) marginStart = px(10) })
        }
        themes.addView(options)
        val personalise = section(first, R.string.personalise)
        val personal = setOf(R.string.screen_appearance, R.string.screen_size, R.string.screen_feedback, R.string.screen_profiles)
        val manage = setOf(R.string.screen_apps, R.string.screen_backup, R.string.screen_stats, R.string.screen_update)
        screens(personalise, Home.settings.filter { it.title in personal })
        row(personalise, Icon.CHECK, R.string.tile_calibrate_title, R.string.tile_calibrate_body) { c.startActivity(Intent(c, CalibrationActivity::class.java)) }
        row(personalise, Icon.EDIT, R.string.setup_try_title, R.string.setup_try_summary) { c.startActivity(Intent(c, TestActivity::class.java)) }
        screens(section(second, R.string.input_tools), Home.settings.filter { it.title !in personal && it.title !in manage })
        screens(section(second, R.string.manage_keyboard), Home.settings.filter { it.title in manage })
        val setup = section(if (wide) first else second, R.string.keyboard_setup)
        enable = row(setup, Icon.SETTINGS, R.string.setup_enable_title, R.string.setup_enable_summary) {
            c.startActivity(Intent(Settings.ACTION_INPUT_METHOD_SETTINGS))
        }
        select = row(setup, Icon.CHECK, R.string.setup_select_title, R.string.setup_select_summary) { input.showInputMethodPicker() }
        tutorial = row(setup, Icon.HELP, R.string.setup_tutorial_title, R.string.setup_tutorial_summary) { c.startActivity(Intent(c, TutorialActivity::class.java)) }
        row(setup, Icon.GRID, R.string.setup_guide_title, R.string.setup_guide_summary) { c.startActivity(Intent(c, OnboardingActivity::class.java)) }
        screens(section(second, R.string.about_links), Home.about)
    }

    fun refresh() {
        val enabled = input.enabledInputMethodList.any { it.packageName == c.packageName }
        val active = Settings.Secure.getString(c.contentResolver, Settings.Secure.DEFAULT_INPUT_METHOD)?.startsWith(c.packageName + "/") == true
        enable.setText(if (enabled) R.string.setup_enabled else R.string.setup_disabled)
        select.setText(if (active) R.string.setup_active else R.string.setup_inactive)
        tutorial.setText(if (Tutorial.hasNew(prefs.tutorialSeen)) R.string.setup_tutorial_new else R.string.setup_tutorial_summary)
        updates.removeAllViews()
        com.metrowin.keyboard.update.Updates.pending(c)?.let { release ->
            row(updates, Icon.HISTORY, R.string.screen_update, R.string.screen_update_summary) {
                open(Home.settings.first { it.title == R.string.screen_update }.fragment)
            }.text = c.getString(R.string.update_tile_body, release.version)
        }
    }
}

/** A small keycap swatch for the theme switch. */
private class ThemeSample(c: Context, private val modern: Boolean) : View(c) {
    private val ink = Paint(Paint.ANTI_ALIAS_FLAG)
    private val palette = SurfaceUi.palette(c)
    override fun onDraw(canvas: Canvas) {
        val gap = dp(2f)
        val w = width / 7f
        val h = height / 3f
        val radius = if (modern) dp(3f) else 0f
        for (row in 0..2) for (col in 0..6) {
            if (row == 2 && col in 2..4) continue
            ink.color = when {
                row == 2 && col == 6 -> if (modern) palette.accent else 0xff1ba1e2.toInt()
                modern -> if (palette.dark) ColorMath.mix(palette.popup, palette.text, 0.3f) else palette.popup
                else -> if (palette.dark) 0xff68696f.toInt() else 0xffc2c2cb.toInt()
            }
            val span = if (row == 2 && col == 1) 4 else 1
            canvas.drawRoundRect(col*w, row*h, (col+span)*w-gap, (row+1)*h-gap, radius, radius, ink)
        }
    }
}
