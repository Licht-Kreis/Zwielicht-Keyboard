package com.metrowin.keyboard.engine

/**
 * What the bar offers for rōmaji that is being typed when there is no dictionary to convert it with (it is still loading, is not
 * installed, or conversion is switched off): the hiragana and the katakana, and, first, what was typed if it did not become kana
 * (English typed on the Japanese keyboard). A span of 0 means all of what is being composed.
 */
object JapaneseCandidates {
    fun fallback(buffer: RomajiBuffer): List<JaCandidate> {
        val hira = buffer.hiragana()
        val out = LinkedHashMap<String, JaCandidate>()
        fun put(text: String) { out.putIfAbsent(text, JaCandidate(text, 0)) }
        if (hira.any { it in 'a'..'z' }) { put(buffer.raw()); put(hira); put(buffer.katakana()) }
        else { put(hira); put(buffer.katakana()) }
        return out.values.toList()
    }

    /** Keep the first dictionary choice and reserve room for whole-input script choices.
     * A zero span consumes pending letters too and never trains the dictionary. */
    fun forBar(buffer: RomajiBuffer, ranked: List<JaCandidate>, limit: Int): List<JaCandidate> {
        if (limit < 1 || buffer.isEmpty) return emptyList()
        val raw = buffer.raw()
        val hira = buffer.hiragana()
        val kata = buffer.katakana()
        val scripts = linkedSetOf(hira, kata, raw, fullWidth(raw))
        val numbers = raw.all { it in '0'..'9' }
        if (numbers) {
            scripts += raw.map { DIGITS[it - '0'] }.joinToString("")
            if (raw.length in 2..20 && raw.first() != '0') scripts += cardinal(raw)
        }
        val choices = if (numbers) emptyList() else ranked.filter {
            it.span == 0 || buffer.isBoundary(it.span)
        }
        val best = choices.firstOrNull() ?: fallback(buffer).first()
        fun whole(c: JaCandidate) = c.span == 0 || (!buffer.hasPending() && c.span == hira.length)
        fun candidate(c: JaCandidate) = if (whole(c) && c.text in scripts) JaCandidate(c.text, 0) else c
        val out = mutableListOf(candidate(best))
        if (whole(best)) scripts.remove(best.text)
        for (c in choices.drop(1)) {
            if (out.size + scripts.size >= limit) break
            if (whole(c) && c.text in scripts) continue
            if (out.none { it.text == c.text && it.span == c.span }) out += c
        }
        for (s in scripts) if (out.size < limit) out += JaCandidate(s, 0)
        return out
    }

    private fun fullWidth(raw: String) = buildString {
        for (c in raw) append(if (c in '!'..'~') c + 0xfee0 else c)
    }

    private const val DIGITS = "〇一二三四五六七八九"

    /** Four-digit groups avoid integer overflow. Preserve leading zeros as identifiers. */
    private fun cardinal(raw: String) = buildString {
        var nonzero = false
        for ((i, c) in raw.withIndex()) {
            val power = raw.lastIndex - i
            val place = power % 4
            if (c != '0') {
                nonzero = true
                if (c != '1' || place == 0) append(DIGITS[c - '0'])
                if (place > 0) append("十百千"[place - 1])
            }
            if (place == 0 && nonzero) {
                if (power > 0) append("万億兆京"[power / 4 - 1])
                nonzero = false
            }
        }
    }
}
