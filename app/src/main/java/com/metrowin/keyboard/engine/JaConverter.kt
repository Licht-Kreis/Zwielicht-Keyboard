package com.metrowin.keyboard.engine

/** What the bar offers for a reading: [text] replaces the first [span] kana of it. */
data class JaCandidate(val text: String, val span: Int) {
    override fun toString() = "$text/$span"
}

/**
 * Kana to kanji by the method of Mozc and the other dictionary-based Japanese input methods: every word of the dictionaries that reads
 * a part of the input is a node of a lattice; each node has its own cost and each pair of neighbours the cost of the parts of speech
 * following one another (the connection matrix of the bundled dictionary); the cheapest path through the lattice from the start to the
 * end of the sentence is the conversion. Keeping the few cheapest paths into every node gives the next best conversions too.
 *
 * Besides the conversions of the whole input it offers the ones of its first phrase (bunsetsu: a word with what attaches to it), so
 * that a long sentence can be written phrase by phrase by tapping, the rest staying to be converted.
 */
class JaConverter(private val core: JaDictionary, private val sources: List<JaSource>) {
    private class Lattice(val n: Int) : JaSink {
        // Sources emit synchronously. One sink belongs to this conversion only.
        var from = 0
        var to = 0
        override fun add(surface: String, lid: Int, rid: Int, cost: Int) = add(from, to, surface, lid, rid, cost)
        private val initial = when { n <= 2 -> 32; n <= 4 -> 64; n <= 7 -> 128; else -> 256 }
        var size = 0
        var start = IntArray(initial); var end = IntArray(initial); var lid = IntArray(initial); var rid = IntArray(initial); var cost = IntArray(initial)
        var surface = arrayOfNulls<String>(initial)
        val endHead = IntArray(n + 1) { -1 }          // linked list of the nodes that end at each position
        var endNext = IntArray(initial)

        fun add(s: Int, e: Int, text: String, l: Int, r: Int, c: Int) {
            if (size == start.size) grow()
            val i = size++
            start[i] = s; end[i] = e; lid[i] = l; rid[i] = r; cost[i] = c; surface[i] = text
            endNext[i] = endHead[e]; endHead[e] = i
        }

        private fun grow() {
            val m = size * 2
            start = start.copyOf(m); end = end.copyOf(m); lid = lid.copyOf(m); rid = rid.copyOf(m); cost = cost.copyOf(m)
            surface = surface.copyOf(m); endNext = endNext.copyOf(m)
        }
    }

    /** The partial paths that end in a node, cheapest first: the cost so far, and the node and path that come before. */
    private class Paths(nodes: Int) {
        val cost = IntArray(nodes * K)
        val prevNode = IntArray(nodes * K)
        val prevPath = IntArray(nodes * K)
        val count = IntArray(nodes)

        fun offer(node: Int, c: Int, pn: Int, pp: Int) {
            val base = node * K
            var n = count[node]
            if (n == K && c >= cost[base + K - 1]) return
            var i = if (n < K) n else K - 1
            while (i > 0 && cost[base + i - 1] > c) {
                cost[base + i] = cost[base + i - 1]; prevNode[base + i] = prevNode[base + i - 1]; prevPath[base + i] = prevPath[base + i - 1]
                i--
            }
            cost[base + i] = c; prevNode[base + i] = pn; prevPath[base + i] = pp
            if (n < K) count[node] = n + 1
        }
    }

    private class Done(val total: Int, val node: Int, val path: Int)

    /**
     * The candidates for [reading] (kana), at most [limit]: the best conversion of all of it first, then the best ones of its first phrase,
     * the other conversions of all of it, and at last the reading in hiragana and in katakana.
     */
    fun convert(reading: String, limit: Int, useHistory: Boolean = true, previous: String? = null): List<JaCandidate> {
        val n = reading.length
        if (n == 0) return emptyList()
        val kata = Romaji.katakana(reading)
        val codes = JaDictionary.encode(reading)
        val out = LinkedHashSet<JaCandidate>()
        fun put(c: JaCandidate) = out.add(c)
        if (codes != null) {
            // A larger request is made only after the user expands the strip.
            val expanded = limit > 12
            val g = build(reading, codes, useHistory, expanded, previous)
            val paths = search(g)
            val done = finish(g, paths)
            if (done.isNotEmpty()) {
                val best = trace(g, paths, done[0])
                put(JaCandidate(text(g, best), n))
                val first = firstPhraseEnd(g, best)
                if (first < n) {
                    for (c in partial(g, paths, first, 5)) put(c)
                }
                val alternatives = if (expanded) limit.coerceAtMost(48) else WHOLE_ALTERNATIVES
                var more = 0
                for (index in 1 until done.size) {
                    val d = done[index]
                    if (more >= alternatives) break
                    val c = JaCandidate(text(g, trace(g, paths, d)), n)
                    if (put(c)) more++
                }
            }
        }
        put(JaCandidate(reading, n))
        put(JaCandidate(kata, n))
        return out.take(limit)
    }

