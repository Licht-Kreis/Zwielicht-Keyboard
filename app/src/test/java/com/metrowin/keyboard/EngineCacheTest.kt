package com.metrowin.keyboard

import com.metrowin.keyboard.engine.EngineCache
import org.junit.Assert.*
import org.junit.Test
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

class EngineCacheTest {
    @Test fun concurrentRequestsLoadOneInstanceAndReadyLookupsDoNotWait() {
        val entered = CountDownLatch(1)
        val release = CountDownLatch(1)
        val calls = AtomicInteger()
        val cache = EngineCache {
            calls.incrementAndGet()
            entered.countDown()
            check(release.await(5, TimeUnit.SECONDS))
            Any()
        }
        val pool = Executors.newFixedThreadPool(5)
        try {
            val first = pool.submit<Any> { cache.get("de") }
            assertTrue(entered.await(5, TimeUnit.SECONDS))
            val ready = pool.submit<Any?> { cache.cached("de") }
            assertNull(ready.get(2, TimeUnit.SECONDS))
            val others = List(3) { pool.submit<Any> { cache.get("de") } }
            release.countDown()
            val result = first.get(5, TimeUnit.SECONDS)
            for (future in others) assertSame(result, future.get(5, TimeUnit.SECONDS))
            assertSame(result, cache.cached("de"))
            assertEquals(1, calls.get())
        } finally {
            release.countDown()
            pool.shutdownNow()
        }
    }

    @Test fun differentLanguagesLoadSeparatelyAndReloadSavesTheReadyOnes() {
        val cache = EngineCache { Any() }
        val english = cache.get("en")
        val german = cache.get("de")
        assertNotSame(english, german)
        assertSame(english, cache.get("en"))
        val saved = mutableListOf<Any>()
        cache.reload { saved += it }
        assertEquals(setOf(english, german), saved.toSet())
        assertTrue(cache.snapshot().isEmpty())
        assertNull(cache.cached("en"))
        assertNotSame(english, cache.get("en"))
    }

    @Test fun invalidationDuringALoadNeverPublishesTheOldGeneration() {
        val entered = CountDownLatch(1)
        val release = CountDownLatch(1)
        val calls = AtomicInteger()
        val stale = Any()
        val fresh = Any()
        val cache = EngineCache {
            if (calls.incrementAndGet() == 1) {
                entered.countDown()
                check(release.await(5, TimeUnit.SECONDS))
                stale
            } else fresh
        }
        val pool = Executors.newFixedThreadPool(2)
        try {
            val original = pool.submit<Any> { cache.get("de") }
            assertTrue(entered.await(5, TimeUnit.SECONDS))
            pool.submit { cache.reload { fail("An unfinished engine must not be saved") } }.get(2, TimeUnit.SECONDS)
            assertSame(fresh, pool.submit<Any> { cache.get("de") }.get(2, TimeUnit.SECONDS))
            release.countDown()
            assertSame(fresh, original.get(5, TimeUnit.SECONDS))
            assertSame(fresh, cache.cached("de"))
            assertEquals(2, calls.get())
        } finally {
            release.countDown()
            pool.shutdownNow()
        }
    }

    @Test fun anUnsuccessfulLoadIsNotCached() {
        val calls = AtomicInteger()
        val cache = EngineCache {
            if (calls.incrementAndGet() == 1) error("simulated load failure")
            Any()
        }
        assertTrue(runCatching { cache.get("es") }.isFailure)
        assertNull(cache.cached("es"))
        val result = cache.get("es")
        assertSame(result, cache.get("es"))
        assertEquals(2, calls.get())
    }
}
