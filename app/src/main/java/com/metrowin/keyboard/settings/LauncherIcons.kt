package com.metrowin.keyboard.settings

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import com.metrowin.keyboard.R

internal data class LauncherIcon(val alias: String, val image: Int, val title: Int, val group: Int) {
    fun description(c: Context) = c.getString(R.string.launcher_label, c.getString(group), c.getString(title))
}

// Alias names persist across updates. Keep these stable even when display names change.
internal val launcherIcons = listOf(
    LauncherIcon("com.metrowin.keyboard.launcher.Original", R.mipmap.ic_launcher, R.string.icon_original, R.string.icons_essentials),
    LauncherIcon("com.metrowin.keyboard.launcher.DarkJade", R.mipmap.ic_launcher_dark_jade, R.string.icon_dark_jade, R.string.icons_essentials),
    LauncherIcon("com.metrowin.keyboard.launcher.Skyline", R.mipmap.ic_launcher_skyline, R.string.icon_skyline, R.string.icons_essentials),
    LauncherIcon("com.metrowin.keyboard.launcher.Cranberry", R.mipmap.ic_launcher_cranberry, R.string.icon_cranberry, R.string.icons_essentials),
    LauncherIcon("com.metrowin.keyboard.launcher.Lavender", R.mipmap.ic_launcher_lavender, R.string.icon_lavender, R.string.icons_essentials),
    LauncherIcon("com.metrowin.keyboard.launcher.Amber", R.mipmap.ic_launcher_amber, R.string.icon_amber, R.string.icons_essentials),
    LauncherIcon("com.metrowin.keyboard.launcher.Aqua", R.mipmap.ic_launcher_aqua, R.string.icon_aqua, R.string.icons_tones),
    LauncherIcon("com.metrowin.keyboard.launcher.DeepIce", R.mipmap.ic_launcher_deep_ice, R.string.icon_deep_ice, R.string.icons_tones),
    LauncherIcon("com.metrowin.keyboard.launcher.DeepTeal", R.mipmap.ic_launcher_deep_teal, R.string.icon_deep_teal, R.string.icons_tones),
    LauncherIcon("com.metrowin.keyboard.launcher.SoftSage", R.mipmap.ic_launcher_soft_sage, R.string.icon_soft_sage, R.string.icons_tones),
    LauncherIcon("com.metrowin.keyboard.launcher.StormySky", R.mipmap.ic_launcher_stormy_sky, R.string.icon_stormy_sky, R.string.icons_tones),
    LauncherIcon("com.metrowin.keyboard.launcher.Slate", R.mipmap.ic_launcher_slate, R.string.icon_slate, R.string.icons_tones),
    LauncherIcon("com.metrowin.keyboard.launcher.SlateBlue", R.mipmap.ic_launcher_slate_blue, R.string.icon_slate_blue, R.string.icons_tones),
    LauncherIcon("com.metrowin.keyboard.launcher.RoyalPlum", R.mipmap.ic_launcher_royal_plum, R.string.icon_royal_plum, R.string.icons_tones),
    LauncherIcon("com.metrowin.keyboard.launcher.Raspberry", R.mipmap.ic_launcher_raspberry, R.string.icon_raspberry, R.string.icons_tones),
    LauncherIcon("com.metrowin.keyboard.launcher.DustyRose", R.mipmap.ic_launcher_dusty_rose, R.string.icon_dusty_rose, R.string.icons_tones),
    LauncherIcon("com.metrowin.keyboard.launcher.Coral", R.mipmap.ic_launcher_coral, R.string.icon_coral, R.string.icons_tones),
    LauncherIcon("com.metrowin.keyboard.launcher.AntiqueGold", R.mipmap.ic_launcher_antique_gold, R.string.icon_antique_gold, R.string.icons_tones),
    LauncherIcon("com.metrowin.keyboard.launcher.Sepia", R.mipmap.ic_launcher_sepia, R.string.icon_sepia, R.string.icons_tones),
    LauncherIcon("com.metrowin.keyboard.launcher.Solarized", R.mipmap.ic_launcher_solarized, R.string.icon_solarized, R.string.icons_tones),
    LauncherIcon("com.metrowin.keyboard.launcher.Parchment", R.mipmap.ic_launcher_parchment, R.string.icon_parchment, R.string.icons_tones),
    LauncherIcon("com.metrowin.keyboard.launcher.Classic", R.mipmap.ic_launcher_classic, R.string.icon_classic, R.string.icons_classic),
    LauncherIcon("com.metrowin.keyboard.launcher.ClassicEmerald", R.mipmap.ic_launcher_classic_emerald, R.string.icon_classic_emerald, R.string.icons_classic),
    LauncherIcon("com.metrowin.keyboard.launcher.ClassicCranberry", R.mipmap.ic_launcher_classic_cranberry, R.string.icon_classic_cranberry, R.string.icons_classic),
    LauncherIcon("com.metrowin.keyboard.launcher.ClassicOriginal", R.mipmap.ic_launcher_classic_original, R.string.icon_classic_original, R.string.icons_classic),
    LauncherIcon("com.metrowin.keyboard.launcher.HalftoneDark", R.mipmap.ic_launcher_halftone_dark, R.string.icon_halftone_dark, R.string.icons_halftone),
    LauncherIcon("com.metrowin.keyboard.launcher.HalftoneEmerald", R.mipmap.ic_launcher_halftone_emerald, R.string.icon_halftone_emerald, R.string.icons_halftone),
    LauncherIcon("com.metrowin.keyboard.launcher.HalftoneLight", R.mipmap.ic_launcher_halftone_light, R.string.icon_halftone_light, R.string.icons_halftone),
    LauncherIcon("com.metrowin.keyboard.launcher.HalftoneSolarized", R.mipmap.ic_launcher_halftone_solarized, R.string.icon_halftone_solarized, R.string.icons_halftone),
    LauncherIcon("com.metrowin.keyboard.launcher.WovenClassic", R.mipmap.ic_launcher_woven_classic, R.string.icon_woven_classic, R.string.icons_woven),
    LauncherIcon("com.metrowin.keyboard.launcher.WovenEmerald", R.mipmap.ic_launcher_woven_emerald, R.string.icon_woven_emerald, R.string.icons_woven),
    LauncherIcon("com.metrowin.keyboard.launcher.WovenLight", R.mipmap.ic_launcher_woven_light, R.string.icon_woven_light, R.string.icons_woven),
    LauncherIcon("com.metrowin.keyboard.launcher.WovenSolarized", R.mipmap.ic_launcher_woven_solarized, R.string.icon_woven_solarized, R.string.icons_woven),
    LauncherIcon("com.metrowin.keyboard.launcher.WovenParchment", R.mipmap.ic_launcher_woven_parchment, R.string.icon_woven_parchment, R.string.icons_woven),
)

