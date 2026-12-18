package com.metrowin.keyboard.engine

/** Words held as text, found by their reading: the dictionaries the user adds, and what the user chose before. */
open class JaTextWords : JaSource {
    private val map = HashMap<String, ArrayList<JaWord>>()
    final override var maxLength = 0
        private set
    var size = 0
        private set

    fun add(reading: String, word: JaWord) {
        map.getOrPut(reading) { ArrayList(2) }.add(word)
        if (reading.length > maxLength) maxLength = reading.length
        size++
    }

    protected fun remove(reading: String) {
        map.remove(reading)?.let { size -= it.size }
    }

    protected fun wordsOf(reading: String): List<JaWord>? = map[reading]

    protected fun all(): Set<Map.Entry<String, ArrayList<JaWord>>> = map.entries

    override fun find(reading: String, codes: ByteArray, from: Int, to: Int, limit: Int, out: JaSink): Boolean {
        val list = map[reading.substring(from, to)]
        if (list != null) {
            var n = 0
            for (w in list.sortedBy { it.cost }) { if (n++ >= limit) break; out.add(w.surface, w.lid, w.rid, w.cost) }
        }
        return to < maxLength
    }
}

/**
 * Reads the dictionary formats a user is likely to have, and writes them in one form: Mozc's own, `reading TAB left id TAB right id TAB
 * cost TAB surface` (so that dictionary files of Mozc and its UT variants can be used as they are).
 *
 *  - SKK dictionaries (SKK-JISYO.L and the like): `よみ /漢字/候補;注釈/`; only the entries without okurigana are used.
 *  - Mozc / Google Japanese Input user dictionaries: `よみ TAB 単語 TAB 品詞 TAB コメント`.
 *  - Mozc's dictionary format itself, as above.
 */
object JaFormats {
    enum class Kind { SKK, MOZC, USER }

    class Parsed(val kind: Kind, val words: List<Pair<String, JaWord>>, val skipped: Int)

    private const val GENERAL = 1851
    private const val SKK_COST = 7000
    private const val MOZC_DEFAULT_COST = 7000
    /** A dictionary this small is the user's own list: its words win over the usual ones. */
    private const val PERSONAL_MAX = 5000
    private const val PERSONAL_COST = 3000

    /** The ids Mozc gives to the parts of speech the user dictionary format names (everything else is a general noun). */
    private val partOfSpeech = mapOf(
        "名詞" to 1851, "固有名詞" to 1920, "人名" to 1921, "姓" to 1923, "名" to 1922, "地名" to 1924, "組織" to 1929,
        "副詞" to 12, "短縮よみ" to 1851, "顔文字" to 1851, "記号" to 1851,
    )

    /** Katakana to hiragana (the readings of dictionaries are not always in hiragana); null if what is left is not all kana. */
    fun reading(text: String): String? {
        val sb = StringBuilder(text.length)
        for (c in text) {
            sb.append(if (c in '\u30A1'..'\u30F6') (c.code - 0x60).toChar() else c)
        }
        val r = sb.toString()
        return if (r.isNotEmpty() && JaDictionary.encode(r) != null) r else null
    }

    fun parse(text: String): Parsed {
        val lines = text.lineSequence().map { it.trimEnd('\r') }.filter { it.isNotBlank() }.toList()
        val sample = lines.asSequence().filter { !it.startsWith(";") && !it.startsWith("#") }.take(20).toList()
        val kind = when {
            sample.any { it.contains(" /") && it.endsWith("/") } -> Kind.SKK
            sample.any { l -> l.split('\t').let { p -> p.size >= 5 && p[1].toIntOrNull() != null && p[2].toIntOrNull() != null && p[3].toIntOrNull() != null } } -> Kind.MOZC
            else -> Kind.USER
        }
        return when (kind) {
            Kind.SKK -> skk(lines)
            Kind.MOZC -> mozc(lines)
            Kind.USER -> user(lines)
        }
    }

    private fun skk(lines: List<String>): Parsed {
        val words = ArrayList<Pair<String, JaWord>>()
        var skipped = 0
        var nasi = lines.none { it.startsWith(";; okuri-nasi") }     // without the marker every line is one without okurigana
        for (line in lines) {
            if (line.startsWith(";;")) { if (line.contains("okuri-nasi")) nasi = true else if (line.contains("okuri-ari")) nasi = false; continue }
            if (!nasi) continue
            val sp = line.indexOf(" /")
            if (sp <= 0) { skipped++; continue }
            val r = reading(line.substring(0, sp)) ?: run { skipped++; null } ?: continue
            val candidates = line.substring(sp + 2).split('/').filter { it.isNotEmpty() }
            var rank = 0
            for (c in candidates) {
                if (c.startsWith("(")) { skipped++; continue }           // Lisp expressions (concat ...), not words
                val surface = c.substringBefore(';')
                if (surface.isEmpty() || surface.length > 60) continue
                words += r to JaWord(surface, GENERAL, GENERAL, SKK_COST + 40 * rank++)
            }
        }
        return Parsed(Kind.SKK, words, skipped)
    }

