package com.metrowin.keyboard

import com.metrowin.keyboard.engine.*
import com.metrowin.keyboard.layout.LanguageLayout
import org.junit.Assert.*
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.io.DataOutputStream
import java.io.DataInputStream
import java.io.File
import java.security.MessageDigest
import java.util.Locale

class GermanGrammarTest {
    private val entries = sortedMapOf(
        "arbeit" to 3, "auto" to 3, "essen" to 6, "haus" to 3, "katze" to 3,
        "lampe" to 3, "morgen" to 4, "schutz" to 3, "tür" to 3, "versicherung" to 3,
    )

    private fun fixture(): Pair<ExtendedLexicon, ByteArray> {
        val raw = entries.keys.map { it.toByteArray(Charsets.UTF_8) }
        val lexBytes = ByteArrayOutputStream().also { buffer ->
            DataOutputStream(buffer).use { out ->
                out.writeInt(0x5A4C5831)
                out.writeInt(raw.size)
                out.writeInt(raw.sumOf { it.size })
                var offset = 0
                out.writeInt(offset)
                for (word in raw) { offset += word.size; out.writeInt(offset) }
                for (word in raw) out.write(word)
            }
        }.toByteArray()
        val grammarBytes = ByteArrayOutputStream().also { buffer ->
            DataOutputStream(buffer).use { out ->
                out.writeInt(0x5A444731)
                out.write(MessageDigest.getInstance("SHA-256").digest(lexBytes))
                out.writeInt(entries.size)
                entries.values.forEach { out.writeByte(it) }
                fun table(vararg words: String) {
                    out.writeInt(words.size)
                    words.sorted().forEach {
                        val bytes = it.toByteArray(Charsets.UTF_8)
                        out.writeShort(bytes.size)
                        out.write(bytes)
                    }
                }
                table("arbeits", "auto", "haus", "kranken")
                table("arbeitsschutz", "autohauskatze")
            }
        }.toByteArray()
        return ExtendedLexicon.read(lexBytes.inputStream(), fingerprint = true) to grammarBytes
    }

    private fun dictionary(): WordDictionary {
        val (lex, bytes) = fixture()
        val grammar = GermanGrammar.read(bytes.inputStream(), lex)
        return WordDictionary(listOf("haus", "essen", "morgen", "katze", "hand", "der"),
            listOf(10000, 5000, 4000, 3000, 1000, 8000), lex, grammar)
    }

    private fun suggester(user: UserModel = UserModel(), blocklist: Blocklist = Blocklist()): Suggester =
        Suggester(dictionary(), user, blocklist, Locale.GERMAN)

    @Test fun recognizesExplicitlyLicensedTwoAndThreePartCompounds() {
        val d = dictionary()
        for (w in listOf("haustür", "arbeitslampe", "krankenversicherung", "autohauslampe", "AutoHauslampe"))
            assertTrue(w, d.contains(w))
        assertEquals(0, d.frequency("arbeitslampe"))
        assertFalse(d.contains("katzehaus")) // Katze is a final constituent, not an approved beginning.
        assertFalse(d.contains("arbeitsqwert"))
        assertFalse(d.contains("haushaushaushauslampe"))
        assertFalse(d.contains("haus12lampe"))
    }

    @Test fun forbiddenCompoundsAreNotAcceptedByTheHeuristic() {
        val d = dictionary()
        assertFalse(d.contains("arbeitsschutz"))
        assertFalse(d.contains("autohauskatze"))
    }

    @Test fun verifiedUnambiguousNounsReceiveCaseOnlyCorrections() {
        val r = suggester().forTyped("haus", "das", SuggestOptions())
        assertTrue(r.typedIsKnown)
        assertEquals("Haus", r.autocorrect)
        assertEquals("Haus", r.capitalization)
        assertEquals("Haus", r.candidates.first())
        assertNull(r.autoScore) // Orthography is not a scored spelling fix.
    }

    @Test fun ambiguousLowercaseWordsAndExplicitUppercaseArePreserved() {
        val s = suggester()
        for ((word, alternate) in listOf("essen" to "Essen", "morgen" to "Morgen")) {
            val r = s.forTyped(word, "wir", SuggestOptions())
            assertNull(word, r.autocorrect)
            assertEquals(alternate, r.capitalization)
            assertTrue(r.candidates.contains(alternate))
        }
        for (word in listOf("Haus", "HAUS")) {
            val r = s.forTyped(word, "das", SuggestOptions())
            assertNull(word, r.autocorrect)
            assertNull(word, r.capitalization)
        }
    }

    @Test fun newCompoundsAreRecognizedAndOfferedButNotAutomaticallyRewritten() {
        val r = suggester().forTyped("krankenversicherung", null, SuggestOptions())
        assertTrue(r.typedIsKnown)
        assertEquals("Krankenversicherung", r.capitalization)
        assertEquals("Krankenversicherung", r.candidates.first())
        assertNull(r.autocorrect)
    }

