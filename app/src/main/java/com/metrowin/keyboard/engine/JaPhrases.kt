package com.metrowin.keyboard.engine

/** An immutable draft. Offsets are exclusive kana ends in the original reading. */
internal data class JaPhrase(val end: Int, val text: String)

internal class JaPhrases(
    val reading: String,
    private val boundaries: List<Int>,
    val parts: List<JaPhrase>,
    val selected: Int,
    private val converter: JaConverter,
    private val personal: Boolean,
    private val previous: String?
) {
    private fun start(i: Int) = parts.getOrNull(i - 1)?.end ?: 0
    val active get() = parts[selected]
    val kana get() = reading.substring(start(selected), active.end)
    val sentence get() = parts.joinToString("") { it.text }

    private fun draft(next: List<JaPhrase>, index: Int) =
        JaPhrases(reading, boundaries, next, index, converter, personal, previous)

    fun select(index: Int) = if (index in parts.indices) draft(parts, index) else this

    fun choose(text: String): JaPhrases {
        if (text.isEmpty() || text == active.text) return this
        val next = parts.toMutableList()
        next[selected] = active.copy(text = text)
        return draft(next, selected)
    }

    private fun movedEnd(delta: Int): Int? {
        if (delta != -1 && delta != 1) return null
        val at = boundaries.binarySearch(active.end)
        if (at < 0) return null
        return boundaries.getOrNull(at + delta)?.takeIf { it > start(selected) }
    }

    fun canMove(delta: Int) = movedEnd(delta) != null

    /** Reconvert only the two spans sharing the changed edge. Run on the conversion worker. */
    fun move(delta: Int): JaPhrases {
        val end = movedEnd(delta) ?: return this
        val nextEnd = parts.getOrNull(selected + 1)?.end ?: reading.length
        fun best(from: Int, to: Int, left: String?): JaPhrase {
            val r = reading.substring(from, to)
            return JaPhrase(to, converter.convert(r, 1, personal, left).firstOrNull()?.text ?: r)
        }
        val next = parts.take(selected).toMutableList()
        next += best(start(selected), end, leftContext())
        if (end < nextEnd) next += best(end, nextEnd, next.last().text)
        next += parts.drop(selected + 2)
        return draft(next, selected)
    }

    private fun leftContext() = parts.getOrNull(selected - 1)?.text ?: previous

    /** A first-phrase suggestion for a shorter reading must never replace the whole selected span. */
    fun choices(): List<String> {
        val r = kana
        val choices = linkedSetOf(active.text)
        for (c in converter.convert(r, 48, personal, leftContext())) {
            if (c.span == r.length && choices.size < 46) choices += c.text
        }
        choices += r
        choices += Romaji.katakana(r)
        return choices.toList()
    }
}
