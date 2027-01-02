package com.metrowin.keyboard.engine

import java.io.BufferedReader
import java.util.Locale

/** A suggestion: the word to show/insert and a score (higher is better). */
data class Candidate(val word: String, val score: Double, val distance: Int = 0)

/**
 * An immutable word list with frequencies, built to answer three questions quickly even with a few hundred thousand words:
 * "does it exist", "what starts with this" (ignoring accents) and "what looks like this" (typos).
 */
class WordDictionary(words: List<String>, freqs: List<Int>, private val extended: ExtendedLexicon = ExtendedLexicon.EMPTY, private val german: GermanGrammar = GermanGrammar.EMPTY) {
    val size: Int = words.size
    /** The sum of all the frequencies: what a word's count is measured against when asking which language a text is in. */
    val totalFrequency: Long by lazy { freq.sumOf { it.toLong() } }
    private val word: Array<String>
    private val freq: IntArray
    private val folded: Array<String>
    private val frequencyOrder: IntArray by lazy {
        // Order by descending frequency, then by the original index. Avoid boxing every index.
        val keys = LongArray(size) { (freq[it].inv().toLong() shl 32) or it.toLong() }
        keys.sort()
        IntArray(size) { keys[it].toInt() }
    }
    val extendedSize: Int get() = extended.size
    private val byEnds: Map<Int, List<Int>> by lazy {
        val counts = HashMap<Int, Int>()
        for (i in 0 until size) {
            val w = wordAt(i)
            if (w.isNotEmpty()) {
                val key = endsKey(w.first(), w.last())
                counts[key] = (counts[key] ?: 0) + 1
            }
        }
        val buckets = counts.mapValues { IntArray(it.value) }
        counts.clear()
        for (i in 0 until size) {
            val w = wordAt(i)
            if (w.isNotEmpty()) {
                val key = endsKey(w.first(), w.last())
                val pos = counts[key] ?: 0
                buckets.getValue(key)[pos] = i
                counts[key] = pos + 1
            }
        }
        buckets.mapValues { it.value.asList() }
    }
    private fun endsKey(first: Char, last: Char) = (first.lowercaseChar().code shl 16) or last.lowercaseChar().code
    private val exact = HashMap<String, Int>(size * 2)
    private val byFirst = HashMap<Char, IntArray>()
    private val apostrophed = HashMap<String, ArrayList<Int>>()   // "cose" -> the words "cos'è" and the like

    init {
        // Sort by folded form once; keep the arrays aligned with that order.
        val folds = Array(size) { Text.fold(words[it]) }
        val idx = Array(size) { it }
        idx.sortWith { left, right ->
            val order = folds[left].compareTo(folds[right])
            if (order == 0) words[left].compareTo(words[right]) else order
        }
        word = Array(size) { words[idx[it]] }
        freq = IntArray(size) { freqs[idx[it]] }
        folded = Array(size) { folds[idx[it]] }
        for (i in 0 until size) exact[word[i]] = i
        // Allocate each bucket once, including non-Latin initials.
        class Bucket(var size: Int = 0) { lateinit var indices: IntArray }
        val buckets = HashMap<Char, Bucket>()
        for (w in word) if (w.isNotEmpty()) buckets.getOrPut(w[0].lowercaseChar()) { Bucket() }.size++
        for ((initial, bucket) in buckets) {
            bucket.indices = IntArray(bucket.size)
            byFirst[initial] = bucket.indices
        }
        for (i in word.indices.reversed()) if (word[i].isNotEmpty()) {
            val bucket = buckets.getValue(word[i][0].lowercaseChar())
            bucket.indices[--bucket.size] = i
        }
        for (i in 0 until size) if ('\'' in folded[i]) apostrophed.getOrPut(folded[i].replace("'", "")) { ArrayList() }.add(i)
    }

    fun contains(w: String) = exact.containsKey(w) || exact.containsKey(w.lowercase(Locale.ROOT)) || extended.contains(w) || german.isCompound(w)

    /** A literal lowercase German word can be offered with its standard noun casing. */
    internal fun capitalization(w: String): String? = german.capitalization(w)

