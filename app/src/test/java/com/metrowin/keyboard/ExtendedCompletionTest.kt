package com.metrowin.keyboard

import com.metrowin.keyboard.engine.*
import com.metrowin.keyboard.layout.LanguageLayout
import org.junit.Assert.*
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.io.DataOutputStream
import java.io.File
import java.util.Locale

class ExtendedCompletionTest {
    private fun lexicon(vararg words: String): ExtendedLexicon {
        val entries = words.distinct().sorted().map { it.toByteArray(Charsets.UTF_8) }
        val buffer = ByteArrayOutputStream()
        DataOutputStream(buffer).use { out ->
            out.writeInt(0x5A4C5831)
            out.writeInt(entries.size)
            out.writeInt(entries.sumOf { it.size })
            var offset = 0
            out.writeInt(offset)
            for (entry in entries) {
                offset += entry.size
                out.writeInt(offset)
            }
            for (entry in entries) out.write(entry)
        }
        return ExtendedLexicon.read(buffer.toByteArray().inputStream())
    }

    @Test fun extendsOnlyAUsefulLiteralPrefixAndPrefersShorterWords() {
        val d = WordDictionary(listOf("zygomatic"), listOf(100),
            lexicon("zyg", "zygo-", "zygoma", "zygomatic", "zygomatics", "zygomorphic", "zygotic", "zz"))
        // The ranked word, the already typed word and the incomplete hyphen fragment are omitted.
        assertEquals(listOf("zygoma", "zygotic", "zygomatics", "zygomorphic"), d.completeExtended("ZYG", 100))
        assertEquals(listOf("zygoma", "zygotic"), d.completeExtended("zyg", 2))
        assertTrue(d.completeExtended("zy", 10).isEmpty())
        assertTrue(d.completeExtended("", 10).isEmpty())
        assertTrue(d.completeExtended("zyg", 0).isEmpty())
        assertTrue(d.completeExtended("zzz", 10).isEmpty())
        assertTrue(d.completeExtended("zygoma", 10).none { it == "zygoma" })
        assertEquals(0, d.frequency("zygomorphic"))
        assertEquals(listOf("zygomatic"), d.complete("zyg", 10).map { it.word })
    }

    @Test fun normalizesCaseAndAccentsWithoutInventingFoldedMatches() {
        val d = WordDictionary(emptyList(), emptyList(), lexicon("dándoselo", "dándome", "dándote"))
        assertEquals(listOf("dándome", "dándote", "dándoselo"), d.completeExtended("DA\u0301N", 10))
        assertTrue(d.completeExtended("dan", 10).isEmpty())
        assertTrue(d.contains("DA\u0301NDOSELO"))
    }

    @Test fun aBroadPrefixHasABoundedSearchEvenWhenAllEntriesAreSkipped() {
        val words = (0 until 600).map { i ->
            "pre" + ('a' + i / 26) + ('a' + i % 26)
        }
        val d = WordDictionary(emptyList(), emptyList(), lexicon(*words.toTypedArray()))
        var visits = 0
        assertTrue(d.completeExtended("pre", Int.MAX_VALUE) { visits++; true }.isEmpty())
        assertEquals(256, visits)
        assertEquals(words.take(4), d.completeExtended("pre", Int.MAX_VALUE))
    }

    @Test fun missingExtendedAssetLeavesAnOrdinaryDictionaryUnchanged() {
        val d = WordDictionary(listOf("hello"), listOf(100))
        assertTrue(d.completeExtended("hel", 4).isEmpty())
        assertEquals(listOf("hello"), d.complete("hel", 4).map { it.word })
    }

    @Test fun rankedAndLearnedSuggestionsRemainAheadWithoutDuplicates() {
        val words = listOf("prelude", "preexisting")
        val freq = listOf(1000, 100)
        val extended = lexicon("prelude", "premeditated", "preordained", "preternatural")
        val user = UserModel().apply { learn(null, "premeditated") }
        val base = Suggester(WordDictionary(words, freq), user, Blocklist(), Locale.ENGLISH)
        val full = Suggester(WordDictionary(words, freq, extended), user, Blocklist(), Locale.ENGLISH)
        val expected = base.forTyped("pre", null, SuggestOptions())
        val actual = full.forTyped("pre", null, SuggestOptions())
        assertEquals(expected.candidates, actual.candidates.take(expected.candidates.size))
        assertEquals(expected.scored, actual.scored)
        assertEquals(expected.autocorrect, actual.autocorrect)
        assertEquals(listOf("preordained", "preternatural"), actual.extended)
        assertEquals(actual.candidates.distinct(), actual.candidates)
    }

