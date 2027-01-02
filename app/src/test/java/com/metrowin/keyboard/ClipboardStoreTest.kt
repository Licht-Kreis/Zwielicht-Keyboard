package com.metrowin.keyboard

import com.metrowin.keyboard.clipboard.ClipboardStore
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class ClipboardStoreTest {
    @get:Rule val tmp = TemporaryFolder()
    private fun store() = ClipboardStore(tmp.root, { 20 })

    @Test fun deletedTextIsNotBroughtBackByReadingTheSameSystemClipboard() {
        val s = store()
        s.addText("ciao")
        s.remove(s.all().first().id)
        // The phone's clipboard still holds "ciao" when the keyboard opens again.
        assertFalse(s.addText("ciao", copied = false))
        assertTrue(s.all().isEmpty())
    }

    @Test fun clearedTextIsNotBroughtBack() {
        val s = store()
        s.addText("uno"); s.addText("due")
        s.clear()
        assertFalse(s.addText("due", copied = false))
        assertTrue(s.all().isEmpty())
    }

    @Test fun copyingTheSameTextAgainAddsItAgain() {
        val s = store()
        s.addText("ciao")
        s.remove(s.all().first().id)
        assertTrue(s.addText("ciao", copied = true))
        assertEquals(1, s.all().size)
    }

    @Test fun deletionIsRememberedAfterARestart() {
        store().apply { addText("ciao"); remove(all().first().id) }
        assertFalse(store().addText("ciao", copied = false))
    }

    @Test fun migrationRemovesRawDismissedTextAndStillRecognizesIt() {
        val file = java.io.File(tmp.root, "dismissed.json")
        file.writeText("""["old secret"]""")
        assertFalse(store().addText("old secret", copied = false))
        assertFalse(file.readText().contains("old secret"))
        assertFalse(store().addText("old secret", copied = false))
        assertTrue(store().addText("old secret"))
    }

    @Test fun pinnedClipsDoNotTakeOverShortcuts() {
        var clock = 100L
        val clips = ClipboardStore(tmp.root, { 10 }, { clock })
        clips.addText("pinned")
        clips.togglePin(clips.all().first().id)
        clock++
        clips.addText("new")
        assertEquals("pinned", clips.all().first().text)
        assertEquals("new", clips.latestText()?.text)
    }

    @Test fun observingClipboardCannotExtendCodeLifetime() {
        var clock = 100L
        val clips = ClipboardStore(tmp.root, { 10 }, { clock })
        clips.addText("123456", lifetimeMs = 60L)
        clock = 140L
        assertFalse(clips.addText("123456", false, 60L, 100L))
        clock = 161L
        assertNull(clips.latestText())
        assertFalse(clips.addText("123456", false, 60L, 100L))
    }
}
