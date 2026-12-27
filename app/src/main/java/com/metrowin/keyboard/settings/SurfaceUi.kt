package com.metrowin.keyboard.settings

import android.content.Context
import android.widget.LinearLayout.LayoutParams
import android.content.res.ColorStateList
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.view.WindowCompat
import com.metrowin.keyboard.*
import com.metrowin.keyboard.theme.*
import com.metrowin.keyboard.ui.*

/** One resolved palette per activity. Android also needs the same night mode for dialogs and widgets. */
abstract class SurfaceActivity : AppCompatActivity() {
    internal val palette by lazy { SurfaceUi.resolve(this) }
    override fun onCreate(savedInstanceState: Bundle?) {
        val p = KeyboardApp.of(this).prefs
        delegate.localNightMode = when (p.themeMode) {
            "light" -> AppCompatDelegate.MODE_NIGHT_NO
            "dark" -> AppCompatDelegate.MODE_NIGHT_YES
            "schedule" -> if (KeyboardTheme.inDarkHours(p.darkFrom, p.darkTo)) AppCompatDelegate.MODE_NIGHT_YES else AppCompatDelegate.MODE_NIGHT_NO
            else -> AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
        }
        if (p.themeStyle == "fluent") setTheme(R.style.Theme_ZwielichtKeyboard_Fluent)
        super.onCreate(savedInstanceState)
        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = !palette.dark
            isAppearanceLightNavigationBars = !palette.dark
        }
    }
}

internal object SurfaceUi {
    fun resolve(c: Context): KeyboardColors {
        val p = KeyboardApp.of(c).prefs
        return KeyboardTheme.resolve(c, p, KeyboardTheme.isSystemDark(c), null,
            if (p.usePictureAccent && p.imageBackground) p.pictureAccent else 0)
    }

    fun palette(c: Context) = (c as? SurfaceActivity)?.palette ?: resolve(c)

    fun card(c: Context, p: KeyboardColors, color: Int = p.key, radius: Float = 10f, active: Boolean = false, top: Boolean = true, bottom: Boolean = true): Drawable {
        val shape = GradientDrawable().apply {
            setColor(color)
            val upper = c.dp(if (top) radius else 2f)
            val lower = c.dp(if (bottom) radius else 2f)
            cornerRadii = floatArrayOf(upper, upper, upper, upper, lower, lower, lower, lower)
            setStroke(if (active || p.highContrast) c.dp(1.5f).toInt() else c.dp(0.75f).toInt().coerceAtLeast(1),
                if (active) p.accentInk else p.stroke)
        }
        return RippleDrawable(ColorStateList.valueOf(ColorMath.withAlpha(p.text, 0x20)), shape, null)
    }

    fun glyph(c: Context, icon: Icon, ink: Int) = object : View(c) {
        val brush = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = ink }
        override fun onDraw(canvas: Canvas) = Icons.draw(canvas, icon, width/2f, height/2f, dp(20f), brush)
    }

    fun header(c: Context, title: CharSequence, home: Boolean): LinearLayout {
        val p = palette(c)
        return LinearLayout(c).apply {
            gravity = Gravity.CENTER_VERTICAL
            setPadding(c.dp(if (home) 18f else 6f).toInt(), c.dp(10f).toInt(), c.dp(16f).toInt(), c.dp(10f).toInt())
            val size = c.dp(48f).toInt()
            val icon = glyph(c, if (home) Icon.GRID else Icon.CHEVRON_LEFT, p.accentInk)
            if (!home && c is SurfaceActivity) {
                icon.contentDescription = c.getString(R.string.navigate_back)
                icon.isFocusable = true
                icon.setOnClickListener { c.onBackPressedDispatcher.onBackPressed() }
            }
            addView(icon, LayoutParams(if (home) c.dp(32f).toInt() else size, size))
            addView(MetroUi.label(c, title, if (home) 18f else 21f, p.text, Fonts.semibold(c)).apply {
                id = R.id.header_title
                setPadding(c.dp(6f).toInt(), 0, 0, 0)
                includeFontPadding = true
            }, LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        }
    }
}
