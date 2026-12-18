package com.metrowin.keyboard

import com.metrowin.keyboard.engine.*
import org.junit.Assert.*
import org.junit.Test
import java.nio.ByteBuffer

class JaPhrasesTest {
    private val history = JaHistory()
    private val core = JaDictionary(ByteBuffer.wrap(javaClass.classLoader!!
        .getResourceAsStream("ja/fixture.mwj")!!.use { it.readBytes() }))
    private val converter = JaConverter(core, listOf(core, history))
    private fun buffer(raw: String) = RomajiBuffer().apply { raw.forEach { type(it) }; settleN() }
    private fun phrases(raw: String) = converter.phrases(buffer(raw), true)!!

    @Test fun initialPhrasesFollowTheSentencePath() {
        val s = phrases("kyouhaiitenkidesune")
        assertEquals("今日はいい天気ですね", s.sentence)
        assertEquals("きょうは", s.kana)
        assertEquals("今日は", s.active.text)
        assertTrue(s.parts.size > 1)
        assertEquals(s.reading, s.parts.indices.joinToString("") { s.select(it).kana })
    }

    @Test fun shorteningAndGrowingRespectCombinedSyllables() {
        val s = phrases("kyou")
        val cut = s.move(-1)
        assertEquals(listOf(2, 3), cut.parts.map { it.end })
        assertEquals("きょ", cut.kana)
        assertFalse(cut.canMove(-1))
        assertSame(cut, cut.move(-1))
        assertEquals("う", cut.select(1).kana)
        assertEquals(s.sentence, cut.move(1).sentence)
        assertFalse(s.canMove(1))
    }

    @Test fun changingOneEdgeKeepsOtherChoices() {
        val s = phrases("kyouhaiitenkidesune")
        val marked = s.choose("京は")
        val changed = marked.select(1).move(-1)
        assertEquals("京は", changed.parts.first().text)
        assertEquals("京は", changed.select(0).active.text)
        assertEquals("今日は", s.active.text)
        assertTrue(history.isEmpty)
    }

    @Test fun alternativesCoverOnlyTheSelectedReading() {
        val s = phrases("kyouhaiitenkidesune")
        assertTrue(s.choices().containsAll(listOf("今日は", "きょうは", "キョウハ")))
        assertFalse("今日" in s.choices())
        assertEquals(s.choices().distinct(), s.choices())
    }

    @Test fun pendingConsonantsAreExcludedAndFinalNIsPreserved() {
        assertNull(converter.phrases(buffer("kyouk"), true))
        assertNull(converter.phrases(buffer("2026"), true))
        assertEquals("こうえん", phrases("kouen").reading)
    }

    @Test fun privateChoicesIgnorePersonalHistoryOnEveryResize() {
        history.record("かんじ", "個人用")
        val s = converter.phrases(buffer("kanji"), false)!!
        assertFalse("個人用" in s.choices())
        assertFalse("個人用" in s.move(-1).move(1).choices())
        assertTrue("個人用" in phrases("kanji").choices())
    }

    @Test fun everyEditPreservesTheEntireReading() {
        val b = buffer("kyouhaiitenkidesune")
        var s = converter.phrases(b, true)!!
        val random = kotlin.random.Random(53)
        repeat(160) {
            s = s.select(random.nextInt(s.parts.size)).move(if (random.nextBoolean()) 1 else -1)
            assertTrue(s.parts.all { b.isBoundary(it.end) && it.text.isNotEmpty() })
            assertTrue(s.parts.zipWithNext().all { (left, right) -> left.end < right.end })
            assertEquals(b.settled(), s.parts.indices.joinToString("") { s.select(it).kana })
        }
    }

    @Test fun previousConversionCanOutrankFrequentHomophonesWithoutChangingOtherContexts() {
        repeat(5) { history.record("かんじ", "感じ", "良い") }
        history.record("かんじ", "漢字", "難しい")
        for (limit in listOf(1, 12, 48)) {
            assertEquals("漢字", converter.convert("かんじ", limit, true, "難しい").first().text)
            assertEquals("感じ", converter.convert("かんじ", limit, true, "良い").first().text)
            assertEquals("感じ", converter.convert("かんじ", limit, true, "別").first().text)
        }
        assertEquals("感じ", converter.convert("かんじ", 1).first().text)
    }

    @Test fun phrasePreviewAndPrivateRankingRespectTheSameBoundary() {
        history.record("かんじ", "個人用", "前")
        val saved = history.serialize()
        assertEquals("個人用", converter.phrases(buffer("kanji"), true, "前")!!.sentence)
        assertEquals("感じ", converter.phrases(buffer("kanji"), false, "前")!!.sentence)
        assertFalse(converter.convert("かんじ", 48, false, "前").any { it.text == "個人用" })
        assertEquals(saved, history.serialize())
    }

    @Test fun contextIsRankedBeforeTheHomophoneLimit() {
        repeat(60) { i -> repeat(2) { history.record("かんじ", "候補$i") } }
        history.record("かんじ", "優先", "前")
        assertEquals("優先", converter.convert("かんじ", 1, true, "前").first().text)
    }

    @Test fun legacyRowsAndNewContextRowsRoundTrip() {
        history.load("かんじ\t感じ\t5\n無効\t例\t-1")
        assertEquals("かんじ\t感じ\t5", history.serialize())
        history.record("かんじ", "漢字", "難しい")
        val saved = history.serialize()
        history.clear()
        history.load(saved)
        assertEquals(saved, history.serialize())
        assertEquals("漢字", converter.convert("かんじ", 1, true, "難しい").first().text)
        assertEquals("感じ", converter.convert("かんじ", 1).first().text)
    }

    @Test fun undoRestoresContextCountsOrderAndEvictedContext() {
        repeat(8) { history.record("かんじ", "漢字", "前$it") }
        history.record("かんじ", "感じ", "別")
        val saved = history.serialize()
        val token = history.record("かんじ", "漢字", "追加")!!
        assertFalse(history.serialize().contains("前0"))
        assertFalse(history.undoChoice(token, "かんじ", "感じ"))
        assertTrue(history.undoChoice(token, "かんじ", "漢字"))
        assertEquals(saved, history.serialize())
        assertFalse(history.undoChoice(token, "かんじ", "漢字"))
    }

    @Test fun clearResetsBothSignalsAndInvalidatesUndo() {
        val token = history.record("かんじ", "個人用", "前")!!
        history.clear()
        assertTrue(history.serialize().isEmpty())
        assertFalse(history.undoChoice(token, "かんじ", "個人用"))
        assertEquals("感じ", converter.convert("かんじ", 1, true, "前").first().text)
    }

    @Test fun malformedOrLongContextCannotInjectHistoryRows() {
        history.record("かんじ", "漢字", "前\n偽\t例\t9")
        history.record("かんじ", "漢字", "前".repeat(25))
        assertEquals("かんじ\t漢字\t2", history.serialize())
    }
}
