package com.metrowin.keyboard

import com.metrowin.keyboard.engine.*
import com.metrowin.keyboard.layout.LanguageLayout
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File
import java.util.Locale

/**
 * Opt-in, real-asset timing report. The default test suite skips this test to
 * avoid retaining extra large dictionaries in a Robolectric test worker.
 * No timing assertions: compare reports on the same machine/JDK/profile.
 */
class ExtendedDictionaryPerformanceTest {
    private val root = File("src/main/assets")

    private fun load(id: String): LanguageEngine {
        val layout = LanguageLayout.parse(File(root, "layouts/$id.mwl").readText(), true)!!
        val extended = File(root, "dictionaries/$id.zlex").inputStream().use {
            ExtendedLexicon.read(it, fingerprint = id == "de")
        }
        val grammar = if (id == "de") File(root, "dictionaries/de.zgram").inputStream().use {
            GermanGrammar.read(it, extended)
        } else GermanGrammar.EMPTY
        val words = File(root, "dictionaries/$id.txt").bufferedReader().use {
            WordDictionary.parse(it, layout.locale, extended = extended, german = grammar)
        }
        val seed = File(root, "bigrams/$id.txt").bufferedReader().use { NextWordSeed.parse(it) }
        val blocked = Blocklist().apply { add(Blocklist.parse(File(root, "blocklists/$id.txt").readText())) }
        return LanguageEngine(layout, words, UserModel(), blocked, File("unused-benchmark-$id.txt"), seed)
    }

    private fun measure(label: String, inputs: List<String>, calculate: (String) -> WordSuggestions) {
        repeat(3) { for (input in inputs) calculate(input) }
        val timings = LongArray(20 * inputs.size)
        var i = 0
        repeat(20) {
            for (input in inputs) {
                val start = System.nanoTime()
                val result = calculate(input)
                timings[i++] = System.nanoTime() - start
                assertTrue("Too many candidate slots", result.candidates.size <= Suggester.MAX_CANDIDATES)
            }
        }
        timings.sort()
        fun ms(percent: Int): String {
            val index = ((timings.size * percent + 99) / 100 - 1).coerceIn(0, timings.lastIndex)
            return String.format(Locale.ROOT, "%.3f", timings[index] / 1_000_000.0)
        }
        println("EXTENDED_BENCH $label: ${timings.size} calls, p50=${ms(50)} ms p95=${ms(95)} ms p99=${ms(99)} ms max=${ms(100)} ms")
    }

    @Test fun reportRealDictionaryLoadAndSuggestionTiming() {
        assumeTrue("Run separately with ZWIELICHT_DICTIONARY_BENCHMARK=1", System.getenv("ZWIELICHT_DICTIONARY_BENCHMARK") == "1")
        val opts = SuggestOptions()
        val inputs = linkedMapOf(
            "en" to listOf("the", "hel", "worl", "becuase", "spectrophotom", "electroencephalogram", "qzxqzx"),
            "es" to listOf("que", "hol", "tambien", "porque", "electroencefal", "electroencefalograma", "qzxqzx"),
            "de" to listOf("der", "hau", "wirklihc", "essen", "elektroenzephalogr", "geschwindigkeitsbegrenzung", "qzxqzx"),
        )
        val engines = inputs.map { (id, samples) ->
            val start = System.nanoTime()
            val engine = load(id)
            println("EXTENDED_BENCH $id load=${(System.nanoTime() - start) / 1_000_000} ms, ranked=${engine.dictionary.size}, extended=${engine.dictionary.extendedSize}")
            measure(id, samples) { engine.suggester.forTyped(it, null, opts) }
            engine
        }
        assertTrue(engines[0].dictionary.contains("electroencephalogram"))
        assertTrue(engines[1].dictionary.contains("electroencefalograma"))
        assertTrue(engines[2].dictionary.contains("elektroenzephalogramm"))
        val poly = Polyglot(engines, home = 0)
        measure("en+es+de", inputs.values.flatten()) {
            poly.forTyped(it, null, null, null, opts, null, emptyList())
        }
    }
}
