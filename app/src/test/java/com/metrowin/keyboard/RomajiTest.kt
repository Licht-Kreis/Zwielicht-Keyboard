package com.metrowin.keyboard

import com.metrowin.keyboard.engine.JapaneseCandidates
import com.metrowin.keyboard.engine.RomajiBuffer
import org.junit.Assert.*
import org.junit.Test

/** Rōmaji to kana and the candidates for it: plain Kotlin, no Android. */
class RomajiTest {
    private fun conv(s: String) = RomajiBuffer().also { b -> s.forEach { b.type(it) } }
    private fun hira(s: String) = conv(s).hiragana()

    @Test fun commonWords() {
        val cases = mapOf(
            "konnichiha" to "こんにちは", "nihongo" to "にほんご", "kitte" to "きって", "gakkou" to "がっこう", "shinbun" to "しんぶん",
            "tsukue" to "つくえ", "ryokou" to "りょこう", "kyou" to "きょう", "matcha" to "まっちゃ", "arigatou" to "ありがとう",
            "sayonara" to "さよなら", "watashi" to "わたし", "ohayou" to "おはよう", "chotto" to "ちょっと", "sanpo" to "さんぽ",
            "onnna" to "おんな", "ongaku" to "おんがく", "toukyou" to "とうきょう", "shashin" to "しゃしん", "ra-men" to "らーめん",
            "fairu" to "ふぁいる",
        )
        for ((romaji, kana) in cases) assertEquals(romaji, kana, hira(romaji))
    }

    @Test fun nIsNWhereTheNextLetterIsNotAVowel() {
        assertEquals("かんじ", hira("kanji"))          // n before a consonant
        assertEquals("かにょう", hira("kanyou"))        // n and yo
        assertEquals("ん", hira("n"))                  // a lone n at the end
        assertEquals("ん", hira("nn"))
        assertEquals("かんな", hira("kanna"))          // "nna" is ん and な
    }

    @Test fun lettersWaitForTheirSyllableAndShowAsTyped() {
        assertEquals("こk", conv("kok").display())
        assertEquals("こn", conv("kon").display())
        assertEquals("こん", conv("kon").hiragana())
        assertEquals("konnichiha", conv("konnichiha").raw())
    }

    @Test fun lettersThatMakeNothingStayAsTyped() {
        assertEquals("へlぉ", conv("hello").display())
        assertEquals("hello", conv("hello").raw())
    }

    @Test fun katakana() {
        assertEquals("コンニチハ", conv("konnichiha").katakana())
        assertEquals("ラーメン", conv("ra-men").katakana())
    }

    @Test fun backspaceTakesBackWhatIsOnScreen() {
        val b = conv("kak")
        b.backspace(); assertEquals("か", b.display())
        b.backspace(); assertEquals("", b.display()); assertTrue(b.isEmpty)
        val c = conv("kya"); c.backspace(); assertEquals("", c.display())     // a syllable goes whole
    }

    @Test fun settledKanaLeaveOutTheLetterThatWaits() {
        assertEquals("きょう", conv("kyou").settled())
        assertEquals("こ", conv("kok").settled())
        assertTrue(conv("kok").hasPending()); assertFalse(conv("ko").hasPending())
    }

    @Test fun aLoneNIsFinalWhenTheWordIsEnded() {
        val b = conv("kon")
        assertEquals("こ", b.settled())
        b.settleN()
        assertEquals("こん", b.settled()); assertFalse(b.hasPending())
    }

    @Test fun consumingTakesTheFirstKanaOff() {
        val b = conv("kyouhaii")
        b.consume(4)
        assertEquals("いい", b.display()); assertEquals("ii", b.raw().takeLast(2))
        // A syllable is never cut: きょ is one.
        val c = conv("kyou"); c.consume(1)
        assertEquals("う", c.display())
    }

    @Test fun fallbackCandidatesAreKanaAndWhatWasTyped() {
        assertEquals(listOf("にほん", "ニホン"), JapaneseCandidates.fallback(conv("nihon")).map { it.text })
        assertEquals("hello", JapaneseCandidates.fallback(conv("hello")).first().text)
        assertTrue(JapaneseCandidates.fallback(conv("nihon")).all { it.span == 0 })
    }

    @Test fun partialCandidateBoundariesPreserveSmallKanaAndPendingLetters() {
        val b = conv("kyouhak")
        assertEquals("きょうはk", b.display())
        for (i in listOf(-1, 0, 1, 5)) assertFalse(b.isBoundary(i))
        for (i in listOf(2, 3, 4)) assertTrue(b.isBoundary(i))
        b.consume(2)
        assertEquals("うはk", b.display())
        assertTrue(b.isBoundary(2))
        assertFalse(b.isBoundary(3))
    }

    private fun choices(raw: String) = JapaneseCandidates.forBar(conv(raw), emptyList(), 12).map { it.text }

    @Test fun scriptsPreserveOriginalLettersAndCase() {
        assertEquals(listOf("ありがとう", "アリガトウ", "Arigatou", "Ａｒｉｇａｔｏｕ"), choices("Arigatou"))
        assertEquals(listOf("にほん", "ニホン", "nihon", "ｎｉｈｏｎ"), choices("nihon"))
        assertEquals(listOf("k", "ｋ"), choices("k"))
    }

    @Test fun numbersRespectJapaneseGroupsAndLeadingZeros() {
        assertEquals(listOf("2026", "２０２６", "二〇二六", "二千二十六"), choices("2026"))
        assertEquals(listOf("007", "００７", "〇〇七"), choices("007"))
        assertEquals(listOf("0", "０", "〇"), choices("0"))
        assertEquals("十", choices("10").last())
        assertEquals("一億一", choices("100000001").last())
        assertEquals("一兆一万十", choices("1000000010010").last())
        assertEquals("一京", choices("10000000000000000").last())
        assertEquals(3, choices("9".repeat(24)).size)
    }

    @Test fun crowdedBarKeepsBestAndScriptsWithoutSplittingKana() {
        val ranked = (1..20).map { com.metrowin.keyboard.engine.JaCandidate("候補$it", 3) }
        val b = conv("kyou")
        val list = JapaneseCandidates.forBar(b, ranked, 12)
        assertEquals(12, list.size)
        assertEquals("候補1", list.first().text)
        assertEquals(listOf("きょう", "キョウ", "kyou", "ｋｙｏｕ"), list.takeLast(4).map { it.text })
        assertTrue(list.takeLast(4).all { it.span == 0 })
        assertEquals("候補1", JapaneseCandidates.forBar(b, ranked, 1).single().text)
        assertTrue(JapaneseCandidates.forBar(b, ranked, 0).isEmpty())
        val invalid = com.metrowin.keyboard.engine.JaCandidate("切", 1)
        assertFalse(JapaneseCandidates.forBar(b, listOf(invalid), 12).contains(invalid))
    }

    @Test fun restoringSegmentsKeepsTheExactSpellingAndBackspaceBoundaries() {
        val b = conv("KiTTe")
        val saved = RomajiBuffer().also { it.copyFrom(b) }
        b.clear()
        assertEquals("きって", saved.display())
        assertEquals("KiTTe", saved.raw())
        saved.backspace()
        assertEquals("きっ", saved.display())
        assertEquals("KiT", saved.raw())
    }
}
