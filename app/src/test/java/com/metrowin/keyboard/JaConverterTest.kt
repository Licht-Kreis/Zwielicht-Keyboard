package com.metrowin.keyboard

import com.metrowin.keyboard.engine.JaCandidate
import com.metrowin.keyboard.engine.JaConverter
import com.metrowin.keyboard.engine.JaDictionary
import com.metrowin.keyboard.engine.JaHistory
import com.metrowin.keyboard.engine.JaSource
import org.junit.Assert.*
import org.junit.Test
import java.nio.ByteBuffer

/**
 * Kana to kanji with a tiny dictionary made for the test (tools/ja/test_data, built with tools/ja/build_dictionary.py): a few dozen
 * words and a connection matrix written by hand, so that what is expected can be worked out from them. Plain Kotlin, no Android.
 */
class JaConverterTest {
    private val dict: JaDictionary = JaDictionary(ByteBuffer.wrap(javaClass.classLoader!!.getResourceAsStream("ja/fixture.mwj")!!.readBytes()))

    private fun converter(vararg extra: JaSource) = JaConverter(dict, listOf<JaSource>(dict) + extra.toList())
    private fun texts(reading: String, c: JaConverter = converter()) = c.convert(reading, 10).map { it.text }

    @Test fun aSentenceIsConvertedWhole() {
        val c = converter().convert("きょうはいいてんきですね", 10)
        assertEquals("今日はいい天気ですね", c.first().text)
        assertEquals(12, c.first().span)
    }

    @Test fun theFirstPhraseIsOfferedAlone() {
        // So that a long sentence can be written phrase by phrase: "今日は" takes the first four kana.
        val c = converter().convert("きょうはいいてんきですね", 10)
        assertTrue(c.toString(), c.any { it.text == "今日は" && it.span == 4 })
    }

    @Test fun homophonesComeInOrderOfCost() {
        val t = texts("こうえん")
        assertEquals(listOf("公園", "講演", "公演", "後援"), t.take(4))
        assertTrue(t.contains("こうえん")); assertTrue(t.contains("コウエン"))
    }

    @Test fun aSentenceDoesNotBeginWithAParticle() {
        // Read as the particle は, "は" would be the cheapest; read as a word it is 歯 or 葉.
        assertEquals("歯", texts("は").first())
    }

    @Test fun aVerbTakesItsAuxiliary() {
        assertEquals("食べます", texts("たべます").first())
        assertEquals("東京", texts("とうきょう").first())
    }

    @Test fun whatNoWordReadsStaysAsKanaWithItsKatakana() {
        assertEquals(listOf("ぬ", "ヌ"), texts("ぬ"))
    }

    @Test fun whatIsNotKanaIsNotConverted() {
        assertEquals(listOf("abc"), texts("abc"))
    }

    @Test fun neverMoreThanAskedFor() {
        assertEquals(2, converter().convert("こうえん", 2).size)
        assertTrue(converter().convert("", 5).isEmpty())
    }

    @Test fun whatTheUserChoseComesFirstTheNextTime() {
        assertEquals("感じ", texts("かんじ").first())
        val h = JaHistory().apply { record("かんじ", "漢字") }
        assertEquals("漢字", texts("かんじ", converter(h)).first())
    }

    @Test fun aChoiceOfSeveralWordsIsRememberedWhole() {
        val h = JaHistory().apply { record("きょうは", "京は") }
        assertEquals("京は", texts("きょうは", converter(h)).first())
    }

    @Test fun theDictionaryFindsReadingsAndSaysWhenNoLongerOneBeginsTheSame() {
        val sink = ArrayList<String>()
        val out = object : com.metrowin.keyboard.engine.JaSink { override fun add(surface: String, lid: Int, rid: Int, cost: Int) { sink += surface } }
        fun find(r: String) = dict.find(r, JaDictionary.encode(r)!!, 0, r.length, 10, out)
        assertTrue(find("きょう") && sink == listOf("今日", "京", "強"))
        sink.clear()
        assertFalse(find("ぬ") || sink.isNotEmpty())
        sink.clear()
        // "とうきょ" is the start of とうきょう: there is no word of that reading, but a longer one begins with it.
        assertTrue(find("とうきょ") && sink.isEmpty())
    }

    @Test fun costsAreWhatTheDictionaryWasBuiltWith() {
        // The matrix of the test dictionary: noun then particle is cheap, particle then particle is not.
        assertEquals(300, dict.connection(1, 2))
        assertEquals(9000, dict.connection(2, 2))
        assertEquals(1000, dict.connection(0, 1))
        // An id the matrix does not have stands for a general noun.
        assertEquals(dict.connection(1, 2), dict.connection(1851, 2))
    }

    @Test fun candidatesPrintReadably() {
        assertEquals("今日/2", JaCandidate("今日", 2).toString())
    }

    @Test fun historyCanBeExcludedWithoutDeletingItOrDisablingImports() {
        val history = JaHistory().apply { record("かんじ", "漢字") }
        val imported = com.metrowin.keyboard.engine.JaTextWords().apply {
            add("ぬ", com.metrowin.keyboard.engine.JaWord("抜", JaDictionary.GENERIC, JaDictionary.GENERIC, 100))
        }
        val c = converter(imported, history)
        assertEquals("漢字", c.convert("かんじ", 1).first().text)
        assertEquals("感じ", c.convert("かんじ", 1, useHistory = false).first().text)
        assertTrue(c.convert("ぬ", 12, useHistory = false).any { it.text == "抜" })
        assertEquals("漢字", c.convert("かんじ", 1).first().text)
    }

    @Test fun onlyTheExpandedRequestFetchesDeepHomophones() {
        val requested = mutableListOf<Int>()
        val words = object : JaSource {
            override val maxLength = 1
            override fun find(reading: String, codes: ByteArray, from: Int, to: Int, limit: Int,
                              out: com.metrowin.keyboard.engine.JaSink): Boolean {
                requested += limit
                repeat(limit) { out.add("候補$it", 1, 1, 100 + it) }
                return false
            }
        }
        val c = converter(words)
        val strip = c.convert("ぬ", 12)
        assertEquals(listOf(30), requested)
        assertTrue(strip.size <= 12)
        assertFalse(strip.any { it.text == "候補35" })
        val panel = c.convert("ぬ", 48)
        assertEquals(listOf(30, 48), requested)
        assertEquals(48, panel.size)
        assertEquals(strip.first().text, panel.first().text)
        assertTrue(panel.any { it.text == "候補35" })
        assertEquals(panel.size, panel.distinctBy { it.text to it.span }.size)
    }

    @Test fun expandedChoicesKeepScriptsAndRespectHistoryExclusion() {
        val history = JaHistory().apply { record("かんじ", "個人用") }
        val c = converter(history)
        val buffer = com.metrowin.keyboard.engine.RomajiBuffer().apply { "kanji".forEach { type(it) } }
        val saved = history.serialize()
        val privateChoices = com.metrowin.keyboard.engine.JapaneseCandidates.forBar(
            buffer, c.convert("かんじ", 48, useHistory = false), 48).map { it.text }
        assertFalse("個人用" in privateChoices)
        assertTrue(privateChoices.containsAll(listOf("感じ", "漢字", "かんじ", "カンジ", "kanji", "ｋａｎｊｉ")))
        assertTrue(c.convert("かんじ", 48).any { it.text == "個人用" })
        assertEquals(saved, history.serialize())
    }
}
