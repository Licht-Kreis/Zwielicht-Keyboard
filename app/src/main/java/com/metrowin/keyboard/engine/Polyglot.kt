package com.metrowin.keyboard.engine

import java.util.Locale
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.max

/**
 * Several languages at once. The keyboard of a person who writes Italian and English does not have to be switched: the engines of the
 * active languages are asked together and the answers are weighed by which language the text is in right now.
 *
 * Which language that is comes from the words written so far (the last few dozen, the newest counting most): a word is more or less
 * likely in each language by its share of that language's word counts, so one Italian word among English ones changes little, and a
 * line of Italian turns the suggestions Italian even if the keys are English. The language of the keyboard has a small head start.
 * A word that any of the languages knows is never "corrected"; a typo is fixed to the likeliest word of the likeliest language.
 */
class Polyglot(private val engines: List<LanguageEngine>, private val home: Int = 0) {
    private val locale: Locale = engines.getOrNull(home)?.layout?.locale ?: Locale.getDefault()

    /** How likely each language is for the text with these [recent] words (oldest first); the numbers add up to 1. */
    fun weights(recent: List<String>, personal: Boolean = true): DoubleArray {
        val n = engines.size
        if (n <= 1) return DoubleArray(n) { 1.0 }
        val scores = DoubleArray(n)
        val window = recent.takeLast(WINDOW)
        val counts = DoubleArray(n)
        window.forEachIndexed { k, word ->
            val age = window.size - 1 - k
            val weight = Math.pow(DECAY, age.toDouble())
            for (i in 0 until n) {
                val e = engines[i]
                counts[i] = e.dictionary.frequency(word).toDouble() +
                    if (personal) e.user.count(word).toDouble() * USER_COUNT else 0.0
            }
            // Names and unknown identifiers are no evidence for the smallest dictionary.
            if (counts.all { it == 0.0 }) return@forEachIndexed
            for (i in 0 until n) {
                scores[i] += weight * ln((counts[i] + 0.5) / (engines[i].dictionary.totalFrequency + 1.0))
            }
        }
        val best = scores.max()
        val z = DoubleArray(n) { i -> exp((scores[i] - best) * SHARP) * (if (i == home) HOME_HEAD_START else 1.0) }
        val sum = z.sum()
        val w = DoubleArray(n) { max(z[it] / sum, FLOOR) }
        val total = w.sum()
        return DoubleArray(n) { w[it] / total }
    }

    /** The language the text is most likely in. */
    fun likely(recent: List<String>): Int = weights(recent).withIndex().maxByOrNull { it.value }?.index ?: home

    fun forTyped(typed: String, previous: String?, before: String?, after: String?, o: SuggestOptions, touch: List<Touch?>?, recent: List<String>): WordSuggestions {
        if (engines.size == 1) return engines[0].suggester.forTyped(typed, previous, o, touch, before, after)
        val w = weights(recent, o.usePersonal)
        val rs = engines.map { it.suggester.forTyped(typed, previous, o, touch, before, after) }
        val known = rs.any { it.typedIsKnown }
        val merged = LinkedHashMap<String, Double>()
        val owner = HashMap<String, Int>()
        rs.forEachIndexed { i, r ->
            val lw = ln(w[i])
            for ((word, score) in r.scored) {
                val weighted = score + lw
                if (weighted > (merged[word] ?: Double.NEGATIVE_INFINITY)) {
                    merged[word] = weighted
                    owner[word] = i
                }
            }
        }
        val dominant = w.indices.maxByOrNull { w[it] } ?: home
        fun display(word: String, source: Int?) =
            if (o.germanCapitalization && source == dominant) engines[dominant].dictionary.displayCase(typed, word, locale)
            else Text.matchCase(typed, word, locale)
        val lower = typed.lowercase(locale)
        val ordered = merged.entries.sortedByDescending { it.value }.map { it.key }.filter { it != lower }
        // The automatic fix: the best of the fixes the languages found, if no language knows the word and no other reading is as likely.
        var auto: String? = null
        var autoEngine: Int? = null
        if (!known && o.autocorrect) {
            var bestScore = Double.NEGATIVE_INFINITY
            rs.forEachIndexed { i, r ->
                val s = r.autoScore ?: return@forEachIndexed
                val a = r.autocorrect ?: return@forEachIndexed
                if (s + ln(w[i]) > bestScore) { bestScore = s + ln(w[i]); auto = a; autoEngine = i }
            }
            val chosen = auto
            if (chosen != null) {
                val raw = chosen.lowercase(locale)
                val rival = ordered.firstOrNull { it != raw }?.let { merged[it] }
                val own = merged[raw]
                val rejected = o.usePersonal && engines.any { it.user.isRejected(lower, raw) }
                if (rejected || (rival != null && own != null && own - rival < TIE)) auto = null
            }
        }
        // German casing is automatic only if German leads and no other active language knows
        // the literal spelling. A case-only suggestion is still available when German leads.
        val capital = rs.getOrNull(dominant)?.capitalization
        val spelling = auto
        if (spelling != null && autoEngine != dominant &&
            autoEngine?.let { engines[it].dictionary.requiresCapital(spelling) } == true) {
            auto = Text.matchCase(typed, spelling.lowercase(locale), locale)
        }
        if (auto == null && capital != null && rs[dominant].autocorrect == capital &&
            (dominant == home || w[dominant] >= 0.70) &&
            rs.indices.none { it != dominant && rs[it].typedIsKnown }) {
            auto = capital
        }
        val list = ArrayList<String>()
        auto?.let { list += it }
        if (capital != null && capital !in list) list += capital
        for (word in ordered) {
            val shown = display(word, owner[word])
            if (shown !in list && list.size < Suggester.MAX_CANDIDATES) list += shown
        }
        // Extended words have no measured frequency; never treat them as rivals of an
        // automatic fix. Use only spare slots and prefer the language of the current text.
        val extended = ArrayList<String>(ExtendedLexicon.MAX_COMPLETIONS)
        for (i in engines.indices.sortedByDescending { w[it] }) {
            for (word in rs[i].extended) {
                if (list.size >= Suggester.MAX_CANDIDATES || extended.size >= ExtendedLexicon.MAX_COMPLETIONS) break
                val shown = display(word, i)
                if (shown in list || word == lower) continue
                list += shown
                extended += word
            }
            if (list.size >= Suggester.MAX_CANDIDATES || extended.size >= ExtendedLexicon.MAX_COMPLETIONS) break
        }
        return WordSuggestions(typed, list, auto, known, ordered.take(12).map { it to (merged[it] ?: 0.0) }, null, false, extended, capital)
    }