    private fun build(reading: String, codes: ByteArray, useHistory: Boolean, expanded: Boolean, previous: String?): Lattice {
        val n = reading.length
        val g = Lattice(n)
        for (s in 0 until n) {
            for (src in sources) {
                // Imported dictionaries remain active. Only automatic choice history is personalisation.
                if (!useHistory && src is JaHistory) continue
                var len = 1
                val most = minOf(src.maxLength, n - s)
                while (len <= most) {
                    val e = s + len
                    val limit = when {
                        s != 0 || e != n -> PER_SPAN
                        expanded -> 48
                        else -> PER_SPAN_WHOLE
                    }
                    g.from = s
                    g.to = e
                    val more = if (s == 0 && previous != null && src is JaHistory)
                        src.findAfter(previous, reading, e, limit, g)
                    else src.find(reading, codes, s, e, limit, g)
                    if (!more) break
                    len++
                }
            }
            // A kana that no word starts with (or that is better left alone) stays as it is, at a price that makes any word cheaper.
            g.add(s, s + 1, reading.substring(s, s + 1), JaDictionary.GENERIC, JaDictionary.GENERIC, UNKNOWN)
        }
        return g
    }

    private fun search(g: Lattice): Paths {
        val p = Paths(g.size)
        // Nodes are in the order of their start, so every node that ends where this one starts has its paths already.
        for (i in 0 until g.size) {
            val s = g.start[i]
            if (s == 0) {
                // A sentence does not begin with a particle or an auxiliary: without this "はし" is read as two particles, cheaper than any noun.
                val start = core.connection(0, g.lid[i]) + (if (core.idClass(g.lid[i]) == 1) START_DEPENDENT else 0)
                p.offer(i, start + g.cost[i], -1, -1)
                continue
            }
            var q = g.endHead[s]
            while (q >= 0) {
                val link = core.connection(g.rid[q], g.lid[i]) + g.cost[i]
                for (k in 0 until p.count[q]) p.offer(i, p.cost[q * K + k] + link, q, k)
                q = g.endNext[q]
            }
        }
        return p
    }

    /** The ways to end the sentence, cheapest first: a path into a node that ends at its end, plus the cost of ending there. */
    private fun finish(g: Lattice, p: Paths): List<Done> {
        val all = ArrayList<Done>()
        var q = g.endHead[g.n]
        while (q >= 0) {
            val end = core.connection(g.rid[q], 0)
            for (k in 0 until p.count[q]) all += Done(p.cost[q * K + k] + end, q, k)
            q = g.endNext[q]
        }
        all.sortBy { it.total }
        return all
    }

    /** The nodes of a path, first to last. */
    private fun trace(g: Lattice, p: Paths, d: Done): IntArray {
        val nodes = IntArray(g.n)
        var first = nodes.size
        var node = d.node; var path = d.path
        while (node >= 0) {
            nodes[--first] = node
            val at = node * K + path
            node = p.prevNode[at]
            path = p.prevPath[at]
        }
        return if (first == 0) nodes else nodes.copyOfRange(first, nodes.size)
    }

    private fun text(g: Lattice, nodes: IntArray): String {
        val sb = StringBuilder()
        for (i in nodes) sb.append(g.surface[i])
        return sb.toString()
    }

    /**
     * Where the first phrase of a path ends: a word with what belongs to it (particles, auxiliaries, suffixes), with the nouns that
     * follow a noun and the prefixes that go before one. The next independent word begins the next phrase.
     */
    private fun startsPhrase(g: Lattice, nodes: IntArray, i: Int): Boolean {
        val prev = core.idClass(g.lid[nodes[i - 1]])
        return when (core.idClass(g.lid[nodes[i]])) {
            1 -> false
            3 -> prev != 2 && prev != 3
            else -> prev != 2
        }
    }

    private fun firstPhraseEnd(g: Lattice, nodes: IntArray): Int {
        for (i in 1 until nodes.size) if (startsPhrase(g, nodes, i)) return g.end[nodes[i - 1]]
        return g.n
    }

    /** Keep the winning path's surfaces, including contextual choices and attached particles. */
    internal fun phrases(buffer: RomajiBuffer, personal: Boolean, previous: String? = null): JaPhrases? {
        if (buffer.hasPending()) return null
        val reading = buffer.settled()
        if (reading.isEmpty()) return null
        val codes = JaDictionary.encode(reading) ?: return null
        val ends = buffer.syllableEnds()
        val g = build(reading, codes, personal, false, previous)
        val paths = search(g)
        val best = finish(g, paths).firstOrNull() ?: return null
        val nodes = trace(g, paths, best)
        val parts = mutableListOf<JaPhrase>()
        val surface = StringBuilder()
        for ((i, node) in nodes.withIndex()) {
            surface.append(g.surface[node])
            val end = g.end[node]
            if (i == nodes.lastIndex || (ends.binarySearch(end) >= 0 && startsPhrase(g, nodes, i + 1))) {
                parts += JaPhrase(end, surface.toString())
                surface.setLength(0)
            }
        }
        return JaPhrases(reading, ends, parts, 0, this, personal, previous)
    }

    /** The cheapest different writings of the first [end] kana, as candidates that take just those. */
    private fun partial(g: Lattice, p: Paths, end: Int, limit: Int): List<JaCandidate> {
        val found = ArrayList<Done>()
        var q = g.endHead[end]
        while (q >= 0) {
            for (k in 0 until p.count[q]) found += Done(p.cost[q * K + k], q, k)
            q = g.endNext[q]
        }
        found.sortBy { it.total }
        val seen = HashSet<String>()
        val result = ArrayList<JaCandidate>()
        for (d in found) {
            val t = text(g, trace(g, p, d))
            if (seen.add(t)) result += JaCandidate(t, end)
            if (result.size >= limit) break
        }
        return result
    }

    companion object {
        /** Cheapest paths kept into each node. */
        private const val K = 4
        private const val PER_SPAN = 10
        private const val PER_SPAN_WHOLE = 30
        private const val WHOLE_ALTERNATIVES = 3
        private const val UNKNOWN = 11000
        private const val START_DEPENDENT = 5000
    }
}
