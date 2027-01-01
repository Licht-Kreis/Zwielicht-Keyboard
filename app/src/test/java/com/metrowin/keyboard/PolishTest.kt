package com.metrowin.keyboard

import android.graphics.Bitmap
import android.graphics.Canvas
import android.text.InputType
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.widget.EditText
import android.widget.TextView
import androidx.test.core.app.ApplicationProvider
import com.metrowin.keyboard.layout.*
import com.metrowin.keyboard.ui.*
import com.metrowin.keyboard.voice.SpeechStage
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

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w360dp-h800dp-xhdpi")
class PolishTest {
    private val app get() = ApplicationProvider.getApplicationContext<KeyboardApp>()
    private fun idle() = ShadowLooper.idleMainLooper(400, TimeUnit.MILLISECONDS)

    private fun descendants(v: View): List<View> = listOf(v) + if (v is ViewGroup)
        (0 until v.childCount).flatMap { descendants(v.getChildAt(it)) } else emptyList()

    private fun capture(root: View, name: String): Int {
        val d = root.resources.displayMetrics
        root.measure(View.MeasureSpec.makeMeasureSpec(d.widthPixels, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(d.heightPixels, View.MeasureSpec.AT_MOST))
        root.layout(0, 0, d.widthPixels, root.measuredHeight)
        val bitmap = Bitmap.createBitmap(root.width, root.height, Bitmap.Config.ARGB_8888)
        try {
            root.draw(Canvas(bitmap))
            File("build/showcase/$name.png").apply { parentFile?.mkdirs() }.outputStream().use {
                assertTrue(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it))
            }
        } finally { bitmap.recycle() }
        return root.height
    }

    @Test fun phone() = exercise(false)
    @Test @Config(qualifiers = "w820dp-h910dp-xhdpi") fun fold() = exercise(true)