    internal fun requiresCapital(w: String): Boolean = german.requiresCapital(w)

    /** The ranked words stay lowercase internally; only their displayed spelling changes. */
    internal fun displayCase(typed: String, word: String, locale: Locale): String {
        val shown = if (german.requiresCapital(word)) word.replaceFirstChar { it.titlecase(Locale.GERMAN) } else word
        return Text.matchCase(typed, shown, locale)
    }

    fun frequency(w: String): Int = (exact[w] ?: exact[w.lowercase(Locale.ROOT)])?.let { freq[it] } ?: 0

    /** Words that start with [prefix] (accents ignored), best first. */
    fun complete(prefix: String, limit: Int, skip: (String) -> Boolean = { false }): List<Candidate> {
        if (prefix.isEmpty() || limit <= 0) return emptyList()
        val p = Text.fold(prefix)
        var lo = 0
        var hi = size
        while (lo < hi) {
            val mid = (lo + hi) ushr 1
            if (folded[mid] < p) lo = mid + 1 else hi = mid
        }
        val lower = prefix.lowercase(Locale.ROOT)
        val top = ArrayList<Candidate>()
        var i = lo
        while (i < size && folded[i].startsWith(p)) {
            val w = word[i]
            if (!skip(w)) {
                // A tiny bonus for matching the accents the user typed, a small penalty for long completions.
                val exactPrefix = if (w.startsWith(lower)) 0.5 else 0.0
                val score = Math.log1p(freq[i].toDouble()) + exactPrefix - 0.05 * (w.length - prefix.length)
                insertTop(top, Candidate(w, score), limit)
            }
            i++
        }
        return top
    }

    /** Unranked vocabulary fills spare suggestion slots, without assigning invented frequencies. */
    fun completeExtended(prefix: String, limit: Int, skip: (String) -> Boolean = { false }): List<String> =
        extended.complete(prefix, limit) { w -> exact.containsKey(w) || skip(w) }

    /** Words that are [typed] with an apostrophe (and maybe accents) added: "cose" gives "cos'è", "cest" gives "c'est". */
    fun withApostrophe(typed: String): List<Candidate> =
        apostrophed[Text.fold(typed)]?.map { Candidate(word[it], Math.log1p(freq[it].toDouble())) }.orEmpty()

    /** The [limit] most frequent words. */
    fun top(limit: Int, skip: (String) -> Boolean = { false }): List<Candidate> {
        if (limit <= 0) return emptyList()
        val top = ArrayList<Candidate>()
        for (i in frequencyOrder) {
            if (!skip(word[i]) && top.none { it.word == word[i] }) top.add(Candidate(word[i], Math.log1p(freq[i].toDouble())))
            if (top.size == limit) break
        }
        return top
    }

    /** Words within [maxDistance] edits of [typed] (on the accent-less forms), best first. */
    fun similar(typed: String, maxDistance: Int, limit: Int, skip: (String) -> Boolean = { false }, firstAlt: Collection<Char> = emptyList()): List<Candidate> {
        if (typed.isEmpty() || limit <= 0) return emptyList()
        val t = Text.fold(typed)
        if (t.isEmpty()) return emptyList()
        val top = ArrayList<Candidate>()
        val first = t[0]
        // Most typos keep the first letter; for the rest a second pass on the second letter is cheap enough.
        val pool = byFirst[first] ?: IntArray(0)
        scan(pool, t, typed, maxDistance, limit, top, skip)
        // A tap that landed on the key next to the first letter: the words that start with a neighbouring key, one edit away.
        for (c in firstAlt) if (c != first) byFirst[c]?.let { scan(it, t, typed, 1, limit, top, skip) }
        // Check a leading transposition even on short words like "hte".
        if (maxDistance > 0 && t.length >= 3 && t[0] != t[1]) {
            val swap = t[1].toString() + t[0] + t.substring(2)
            exact[swap]?.let { i ->
                if (!skip(word[i])) insertTop(top, Candidate(word[i], Math.log1p(freq[i].toDouble()) - 3.0, 1), limit)
            }
        }
        if (top.size < limit && t.length > 3) {
            for (c in firstLetterNeighbours(t)) byFirst[c]?.let { scan(it, t, typed, maxDistance.coerceAtMost(1), limit, top, skip) }
        }
        return top
    }