    private fun mozc(lines: List<String>): Parsed {
        val words = ArrayList<Pair<String, JaWord>>()
        var skipped = 0
        for (line in lines) {
            if (line.startsWith("#")) continue
            val p = line.split('\t')
            val lid = p.getOrNull(1)?.toIntOrNull(); val rid = p.getOrNull(2)?.toIntOrNull(); val cost = p.getOrNull(3)?.toIntOrNull()
            val r = reading(p[0])
            if (p.size < 5 || lid == null || rid == null || cost == null || r == null || p[4].isEmpty()) { skipped++; continue }
            words += r to JaWord(p[4], lid, rid, cost.coerceIn(0, 30000))
        }
        return Parsed(Kind.MOZC, words, skipped)
    }

    private fun user(lines: List<String>): Parsed {
        val rows = ArrayList<Triple<String, String, String>>()
        var skipped = 0
        for (line in lines) {
            if (line.startsWith("#") || line.startsWith("!")) continue
            val p = line.split('\t')
            val r = if (p.size >= 2) reading(p[0]) else null
            if (r == null || p[1].isEmpty()) { skipped++; continue }
            val pos = p.getOrNull(2).orEmpty()
            if (pos == "抑制単語") { skipped++; continue }                  // "suppressed word": it is not to be offered
            rows += Triple(r, p[1], pos)
        }
        val cost = if (rows.size <= PERSONAL_MAX) PERSONAL_COST else MOZC_DEFAULT_COST
        val words = rows.map { (r, s, pos) ->
            val id = partOfSpeech.entries.firstOrNull { pos.startsWith(it.key) }?.value ?: GENERAL
            r to JaWord(s, id, id, cost)
        }
        return Parsed(Kind.USER, words, skipped)
    }

    fun write(words: List<Pair<String, JaWord>>): String {
        val sb = StringBuilder(words.size * 24)
        for ((r, w) in words) sb.append(r).append('\t').append(w.lid).append('\t').append(w.rid).append('\t').append(w.cost).append('\t').append(w.surface).append('\n')
        return sb.toString()
    }

    /** A dictionary written by [write] (it is also what a Mozc dictionary file looks like). */
    fun load(text: String): JaTextWords {
        val d = JaTextWords()
        for ((r, w) in mozc(text.lineSequence().filter { it.isNotBlank() }.toList()).words) d.add(r, w)
        return d
    }
}

/**
 * What the user chose: each choice is remembered with how often it was made, and offered the next time as a word of its own, cheaper
 * the more often it was chosen. Choices of several words ("きょうは" as "今日は") are remembered whole, so that a correction that took
 * two taps takes none the next time. The oldest choices are forgotten beyond [CAPACITY].
 */
class JaHistory : JaTextWords() {
    private class Choice(val reading: String, val surface: String, val count: Int,
                         val contexts: Map<String, Int> = emptyMap()) {
        val key get() = reading + "\t" + surface
        fun increment(previous: String?): Choice {
            val next = if (previous == null || !valid(previous, MAX_CONTEXT)) contexts else {
                val recent = LinkedHashMap(contexts)
                recent[previous] = ((recent.remove(previous) ?: 0) + 1).coerceAtMost(MAX_COUNT)
                if (recent.size > CONTEXTS) recent.remove(recent.keys.first())
                recent
            }
            return Choice(reading, surface, (count + 1).coerceAtMost(MAX_COUNT), next)
        }
    }

    // Reading history must not change its eviction order. Only confirmed writes move a choice.
    private val choices = LinkedHashMap<String, Choice>()
    private class Undo(val key: String, val old: Choice?, val evicted: Choice?, val index: Int)
    private var undo: Undo? = null
    private var revision = 0L
    @Volatile internal var generation = 0L
        private set
    val isEmpty get() = choices.isEmpty()