    private fun exercise(wide: Boolean) {
        for (style in listOf("metro", "fluent")) {
            val prefix = style + if (wide) "-fold" else "-phone"
            app.prefs.sp.edit().clear().putString(K.LANGUAGES, "en,es,ja").putString(K.CURRENT_LANGUAGE, "en")
                .putString(K.KEYBOARD_BACKDROP, "animated").putString(K.THEME_STYLE, style).putString(K.THEME_MODE, "dark").putBoolean(K.MIC_BUTTON, true)
                .putString(K.SPLIT_MODE, if (wide) "on" else "off").putLong(K.UPDATE_LAST, System.currentTimeMillis()).commit()
            val ctl = Robolectric.buildService(TestIME::class.java).create()
            try {
                val ime = ctl.get()
                ime.worker = java.util.concurrent.Executor { it.run() }
                val root = ime.onCreateInputView()
                val info = EditorInfo().apply { inputType = InputType.TYPE_CLASS_TEXT; packageName = "com.example" }
                ime.info = info
                ime.ic = EditText(app).apply { inputType = info.inputType }.onCreateInputConnection(EditorInfo())
                ime.onStartInput(info, false)
                ime.onStartInputView(info, false)
                idle()
                val h = capture(root, prefix)
                val scene = root.background as ArchiveBackdrop
                assertTrue(scene.palette.scene)
                assertEquals(root.height, scene.bounds.height())
                assertNull(ime.keyboardView!!.background)
                ShadowLooper.idleMainLooper(2400, TimeUnit.MILLISECONDS)
                capture(root, "$prefix-open")
                ime.onUpdateSelection(0, 0, 0, 3, -1, -1)
                idle()
                val row = descendants(root).filterIsInstance<ActionRow>().single()
                assertEquals(View.GONE, row.visibility)
                assertEquals(h, capture(root, "$prefix-selection"))
                ime.onFunction(Key(KeyType.LANGUAGE), false)
                assertEquals("es", app.prefs.currentLanguage)
                ime.onLanguageLongPress()
                idle()
                assertEquals(h, capture(root, "$prefix-choose"))
                val picker = descendants(root).filterIsInstance<LanguagePicker>().single()
                assertEquals(ime.keyboardView!!.height, picker.height)
                val options = descendants(picker).filterIsInstance<TextView>()
                assertEquals(1, options.count { it.isSelected })
                options.first { it.text == app.layouts.get("en")!!.name }.performClick()
                assertEquals("en", app.prefs.currentLanguage)
                assertNull(picker.parent)
                val v = ime.voiceCallbacks
                v.onListening(true)
                assertEquals(h, capture(root, "$prefix-wait"))
                v.onStage(SpeechStage.SPEAKING)
                repeat(30) { v.onLevel((it * 7 % 12).toFloat()) }
                assertEquals(h, capture(root, "$prefix-speaking"))
                v.onStage(SpeechStage.PROCESSING)
                v.onListening(false)
                app.prefs.putString(K.ACTION_ROW, "on")
                idle()
                capture(root, "$prefix-actions")
                assertEquals(View.VISIBLE, row.visibility)
                val buttons = descendants(row).filterIsInstance<IconButton>()
                assertEquals(7, buttons.size)
                assertTrue(buttons.all { !it.contentDescription.isNullOrBlank() })
                buttons.last().performClick()
                idle()
                capture(root, "$prefix-edit")
                val edit = descendants(root).filterIsInstance<EditPanel>().single()
                assertSame(scene, root.background)
                assertTrue(scene.isVisible)
                checkLabels(edit)
                descendants(edit).single { it.contentDescription == app.getString(R.string.edit_tab_quick) }.performClick()
                capture(root, "$prefix-quick")
                checkLabels(edit)
                val header = descendants(edit).filterIsInstance<TextView>().single { it.text == app.getString(R.string.q_this_app) }
                assertTrue(header.width > root.width * .85)
                assertFalse(header.isClickable)
                descendants(edit).single { it.contentDescription == app.getString(R.string.screen_clipboard) }.performClick()
                idle()
                capture(root, "$prefix-clips")
                val clips = descendants(root).filterIsInstance<ClipboardPanel>().single()
                assertEquals(View.VISIBLE, clips.visibility)
                assertSame(scene, root.background)
                assertTrue(scene.isVisible)
                descendants(clips).single { it.contentDescription == app.getString(R.string.st_edit) }.performClick()
                idle()
                assertEquals(View.VISIBLE, edit.visibility)
                ime.onTool(Tool.EMOJI)
                idle()
                capture(root, "$prefix-emoji")
                assertSame(scene, root.background)
                assertTrue(scene.isVisible)
                assertEquals(View.VISIBLE, descendants(root).filterIsInstance<EmojiPanel>().single().visibility)
            } finally { ctl.destroy() }
        }
    }