    @Test fun fallbackIsDisplayedButCannotBecomeAnAutomaticCorrection() {
        val base = WordDictionary(listOf("hello"), listOf(1000))
        val full = WordDictionary(listOf("hello"), listOf(1000), lexicon("hellpest", "hellproof"))
        val options = SuggestOptions()
        val expected = Suggester(base, UserModel(), Blocklist(), Locale.ENGLISH).forTyped("hellp", null, options)
        val actual = Suggester(full, UserModel(), Blocklist(), Locale.ENGLISH).forTyped("hellp", null, options)
        assertEquals("hello", expected.autocorrect)
        assertEquals(expected.autocorrect, actual.autocorrect)
        assertEquals(expected.autoScore, actual.autoScore)
        assertEquals(expected.scored, actual.scored)
        assertEquals(listOf("hello", "hellpest", "hellproof"), actual.candidates)
        assertTrue(full.similar("hellpes", 2, 10).none { it.word == "hellpest" })
        assertEquals(listOf("hello"), full.top(10).map { it.word })
    }

    @Test fun fallbackHonorsCapitalizationAndTheOffensiveWordOption() {
        val dictionary = WordDictionary(emptyList(), emptyList(), lexicon("dándome", "dándoselo", "dándote"))
        val blocked = Blocklist().apply { add(listOf("dándome")) }
        val s = Suggester(dictionary, UserModel(), blocked, Locale("es"))
        val on = s.forTyped("DÁN", null, SuggestOptions())
        assertEquals(listOf("DÁNDOTE", "DÁNDOSELO"), on.candidates)
        assertNull(on.autocorrect)
        val off = s.forTyped("Dán", null, SuggestOptions(blockOffensive = false))
        assertEquals(listOf("Dándome", "Dándote", "Dándoselo"), off.candidates)
        assertTrue(s.forTyped("dándoselo", null, SuggestOptions()).typedIsKnown)
        assertNull(s.forTyped("dándoselo", null, SuggestOptions()).autocorrect)
    }

    @Test fun aFullRankedStripIsNotDisplacedByExtendedWords() {
        val words = (0 until 11).map { "pre" + ('a' + it) + "word" }
        val counts = words.indices.map { 1000 - it }
        val base = Suggester(WordDictionary(words, counts), UserModel(), Blocklist(), Locale.ENGLISH)
        val full = Suggester(WordDictionary(words, counts, lexicon("presto")), UserModel(), Blocklist(), Locale.ENGLISH)
        val expected = base.forTyped("pre", null, SuggestOptions())
        val actual = full.forTyped("pre", null, SuggestOptions())
        assertEquals(11, expected.candidates.size)
        assertEquals(expected.candidates, actual.candidates)
        assertTrue(actual.extended.isEmpty())
    }

    @Test fun multilingualFallbackPrefersTheTextLanguageAndAvoidsDuplicates() {
        fun engine(id: String, locale: String, common: String, vararg rare: String): LanguageEngine {
            val layout = LanguageLayout.parse("id=$id\nname=$id\nlocale=$locale\nrow=q w e r t y u i o p\nrow=a s d f g h j k l\nrow=z x c v b n m\n", true)!!
            return LanguageEngine(layout, WordDictionary(listOf(common), listOf(10000), lexicon(*rare)),
                UserModel(), Blocklist(), File("unused-user-$id.txt"))
        }
        val en = engine("en", "en_US", "the", "zygoma", "zygomatic")
        val de = engine("de", "de_DE", "der", "zygomatic", "zygomorph")
        val poly = Polyglot(listOf(en, de), 0)
        val opts = SuggestOptions()
        val english = poly.forTyped("zyg", null, null, null, opts, null, listOf("the", "the"))
        val german = poly.forTyped("zyg", null, null, null, opts, null, listOf("der", "der"))
        assertEquals(listOf("zygoma", "zygomatic", "zygomorph"), english.candidates)
        assertEquals(listOf("zygomatic", "zygomorph", "zygoma"), german.candidates)
        assertTrue(english.scored.isEmpty())
        assertNull(english.autocorrect)
        assertNull(german.autocorrect)
    }

    @Test fun multilingualFallbackDoesNotParticipateInTheAutocorrectionDecision() {
        fun en(extended: ExtendedLexicon): LanguageEngine {
            val layout = LanguageLayout.parse("id=en\nname=en\nlocale=en_US\nrow=q w e r t y u i o p\nrow=a s d f g h j k l\nrow=z x c v b n m\n", true)!!
            return LanguageEngine(layout, WordDictionary(listOf("hello"), listOf(10000), extended),
                UserModel(), Blocklist(), File("unused-user-en.txt"))
        }
        val layout = LanguageLayout.parse("id=de\nname=de\nlocale=de_DE\nrow=q w e r t y u i o p\nrow=a s d f g h j k l\nrow=z x c v b n m\n", true)!!
        val de = LanguageEngine(layout, WordDictionary(listOf("der"), listOf(10000)),
            UserModel(), Blocklist(), File("unused-user-de.txt"))
        val opts = SuggestOptions()
        val base = Polyglot(listOf(en(ExtendedLexicon.EMPTY), de), 0)
            .forTyped("hellp", null, null, null, opts, null, emptyList())
        val actual = Polyglot(listOf(en(lexicon("hellpest")), de), 0)
            .forTyped("hellp", null, null, null, opts, null, emptyList())
        assertEquals("hello", base.autocorrect)
        assertEquals(base.autocorrect, actual.autocorrect)
        assertEquals(base.scored, actual.scored)
        assertEquals(base.candidates + "hellpest", actual.candidates)
    }

}
