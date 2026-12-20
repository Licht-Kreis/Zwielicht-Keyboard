package com.metrowin.keyboard.ui

import com.metrowin.keyboard.theme.ColorMath
import com.metrowin.keyboard.theme.KeyboardColors
import com.metrowin.keyboard.theme.ThemeStyle

/** Resolve once per theme change. Use an opaque surface even over wallpaper. */
internal class CompassPalette(colors: KeyboardColors, custom: Int, highContrast: Boolean) {
    private val paper = if (colors.dark) 0xFF000000.toInt() else -1
    private val source = ColorMath.withAlpha(if (custom == 0) colors.accent else custom, 255)
    private val bar = ColorMath.withAlpha(colors.bar, 255)
    val background = when {
        highContrast || bar == paper -> paper
        colors.style == ThemeStyle.GLASS -> ColorMath.mix(ColorMath.mix(bar, paper, 0.20f), source, 0.08f)
        colors.style == ThemeStyle.DROID -> ColorMath.mix(bar, source, 0.05f)
        else -> bar
    }
    private val contrastInk = if (ColorMath.luminance(background) > 0.179) 0xFF000000.toInt() else -1
    val ink = if (highContrast) contrastInk else CompassScale.accent(
        ColorMath.withAlpha(colors.text, 255), background, contrastInk)
    val accent = if (highContrast) contrastInk else CompassScale.accent(source, background, contrastInk)
}
