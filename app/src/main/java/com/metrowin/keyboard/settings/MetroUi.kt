package com.metrowin.keyboard.settings

import android.content.Context
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.metrowin.keyboard.KeyboardApp
import com.metrowin.keyboard.R
import com.metrowin.keyboard.theme.Accents
import com.metrowin.keyboard.theme.ColorMath
import com.metrowin.keyboard.ui.Fonts
import com.metrowin.keyboard.ui.dp

/** The pieces of the app's screens that make them look like Windows Phone: a small upper-case app name, a big light title, flat buttons. */
object MetroUi {
    fun accent(c: Context): Int {
        val p = SurfaceUi.palette(c)
        return if (p.fluent) p.accentInk else p.accent
    }

    internal fun applyBackdrop(root: View) {
        val palette = SurfaceUi.palette(root.context)
        val mode = KeyboardApp.of(root.context).prefs.settingsBackdrop.effective(palette)
        if (mode != com.metrowin.keyboard.theme.BackdropMode.NONE) {
            root.background = com.metrowin.keyboard.ui.ArchiveBackdrop(palette, mode, root.resources.displayMetrics.density)
        } else if (palette.fluent || palette.highContrast || palette.background == Color.BLACK) {
            root.setBackgroundColor(palette.background)
        } else root.setBackgroundResource(R.color.metro_bg)
    }

    /** Android 15 draws apps edge to edge: keep the content out from under the system bars and the keyboard. */
    fun applyInsets(root: View) {
        applyBackdrop(root)
        val l = root.paddingLeft; val t = root.paddingTop; val r = root.paddingRight; val b = root.paddingBottom
        ViewCompat.setOnApplyWindowInsetsListener(root) { v, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
            val ime = insets.getInsets(WindowInsetsCompat.Type.ime())
            v.setPadding(l + bars.left, t + bars.top, r + bars.right, b + maxOf(bars.bottom, ime.bottom))
            insets
        }
        ViewCompat.requestApplyInsets(root)
    }

    fun fg(c: Context) = SurfaceUi.palette(c).text
    fun subtle(c: Context) = SurfaceUi.palette(c).subtle
    fun tile(c: Context) = if (SurfaceUi.palette(c).fluent) SurfaceUi.palette(c).key else ContextCompat.getColor(c, R.color.metro_tile)

    /** The app name and the page title, as the top of a Windows Phone page. */
    fun header(c: Context, title: CharSequence): LinearLayout {
        if (SurfaceUi.palette(c).fluent) return SurfaceUi.header(c, title, false)
        val box = LinearLayout(c).apply { orientation = LinearLayout.VERTICAL; setPadding(c.dp(24f).toInt(), c.dp(20f).toInt(), c.dp(24f).toInt(), c.dp(4f).toInt()) }
        box.addView(label(c, c.getString(R.string.app_name).uppercase(), 13f, subtle(c), Fonts.semibold(c)))
        val t = label(c, title.toString().lowercase(), 40f, fg(c), Fonts.light(c)).apply { id = R.id.header_title }
        t.setPadding(0, c.dp(2f).toInt(), 0, 0)
        box.addView(t)
        return box
    }

    fun label(c: Context, text: CharSequence, sp: Float, color: Int, face: android.graphics.Typeface): TextView =
        TextView(c).apply { this.text = text; textSize = sp; setTextColor(color)
            val modern = SurfaceUi.palette(c).fluent
            typeface = if (modern && face == Fonts.light(c)) {
                if (sp >= 20f) Fonts.semibold(c) else Fonts.regular(c)
            } else face
            if (modern && sp > 24f) textSize = 23f
            includeFontPadding = modern }

    /** A flat rectangle button: filled with the accent, or outlined. */
    fun button(c: Context, text: CharSequence, filled: Boolean = true, onClick: () -> Unit): TextView = TextView(c).apply {
        this.text = text; textSize = 16f; typeface = Fonts.semibold(c); gravity = Gravity.CENTER
        val p = SurfaceUi.palette(c)
        val a = p.accent
        setTextColor(if (filled) ColorMath.onColor(a) else fg(c))
        minHeight = c.dp(48f).toInt()
        background = if (p.fluent) SurfaceUi.card(c, p, if (filled) a else p.key, 8f) else GradientDrawable().apply { if (filled) setColor(a) else { setColor(Color.TRANSPARENT); setStroke(c.dp(2f).toInt(), fg(c)) } }
        setPadding(c.dp(20f).toInt(), c.dp(12f).toInt(), c.dp(20f).toInt(), c.dp(12f).toInt())
        minWidth = c.dp(120f).toInt()
        setOnClickListener { onClick() }
    }

    fun space(c: Context, dp: Int) = View(c).apply { layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, c.dp(dp.toFloat()).toInt()) }
}