    @Test fun autocorrectOffAndRejectionLeaveOnlyTheManualCaseChoice() {
        val off = suggester().forTyped("haus", null, SuggestOptions(autocorrect = false))
        assertNull(off.autocorrect)
        assertEquals("Haus", off.capitalization)
        val user = UserModel().apply { reject("haus", "haus") }
        val rejected = suggester(user).forTyped("haus", null, SuggestOptions())
        assertNull(rejected.autocorrect)
        assertEquals("Haus", rejected.capitalization)
    }

    @Test fun blocklistAndNonTextOptionSuppressCaseSuggestions() {
        val blocked = Blocklist().apply { add(listOf("haus")) }
        assertNull(suggester(blocklist = blocked).forTyped("haus", null, SuggestOptions()).capitalization)
        val r = suggester().forTyped("haus", null, SuggestOptions(germanCapitalization = false))
        assertNull(r.capitalization)
        assertNull(r.autocorrect)
        assertFalse(r.candidates.contains("Haus"))
    }

    @Test fun completionsAndNextWordsUseNounCasingWithoutChangingTheScores() {
        val s = suggester()
        val r = s.forTyped("ka", "die", SuggestOptions())
        assertTrue(r.candidates.contains("Katze"))
        assertTrue(r.scored.any { it.first == "katze" })
        assertFalse(r.scored.any { it.first == "Katze" })
        assertEquals("Haus", s.nextWords(null, null, 1, SuggestOptions()).first())
        assertEquals("haus", s.nextWordsScored(null, null, 1, SuggestOptions()).first().first)
    }

    private fun engine(id: String, dict: WordDictionary): LanguageEngine {
        val layout = LanguageLayout.parse("id=$id\nname=$id\nlocale=${if (id == "de") "de_DE" else "en_US"}\nrow=q w e r t y u i o p\nrow=a s d f g h j k l\nrow=z x c v b n m\n", true)!!
        return LanguageEngine(layout, dict, UserModel(), Blocklist(), File("unused-$id.txt"))
    }

    @Test fun multilingualCasingCannotOverrideAnotherLanguagesKnownWord() {
        val de = engine("de", dictionary())
        val en = engine("en", WordDictionary(listOf("the", "haus"), listOf(10000, 500)))
        val poly = Polyglot(listOf(de, en), 0)
        val r = poly.forTyped("haus", null, null, null, SuggestOptions(), null, listOf("der"))
        assertTrue(r.typedIsKnown)
        assertNull(r.autocorrect)
        assertEquals("Haus", r.capitalization)
        val english = poly.forTyped("haus", null, null, null, SuggestOptions(), null, listOf("the", "the", "the"))
        assertNull(english.capitalization)
        assertNull(english.autocorrect)
    }

    @Test fun dominantGermanCanCapitalizeWithoutAnEnglishConflict() {
        val de = engine("de", dictionary())
        val en = engine("en", WordDictionary(listOf("the"), listOf(10000)))
        val r = Polyglot(listOf(de, en), 0).forTyped("haus", null, null, null, SuggestOptions(), null, listOf("der"))
        assertEquals("Haus", r.autocorrect)
    }

    @Test fun absentMetadataAndMismatchedOrTruncatedAssetsAreSafe() {
        val (lex, bytes) = fixture()
        val ordinary = WordDictionary(listOf("haus"), listOf(1000), lex)
        assertFalse(ordinary.contains("haustür"))
        assertNull(ordinary.capitalization("haus"))
        assertTrue(runCatching { GermanGrammar.read(bytes.copyOf(15).inputStream(), lex) }.isFailure)
        val modified = bytes.copyOf().apply { this[4] = (this[4].toInt() xor 1).toByte() }
        assertTrue(runCatching { GermanGrammar.read(modified.inputStream(), lex) }.isFailure)
        assertTrue(runCatching { GermanGrammar.read(bytes.inputStream(), ExtendedLexicon.EMPTY) }.isFailure)
    }

    @Test fun shippedGrammarIsBoundToTheShippedLexiconWithoutLoadingItAllIntoMemory() {
        val directory = File("src/main/assets/dictionaries")
        val lex = File(directory, "de.zlex")
        val grammar = File(directory, "de.zgram")
        assertTrue("Stage 3 German lexicon must be bundled", lex.isFile)
        assertTrue("Stage 3.5 German grammar must be bundled", grammar.isFile)
        val digest = MessageDigest.getInstance("SHA-256")
        lex.inputStream().buffered().use { input ->
            val buffer = ByteArray(8192)
            while (true) {
                val n = input.read(buffer)
                if (n < 0) break
                digest.update(buffer, 0, n)
            }
        }
        DataInputStream(grammar.inputStream().buffered()).use { input ->
            assertEquals(0x5A444731, input.readInt())
            val expected = ByteArray(32).also { input.readFully(it) }
            assertArrayEquals(expected, digest.digest())
        }
    }

}