    @Test fun spaceTaskOpensFromARealHoldAndClosesWithoutTyping() {
        val controller = Robolectric.buildActivity(androidx.appcompat.app.AppCompatActivity::class.java).setup()
        val activity = controller.get()
        try {
            val view = KeyboardView(activity)
            activity.setContentView(view, ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
            val layout = app.layouts.get("en")!!
            val page = KeyboardBuilder.letters(layout, false, true, true, true)
            view.setPage(page)
            view.setBehavior(true, 400, true, true, true)
            view.setSpaceTask(listOf(Icon.EMOJI, Icon.GIF, Icon.TRANSLATE, Icon.CLIPBOARD, Icon.MIC,
                Icon.EDIT, Icon.GLOBE, Icon.HELP, Icon.SETTINGS).map { TaskItem(it.name.lowercase(), it, it.name) })
            view.setLanguageName("English", code = "EN", keyLabel = "ENG")
            val space = page.keys.first { it.type == KeyType.SPACE }
            for (style in listOf("metro", "fluent")) {
                app.prefs.putString(K.THEME_STYLE, style)
                view.setColors(com.metrowin.keyboard.theme.KeyboardTheme.resolve(app, app.prefs, true, null))
                idle()
                capture(view, "$style-before-hold")
                val now = android.os.SystemClock.uptimeMillis()
                fun event(action: Int) {
                    val e = android.view.MotionEvent.obtain(now, android.os.SystemClock.uptimeMillis(), action, space.centerX, space.centerY, 0)
                    try { assertTrue(view.dispatchTouchEvent(e)) } finally { e.recycle() }
                }
                event(android.view.MotionEvent.ACTION_DOWN)
                repeat(50) { ShadowLooper.idleMainLooper(16, TimeUnit.MILLISECONDS) }
                capture(view, "$style-tools")
                event(android.view.MotionEvent.ACTION_CANCEL)
                idle()
                capture(view, "$style-after-hold")
                val before = File("build/showcase/$style-before-hold.png").readBytes()
                assertFalse(before.contentEquals(File("build/showcase/$style-tools.png").readBytes()))
                assertArrayEquals(before, File("build/showcase/$style-after-hold.png").readBytes())
            }
        } finally { controller.pause().stop().destroy() }
    }

    @Test fun migrationRetiresTheOldAutomaticDefaultAndPreservesExplicitChoices() {
        for ((previous, expected) in mapOf("auto" to "off", "selection" to "selection", "on" to "on", "off" to "off")) {
            app.prefs.putString(K.ACTION_ROW, previous)
            app.prefs.migrateTheme()
            assertEquals(expected, app.prefs.actionRow)
        }
    }

    @Test fun changingDictationLanguageDropsTheOldSessionAndKeepsTheLayout() {
        val shadow = org.robolectric.Shadows.shadowOf(app)
        shadow.grantPermissions(android.Manifest.permission.RECORD_AUDIO)
        val manager = org.robolectric.Shadows.shadowOf(app.packageManager)
        val service = android.content.ComponentName(app.packageName, "test.speech.RecognitionService")
        manager.addServiceIfNotPresent(service)
        manager.addIntentFilterForService(service, android.content.IntentFilter(android.speech.RecognitionService.SERVICE_INTERFACE))
        app.prefs.sp.edit().clear().putString(K.LANGUAGES, "en,es,ja").putString(K.CURRENT_LANGUAGE, "en")
            .putString(K.THEME_STYLE, "fluent").putString(K.THEME_MODE, "dark")
            .putLong(K.UPDATE_LAST, System.currentTimeMillis()).commit()
        val ctl = Robolectric.buildService(TestIME::class.java).create()
        try {
            val ime = ctl.get()
            ime.worker = java.util.concurrent.Executor { it.run() }
            val root = ime.onCreateInputView()
            val info = EditorInfo().apply { inputType = InputType.TYPE_CLASS_TEXT; packageName = "com.example" }
            val box = EditText(app).apply { inputType = info.inputType }
            ime.info = info
            ime.ic = box.onCreateInputConnection(EditorInfo())
            ime.onStartInput(info, false)
            ime.onStartInputView(info, false)
            idle()
            val h = capture(root, "before-voice")
            ime.onTool(Tool.MIC)
            idle()
            fun recognizer() = org.robolectric.Shadows.shadowOf(org.robolectric.shadows.ShadowSpeechRecognizer.getLatestSpeechRecognizer())
            val first = recognizer()
            first.triggerOnRmsChanged(9f)
            assertEquals(SpeechStage.WAITING, ime.suggestionBar!!.speechStage)
            val bar = ime.suggestionBar!!
            val now = android.os.SystemClock.uptimeMillis()
            for (action in listOf(android.view.MotionEvent.ACTION_DOWN, android.view.MotionEvent.ACTION_UP)) {
                val event = android.view.MotionEvent.obtain(now, now, action, 80f * app.resources.displayMetrics.density, bar.height / 2f, 0)
                try { assertTrue(bar.dispatchTouchEvent(event)) } finally { event.recycle() }
            }
            idle()
            assertEquals(h, capture(root, "voice-picker"))
            assertTrue(ime.suggestionBar!!.contentDescription.contains(app.getString(R.string.voice_waiting)))
            val picker = descendants(root).filterIsInstance<LanguagePicker>().single()
            descendants(picker).filterIsInstance<TextView>().first { it.text.startsWith("Español") }.performClick()
            idle()
            val second = recognizer()
            assertNotSame(first, second)
            assertTrue(first.isDestroyed)
            assertEquals("en", app.prefs.currentLanguage)
            assertEquals(app.layouts.get("es")!!.locale.toLanguageTag(),
                second.lastRecognizerIntent.getStringExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE))
            val result = android.os.Bundle().apply {
                putStringArrayList(android.speech.SpeechRecognizer.RESULTS_RECOGNITION, arrayListOf("hola"))
            }
            first.triggerOnResults(result)
            assertEquals("", box.text.toString())
            second.triggerOnPartialResults(result)
            assertEquals(SpeechStage.SPEAKING, ime.suggestionBar!!.speechStage)
            second.triggerOnEndOfSpeech()
            assertEquals(SpeechStage.PROCESSING, ime.suggestionBar!!.speechStage)
            ime.onFinishInputView(true)
            assertTrue(second.isDestroyed)
        } finally { ctl.destroy() }
    }