internal class LauncherIcons(c: Context) {
    private val pm = c.packageManager
    private val components = launcherIcons.associateWith { ComponentName(c.packageName, it.alias) }

    // PackageManager is the only source of truth, including after a preferences restore.
    private fun enabled(icon: LauncherIcon) = when (pm.getComponentEnabledSetting(components.getValue(icon))) {
        PackageManager.COMPONENT_ENABLED_STATE_DEFAULT -> icon == launcherIcons.first()
        PackageManager.COMPONENT_ENABLED_STATE_ENABLED -> true
        else -> false
    }

    fun current() = launcherIcons.firstOrNull(::enabled) ?: launcherIcons.first()

    fun select(target: LauncherIcon): Boolean {
        require(target in components)
        return try {
            val active = launcherIcons.filter(::enabled)
            val changes = listOfNotNull(target.takeUnless { it in active }) + (active - target)
            if (changes.isEmpty()) return true
            if (Build.VERSION.SDK_INT >= 33) {
                pm.setComponentEnabledSettings(changes.map {
                    PackageManager.ComponentEnabledSetting(
                        components.getValue(it),
                        if (it == target) PackageManager.COMPONENT_ENABLED_STATE_ENABLED
                        else PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                        PackageManager.DONT_KILL_APP
                    )
                })
            } else {
                // Always enable the destination first. If interrupted, a launcher is still available.
                changes.forEach {
                    pm.setComponentEnabledSetting(
                        components.getValue(it),
                        if (it == target) PackageManager.COMPONENT_ENABLED_STATE_ENABLED
                        else PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                        PackageManager.DONT_KILL_APP
                    )
                }
            }
            true
        } catch (_: RuntimeException) {
            false
        }
    }
}
