package com.metrowin.keyboard.engine

import java.io.DataInputStream
import java.io.InputStream
import java.text.Normalizer
import java.util.Locale

/**
 * Conservative German orthography, built from the original frami Hunspell sources.
 * One byte per existing de.zlex entry; the small sorted stem and forbidden-word
 * tables are the only additional word strings retained. No runtime Hunspell dependency.
 */
class GermanGrammar private constructor(
    private val lexicon: ExtendedLexicon,
    private val flags: ByteArray,
    private val stems: Array<String>,
    private val forbidden: Array<String>,
) {
    private fun flag(word: String): Int {
        if (flags.isEmpty()) return 0
        val i = lexicon.indexOf(word)
        return if (i >= 0) flags[i].toInt() else 0
    }

    /** Only entries verified as accepted in title case, but not in lowercase. */
    internal fun requiresCapital(word: String): Boolean = (flag(word) and TITLE) != 0

    /** Explicit ambiguous nouns and new compounds are manual casing choices only. */
    internal fun capitalization(word: String): String? {
        if (flags.isEmpty() || word.isEmpty() || word != word.lowercase(Locale.GERMAN)) return null
        val index = lexicon.indexOf(word)
        if (index >= 0) {
            if ((flags[index].toInt() and (TITLE or ALTERNATE)) == 0) return null
        } else if (!isCompound(word)) return null
        return word.replaceFirstChar { it.titlecase(Locale.GERMAN) }.takeIf { it != word }
    }

    /**
     * The dictionary explicitly licenses the beginning/middle stems (including linking
     * forms) and the final constituent. Do not join arbitrary dictionary words.
     * At most three constituents, each at least 3 letters, and at most 48 letters.
     * This is a recognition heuristic, not a complete implementation of Hunspell.
     */
    internal fun isCompound(word: String): Boolean {
        if (stems.isEmpty() || word.length !in (2 * MIN_PART)..MAX_WORD || !word.all { it.isLetter() }) return false
        val key = Normalizer.normalize(word.lowercase(Locale.GERMAN), Normalizer.Form.NFC)
        if (key.length !in (2 * MIN_PART)..MAX_WORD || forbidden.binarySearch(key) >= 0) return false
        for (first in MIN_PART..minOf(MAX_PART, key.length - MIN_PART)) {
            if (stems.binarySearch(key.substring(0, first)) < 0) continue
            if (ending(key.substring(first))) return true
            for (middle in (first + MIN_PART)..minOf(first + MAX_PART, key.length - MIN_PART)) {
                if (stems.binarySearch(key.substring(first, middle)) >= 0 && ending(key.substring(middle))) return true
            }
        }
        return false
    }

    private fun ending(word: String): Boolean = word.length in MIN_PART..MAX_PART && (flag(word) and END) != 0

    companion object {
        private const val TITLE = 1
        private const val END = 2
        private const val ALTERNATE = 4
        private const val MIN_PART = 3
        private const val MAX_PART = 40
        private const val MAX_WORD = 48
        val EMPTY = GermanGrammar(ExtendedLexicon.EMPTY, byteArrayOf(), emptyArray(), emptyArray())

        /** ZDG1: magic, SHA-256 of de.zlex, count, flags, two sorted UTF-8 word tables. */
        fun read(input: InputStream, lexicon: ExtendedLexicon): GermanGrammar {
            val data = DataInputStream(input.buffered())
            require(data.readInt() == 0x5A444731) { "Unknown German grammar format" }
            val digest = ByteArray(32).also { data.readFully(it) }
            require(lexicon.matchesFingerprint(digest)) { "German grammar does not match de.zlex" }
            val count = data.readInt()
            require(count == lexicon.size && count in 1..2_000_000)
            val flags = ByteArray(count).also { data.readFully(it) }
            require(flags.all { it.toInt() in 0..7 && (it.toInt() and (TITLE or ALTERNATE)) != (TITLE or ALTERNATE) })
            fun table(max: Int): Array<String> {
                val n = data.readInt()
                require(n in 0..max)
                val words = Array(n) {
                    val length = data.readUnsignedShort()
                    require(length in 1..160)
                    val bytes = ByteArray(length).also { data.readFully(it) }
                    String(bytes, Charsets.UTF_8).also { word ->
                        require(word.isNotEmpty() && word.all { it.isLetter() } && word == word.lowercase(Locale.GERMAN))
                    }
                }
                for (i in 1 until n) require(words[i - 1] < words[i])
                return words
            }
            val stems = table(20_000)
            val forbidden = table(10_000)
            require(data.read() == -1) { "Trailing German grammar data" }
            return GermanGrammar(lexicon, flags, stems, forbidden)
        }
    }
}