    @Test fun languageKeyIsNextToSymbolsOnBothLayoutsAndRespectsHiding() {
        for (split in listOf(true, false)) {
            val layout = app.layouts.get("en")!!
            val page = KeyboardBuilder.letters(layout, false, true, true, true, split)
            assertEquals(listOf(KeyType.SYMBOLS, KeyType.LANGUAGE, KeyType.EMOJI), page.rows.last().take(3).map { it.type })
            assertFalse(KeyboardBuilder.letters(layout, false, true, false, true, split).keys.any { it.type == KeyType.LANGUAGE })
        }
    }

    private fun checkLabels(panel: EditPanel) {
        val labels = descendants(panel).filterIsInstance<TextView>()
        assertTrue(labels.isNotEmpty())
        for (label in labels) {
            val layout = label.layout
            assertTrue("Clipped: " + label.text, layout.height + label.paddingTop + label.paddingBottom <= label.height)
            assertTrue(label.width > 0)
            if (label.isClickable) assertTrue(label.height >= label.dp(48).toInt())
        }
    }

    @Test @Config(qualifiers = "w320dp-h640dp-xhdpi")
    fun largeLabelsSurviveResizingAndSwitchingTabs() {
        val prefs = app.prefs
        val config = android.content.res.Configuration(app.resources.configuration).apply { fontScale = 1.4f }
        val ctx = app.createConfigurationContext(config)
        val panel = EditPanel(ctx)
        val actions = mutableListOf<String>()
        panel.listener = object : EditPanel.Listener {
            override fun onBack() {}
            override fun stateOf(id: String) = false
            override fun labelOf(id: String) = if (id == "profile") "Profile: a very long profile name" else null
            override fun onAction(id: String) { actions += id }
        }
        panel.setColors(com.metrowin.keyboard.theme.KeyboardTheme.resolve(ctx, prefs, true, null))
        panel.open()
        for (page in listOf(R.string.edit_tab_edit, R.string.edit_tab_quick)) {
            descendants(panel).single { it.contentDescription == app.getString(page) }.performClick()
            for (width in listOf(320, 820, 360)) {
                panel.measure(View.MeasureSpec.makeMeasureSpec(panel.dp(width).toInt(), View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(panel.dp(240).toInt(), View.MeasureSpec.EXACTLY))
                panel.layout(0, 0, panel.measuredWidth, panel.measuredHeight)
                checkLabels(panel)
                val cells = descendants(panel).filterIsInstance<TextView>().filter { it.isClickable }
                assertEquals(if (page == R.string.edit_tab_edit) 28 else 13, cells.size)
            }
        }
        descendants(panel).filterIsInstance<TextView>().single { it.text == app.getString(R.string.q_suggestions) }.performClick()
        assertEquals(listOf("suggestions"), actions)
    }
}
