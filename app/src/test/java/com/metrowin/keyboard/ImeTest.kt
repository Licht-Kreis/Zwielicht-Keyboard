package com.metrowin.keyboard

import android.os.Looper
import android.text.InputType
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputConnection
import android.widget.EditText
import androidx.test.core.app.ApplicationProvider
import com.metrowin.keyboard.engine.SwipePoint
import com.metrowin.keyboard.ime.MetroWinIME
import com.metrowin.keyboard.layout.Key
import com.metrowin.keyboard.layout.KeyType
import com.metrowin.keyboard.ui.Slot
import com.metrowin.keyboard.ui.Tool
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.android.controller.ServiceController
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowLooper
import java.util.concurrent.TimeUnit

/** An input method wired to a real text box instead of the system's input pipeline. */
class TestIME : MetroWinIME() {
    var ic: InputConnection? = null
    var info: EditorInfo? = null
    override fun getCurrentInputConnection(): InputConnection? = ic
    override fun getCurrentInputEditorInfo(): EditorInfo? = info
}

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ImeTest {
    private lateinit var app: KeyboardApp
    private var controller: ServiceController<TestIME>? = null
    private lateinit var ime: TestIME
    private lateinit var box: EditText

    private fun idle() = ShadowLooper.idleMainLooper(2, TimeUnit.SECONDS)

    private fun start(inputType: Int = InputType.TYPE_CLASS_TEXT, pkg: String = "com.example", imeOptions: Int = 0) {
        val info = EditorInfo().apply { this.inputType = inputType; packageName = pkg; this.imeOptions = imeOptions }
        box = EditText(app)
        box.inputType = inputType
        ime.ic = box.onCreateInputConnection(EditorInfo().apply { this.inputType = inputType })
        ime.info = info
        ime.onStartInput(info, false)
        ime.onStartInputView(info, false)
        idle()
    }

    private fun <T : View> find(v: View, type: Class<T>): T? =
        if (type.isInstance(v)) type.cast(v) else (v as? android.view.ViewGroup)?.let { g -> (0 until g.childCount).firstNotNullOfOrNull { find(g.getChildAt(it), type) } }

    private val panels = mapOf(
        Tool.EMOJI to com.metrowin.keyboard.ui.EmojiPanel::class.java, Tool.CLIPBOARD to com.metrowin.keyboard.ui.ClipboardPanel::class.java,
        Tool.GIF to com.metrowin.keyboard.ui.GifPanel::class.java, Tool.TRANSLATE to com.metrowin.keyboard.ui.TranslatePanel::class.java,
        Tool.EDIT to com.metrowin.keyboard.ui.EditPanel::class.java, Tool.HELP to com.metrowin.keyboard.ui.TutorialPanel::class.java,
    )

    /** Android builds the keyboard again on a change of theme, rotation or font: every panel must open in the new one. */
    @Test fun panelsStillOpenAfterTheViewIsBuiltAgain() {
        panels.keys.forEach { ime.onTool(it); idle() }
        val root = ime.onCreateInputView()
        start()
        for ((tool, type) in panels) {
            ime.onTool(tool); idle()
            assertEquals("$tool", View.VISIBLE, find(root, type)?.visibility)
        }
    }

    @Test fun everyPanelIsAsTallAsTheKeyboard() {
        val root = ime.onCreateInputView()
        start()
        root.measure(View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(2400, View.MeasureSpec.AT_MOST))
        // The bar gives its room to the panel: the two together are what the panel fills.
        val bar = (root as ViewGroup).getChildAt(0)
        val h = ime.keyboardView!!.measuredHeight + bar.measuredHeight
        assertTrue(h > bar.measuredHeight)
        for ((tool, type) in panels) {
            ime.onTool(tool); idle()
            root.measure(View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(2400, View.MeasureSpec.AT_MOST))
            assertEquals("$tool", h, find(root, type)?.measuredHeight)
            assertEquals("$tool", View.GONE, bar.visibility)
        }
    }

    @Test fun codesAndLongNumbersAreListedWithOnlyTheirEnd() {
        val masked = com.metrowin.keyboard.clipboard.ClipKind::masked
        assertEquals("•••• 56", masked("123456"))
        assertEquals("•••• 1111", masked("4111 1111 1111 1111"))
        assertEquals("•••• 3456", masked("IT60X0542811101000000123456"))
        assertEquals("333 123 4567", masked("333 123 4567"))
        assertEquals("ciao 123456", masked("ciao 123456"))
    }

    @Test fun aFailureInTheBackgroundOrInAPanelLeavesTheKeyboardWorking() {
        ime.guarded { it.run() }.execute { error("boom") }
        val root = ime.onCreateInputView()
        start()
        // A setting of the wrong type makes the tutorial fail while it opens.
        app.prefs.sp.edit().putString(K.TUTORIAL_SEEN, "boom").commit()
        ime.onTool(Tool.HELP); idle()
        assertEquals(View.VISIBLE, ime.keyboardView!!.visibility)
        assertNull(find(root, com.metrowin.keyboard.ui.TutorialPanel::class.java))
        ime.onTool(Tool.EMOJI); idle()
        assertEquals(View.VISIBLE, find(root, com.metrowin.keyboard.ui.EmojiPanel::class.java)?.visibility)
    }

    @Test fun aPanelTakenOutOfTheViewComesBack() {
        val root = ime.onCreateInputView()
        start()
        ime.onTool(Tool.EMOJI); idle()
        val panel = find(root, com.metrowin.keyboard.ui.EmojiPanel::class.java)!!
        (panel.parent as android.view.ViewGroup).removeView(panel)
        ime.onTool(Tool.EMOJI); idle()
        assertSame(panel, find(root, com.metrowin.keyboard.ui.EmojiPanel::class.java))
    }

    @Test fun theKeyPreviewSitsAboveTheTopRowWithoutCoveringIt() {
        // A top-row key 3 px down, a 46 px bar above: the preview is made lower and ends before the key.
        val (top, h) = com.metrowin.keyboard.ui.KeyboardView.above(3f, 68f, 46f, 2f, 40f)
        assertTrue(top >= -46f && top + h <= 3f)
        // A key lower down has room for the whole of it.
        assertEquals(68f, com.metrowin.keyboard.ui.KeyboardView.above(120f, 68f, 46f, 2f, 40f).second)
    }

    @Test fun gifsStillOpenAfterTheFieldChangesDuringASearch() {
        val root = ime.onCreateInputView()
        start()
        ime.onTool(Tool.GIF); idle()
        find(root, com.metrowin.keyboard.ui.GifPanel::class.java)!!.listener!!.onSearch()
        assertEquals(View.VISIBLE, (ime.suggestionBar!!.parent as View).visibility)
        type("cat")
        start()
        assertEquals(View.VISIBLE, ime.keyboardView!!.visibility)
        ime.onTool(Tool.GIF); idle()
        assertEquals(View.VISIBLE, find(root, com.metrowin.keyboard.ui.GifPanel::class.java)?.visibility)
        assertSame(ime.keyboardView!!.parent, find(root, com.metrowin.keyboard.ui.GifPanel::class.java)?.parent)
    }

    @Test fun editModifiersBelongToOneEditor() {
        val root = ime.onCreateInputView()
        start()
        ime.onTool(Tool.EDIT)
        val callbacks = find(root, com.metrowin.keyboard.ui.EditPanel::class.java)!!.listener!!
        for (key in listOf("ctrl", "alt")) {
            callbacks.onAction(key)
            assertEquals(true, callbacks.stateOf(key))
        }
        start(pkg = "com.example.other")
        assertEquals(false, callbacks.stateOf("ctrl"))
        assertEquals(false, callbacks.stateOf("alt"))
        type("a")
        assertEquals("a", text.lowercase())
    }

    @Test fun submittingGifSearchRestoresTheFullPanel() {
        val root = ime.onCreateInputView()
        start()
        ime.onTool(Tool.GIF)
        val gifs = find(root, com.metrowin.keyboard.ui.GifPanel::class.java)!!
        gifs.listener!!.onSearch()
        type("sun")
        ime.onFunction(Key(KeyType.ENTER), false)
        idle()
        assertEquals("", text)
        assertSame(ime.keyboardView!!.parent, gifs.parent)
        assertEquals(View.INVISIBLE, ime.keyboardView!!.visibility)
        assertEquals(View.GONE, (ime.suggestionBar!!.parent as View).visibility)
        gifs.listener!!.onBack()
        assertEquals(View.VISIBLE, ime.keyboardView!!.visibility)
        assertEquals(View.VISIBLE, (ime.suggestionBar!!.parent as View).visibility)
    }

    @Test fun clipboardRemasksRevealedCodesWhenReopened() {
        app.clipboard.clear(true)
        app.clipboard.addText("125639")
        val root = ime.onCreateInputView()
        start()
        fun layout() {
            root.measure(View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(2400, View.MeasureSpec.AT_MOST))
            root.layout(0, 0, 1080, root.measuredHeight)
        }
        ime.onTool(Tool.CLIPBOARD)
        layout()
        val list = find(root, androidx.recyclerview.widget.RecyclerView::class.java)!!
        fun shows(label: String): Boolean {
            val matches = ArrayList<View>()
            list.findViewsWithText(matches, label, View.FIND_VIEWS_WITH_TEXT)
            return matches.isNotEmpty()
        }
        assertTrue(shows("•••• 39"))
        assertFalse(shows("125639"))
        assertTrue(list.getChildAt(0).performLongClick())
        list.requestLayout()
        layout()
        assertTrue(shows("125639"))
        ime.onTool(Tool.EDIT)
        ime.onTool(Tool.CLIPBOARD)
        list.requestLayout()
        layout()
        assertTrue(shows("•••• 39"))
        assertFalse(shows("125639"))
    }

    private fun cacheNewVersion() {
        val filename = "Zwielicht-Keyboard-99.1S.apk"
        app.prefs.updateRelease = com.metrowin.keyboard.update.Release(
            "v99.1S", "99.1S", "2099-01-01", "",
            com.metrowin.keyboard.update.Repo.DOWNLOADS + "v99.1S/" + filename, filename, 1L, null
        ).toJson()
    }

    @Test fun aNewVersionIsShownOnTheBarOnceAndTypingClearsIt() {
        cacheNewVersion()
        start()
        assertTrue(ime.suggestionBar!!.statusForTest()!!.contains("99.1S"))
        type("a")
        assertNull(ime.suggestionBar!!.statusForTest())
        start()
        assertNull(ime.suggestionBar!!.statusForTest())
    }

    @Test fun privateEditorsNeverConsumeNoticesAndTimeoutPreservesOtherStatus() {
        cacheNewVersion()
        start(InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD)
        assertNull(ime.suggestionBar!!.statusForTest())
        app.prefs.sp.edit().putBoolean(K.INCOGNITO, true).commit()
        start()
        assertNull(ime.suggestionBar!!.statusForTest())
        assertEquals(0L, app.prefs.updateNoticed)
        app.prefs.sp.edit().putBoolean(K.INCOGNITO, false).commit()
        start()
        assertNotNull(ime.suggestionBar!!.statusForTest())
        ime.suggestionBar!!.setStatus("Search")
        ShadowLooper.idleMainLooper(7, TimeUnit.SECONDS)
        assertEquals("Search", ime.suggestionBar!!.statusForTest())
    }

    @Test fun updateNoticeExpiresAndCanOpenSettingsAfterTheCooldown() {
        cacheNewVersion()
        start()
        assertNotNull(ime.suggestionBar!!.statusForTest())
        ShadowLooper.idleMainLooper(5, TimeUnit.SECONDS)
        assertNull(ime.suggestionBar!!.statusForTest())
        app.prefs.updateNoticed = System.currentTimeMillis() - TimeUnit.HOURS.toMillis(7)
        start()
        ime.onStatusTap()
        assertNull(ime.suggestionBar!!.statusForTest())
        assertEquals(com.metrowin.keyboard.settings.SettingsActivity::class.java.name,
            shadowOf(app).nextStartedActivity.component!!.className)
    }

    @Test fun passwordFieldLeavesNoLightingAfterRelease() {
        app.prefs.sp.edit().putBoolean(K.KEY_GLOW, true).putBoolean(K.KEY_RIPPLE, true)
            .putString(K.KEY_RGB, "reactive").commit()
        start(InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD)
        val kb = ime.keyboardView!!
        kb.measure(View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED))
        kb.layout(0, 0, 1080, kb.measuredHeight)
        val pos = kb.letterCenters().getValue('a')
        fun face(): android.graphics.Bitmap {
            val image = android.graphics.Bitmap.createBitmap(kb.width, kb.height, android.graphics.Bitmap.Config.ARGB_8888)
            kb.draw(android.graphics.Canvas(image))
            return android.graphics.Bitmap.createBitmap(image, pos.x.toInt() - 10, pos.y.toInt() - 10, 20, 20)
        }
        val original = face()
        val now = android.os.SystemClock.uptimeMillis()
        for (action in listOf(android.view.MotionEvent.ACTION_DOWN, android.view.MotionEvent.ACTION_UP)) {
            val event = android.view.MotionEvent.obtain(now, now, action, pos.x, pos.y, 0)
            kb.dispatchTouchEvent(event)
            event.recycle()
        }
        assertEquals("a", text.lowercase())
        assertTrue(original.sameAs(face()))
    }

    @After fun tearDown() {
        // onDestroy unregisters listeners and shuts down the IME's background executors.
        controller?.destroy()
        controller = null
    }

    @Before fun setUp() {
        app = ApplicationProvider.getApplicationContext()
        // The service preloads every enabled dictionary during onCreate.
        app.prefs.sp.edit().clear().putLong(K.UPDATE_LAST, System.currentTimeMillis()).putString(K.LANGUAGES, "it").putString(K.CURRENT_LANGUAGE, "it").commit()
        val service = Robolectric.buildService(TestIME::class.java).create()
        controller = service
        ime = service.get()
        ime.worker = java.util.concurrent.Executor { it.run() }
        ime.onCreateInputView()
        start()
    }

    /** Types like the keyboard view does: it hands over the letter already in capitals when shift is on. Time does not move between keys. */
    private fun type(s: String) {
        for (c in s) {
            if (c == ' ') ime.onFunction(Key(KeyType.SPACE), false)
            else ime.onText(Key(KeyType.CHAR, c.toString()), if (ime.shiftState != 0) c.uppercase() else c.toString())
            shadowOf(Looper.getMainLooper()).idle()
        }
    }
    private fun backspace() { ime.onFunction(Key(KeyType.BACKSPACE), false); idle() }
    private val text get() = box.text.toString()

    @Test fun typoIsCorrectedWhenTheWordEnds() {
        type("ciaoo ")
        assertEquals("ciao ", text)
    }

    @Test fun backspaceRightAfterACorrectionGivesBackWhatWasTyped() {
        type("ciaoo ")
        backspace()
        assertEquals("ciaoo", text)
        // And the word is editable again: one more backspace removes a letter, not the whole word.
        backspace()
        assertEquals("ciao", text)
    }

    @Test fun spokenDeleteRemovesThePreviousWordEvenWhenTheCommandWasPreviewed() {
        ime.ic!!.commitText("uno due ", 1)
        ime.voiceCallbacks.onPartial("cancella")
        ime.voiceCallbacks.onResult("cancella")
        assertEquals("uno ", text)
    }

    @Test fun nextPhraseAfterAnInterruptionKeepsThePreviousTranscript() {
        ime.voiceCallbacks.onPartial("ciao")
        ime.voiceCallbacks.onPhraseEnd()
        ime.voiceCallbacks.onResult("mondo")
        assertEquals("ciao mondo ", text.lowercase())
    }

    @Test fun heardTextIsWrittenInTheFieldAsItComes() {
        val v = ime.voiceCallbacks
        v.onPartial("ciao co"); idle()
        assertEquals("ciao co", text.lowercase())
        v.onPartial("ciao come"); idle()
        assertEquals("ciao come", text.lowercase())
        v.onResult("ciao come stai"); idle()
        assertEquals("ciao come stai ", text.lowercase())
        // The next phrase goes on after it.
        v.onPartial("bene"); v.onResult("bene"); idle()
        assertEquals("ciao come stai bene ", text.lowercase())
    }

    @Test fun aKeyKeepsWhatWasHeardAndTypesAfterIt() {
        ime.voiceCallbacks.onPartial("ciao"); idle()
        ime.onPress(Key(KeyType.CHAR, "x"))
        type("x")
        assertEquals("ciaox", text.lowercase())
    }

    private fun slotTexts() = ime.suggestionBar!!.slotsForTest().filterNotNull().map { it.text }

    @Test fun colonAndAWordOffersEmoji() {
        type("ciao :cane")
        val found = ime.suggestionBar!!.slotsForTest().filterNotNull()
        assertTrue(found.isNotEmpty())
        assertTrue(found.all { it.emoji })
        assertTrue(found.map { it.text }.contains("🐶"))
        // Choosing one replaces the colon and the word.
        ime.onSlot(found.first { it.text == "🐶" })
        idle()
        assertEquals("ciao 🐶", text)
    }

    @Test fun smartEmojiSearchCanBeSwitchedOffAndIgnoresLinks() {
        type("vai su http:ciao")
        assertTrue(slotTexts().none { it == "🐶" })
        assertTrue(ime.suggestionBar!!.slotsForTest().filterNotNull().none { it.emoji })
        app.prefs.sp.edit().putBoolean(K.SMART_EMOJI, false).commit(); idle()
        type(" :cane")
        assertTrue(ime.suggestionBar!!.slotsForTest().filterNotNull().none { it.emoji })
    }

    @Test fun knownWordsAreLeftAlone() {
        type("casa ")
        assertEquals("casa ", text)
    }

    @Test fun accentIsAddedWhenOnlyTheAccentIsMissing() {
        type("perche ")
        assertEquals("perché ", text)
    }

    @Test fun doubleSpaceTypesAFullStop() {
        type("casa  ")
        assertEquals("casa. ", text)
    }

    @Test fun doubleSpaceCanBeSwitchedOff() {
        app.prefs.putBoolean(K.DOUBLE_SPACE, false)
        type("casa  ")
        assertEquals("casa  ", text)
    }

    @Test fun autocorrectCanBeSwitchedOff() {
        app.prefs.putBoolean(K.AUTOCORRECT, false); idle()
        type("ciaoo ")
        assertEquals("ciaoo ", text)
    }

    @Test fun passwordFieldsAreTypedAsTheyAreAndNothingIsLearned() {
        start(InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD)
        type("ciaoo ")
        assertEquals("ciaoo ", text)
        assertNull(app.cachedEngine("it")?.user?.count("ciaoo")?.takeIf { it > 0 })
    }

    @Test fun thePickedSuggestionReplacesTheWordAndAddsASpace() {
        type("per")
        ime.onSlot(Slot("persona"))
        assertEquals("persona ", text)
    }

    @Test fun punctuationRemovesTheSpaceAddedAfterASuggestion() {
        type("per")
        ime.onSlot(Slot("persona"))
        ime.onText(Key(KeyType.CHAR, ","), ","); idle()
        assertEquals("persona,", text)
    }

    @Test fun whatIsTypedIsLearnedAndStopsBeingCorrected() {
        type("xqzjk ")   // not a word; far from everything, so typed as it is
        assertEquals("xqzjk ", text)
        assertTrue(app.engine("it").user.count("xqzjk") > 0)
    }

    @Test fun nextWordFollowsWhatWasWrittenOften() {
        repeat(3) { type("ciao casa ") }
        idle()
        val eng = app.engine("it")
        assertEquals("casa", eng.suggester.nextWords("ciao", null, 3, com.metrowin.keyboard.engine.SuggestOptions()).first())
    }

    @Test fun capitalAtTheStartOfASentence() {
        start(InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES)
        assertEquals(1, ime.shiftState)
        type("c")
        assertEquals("C", text)
        assertEquals(0, ime.shiftState)
    }

    @Test fun launcherSearchBoxGetsNoCorrectionAndNoLearning() {
        start(pkg = "com.metrowin.launcher")
        type("ciaoo ")
        assertEquals("ciaoo ", text)
        assertEquals(0, app.engine("it").user.count("ciaoo"))
    }

    @Test fun apostropheBreaksWordsInItalianButNotInEnglish() {
        type("l'")
        assertEquals("l'", text)
        // Italian: "l'" is not a word to correct, and the next word starts fresh.
        type("ora")
        assertEquals("l'ora", text)
    }

    @Test fun languageSwitchChangesLayoutAndKeepsTyping() {
        app.prefs.languages = listOf("it", "en")
        start()
        ime.onFunction(Key(KeyType.LANGUAGE), false); idle()
        assertEquals("en", app.prefs.currentLanguage)
        type("the ")
        assertEquals("the ", text)
    }

    private fun swipePath(): List<SwipePoint> {
        val kb = ime.keyboardView!!
        kb.measure(View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED))
        kb.layout(0, 0, 1080, kb.measuredHeight)
        val centers = kb.letterCenters()
        val pts = ArrayList<SwipePoint>()
        val word = "grazie"
        for (i in 1 until word.length) {
            val a = centers.getValue(word[i - 1]); val b = centers.getValue(word[i])
            for (s in 0 until 10) pts += SwipePoint(a.x + (b.x - a.x) * s / 10f, a.y + (b.y - a.y) * s / 10f)
        }
        pts += centers.getValue(word.last())
        return pts
    }

    @Test fun delayedSwipeCannotTypeInAnotherEditor() {
        val pending = mutableListOf<Runnable>()
        ime.worker = java.util.concurrent.Executor { pending += it }
        ime.onSwipe(swipePath())
        assertTrue(pending.isNotEmpty())
        ime.worker = java.util.concurrent.Executor { it.run() }
        start(pkg = "com.other")
        pending.forEach { it.run() }
        idle()
        assertEquals("", text)
    }

    @Test fun swipeOverTheLettersWritesTheWord() {
        val pts = swipePath()
        ime.onSwipe(pts); idle()
        assertEquals("grazie ", text)
    }

    @Test fun numberFieldsGetTheNumberPad() {
        start(InputType.TYPE_CLASS_NUMBER)
        val kb = ime.keyboardView!!
        kb.measure(View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED))
        kb.layout(0, 0, 1080, kb.measuredHeight)
        assertTrue(kb.letterCenters().isEmpty())
    }

    @Test fun enterRunsTheEditorAction() {
        start(imeOptions = EditorInfo.IME_ACTION_SEARCH)
        var action = -1
        box.setOnEditorActionListener { _, a, _ -> action = a; true }
        type("casa")
        ime.onFunction(Key(KeyType.ENTER), false); idle()
        assertEquals(EditorInfo.IME_ACTION_SEARCH, action)
    }

    // --- suggestions are everywhere except where the text is secret ------------------------------------------------------

    @Test fun suggestionsStillAppearWhereTheAppAsksForNone() {
        start(InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS)
        type("cia")
        assertTrue(slotTexts().isNotEmpty())
        // The app asked for no corrections, and gets none.
        type("oo ")
        assertEquals("ciaoo ", text)
    }

    @Test fun theAppsRequestForNoSuggestionsIsRespectedWhenTheUserWantsThat() {
        app.prefs.putBoolean(K.SUGGEST_IGNORE_FLAG, false)
        start(InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS)
        type("cia")
        assertTrue(slotTexts().isEmpty())
    }

    @Test fun passwordFieldsNeverShowSuggestions() {
        for (variation in listOf(InputType.TYPE_TEXT_VARIATION_PASSWORD, InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD, InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD)) {
            start(InputType.TYPE_CLASS_TEXT or variation)
            type("cia")
            assertTrue("variation $variation", slotTexts().isEmpty())
        }
        start(InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_VARIATION_PASSWORD)
        assertTrue(slotTexts().isEmpty())
    }

    @Test fun emailAndWebAddressFieldsGetWordsButNoCorrection() {
        for (variation in listOf(InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS, InputType.TYPE_TEXT_VARIATION_URI)) {
            start(InputType.TYPE_CLASS_TEXT or variation)
            type("cia")
            assertTrue("variation $variation", slotTexts().isNotEmpty())
            type("oo ")
            assertEquals("variation $variation", "ciaoo ", text)
        }
    }

    @Test fun nothingIsGuessedBeforeTheFirstLetterOfAnEmailAddress() {
        start(InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS)
        assertTrue(slotTexts().isEmpty())
    }

    @Test fun leavingAPasswordFieldForATextFieldBringsTheWordsBack() {
        start(InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD)
        assertTrue(slotTexts().isEmpty())
        start()
        type("per")
        assertTrue(slotTexts().isNotEmpty())
    }

    // --- Japanese: rōmaji becomes kana as it is typed ------------------------------------------------------------------

    private fun useJapanese() {
        app.prefs.sp.edit().putString(K.LANGUAGES, "ja").putString(K.CURRENT_LANGUAGE, "ja").commit()
        start()
    }

    @Test fun japaneseLayoutIsThereAndWritesRomajiAsKana() {
        val ja = app.layouts.get("ja")!!
        assertTrue(ja.romaji)
        assertEquals("、", ja.comma); assertEquals("。", ja.period)
        assertEquals("日本語", ja.name)
    }

    @Test fun romajiBecomesKanaAsItIsTyped() {
        useJapanese()
        type("konnichiha")
        assertEquals("こんにちは", text)
        type("k")
        assertEquals("こんにちはk", text)
    }

    @Test fun spaceWritesTheKanaAndNoSpace() {
        useJapanese()
        type("nihon ")
        assertEquals("にほん", text)
        // And the next word goes on after it.
        type("go ")
        assertEquals("にほんご", text)
    }

    @Test fun enterWritesTheKanaAndNothingElse() {
        useJapanese()
        type("nihon")
        ime.onFunction(Key(KeyType.ENTER), false); idle()
        assertEquals("にほん", text)
    }

    /** The tiny dictionary of the tests (tools/ja/test_data), as the main dictionary. */
    private fun useDictionary(extra: List<com.metrowin.keyboard.engine.JaSource> = emptyList()) {
        val bytes = javaClass.classLoader!!.getResourceAsStream("ja/fixture.mwj")!!.use { it.readBytes() }
        app.ja.useForTest(com.metrowin.keyboard.engine.JaDictionary(java.nio.ByteBuffer.wrap(bytes)), extra)
    }

    private fun bar() = ime.suggestionBar!!
    private fun first() = bar().slotsForTest().filterNotNull().first()

    @Test fun withoutADictionaryTheBarOffersTheKana() {
        // Exercise fallback deterministically even when a local core.mwj is installed.
        app.prefs.putBoolean(K.JA_CONVERT, false)
        useJapanese()
        type("nihon")
        assertEquals(listOf("にほん", "ニホン", "nihon", "ｎｉｈｏｎ"),
            (bar().slotsForTest().filterNotNull() + bar().moreForTest()).map { it.text })
        ime.onSlot(bar().slotsForTest().filterNotNull()[1]); idle()
        assertEquals("ニホン", text)
    }

    @Test fun withTheDictionarySpaceWritesTheConversion() {
        useDictionary(); useJapanese()
        type("kyouhaiitenkidesune")
        assertEquals("今日はいい天気ですね", first().text)
        assertTrue(first().best)
        type(" ")
        assertEquals("今日はいい天気ですね", text)
    }

    @Test fun aPhraseCanBeChosenAndTheRestStaysToBeConverted() {
        useDictionary(); useJapanese()
        type("kyouhaiitenkidesune")
        // The bar offers the first phrase alone; choosing it writes it and leaves the rest of the kana to convert.
        val phrase = (bar().slotsForTest().filterNotNull() + bar().moreForTest()).first { it.text == "今日は" }
        assertEquals(4, phrase.span)
        ime.onSlot(phrase); idle()
        assertEquals("今日はいいてんきですね", text)
        assertEquals("いい天気ですね", first().text)
        type(" ")
        assertEquals("今日はいい天気ですね", text)
    }

    @Test fun whatWasChosenComesFirstTheNextTime() {
        useDictionary(); useJapanese()
        type("kanji")
        assertEquals("感じ", first().text)
        ime.onSlot(bar().slotsForTest().filterNotNull().first { it.text == "漢字" }); idle()
        assertEquals("漢字", text)
        type("kanji")
        assertEquals("漢字", first().text)
    }

    @Test fun privateJapaneseUsesTheDictionaryWithoutReadingOrUpdatingChoices() {
        useDictionary()
        app.ja.learn("かんじ", "漢字")
        val saved = app.ja.history.serialize()
        app.prefs.incognito = true
        useJapanese()
        type("kanji")
        assertEquals("感じ", first().text)
        type(" ")
        assertEquals("感じ", text)
        type("kanji")
        ime.onSlot(bar().slotsForTest().filterNotNull().first { it.text == "漢字" })
        assertEquals("感じ漢字", text)
        assertEquals(saved, app.ja.history.serialize())
        app.prefs.incognito = false
        start()
        type("kanji")
        assertEquals("漢字", first().text)
    }

    @Test fun japaneseRespectsEditorPrivacyAndDisabledPersonalLearning() {
        useDictionary(); useJapanese()
        start(imeOptions = EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING)
        type("kyou ")
        assertEquals("今日", text)
        assertTrue(app.ja.history.isEmpty)
        app.prefs.putBoolean(K.LEARN, false)
        start()
        type("kyouha")
        ime.onText(Key(KeyType.CHAR, "。"), "。")
        assertEquals("今日は。", text)
        assertTrue(app.ja.history.isEmpty)
    }

    @Test fun perAppPrivacyAppliesToPartialConversionAndItsSuffix() {
        useDictionary()
        app.rules.set("com.example", AppRules.PRIVATE, true)
        useJapanese()
        type("kyouhaiitenkidesune")
        val phrase = (bar().slotsForTest().filterNotNull() + bar().moreForTest()).first { it.text == "今日は" }
        ime.onSlot(phrase); idle()
        app.rules.set("com.example", AppRules.PRIVATE, false)
        idle()
        type(" ")
        assertEquals("今日はいい天気ですね", text)
        assertTrue(app.ja.history.isEmpty)
        type("kyou ")
        assertFalse(app.ja.history.isEmpty)
    }

    @Test fun switchingIncognitoMidCompositionDiscardsOldCandidatesAndStaysPrivate() {
        useDictionary(); useJapanese()
        type("kanji")
        val stale = first()
        app.prefs.incognito = true
        idle()
        app.prefs.incognito = false
        idle()
        ime.onSlot(stale)
        assertEquals("かんじ", text)
        type(" ")
        assertEquals("感じ", text)
        assertTrue(app.ja.history.isEmpty)
    }

    @Test fun staleJapaneseTapCannotReplaceANewerReadingOrAnotherField() {
        useDictionary(); useJapanese()
        type("kyou")
        val stale = first()
        type("ha")
        ime.onSlot(stale)
        assertEquals("きょうは", text)
        start()
        type("kyou")
        ime.onSlot(stale)
        assertEquals("きょう", text)
        assertTrue(app.ja.history.isEmpty)
    }

    @Test fun rejectedJapaneseCommitPreservesCompositionAndDoesNotLearn() {
        useDictionary(); useJapanese()
        type("kanji")
        val real = ime.ic!!
        ime.ic = object : android.view.inputmethod.InputConnectionWrapper(real, false) {
            override fun commitText(text: CharSequence?, newCursorPosition: Int) = false
        }
        type(" ")
        assertEquals("かんじ", text)
        assertTrue(app.ja.history.isEmpty)
        ime.ic = real
        type(" ")
        assertEquals("感じ", text)
        assertFalse(app.ja.history.isEmpty)
    }

    @Test fun rejectedSuffixCompositionFallsBackToPlainKana() {
        useDictionary(); useJapanese()
        type("kyouhaiitenkidesune")
        val phrase = (bar().slotsForTest().filterNotNull() + bar().moreForTest()).first { it.text == "今日は" }
        ime.ic = object : android.view.inputmethod.InputConnectionWrapper(ime.ic!!, false) {
            override fun setComposingText(text: CharSequence?, newCursorPosition: Int) = false
        }
        ime.onSlot(phrase); idle()
        assertEquals("今日はいいてんきですね", text)
        assertTrue(bar().slotsForTest().filterNotNull().isEmpty())
    }

    @Test fun delayedJapaneseResultCannotReappearInAnotherEditor() {
        useDictionary(); useJapanese()
        val jobs = mutableListOf<Runnable>()
        ime.worker = java.util.concurrent.Executor { jobs.add(it) }
        type("kyou")
        assertTrue(jobs.isNotEmpty())
        // Complete a lookup, then change editors before the main thread processes the result.
        jobs.toList().forEach { it.run() }
        start(InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD)
        idle()
        assertTrue(bar().slotsForTest().filterNotNull().isEmpty())
        assertTrue(bar().moreForTest().isEmpty())
        assertEquals("", text)
    }

    @Test fun aLetterStillWaitingDoesNotTakeTheConversionsAway() {
        useDictionary(); useJapanese()
        type("kyouhak")
        // はk: the kana that are final are converted, the k waits.
        assertEquals("今日は", first().text)
        type(" ")
        assertEquals("今日はk", text)
    }

    @Test fun conversionCanBeSwitchedOff() {
        useDictionary()
        app.prefs.putBoolean(K.JA_CONVERT, false)
        useJapanese()
        type("kyou ")
        assertEquals("きょう", text)
    }

    @Test fun punctuationEndsTheWordWithItsConversion() {
        useDictionary(); useJapanese()
        type("kyouha")
        ime.onText(Key(KeyType.CHAR, "。"), "。"); idle()
        assertEquals("今日は。", text)
    }

    @Test fun enterWritesTheKanaAsTheyAre() {
        useDictionary(); useJapanese()
        type("kyou")
        ime.onFunction(Key(KeyType.ENTER), false); idle()
        assertEquals("きょう", text)
    }

    @Test fun backspaceTakesBackTheLastThingOnScreen() {
        useJapanese()
        type("kak")
        assertEquals("かk", text)
        backspace(); assertEquals("か", text)
        backspace(); assertEquals("", text)
    }

    @Test fun theIdeographicCommaEndsTheWord() {
        useJapanese()
        type("nihon")
        ime.onText(Key(KeyType.CHAR, "、"), "、"); idle()
        assertEquals("にほん、", text)
    }

    @Test fun passwordFieldsStayInLetters() {
        useJapanese()
        start(InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD)
        type("ka")
        assertEquals("ka", text)
    }

    // --- more suggestions on the strip -----------------------------------------------------------------------------------

    @Test fun moreThanThreeSuggestionsWaitOnTheStrip() {
        type("ca")
        val bar = ime.suggestionBar!!
        val more = bar.moreForTest()
        assertTrue("more: $more", more.isNotEmpty())
        assertTrue(more.size <= 9)
        // Twelve at most in all, and none twice.
        val all = bar.slotsForTest().filterNotNull() + more
        assertTrue(all.size <= 12)
        assertEquals(all.size, all.map { it.text.lowercase() }.toSet().size)
        // They are all on the strip, the three of the word in the middle of it.
        assertEquals(all.size, bar.stripForTest().count { it != null })
    }

    @Test fun theSettingTurnsTheMoreSuggestionsOff() {
        app.prefs.putBoolean(K.MORE_SUGGESTIONS, false)
        start()
        type("ca")
        assertTrue(ime.suggestionBar!!.moreForTest().isEmpty())
    }

    @Test fun theQuickButtonCanBeLeftOut() {
        app.prefs.putString(K.QUICK_TOOL, "none")
        start()
        assertNull(com.metrowin.keyboard.ui.Tool.quickFrom(app.prefs.quickTool))
    }

    // --- the space bar: languages, speed and counts ----------------------------------------------------------------------

    private fun spaceStats() = ime.keyboardView!!.spaceStatsForTest()
    private fun spaceLanguages() = ime.keyboardView!!.spaceLanguagesForTest()

    @Test fun theSpaceBarNamesTheLanguagesTheSuggestionsComeFrom() {
        app.prefs.languages = listOf("it", "en")
        start()
        // Italian keys, and English mixed in (the default): "Italiano / English".
        assertEquals(listOf("Italiano", "English"), spaceLanguages())
        // Not when the languages are not mixed, nor when the setting is off, nor where nothing is suggested.
        app.prefs.sp.edit().putBoolean(K.MULTI_LANG, false).commit(); start()
        assertEquals(listOf("Italiano"), spaceLanguages())
        app.prefs.sp.edit().putBoolean(K.MULTI_LANG, true).putBoolean(K.SPACE_LANGS, false).commit(); start()
        assertEquals(listOf("Italiano"), spaceLanguages())
        app.prefs.sp.edit().putBoolean(K.SPACE_LANGS, true).commit()
        start(InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD)
        assertEquals(listOf("Italiano"), spaceLanguages())
    }

    @Test fun aLanguageWithoutAWordListIsNotClaimedAsAPredictionLanguage() {
        // Arabic has a keyboard but no dictionary: nothing is predicted in it, so the bar does not say so.
        app.prefs.sp.edit().putString(K.LANGUAGES, "it,ar").commit(); start()
        assertEquals(listOf("Italiano"), spaceLanguages())
    }

    @Test fun theNumbersAreOffUnlessAsked() {
        type("ciao come stai "); idle()
        assertNull(spaceStats())
    }

    @Test fun wordsAndLettersCountWhatIsTypedInThisField() {
        app.prefs.sp.edit().putString(K.SPACE_STATS, "both").commit(); start()
        type("ciaoo come stai "); idle()
        val s = spaceStats()!!
        assertEquals("the corrected word counts as it was written", 3, s.words)
        assertEquals("the original spelling counts even after autocorrection", 5 + 4 + 4, s.letters)
        assertNotNull("speed is told once there is enough to tell", s.wpm)
    }

    @Test fun theWordBeingTypedIsCountedAsItIsTyped() {
        app.prefs.sp.edit().putString(K.SPACE_STATS, "counts").commit(); start()
        type("ciao com"); idle()
        assertEquals(2, spaceStats()!!.words); assertEquals(4 + 3, spaceStats()!!.letters)
    }

    @Test fun anotherFieldStartsTheNumbersAgain() {
        app.prefs.sp.edit().putString(K.SPACE_STATS, "both").commit(); start()
        type("ciao come stai "); idle()
        assertTrue(spaceStats()!!.words >= 3)
        start()
        assertEquals(0, spaceStats()!!.words); assertEquals(0, spaceStats()!!.letters); assertNull(spaceStats()!!.wpm)
    }

    @Test fun theSameFieldComingBackKeepsThem() {
        app.prefs.sp.edit().putString(K.SPACE_STATS, "both").commit(); start()
        type("ciao come "); idle()
        val info = ime.info
        ime.onStartInputView(info, true)       // the same field again (a turn of the phone, the keyboard hidden and shown)
        idle()
        assertEquals(2, spaceStats()!!.words)
    }

    @Test fun nothingIsCountedInASecretField() {
        app.prefs.sp.edit().putString(K.SPACE_STATS, "both").commit()
        start(InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD)
        type("secret words "); idle()
        assertNull(spaceStats())
    }

    @Test fun theNumbersGoOffWithTheSetting() {
        app.prefs.sp.edit().putString(K.SPACE_STATS, "both").commit(); start()
        type("ciao "); idle()
        assertNotNull(spaceStats())
        app.prefs.sp.edit().putString(K.SPACE_STATS, "off").commit(); start()
        assertNull(spaceStats())
    }

    private fun pickJapanese(value: String) {
        ime.onSlot((bar().slotsForTest().filterNotNull() + bar().moreForTest()).first { it.text == value })
        idle()
    }

    @Test fun backspaceReopensTheReadingAndLetsMeChooseAgain() {
        useDictionary(); useJapanese()
        type("kanji ")
        assertEquals("感じ", text)
        backspace()
        assertEquals("かんじ", text)
        assertTrue(app.ja.history.isEmpty)
        pickJapanese("漢字")
        assertEquals("漢字", text)
        backspace()
        assertEquals("かんじ", text)
        assertEquals("感じ", first().text)
        backspace()
        assertEquals("かん", text)
    }

    @Test fun latinAndNumericChoicesCanBeReopenedWithoutLearningThem() {
        useDictionary(); useJapanese()
        type("kanji")
        pickJapanese("ｋａｎｊｉ")
        assertEquals("ｋａｎｊｉ", text)
        backspace()
        assertEquals("かんじ", text)
        pickJapanese("kanji")
        type("2026")
        pickJapanese("二千二十六")
        assertEquals("kanji二千二十六", text)
        backspace()
        assertEquals("kanji2026", text)
        assertTrue(app.ja.history.isEmpty)
    }

    @Test fun aPrivateReconversionRemainsPrivate() {
        useDictionary()
        app.prefs.incognito = true
        useJapanese()
        type("kanji ")
        backspace()
        assertEquals("かんじ", text)
        pickJapanese("漢字")
        assertTrue(app.ja.history.isEmpty)
    }

    @Test fun aNewEditorWithIdenticalTextCannotReopenThePreviousConversion() {
        useDictionary(); useJapanese()
        type("kanji ")
        start()
        box.setText("感じ")
        box.setSelection(2)
        backspace()
        assertNotEquals("かんじ", text)
        assertTrue(bar().slotsForTest().filterNotNull().isEmpty())
    }

    @Test fun aRefusedReconversionKeepsTheAcceptedTextAndHistory() {
        useDictionary(); useJapanese()
        var reject = false
        ime.ic = object : android.view.inputmethod.InputConnectionWrapper(ime.ic!!, false) {
            override fun setComposingText(text: CharSequence?, newCursorPosition: Int): Boolean =
                !reject && text != null && super.setComposingText(text, newCursorPosition)
        }
        type("kanji ")
        val saved = app.ja.history.serialize()
        reject = true
        backspace()
        assertEquals("感じ", text)
        assertEquals(saved, app.ja.history.serialize())
    }

    @Test fun punctuationAndElapsedTimeDisarmReconversion() {
        useDictionary(); useJapanese()
        type("kanji ")
        ime.onText(Key(KeyType.CHAR, "。"), "。")
        backspace()
        assertNotEquals("かんじ", text)
        start()
        type("kanji ")
        ShadowLooper.idleMainLooper(6, TimeUnit.SECONDS)
        backspace()
        assertNotEquals("かんじ", text)
    }

    private fun openChoices(): android.view.ViewGroup {
        val toggle = ime.japaneseExpand!!
        assertEquals(View.VISIBLE, toggle.visibility)
        assertTrue(toggle.performClick())
        idle()
        return ime.japanesePanel!!.getChildAt(0) as android.view.ViewGroup
    }

    private fun candidateCells(grid: android.view.ViewGroup) =
        (0 until grid.childCount).map { grid.getChildAt(it) as android.widget.TextView }

    @Test fun deepHomophonesAreOnlyInThePanelAndUseTheNormalCommitPath() {
        val words = com.metrowin.keyboard.engine.JaTextWords().apply {
            repeat(60) { add("ぬ", com.metrowin.keyboard.engine.JaWord("候補$it", 1, 1, 100 + it)) }
        }
        useDictionary(listOf(words)); useJapanese()
        type("nu")
        val strip = bar().slotsForTest().filterNotNull() + bar().moreForTest()
        assertTrue(strip.size <= 12)
        assertFalse(strip.any { it.text == "候補35" })
        val cells = candidateCells(openChoices())
        assertTrue(cells.size in 36..48)
        assertEquals(strip.map { it.text }, cells.take(strip.size).map { it.text.toString() })
        cells.first { it.text.toString() == "候補35" }.performClick()
        assertEquals("候補35", text)
        assertNull(ime.japanesePanel)
        backspace()
        assertEquals("ぬ", text)
    }

    @Test fun changingPrivacyWhileExpandedRetiresTheOldCells() {
        useDictionary(); useJapanese()
        app.ja.learn("かんじ", "個人用")
        val saved = app.ja.history.serialize()
        type("kanji")
        val old = candidateCells(openChoices()).first { it.text.toString() == "個人用" }
        app.prefs.incognito = true
        idle()
        assertNull(ime.japanesePanel)
        old.performClick()
        assertEquals("かんじ", text)
        val privateCells = candidateCells(openChoices())
        assertFalse(privateCells.any { it.text.toString() == "個人用" })
        privateCells.first { it.text.toString() == "漢字" }.performClick()
        assertEquals("漢字", text)
        assertEquals(saved, app.ja.history.serialize())
    }

    @Test fun expandedChoiceCommitsAndCanBeReopenedWithBackspace() {
        useDictionary(); useJapanese()
        type("kanji")
        val grid = openChoices()
        assertEquals(View.INVISIBLE, ime.keyboardView!!.visibility)
        candidateCells(grid).first { it.text.toString() == "漢字" }.performClick()
        assertEquals("漢字", text)
        assertNull(ime.japanesePanel)
        assertEquals(View.VISIBLE, ime.keyboardView!!.visibility)
        backspace()
        assertEquals("かんじ", text)
    }

    @Test fun closingTheGridPreservesTheReadingAndRejectsAnOldTap() {
        useDictionary(); useJapanese()
        type("kanji")
        val old = candidateCells(openChoices()).first()
        ime.japaneseExpand!!.performClick()
        assertNull(ime.japanesePanel)
        old.performClick()
        assertEquals("かんじ", text)
        type(" ")
        assertEquals("感じ", text)
    }

    @Test fun expandedPartialChoiceLeavesTheRemainingKana() {
        useDictionary(); useJapanese()
        type("kyouhaiitenkidesune")
        candidateCells(openChoices()).first { it.text.toString() == "今日は" }.performClick()
        idle()
        assertEquals("今日はいいてんきですね", text)
        assertEquals("いい天気ですね", first().text)
        assertNull(ime.japanesePanel)
    }

    @Test fun switchingEditorsDiscardsTheGridAndPendingResults() {
        useDictionary(); useJapanese()
        type("kanji")
        val jobs = mutableListOf<Runnable>()
        ime.worker = java.util.concurrent.Executor { jobs.add(it) }
        val old = candidateCells(openChoices()).first()
        assertTrue(jobs.isNotEmpty())
        jobs.toList().forEach { it.run() }
        start(InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD)
        old.performClick()
        assertEquals("", text)
        assertNull(ime.japanesePanel)
        assertEquals(View.GONE, ime.japaneseExpand!!.visibility)
    }

    @Test fun moreSuggestionsSettingAndFallbackAreRespected() {
        app.prefs.putBoolean(K.JA_CONVERT, false)
        useJapanese()
        type("2026")
        val cells = candidateCells(openChoices())
        assertEquals(listOf("2026", "２０２６", "二〇二六", "二千二十六"), cells.map { it.text.toString() })
        ime.japaneseExpand!!.performClick()
        app.prefs.putBoolean(K.MORE_SUGGESTIONS, false)
        start()
        type("kanji")
        assertEquals(View.GONE, ime.japaneseExpand!!.visibility)
        assertNull(ime.japanesePanel)
    }

    @Test fun expandedChoicesFitMoreColumnsWithoutChangingKeyboardHeight() {
        useDictionary(); useJapanese()
        type("kanji")
        val grid = openChoices()
        val host = ime.keyboardView!!.parent as android.widget.FrameLayout
        fun countAt(dp: Int): Int {
            val w = (dp * app.resources.displayMetrics.density).toInt()
            host.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED))
            host.layout(0, 0, w, host.measuredHeight)
            assertTrue(host.height > 0)
            assertEquals(ime.keyboardView!!.height, ime.japanesePanel!!.height)
            val cells = candidateCells(grid)
            assertTrue(cells.all { it.width > 0 && it.left >= 0 && it.right <= w })
            return cells.count { it.top == cells.first().top }
        }
        assertTrue(countAt(900) > countAt(320))
    }

    private fun editPhrases(): com.metrowin.keyboard.ui.JapanesePhraseEditor {
        openChoices()
        assertEquals(View.VISIBLE, ime.phraseButton!!.visibility)
        assertTrue(ime.phraseButton!!.performClick())
        idle()
        return ime.phraseEditor!!
    }

    private fun pickPhrase(value: String) {
        val grid = ime.phraseEditor!!.choices!!.getChildAt(0) as android.view.ViewGroup
        candidateCells(grid).first { it.text.toString() == value }.performClick()
        idle()
    }

    @Test fun aPhraseCanBeRevisitedBeforeOneReversibleCommit() {
        useDictionary(); useJapanese()
        type("kyouhaiitenkidesune")
        val ui = editPhrases()
        pickPhrase("きょうは")
        ui.select(1); idle()
        val second = ui.draft!!.kana
        pickPhrase(second)
        ui.select(0); idle()
        assertEquals("きょうは", ui.draft!!.active.text)
        pickPhrase("今日は")
        assertEquals(second, ui.draft!!.parts[1].text)
        assertEquals("きょうはいいてんきですね", text)
        assertTrue(app.ja.history.isEmpty)
        val sentence = ui.draft!!.sentence
        ui.confirm.performClick(); idle()
        assertEquals(sentence, text)
        assertNull(ime.japanesePanel)
        assertEquals(View.VISIBLE, ime.keyboardView!!.visibility)
        backspace()
        assertEquals("きょうはいいてんきですね", text)
        assertTrue(app.ja.history.isEmpty)
    }

    @Test fun phraseControlsMoveOneSyllableAndCancelDoesNotCommit() {
        useDictionary(); useJapanese()
        type("kyou")
        val ui = editPhrases()
        ui.shorter.performClick(); idle()
        assertEquals("きょ", ui.draft!!.kana)
        assertFalse(ui.shorter.isEnabled)
        ui.longer.performClick(); idle()
        assertEquals("きょう", ui.draft!!.kana)
        assertFalse(ui.longer.isEnabled)
        ui.discard.performClick(); idle()
        assertNull(ime.phraseEditor)
        assertEquals("きょう", text)
        assertTrue(app.ja.history.isEmpty)
        type("ha ")
        assertEquals("今日は", text)
    }

    @Test fun phraseModeNeverConsumesAPendingConsonantOrAnIdentifier() {
        useDictionary(); useJapanese()
        type("kyouk")
        openChoices()
        assertEquals(View.GONE, ime.phraseButton!!.visibility)
        start()
        type("2026")
        openChoices()
        assertEquals(View.GONE, ime.phraseButton!!.visibility)
    }

    @Test fun rejectingTheFinalEditKeepsTheDraftForRetry() {
        useDictionary(); useJapanese()
        var reject = true
        ime.ic = object : android.view.inputmethod.InputConnectionWrapper(ime.ic!!, false) {
            override fun commitText(text: CharSequence?, newCursorPosition: Int): Boolean =
                !reject && text != null && super.commitText(text, newCursorPosition)
        }
        type("kanji")
        val ui = editPhrases()
        pickPhrase("漢字")
        ui.confirm.performClick()
        assertSame(ui, ime.phraseEditor)
        assertEquals("かんじ", text)
        assertTrue(app.ja.history.isEmpty)
        reject = false
        ui.confirm.performClick()
        assertEquals("漢字", text)
        assertNull(ime.phraseEditor)
    }

    @Test fun privateDraftDoesNotReadOrChangeHistory() {
        useDictionary()
        app.ja.learn("かんじ", "個人用")
        val saved = app.ja.history.serialize()
        app.prefs.incognito = true
        useJapanese()
        type("kanji")
        val ui = editPhrases()
        assertEquals("感じ", ui.draft!!.sentence)
        pickPhrase("漢字")
        ui.confirm.performClick()
        assertEquals("漢字", text)
        assertEquals(saved, app.ja.history.serialize())
    }

    @Test fun aLatePhraseLookupCannotReturnInAnotherEditor() {
        useDictionary(); useJapanese()
        type("kyouhaiitenkidesune")
        // The editor captures its executor on creation. Delay only the boundary change.
        val direct = ime.worker
        val jobs = mutableListOf<Runnable>()
        var defer = false
        ime.worker = java.util.concurrent.Executor { job ->
            if (defer) jobs.add(job) else direct.execute(job)
        }
        val ui = editPhrases()
        assertTrue(ui.shorter.isEnabled)
        defer = true
        assertTrue(ui.shorter.performClick())
        defer = false
        assertEquals(1, jobs.size)
        // Queue the result on the main looper. start() switches editors before draining it.
        jobs.single().run()
        start(InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD)
        ui.confirm.performClick()
        assertNull(ime.phraseEditor)
        assertNull(ui.draft)
        assertEquals("", text)
    }

    @Test fun consecutiveConversionsLearnContextAndReopenReversesIt() {
        useDictionary(); useJapanese()
        repeat(5) { app.ja.learn("かんじ", "感じ") }
        type("kyou ")
        val left = text
        val before = app.ja.history.serialize()
        type("kanji")
        assertEquals("感じ", first().text)
        ime.onSlot((bar().slotsForTest().filterNotNull() + bar().moreForTest()).first { it.text == "漢字" })
        idle()
        assertEquals("漢字", app.ja.convert("かんじ", 1, true, left)!!.first().text)
        backspace()
        assertEquals(before, app.ja.history.serialize())
        assertEquals("感じ", first().text)
        ime.onSlot((bar().slotsForTest().filterNotNull() + bar().moreForTest()).first { it.text == "漢字" })
        idle()
        type("kyou kanji")
        assertEquals("漢字", first().text)
        type(" ")
        assertEquals(left + "漢字" + left + "漢字", text)
    }

    @Test fun identicalTextInAnotherEditorDoesNotSupplyContext() {
        useDictionary(); useJapanese()
        type("kyou ")
        val left = text
        repeat(5) { app.ja.learn("かんじ", "感じ") }
        app.ja.learn("かんじ", "漢字", left)
        start()
        ime.ic!!.commitText(left, 1)
        type("kanji")
        assertEquals("感じ", first().text)
    }

    @Test fun punctuationBreaksThePreviousConversionLink() {
        useDictionary(); useJapanese()
        type("kyou ")
        repeat(5) { app.ja.learn("かんじ", "感じ") }
        app.ja.learn("かんじ", "漢字", text)
        ime.onText(Key(KeyType.CHAR, "。"), "。")
        type("kanji")
        assertEquals("感じ", first().text)
    }

    @Test fun highlightedCorrectionMatchesSpaceAndExpires() {
        type("ciaoo")
        val slot = bar().slotsForTest().filterNotNull().single { it.automatic }
        assertEquals("ciao", slot.text)
        type(" ")
        assertEquals(slot.text + " ", text)
        ime.onSlot(slot)
        assertEquals("ciao ", text)
    }

    @Test fun keepHashtagsLiteral() {
        type("#ciaoo")
        assertFalse(bar().slotsForTest().any { it?.automatic == true })
        type(" ")
        assertEquals("#ciaoo ", text)
    }

    @Test fun noAutomaticHighlightWhenSuggestionsAreOff() {
        start(InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS)
        type("ciaoo")
        assertFalse(bar().slotsForTest().any { it?.automatic == true })
    }

    @Test fun undoSurvivesSpaceWithoutLearning() {
        app.prefs.putBoolean(K.LEARN, false)
        start()
        type("ciaoo ")
        backspace()
        type(" ")
        assertEquals("ciaoo ", text)
    }

    @Test fun selectedWordIsReplacedOnlyOnTap() {
        box.setText("uno ciaoo tre")
        box.setSelection(4, 9)
        ime.onUpdateSelection(0, 0, 4, 9, -1, -1)
        idle()
        assertEquals("uno ciaoo tre", text)
        val slot = bar().slotsForTest().filterNotNull().first { it.text == "ciao" }
        assertFalse(slot.automatic)
        ime.onSlot(slot)
        assertEquals("uno ciao tre", text)
    }

    @Test fun deletingFirstLetterRestoresSpanishShift() {
        type("¿")
        assertEquals(1, ime.shiftState)
        type("c")
        backspace()
        assertEquals(1, ime.shiftState)
    }

    @Test fun changingSelectionDiscardsOldReplacements() {
        box.setText("ciaoo uno ciaoo")
        box.setSelection(0, 5)
        ime.onUpdateSelection(0, 0, 0, 5, -1, -1)
        idle()
        val stale = bar().slotsForTest().filterNotNull().first { it.text == "ciao" }
        box.setSelection(10, 15)
        ime.onUpdateSelection(0, 5, 10, 15, -1, -1)
        ime.onSlot(stale)
        assertEquals("ciaoo uno ciaoo", text)
        idle()
        assertTrue(bar().slotsForTest().any { it?.text == "ciao" })
    }

    @Test fun partialAndMultiWordSelectionsHaveNoReplacements() {
        box.setText("ciaoox uno")
        box.setSelection(0, 5)
        ime.onUpdateSelection(0, 0, 0, 5, -1, -1)
        idle()
        assertTrue(bar().slotsForTest().all { it == null })
        box.setSelection(0, 10)
        ime.onUpdateSelection(0, 5, 0, 10, -1, -1)
        idle()
        assertTrue(bar().slotsForTest().all { it == null })
        assertEquals("ciaoox uno", text)
    }

    @Test fun staleCodeCannotBeInserted() {
        app.clipboard.addText("123456")
        app.clipboard.clear()
        ime.onSlot(Slot("123456", otp = true))
        assertEquals("", text)
    }

    @Test fun deleteWordKeepsJoinedEmojiIntactForRestoreAndClearsOnEditorChange() {
        val root = ime.onCreateInputView()
        start()
        val original = "ok 👩‍💻 "
        box.setText(original)
        box.setSelection(original.length)
        ime.onBackspaceSlide(1)
        assertEquals("ok ", text)
        ime.onTool(Tool.EDIT)
        val actions = find(root, com.metrowin.keyboard.ui.EditPanel::class.java)!!.listener!!
        actions.onAction("restore")
        assertEquals(original, text)
        ime.onBackspaceSlide(1)
        start(pkg = "other.app")
        actions.onAction("restore")
        assertEquals("", text)
    }

    @Test fun noLearningFieldsCannotRetainDeletedWords() {
        val root = ime.onCreateInputView()
        start(imeOptions = EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING)
        box.setText("private")
        box.setSelection(7)
        ime.onBackspaceSlide(1)
        ime.onTool(Tool.EDIT)
        find(root, com.metrowin.keyboard.ui.EditPanel::class.java)!!.listener!!.onAction("restore")
        assertEquals("", text)
    }
}
