package com.metrowin.keyboard.engine

import java.io.DataInputStream
import java.io.InputStream
import java.text.Normalizer
import java.security.DigestInputStream
import java.security.MessageDigest
import java.util.Locale

/** Compact vocabulary: UTF-8 payload and offsets, without one String or hash entry per word. */
class ExtendedLexicon private constructor(private val offsets: IntArray, private val bytes: ByteArray, private val fingerprint: ByteArray? = null) {
    val size: Int get() = offsets.size - 1
    private fun wordAt(i: Int) = String(bytes, offsets[i], offsets[i + 1] - offsets[i], Charsets.UTF_8)
    private fun normalize(word: String) = Normalizer.normalize(word.lowercase(Locale.ROOT), Normalizer.Form.NFC)

    private fun search(key: String): Int {
        var lo = 0
        var hi = size
        while (lo < hi) {
            val mid = (lo + hi) ushr 1
            val cmp = wordAt(mid).compareTo(key)
            if (cmp == 0) return mid
            if (cmp < 0) lo = mid + 1 else hi = mid
        }
        return -lo - 1
    }

    fun contains(word: String): Boolean = search(normalize(word)) >= 0

    internal fun indexOf(word: String): Int = search(normalize(word)).coerceAtLeast(-1)

    internal fun matchesFingerprint(expected: ByteArray): Boolean = fingerprint?.contentEquals(expected) == true

    /**
     * Low-priority literal-prefix completions. ZLX1 has no frequencies and is sorted by the
     * original spelling, not the accent-folded form. Prefer short extensions, with alphabetical
     * ties, among a bounded window. No index, cache or collection proportional to lexicon size.
     */
    internal fun complete(prefix: String, limit: Int, skip: (String) -> Boolean): List<String> {
        if (size == 0 || limit <= 0 || prefix.length < MIN_PREFIX_LENGTH) return emptyList()
        val key = normalize(prefix)
        if (key.count { it.isLetter() } < MIN_PREFIX_LENGTH) return emptyList()
        val cap = minOf(limit, MAX_COMPLETIONS)
        val top = ArrayList<String>(cap)
        val found = search(key)
        var i = if (found >= 0) found + 1 else -found - 1
        val end = minOf(size, i + MAX_SCAN)
        while (i < end) {
            val w = wordAt(i++)
            if (!w.startsWith(key)) break
            // No exact match (already typed), partial affix fragments, duplicates of ranked
            // words or blocked entries. Only actual extensions are useful here.
            if (w == key || !Text.isWordChar(w.last()) || skip(w)) continue
            var pos = top.size
            while (pos > 0 && (top[pos - 1].length > w.length ||
                    (top[pos - 1].length == w.length && top[pos - 1] > w))) pos--
            if (pos >= cap) continue
            top.add(pos, w)
            if (top.size > cap) top.removeAt(top.lastIndex)
        }
        return top
    }

    companion object {
        private const val MIN_PREFIX_LENGTH = 3
        private const val MAX_SCAN = 256
        internal const val MAX_COMPLETIONS = 4
        val EMPTY = ExtendedLexicon(intArrayOf(0), byteArrayOf())
        /** ZLX1: big-endian magic, count, payload size, count+1 offsets, sorted UTF-8 words. */
        fun read(input: InputStream, fingerprint: Boolean = false): ExtendedLexicon {
            val digest = if (fingerprint) MessageDigest.getInstance("SHA-256") else null
            val source = if (digest != null) DigestInputStream(input, digest) else input
            val data = DataInputStream(source.buffered())
            require(data.readInt() == 0x5A4C5831) { "Unknown lexicon format" }
            val count = data.readInt()
            val length = data.readInt()
            require(count in 0..2_000_000 && length in 0..64_000_000 && count <= length)
            val offsets = IntArray(count + 1) { data.readInt() }
            require(offsets.first() == 0 && offsets.last() == length)
            for (i in 0 until count) require(offsets[i + 1] > offsets[i] && offsets[i + 1] <= length && offsets[i + 1] - offsets[i] <= 160)
            val bytes = ByteArray(length)
            data.readFully(bytes)
            require(data.read() == -1) { "Trailing lexicon data" }
            return ExtendedLexicon(offsets, bytes, digest?.digest())
        }
    }
}
