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
import com.metrowin.keyboard.theme.BackdropMode
import com.metrowin.keyboard.ui.ArchiveBackdrop
import com.metrowin.keyboard.ui.KeyboardView
import android.view.ViewGroup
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

    @Test fun builtInDefaultsAndPhotoPriority() {
        setup("fluent", "dark")
        val p = app.prefs
        assertEquals(BackdropMode.NONE, p.keyboardBackdrop)
        assertEquals(BackdropMode.ANIMATED, p.settingsBackdrop)
        assertEquals(BackdropMode.NONE, BackdropMode.from("unsupported"))
        val kb = KeyboardView(app)
        val colors = KeyboardTheme.resolve(app, p, true, null)
        kb.setColors(colors)
        assertEquals(BackdropMode.STATIC, BackdropMode.ANIMATED.effective(colors, powerSave = true))
        assertEquals(BackdropMode.ANIMATED, BackdropMode.ANIMATED.effective(colors))
        kb.setBackgroundImage(null, 50, p.keyboardBackdrop)
        assertNull(kb.background)
        val photo = Bitmap.createBitmap(10, 10, Bitmap.Config.ARGB_8888)
        try {
            kb.setBackgroundImage(photo, 50, BackdropMode.ANIMATED)
            assertNull(kb.background)
            kb.setBackgroundImage(null, 50, BackdropMode.ANIMATED)
            assertEquals(BackdropMode.ANIMATED, (kb.background as ArchiveBackdrop).mode)
            for (option in listOf(K.HIGH_CONTRAST, K.OLED_BLACK)) {
                p.putBoolean(option, true)
                kb.setColors(KeyboardTheme.resolve(app, p, true, null))
                kb.setBackgroundImage(null, 50, BackdropMode.ANIMATED)
                assertNull(kb.background)
                p.putBoolean(option, false)
            }
        } finally { photo.recycle() }
    }

    @Test fun scenesMoveAndStaticFramesStayFixed() {
        for (style in ThemeStyle.entries) {
            setup(style.code, "dark")
            val colors = KeyboardTheme.resolve(app, app.prefs, true, null)
            val still = ArchiveBackdrop(colors, BackdropMode.STATIC, 1f)
            val moving = ArchiveBackdrop(colors, BackdropMode.ANIMATED, 1f)
            still.setBounds(0, 0, 420, 880)
            moving.bounds = still.bounds
            val a = Bitmap.createBitmap(420, 880, Bitmap.Config.ARGB_8888)
            val b = Bitmap.createBitmap(420, 880, Bitmap.Config.ARGB_8888)
            try {
                still.draw(Canvas(a))
                idle()
                still.draw(Canvas(b))
                assertTrue(a.sameAs(b))
                moving.drawAt(Canvas(a), 0L)
                moving.drawAt(Canvas(b), 980L)
                assertFalse(a.sameAs(b))
                moving.setBounds(0, 0, 420, 300)
                b.eraseColor(0)
                moving.drawAt(Canvas(b), 4000L)
                assertEquals(0, b.getPixel(100, 301))
                assertTrue(b.getPixel(100, 280) != 0)
            } finally { a.recycle(); b.recycle() }
        }
    }

    @Test fun archiveScenesResizeAndKeepAStableStillFrame() {
        for (style in ThemeStyle.entries) for (mode in listOf("dark", "light")) {
            setup(style.code, mode)
            val colors = KeyboardTheme.resolve(app, app.prefs, mode == "dark", null)
            val scene = ArchiveBackdrop(colors, BackdropMode.ANIMATED, 1f)
            for ((w, h) in listOf(360 to 800, 840 to 720, 840 to 240)) {
                scene.setBounds(0, 0, w, h)
                val a = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                val b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                try {
                    scene.drawAt(Canvas(a), ArchiveBackdrop.STILL)
                    scene.drawAt(Canvas(b), 4170L)
                    assertFalse(a.sameAs(b))
                    assertEquals(255, b.getPixel(w-1, h-1) ushr 24)
                    if (mode == "dark" && w == 360) {
                        File("build/showcase/${style.code}-scene.png").apply { parentFile?.mkdirs() }.outputStream().use {
                            assertTrue(b.compress(Bitmap.CompressFormat.PNG, 100, it))
                        }
                    }
                    scene.drawAt(Canvas(b), ArchiveBackdrop.STILL)
                    assertTrue(a.sameAs(b))
                } finally { a.recycle(); b.recycle() }
            }
        }
    }

    @Test fun profileSeparatesSettingsAndKeys() {
        setup("metro", "dark")
        val profiles = Profiles(app.prefs, File(app.cacheDir, "backdrops.json"))
        profiles.save("default")
        app.prefs.putString(K.KEYBOARD_BACKDROP, "static")
        app.prefs.putString(K.SETTINGS_BACKDROP, "none")
        profiles.save("quiet")
        assertTrue(profiles.apply("default"))
        assertEquals(BackdropMode.NONE, app.prefs.keyboardBackdrop)
        assertEquals(BackdropMode.ANIMATED, app.prefs.settingsBackdrop)
        assertTrue(profiles.apply("quiet"))
        assertEquals(BackdropMode.STATIC, app.prefs.keyboardBackdrop)
        assertEquals(BackdropMode.NONE, app.prefs.settingsBackdrop)
    }

    private fun hasText(view: View, string: Int): Boolean {
        if (view is android.widget.TextView && view.text.toString() == app.getString(string)) return true
        return view is ViewGroup && (0 until view.childCount).any { hasText(view.getChildAt(it), string) }
    }

    @Test fun settingsBackgroundCanChangeInPlaceWithoutChangingTheKeyboard() {
        setup("fluent", "dark")
        val ctl = Robolectric.buildActivity(SettingsActivity::class.java).setup()
        try {
            val a = ctl.get()
            val root = a.findViewById<View>(R.id.settings_root)
            for (value in listOf("none", "static", "animated")) {
                app.prefs.putString(K.SETTINGS_BACKDROP, value)
                idle()
                val installed = (root.background as? ArchiveBackdrop)?.mode ?: BackdropMode.NONE
                assertEquals(value, installed.code)
                assertSame(a, ctl.get())
                assertEquals(BackdropMode.NONE, app.prefs.keyboardBackdrop)
            }
        } finally { ctl.pause().stop().destroy() }
    }

    @Test fun metroHomeHasAppearanceShortcutAndPanorama() {
        setup("metro", "dark")
        val ctl = Robolectric.buildActivity(SettingsActivity::class.java).setup()
        try {
            idle()
            val root = ctl.get().findViewById<View>(R.id.settings_root)
            assertTrue(root.background is ArchiveBackdrop)
            assertTrue(hasText(root, R.string.switch_fluent))
            capture(root, "metro-settings", true)
        } finally { ctl.pause().stop().destroy() }
    }

    private fun capture(root: View, name: String, full: Boolean = false) {
        val d = root.resources.displayMetrics
        root.measure(View.MeasureSpec.makeMeasureSpec(d.widthPixels, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(d.heightPixels, if (full) View.MeasureSpec.EXACTLY else View.MeasureSpec.AT_MOST))
        root.layout(0, 0, d.widthPixels, root.measuredHeight)
        assertTrue(root.height > 0)
        val bitmap = Bitmap.createBitmap(root.width, root.height, Bitmap.Config.ARGB_8888)
        try {
            // Capture a settled frame instead of the first instant of the opening animation.
            if (full && root.background is ArchiveBackdrop) {
                root.background.draw(Canvas(bitmap))
                ShadowLooper.idleMainLooper(4100, TimeUnit.MILLISECONDS)
            }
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
                if (mode == "dark") {
                    for (value in listOf("static", "animated", "none")) {
                        app.prefs.putString(K.KEYBOARD_BACKDROP, value)
                        idle()
                        capture(root, "$style-$value")
                        assertEquals(height, root.height)
                    }
                }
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
            val about = home.findViewWithTag<ViewGroup>(R.string.about_links)
            val setup = home.findViewWithTag<ViewGroup>(R.string.keyboard_setup)
            val manage = home.findViewWithTag<ViewGroup>(R.string.manage_keyboard)
            assertEquals(4, setup.childCount)
            assertEquals(2, about.childCount)
            for (link in listOf(R.string.screen_about, R.string.screen_projects)) {
                assertTrue(hasText(about, link))
                assertFalse(hasText(setup, link))
                assertFalse(hasText(manage, link))
            }
            home.scrollTo(0, 100000)
            idle()
            capture(root, "links-$mode$suffix", true)
            home.scrollTo(0, 0)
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

    @Test fun measureKeyboardScenesAtCompactAndUnfoldedSizes() {
        for (style in ThemeStyle.entries) {
            setup(style.code, "dark")
            val colors = KeyboardTheme.resolve(app, app.prefs, true, null)
            val host = android.view.View(app)
            val scene = ArchiveBackdrop(colors, BackdropMode.ANIMATED, 1f, host)
            for (width in listOf(360, 840, 360)) {
                scene.setBounds(0, 0, width, 240)
                val bitmap = Bitmap.createBitmap(width, 240, Bitmap.Config.ARGB_8888)
                try {
                    val canvas = Canvas(bitmap)
                    repeat(4) { scene.drawAt(canvas, it * 50L) }
                    val samples = LongArray(25) { frame ->
                        val start = System.nanoTime()
                        scene.drawAt(canvas, 2500L + frame * 50L)
                        System.nanoTime() - start
                    }
                    samples.sort()
                    assertEquals(255, bitmap.getPixel(width - 1, 239) ushr 24)
                    println("SCENE ${style.code} width=$width medianUs=${samples[12]/1000} p95Us=${samples[23]/1000}")
                } finally { bitmap.recycle() }
            }
        }
    }
}
