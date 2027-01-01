package com.metrowin.keyboard.theme

import android.content.Context
import android.content.res.Configuration
import android.os.Build
import com.metrowin.keyboard.Prefs

enum class ThemeStyle(val code: String) {
    METRO("metro"), FLUENT("fluent");

    companion object {
        fun from(code: String?) = when (code) {
            "glass", "droid", "fluent" -> FLUENT
            else -> METRO
        }
    }
}

/** Everything the views need to paint the keyboard, resolved from the settings. Plain data, so it is cheap to compare. */
data class KeyboardColors(
    val style: ThemeStyle,
    val dark: Boolean,
    val background: Int,
    val bar: Int,
    val key: Int,
    val keyPressed: Int,
    val special: Int,
    val text: Int,
    val subtle: Int,
    val accent: Int,
    val onAccent: Int,
    val stroke: Int,
    val popup: Int,
    val cornerDp: Float,
    val strokeDp: Float,
    val translucent: Boolean,
    val highContrast: Boolean = false,
    val scene: Boolean = false,
) {
    val fluent get() = style == ThemeStyle.FLUENT
    val accentInk = com.metrowin.keyboard.ui.CompassScale.accent(
        if (fluent && !dark && accent == 0xffebca89.toInt()) 0xff765411.toInt() else accent, bar, text
    )
}

object KeyboardTheme {
    /**
     * @param adaptive the colour sampled from the app under the keyboard (see ScreenColorService), or null
     * @param systemDark whether Android is in dark mode
     * @param pictureAccent the accent taken from the user's picture, or 0
     */
    fun resolve(context: Context, p: Prefs, systemDark: Boolean, adaptive: Int?, pictureAccent: Int = 0): KeyboardColors {
        val style = ThemeStyle.from(p.themeStyle)
        val dark = when (p.themeMode) {
            "dark" -> true
            "light" -> false
            "schedule" -> inDarkHours(p.darkFrom, p.darkTo)
            else -> systemDark
        }
        val fluent = style == ThemeStyle.FLUENT
        val system = if (fluent && p.dynamicColor && p.customAccent == 0 && pictureAccent == 0 && Build.VERSION.SDK_INT >= 31) {
            context.getColor(if (dark) android.R.color.system_accent1_200 else android.R.color.system_accent1_600)
        } else null
        val accent = when {
            p.customAccent != 0 -> p.customAccent or 0xFF000000.toInt()
            pictureAccent != 0 -> pictureAccent or 0xFF000000.toInt()
            system != null -> system
            fluent && !p.sp.contains(com.metrowin.keyboard.K.ACCENT_INDEX) -> 0xffebca89.toInt()
            else -> Accents.metro[p.accentIndex]
        }
        val base = when {
            dark && p.oledBlack -> 0xff000000.toInt()
            fluent -> if (dark) 0xff151822.toInt() else 0xffe8ebf2.toInt()
            dark -> 0xff1b1b1b.toInt()
            else -> 0xffd6d6d6.toInt()
        }
        // Bound the amount of sampled colour so that a mid-tone app cannot wash out the labels.
        val bg = if (adaptive == null || p.highContrast || (dark && p.oledBlack)) base
            else ColorMath.mix(base, adaptive or 0xff000000.toInt(), if (fluent) 0.22f else 0.32f)
        val text = if (fluent) (if (dark) 0xfff7f8ff.toInt() else 0xff151b2d.toInt()) else ColorMath.onColor(bg)
        val onAccent = ColorMath.onColor(accent)
        val subtle = ColorMath.withAlpha(text, if (fluent) 0xca else 0xb0)
        val palette = when (style) {
            ThemeStyle.METRO -> KeyboardColors(
                style, dark, bg, ColorMath.mix(bg, text, 0.04f),
                key = if (dark) ColorMath.mix(bg, text, 0.14f) else 0xfff2f2f2.toInt(),
                keyPressed = accent, special = ColorMath.mix(bg, text, if (dark) 0.07f else 0.10f),
                text = text, subtle = subtle, accent = accent, onAccent = onAccent, stroke = 0,
                popup = ColorMath.mix(bg, text, 0.22f), cornerDp = 1f, strokeDp = 0f, translucent = false,
            )
            ThemeStyle.FLUENT -> KeyboardColors(
                style, dark, bg, ColorMath.mix(bg, text, 0.032f),
                key = if (dark) 0xcc353a4a.toInt() else 0xe6ffffff.toInt(),
                keyPressed = accent, special = if (dark) 0xd1242835.toInt() else 0xcbd0d8e9.toInt(),
                text = text, subtle = subtle, accent = accent, onAccent = onAccent,
                stroke = if (dark) 0x23ffffff else 0x1a1a2746,
                popup = if (dark) 0xff272e40.toInt() else 0xfff8faff.toInt(),
                cornerDp = 8f, strokeDp = 0.75f, translucent = true,
            )
        }
        return highContrast(p.highContrast, palette)
    }

    /** Whether the clock is in the hours the user wants the dark look: from [from] to [to], over midnight when [from] is the later hour. */
    fun inDarkHours(from: Int, to: Int, hour: Int = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY)): Boolean =
        if (from <= to) hour in from until to else hour >= from || hour < to

    /** Pure black and white, strong outline: for people who need every key to stand out. */
    private fun highContrast(on: Boolean, c: KeyboardColors): KeyboardColors {
        if (!on) return c
        val ink = if (c.dark) 0xFFFFFFFF.toInt() else 0xFF000000.toInt()
        val paper = if (c.dark) 0xFF000000.toInt() else 0xFFFFFFFF.toInt()
        return c.copy(
            background = paper, bar = paper, key = if (c.dark) 0xFF1A1A1A.toInt() else 0xFFF0F0F0.toInt(), special = if (c.dark) 0xFF333333.toInt() else 0xFFD8D8D8.toInt(),
            highContrast = true, translucent = false, text = ink, subtle = ink, stroke = ink, strokeDp = 1.5f, popup = if (c.dark) 0xFF222222.toInt() else 0xFFEEEEEE.toInt(),
        )
    }

    fun isSystemDark(context: Context) =
        context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES
}