    /** The likely next words over all the languages, the likelier languages first. */
    fun nextWords(previous: String?, before: String?, limit: Int, o: SuggestOptions, recent: List<String>): List<String> {
        if (engines.size == 1) return engines[0].suggester.nextWords(previous, before, limit, o)
        val w = weights(recent, o.usePersonal)
        val mix = LinkedHashMap<String, Double>()
        val owners = HashMap<String, Pair<Int, Double>>()
        val dominant = w.indices.maxByOrNull { w[it] } ?: home
        engines.forEachIndexed { i, e ->
            val own = e.suggester.nextWordsScored(previous, before, limit * 2, o)
            // A language should not win just because it returned more candidates.
            own.forEachIndexed { rank, (word, logProbability) ->
                val score = w[i] * (0.75 * exp(logProbability) + 0.25 / (rank + 1))
                mix.merge(word, score) { a, b -> a + b }
                if (score > (owners[word]?.second ?: Double.NEGATIVE_INFINITY)) owners[word] = i to score
            }
        }
        return mix.entries.sortedByDescending { it.value }.take(limit).map {
            if (o.germanCapitalization && owners[it.key]?.first == dominant) engines[dominant].dictionary.displayCase("", it.key, locale)
            else it.key
        }
    }

    fun phrase(previous: String?, o: SuggestOptions, recent: List<String>, before: String? = null): String? {
        if (!o.usePersonal || !o.phrases) return null
        return engines.getOrNull(likely(recent))?.suggester?.phrase(previous, o, before)
    }

    /** The engine a typed word is learned by: one that knows it, the likelier language first; else the likeliest language. */
    fun learnTarget(word: String, recent: List<String>): LanguageEngine? {
        if (engines.isEmpty()) return null
        val w = weights(recent)
        val byLikelihood = engines.indices.sortedByDescending { w[it] }
        return engines[byLikelihood.firstOrNull { engines[it].dictionary.contains(word) || engines[it].user.count(word) > 0 } ?: byLikelihood.first()]
    }

    companion object {
        private const val WINDOW = 28              // how many of the last words say which language it is
        private const val DECAY = 0.94             // an older word counts a little less than a newer one
        private const val SHARP = 0.45             // how sure the weights are of themselves
        private const val HOME_HEAD_START = 1.6    // the language of the keys is a little likelier from the start
        private const val FLOOR = 0.04             // no language is ever ruled out
        private const val USER_COUNT = 60          // a word the user wrote before counts as if it were frequent
        private const val TIE = 0.7

        private val recentToken = Regex("""\p{L}[\p{L}\p{M}]*(?:['’]\p{L}[\p{L}\p{M}]*)*""")

        /** The words of a text, lower case, newest last: what [weights] reads. Punctuation does not end the run, a language goes on across sentences. */
        fun recentWords(text: CharSequence, max: Int = WINDOW): List<String> =
            recentToken.findAll(text).map {
                java.text.Normalizer.normalize(it.value.lowercase(Locale.ROOT).replace('’', '\''), java.text.Normalizer.Form.NFC)
            }.toList().takeLast(max)
    }
}