    private fun scan(pool: IntArray, t: String, typed: String, maxDistance: Int, limit: Int, top: ArrayList<Candidate>, skip: (String) -> Boolean) {
        for (i in pool) {
            val f = folded[i]
            if (kotlin.math.abs(f.length - t.length) > maxDistance) continue
            val d = EditDistance.within(t, f, maxDistance)
            if (d > maxDistance) continue
            val w = word[i]
            if (w == typed || skip(w)) continue
            val accentOnly = d == 0
            val score = Math.log1p(freq[i].toDouble()) - 3.0 * d + (if (accentOnly) 6.0 else 0.0)
            insertTop(top, Candidate(w, score, d), limit)
        }
    }

    /** Words whose second letter is the first typed: "sdd" typed instead of "dds" is rare, so only the transposition case. */
    private fun firstLetterNeighbours(t: String): List<Char> = if (t.length > 1) listOf(t[1]) else emptyList()

    /** All words that start with [first] and end with [last] (lower case), for the swipe decoder. */
    fun withEnds(first: Char, last: Char): List<Int> {
        return byEnds[endsKey(first, last)].orEmpty()
    }

    fun wordAt(i: Int) = word[i]
    fun freqAt(i: Int) = freq[i]

    private fun insertTop(top: ArrayList<Candidate>, c: Candidate, limit: Int) {
        if (top.any { it.word == c.word }) return
        if (top.size == limit && c.score <= top.last().score) return
        var pos = top.size
        while (pos > 0 && top[pos - 1].score < c.score) pos--
        top.add(pos, c)
        if (top.size > limit) top.removeAt(top.size - 1)
    }

    companion object {
        val EMPTY = WordDictionary(emptyList(), emptyList())

        /**
         * Reads a word list in any of the usual shapes: one word per line; "word<TAB>count" or "word count" (frequency lists);
         * Hunspell ".dic" ("word/FLAGS", first line is a count). Without counts, the order of the file is taken as the
         * frequency order. Lines that are not a single word are ignored.
         */
        fun parse(reader: BufferedReader, locale: Locale, maxWords: Int = 400_000, extended: ExtendedLexicon = ExtendedLexicon.EMPTY, german: GermanGrammar = GermanGrammar.EMPTY): WordDictionary {
            val seen = HashMap<String, Int>()
            val ranked = ArrayList<String>()
            var anyCount = false
            var first = true
            for (raw in reader.lineSequence()) {
                if (seen.size >= maxWords) break
                var line = raw.trim().removePrefix("\uFEFF")
                if (line.isEmpty() || line.startsWith("#")) continue
                if (first) { first = false; if (line.all { it.isDigit() }) continue }
                var count = -1
                val tab = line.indexOf('\t')
                val space = line.indexOf(' ')
                val cut = if (tab >= 0) tab else space
                if (cut > 0) {
                    val tail = line.substring(cut + 1).trim()
                    val n = tail.toIntOrNull() ?: tail.toDoubleOrNull()?.toInt()
                    if (n != null) { count = n; line = line.substring(0, cut) } else continue
                }
                val slash = line.indexOf('/')
                if (slash > 0) line = line.substring(0, slash)
                if (line.length > 40 || line.any { it.isWhitespace() || it.isDigit() }) continue
                val w = line.lowercase(locale)
                if (count >= 0) anyCount = true
                if (!seen.containsKey(w)) { seen[w] = if (count >= 0) count else -1; ranked += w }
            }
            val n = ranked.size
            val freqs = ranked.mapIndexed { rank, w ->
                val c = seen[w] ?: -1
                if (anyCount) (if (c >= 0) c else 1).coerceAtLeast(1) else (1_000_000.0 / (rank + 10)).toInt().coerceAtLeast(1)
            }
            return WordDictionary(ranked, freqs, extended, german).also { check(it.size == n) }
        }
    }
}
