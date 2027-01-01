package com.metrowin.keyboard.ui

import android.graphics.LinearGradient
import android.graphics.Shader
import android.graphics.drawable.GradientDrawable
import com.metrowin.keyboard.theme.ColorMath
import com.metrowin.keyboard.theme.KeyboardColors

/** One scene under the input view. Each foreground layer supplies its own contrast. */
internal val KeyboardColors.panelTint: Int
    get() = if (scene) ColorMath.withAlpha(background, if (dark) 106 else 152) else background

internal val KeyboardColors.stripTint: Int
    get() = if (scene) ColorMath.withAlpha(bar, if (dark) 142 else 174) else bar

internal val KeyboardColors.tileTint: Int
    get() = if (scene) ColorMath.withAlpha(key, if (fluent) 177 else 202) else key

internal fun KeyboardColors.glassStops(base: Int): IntArray {
    val opacity = base ushr 24
    val top = ColorMath.mix(base, 0xffffffff.toInt(), if (dark) .105f else .38f)
    val bottom = ColorMath.mix(base, accent, if (dark) .025f else .055f)
    return intArrayOf(ColorMath.withAlpha(top, (opacity + 14).coerceAtMost(255)), base,
        ColorMath.withAlpha(bottom, opacity))
}

internal fun KeyboardColors.keyGlass(base: Int) =
    LinearGradient(0f, 0f, 0f, 1f, glassStops(base), null, Shader.TileMode.CLAMP)

internal fun KeyboardColors.surface(base: Int): GradientDrawable =
    if (fluent && !highContrast) GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, glassStops(base))
    else GradientDrawable().apply { setColor(base) }
