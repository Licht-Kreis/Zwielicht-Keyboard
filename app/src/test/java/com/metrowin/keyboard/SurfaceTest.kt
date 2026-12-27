package com.metrowin.keyboard

import android.graphics.Bitmap
import android.graphics.Canvas
import android.text.InputType
import android.view.View
import android.view.inputmethod.EditorInfo
import android.widget.EditText
import androidx.test.core.app.ApplicationProvider
import com.metrowin.keyboard.layout.Key
import com.metrowin.keyboard.layout.KeyType
import com.metrowin.keyboard.settings.*
import com.metrowin.keyboard.theme.KeyboardTheme
import com.metrowin.keyboard.theme.ThemeStyle
import com.metrowin.keyboard.ui.Tool
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowLooper
import java.io.File
import java.util.concurrent.TimeUnit

/** Exercise the actual input service and settings hierarchy. Captures go under app/build/showcase. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w420dp-h880dp-xxhdpi")
class SurfaceTest {
    private val app get() = ApplicationProvider.getApplicationContext<KeyboardApp>()
    private fun idle() = ShadowLooper.idleMainLooper(500, TimeUnit.MILLISECONDS)

    private fun setup(style: String, mode: String) {
        app.prefs.sp.edit().clear().putBoolean(K.ONBOARDING_DONE, true).putBoolean(K.SETTINGS_ANIM, false)
            .putLong(K.UPDATE_LAST, System.currentTimeMillis()).putString(K.LANGUAGES, "en")
            .putString(K.CURRENT_LANGUAGE, "en").putString(K.THEME_STYLE, style).putString(K.THEME_MODE, mode).commit()
    }

    @Test fun migratesPersistedValuesWithoutLosingUserChoices() {
        assertEquals(listOf("metro", "fluent"), ThemeStyle.entries.map { it.code })
        assertEquals(listOf("metro", "fluent"), app.resources.getStringArray(R.array.theme_style_values).toList())
        for ((old, current) in mapOf("classic" to "metro", "glass" to "fluent", "droid" to "fluent", "unknown" to "metro")) {
            setup(old, "light")
            app.prefs.sp.edit().putInt(K.CUSTOM_ACCENT, 0xff226622.toInt()).putBoolean(K.DYNAMIC_COLOR, false).commit()
            val p = Prefs(app)
            p.migrateTheme()
            assertEquals(current, p.sp.getString(K.THEME_STYLE, null))
            assertFalse(p.dynamicColor)
            assertEquals(0xff226622.toInt(), KeyboardTheme.resolve(app, p, true, null).accent)
        }
        setup("droid", "dark")
        assertTrue(Prefs(app).dynamicColor)
    }

    @Test fun applyingAProfileRestoresItsDefaultAccent() {
        setup("fluent", "dark")
        val p = app.prefs
        val profiles = Profiles(p, File(app.cacheDir, "theme-profiles.json"))
        profiles.save("standard")
        p.sp.edit().putString(K.THEME_STYLE, "metro").putInt(K.ACCENT_INDEX, 3)
            .putBoolean(K.HIGH_CONTRAST, true).putInt(K.CUSTOM_ACCENT, 0xff660000.toInt()).commit()
        assertTrue(profiles.apply("standard"))
        val colors = KeyboardTheme.resolve(app, p, false, null)
        assertTrue(colors.fluent)
        assertFalse(colors.highContrast)
        assertEquals(0xffebca89.toInt(), colors.accent)
    }

    @Test fun backupConvertsPreviousThemeIds() {
        setup("glass", "light")
        val out = java.io.ByteArrayOutputStream()
        com.metrowin.keyboard.backup.Backup.write(app, out)
        setup("metro", "dark")
        com.metrowin.keyboard.backup.Backup.restore(app, out.toByteArray().inputStream())
        assertEquals("fluent", app.prefs.sp.getString(K.THEME_STYLE, null))
        assertEquals("light", app.prefs.themeMode)
    }

    @Test fun panelButtonsSupportNonTouchActivation() {
        var taps = 0
        val button = com.metrowin.keyboard.ui.IconButton(app, null, "Test")
        button.onClick = { taps++ }
        assertTrue(button.performClick())
        button.isEnabled = false
        assertFalse(button.performClick())
        assertEquals(1, taps)
    }

    @Test fun fluentAdaptsToSystemAndHighContrast() {
        setup("fluent", "system")
        val p = app.prefs
        for (dark in listOf(true, false)) {
            p.sp.edit().putBoolean(K.HIGH_CONTRAST, false).commit()
            val colors = KeyboardTheme.resolve(app, p, dark, null)
            assertEquals(dark, colors.dark)
            assertEquals(0xffebca89.toInt(), colors.accent)
            p.sp.edit().putBoolean(K.HIGH_CONTRAST, true).commit()
            val sharp = KeyboardTheme.resolve(app, p, dark, 0xff808080.toInt())
            assertTrue(sharp.highContrast)
            assertEquals(if (dark) android.graphics.Color.BLACK else android.graphics.Color.WHITE, sharp.background)
        }
    }

    private fun capture(root: View, name: String, full: Boolean = false) {
        val d = root.resources.displayMetrics
        root.measure(View.MeasureSpec.makeMeasureSpec(d.widthPixels, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(d.heightPixels, if (full) View.MeasureSpec.EXACTLY else View.MeasureSpec.AT_MOST))
        root.layout(0, 0, d.widthPixels, root.measuredHeight)
        assertTrue(root.height > 0)
        val bitmap = Bitmap.createBitmap(root.width, root.height, Bitmap.Config.ARGB_8888)
        try {
            root.draw(Canvas(bitmap))
            File("build/showcase/$name.png").apply { parentFile?.mkdirs() }.outputStream().use {
                assertTrue(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it))
            }
            assertTrue(bitmap.getPixel(root.width / 2, root.height / 2) != 0)
        } finally { bitmap.recycle() }
    }

    @Test fun typingAndEditingKeepTheirGeometry() {
        var height = 0
        for (style in listOf("metro", "fluent")) for (mode in listOf("dark", "light")) {
            setup(style, mode)
            val ctl = Robolectric.buildService(TestIME::class.java).create()
            try {
                val ime = ctl.get()
                ime.worker = java.util.concurrent.Executor { it.run() }
                val root = ime.onCreateInputView()
                val info = EditorInfo().apply { inputType = InputType.TYPE_CLASS_TEXT; packageName = "com.example" }
                val box = EditText(app).apply { inputType = info.inputType }
                ime.ic = box.onCreateInputConnection(EditorInfo())
                ime.info = info
                ime.onStartInput(info, false)
                ime.onStartInputView(info, false)
                idle()
                for (c in "world") ime.onText(Key(KeyType.CHAR, c.toString()), c.toString())
                idle()
                assertEquals("world", box.text.toString())
                capture(root, "$style-$mode")
                if (height == 0) height = root.height
                assertEquals(height, root.height)
                ime.onTool(Tool.EDIT)
                idle()
                capture(root, "$style-$mode-edit")
            } finally { ctl.destroy() }
        }
    }

    private fun settings(mode: String, wide: Boolean) {
        setup("fluent", mode)
        val ctl = Robolectric.buildActivity(SettingsActivity::class.java).setup()
        try {
            val a = ctl.get()
            val fm = a.supportFragmentManager
            idle()
            val root = a.findViewById<View>(R.id.settings_root)
            val home = fm.findFragmentById(R.id.settings_container)!!.requireView()
            assertTrue(home is FluentHome)
            val suffix = if (wide) "-wide" else ""
            capture(root, "settings-$mode$suffix", true)
            assertTrue(Navigation.open(fm, AppearanceFragment::class.java.name, a))
            idle()
            assertTrue(fm.findFragmentById(R.id.settings_container) is AppearanceFragment)
            capture(root, "appearance-$mode$suffix", true)
            assertTrue(fm.popBackStackImmediate())
            assertTrue(fm.findFragmentById(R.id.settings_container)!!.requireView() is FluentHome)
        } finally { ctl.pause().stop().destroy() }
    }

    @Test fun changingThemeKeepsTheOpenScreenAndBackStack() {
        setup("metro", "dark")
        val ctl = Robolectric.buildActivity(SettingsActivity::class.java).setup()
        try {
            val a = ctl.get()
            idle()
            assertTrue(Navigation.open(a.supportFragmentManager, AppearanceFragment::class.java.name, a))
            idle()
            app.prefs.putString(K.THEME_STYLE, "fluent")
            ctl.recreate()
            idle()
            val fm = ctl.get().supportFragmentManager
            assertTrue(fm.findFragmentById(R.id.settings_container) is AppearanceFragment)
            assertTrue(fm.popBackStackImmediate())
            assertTrue(fm.findFragmentById(R.id.settings_container)!!.requireView() is FluentHome)
        } finally { ctl.pause().stop().destroy() }
    }

    @Test @Config(qualifiers = "w320dp-h700dp-xhdpi")
    fun compactSetupRetainsProgressOnRecreation() {
        setup("fluent", "dark")
        val ctl = Robolectric.buildActivity(OnboardingActivity::class.java).setup()
        try {
            fun header() = ctl.get().findViewById<android.widget.TextView>(R.id.header_title).text.toString()
            val buttons = ArrayList<View>()
            ctl.get().window.decorView.findViewsWithText(buttons, app.getString(R.string.onb_start), View.FIND_VIEWS_WITH_TEXT)
            assertTrue(buttons.first().performClick())
            assertEquals(app.getString(R.string.onb_enable_title), header())
            ctl.recreate()
            assertEquals(app.getString(R.string.onb_enable_title), header())
            ctl.get().onBackPressedDispatcher.onBackPressed()
            assertEquals(app.getString(R.string.onb_welcome_title), header())
        } finally { ctl.pause().stop().destroy() }
    }

    @Test fun phoneSettings() = settings("dark", false)
    @Test fun lightSettings() = settings("light", false)
    @Test @Config(qualifiers = "w840dp-h880dp-xhdpi")
    fun unfoldedSettings() = settings("dark", true)
}