    @Synchronized
    internal fun undoChoice(token: Long, reading: String, surface: String): Boolean {
        val last = undo ?: return false
        if (token != revision || last.key != reading + "\t" + surface) return false
        choices.remove(last.key)
        val restore = last.old ?: last.evicted
        if (restore != null) {
            val tail = choices.values.drop(last.index)
            choices[restore.key] = restore
            for (c in tail) { choices.remove(c.key); choices[c.key] = c }
            if (restore.reading != reading) refresh(restore.reading)
        }
        undo = null
        revision++
        refresh(reading)
        return true
    }

    @Synchronized
    fun record(reading: String, surface: String, previous: String? = null): Long? {
        if (!valid(reading, MAX_READING) || !valid(surface, 256) || surface == reading) return null
        val key = reading + "\t" + surface
        val index = if (key in choices) choices.keys.indexOf(key) else 0
        val old = choices.remove(key)
        val gone = if (choices.size >= CAPACITY) choices.remove(choices.keys.first()) else null
        choices[key] = (old ?: Choice(reading, surface, 0)).increment(previous)
        undo = Undo(key, old, gone, index)
        if (gone != null && gone.reading != reading) refresh(gone.reading)
        refresh(reading)
        return ++revision
    }

    @Synchronized
    fun clear() { generation++; revision++; undo = null; choices.clear(); rebuild() }

    // Rank before truncating the homophone list, including choices below the usual strip cutoff.
    @Synchronized
    internal fun findAfter(previous: String, reading: String, end: Int, limit: Int, out: JaSink): Boolean {
        val kana = reading.substring(0, end)
        val words = wordsOf(kana) ?: return end < maxLength
        words.map { w ->
            val hits = choices[kana + "\t" + w.surface]?.contexts?.get(previous) ?: 0
            if (hits == 0) w else JaWord(w.surface, w.lid, w.rid, w.cost - 2200 - 400 * minOf(hits, 5))
        }.sortedBy { it.cost }.take(limit).forEach { out.add(it.surface, it.lid, it.rid, it.cost) }
        return end < maxLength
    }

    /** The words of one reading, made again from what was chosen for it. */
    private fun refresh(reading: String) {
        remove(reading)
        for (c in choices.values) if (c.reading == reading) add(reading, word(c))
    }

    // The cost goes down with every choice: the first choice already puts the word ahead of the usual ones.
    private fun word(c: Choice) = JaWord(c.surface, GENERIC, GENERIC, maxOf(MIN_COST, START_COST - STEP * minOf(c.count, 5)))

    private fun rebuild() {
        for (r in all().map { it.key }) remove(r)
        for (c in choices.values) add(c.reading, word(c))
    }

    @Synchronized
    fun serialize(): String = choices.values.joinToString("\n") { c ->
        buildString {
            append(c.key).append('\t').append(c.count)
            for ((previous, hits) in c.contexts) append('\t').append(previous).append('\t').append(hits)
        }
    }

    /** The first three columns stay compatible with existing backups. */
    @Synchronized
    fun load(text: String) {
        generation++
        revision++
        undo = null
        choices.clear()
        for (line in text.lineSequence()) {
            val p = line.split('\t')
            val n = p.getOrNull(2)?.toIntOrNull()?.takeIf { it > 0 }?.coerceAtMost(MAX_COUNT) ?: continue
            if (!valid(p[0], MAX_READING) || !valid(p[1], 256) || p[0] == p[1]) continue
            val contexts = linkedMapOf<String, Int>()
            for (i in 3 until minOf(p.lastIndex, 3 + 2 * CONTEXTS) step 2) {
                val hits = p[i + 1].toIntOrNull() ?: continue
                if (valid(p[i], MAX_CONTEXT) && hits > 0) contexts[p[i]] = minOf(hits, n)
            }
            val choice = Choice(p[0], p[1], n, contexts)
            choices[choice.key] = choice
            if (choices.size > CAPACITY) choices.remove(choices.keys.first())
        }
        rebuild()
    }

    @Synchronized
    override fun find(reading: String, codes: ByteArray, from: Int, to: Int, limit: Int, out: JaSink): Boolean = super.find(reading, codes, from, to, limit, out)

    private companion object {
        fun valid(s: String, max: Int) = s.length in 1..max && s.none { it.isISOControl() }
        const val MAX_COUNT = 1000000
        const val CONTEXTS = 8
        const val MAX_CONTEXT = 24
        const val CAPACITY = 5000
        const val MAX_READING = 40
        const val GENERIC = JaDictionary.GENERIC
        const val START_COST = 4200
        const val STEP = 500
        const val MIN_COST = 1500
    }
}
