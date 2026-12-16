package com.metrowin.keyboard.engine

import java.util.concurrent.ConcurrentHashMap

/**
 * A per-process cache of loaded language engines.
 *
 * ConcurrentHashMap.getOrPut may call its loader more than once for the same key.
 * computeIfAbsent instead performs one successful load per key and generation.
 * Ready-only lookups never wait for a disk load. Invalidation creates a new
 * generation so an old in-flight load cannot populate the replacement map.
 */
internal class EngineCache<T : Any>(private val load: (String) -> T) {
    @Volatile private var entries = ConcurrentHashMap<String, T>()
    private val reloadLock = Any()

    /** Call on a worker thread; loading a dictionary can take time. */
    fun get(id: String): T {
        while (true) {
            val generation = entries
            val engine = generation.computeIfAbsent(id) { load(it) }
            if (generation === entries) return engine
            // An import/blocklist reload happened while this result was being built.
            // Retry against the current generation instead of returning the stale result.
        }
    }

    fun cached(id: String): T? = entries[id]

    fun snapshot(): List<T> = entries.values.toList()

    /** Preserve the existing save-before-reload behavior without waiting on in-flight loads. */
    fun reload(save: (T) -> Unit) = synchronized(reloadLock) {
        val previous = entries
        previous.values.forEach(save)
        entries = ConcurrentHashMap()
    }
}
