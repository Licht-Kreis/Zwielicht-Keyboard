package com.metrowin.keyboard

import androidx.test.core.app.ApplicationProvider
import com.metrowin.keyboard.emoji.EmojiCategory
import com.metrowin.keyboard.emoji.EmojiData
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class EmojiDataTest {
    @Test
    fun returnsTextEmoticonsImmediatelyAndMakesDeviceEmojiAvailableWhenReady() {
        val app = ApplicationProvider.getApplicationContext<KeyboardApp>()
        val ready = CountDownLatch(1)

        val immediate = EmojiData.categories(app, listOf("😀")) { ready.countDown() }
        assertEquals(listOf("😀"), immediate[EmojiCategory.RECENT])
        assertTrue(immediate.containsKey(EmojiCategory.CLASSIC))
        assertTrue(immediate.containsKey(EmojiCategory.KAOMOJI))

        // Another test or the service may have completed the cache before this test began.
        if (!immediate.containsKey(EmojiCategory.SMILEYS)) {
            assertTrue("device emoji list was not ready", ready.await(30, TimeUnit.SECONDS))
        }
        val complete = EmojiData.categories(app, emptyList())
        assertTrue(complete.containsKey(EmojiCategory.SMILEYS))
    }
}
