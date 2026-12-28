package com.metrowin.keyboard

import android.Manifest
import android.content.ComponentName
import android.content.IntentFilter
import android.os.Bundle
import android.speech.RecognitionService
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.test.core.app.ApplicationProvider
import com.metrowin.keyboard.voice.SpeechStage
import com.metrowin.keyboard.voice.VoiceInput
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadows.ShadowLooper
import org.robolectric.shadows.ShadowSpeechRecognizer
import java.util.concurrent.TimeUnit

@RunWith(RobolectricTestRunner::class)
class VoiceRecoveryTest {
    private val app get() = ApplicationProvider.getApplicationContext<KeyboardApp>()
    private lateinit var voice: VoiceInput
    private val errors = mutableListOf<Int>()
    private val text = mutableListOf<String>()
    private val stages = mutableListOf<SpeechStage>()
    private val listening = mutableListOf<Boolean>()
    private var ended = 0
    private fun advance(ms: Long) = ShadowLooper.idleMainLooper(ms, TimeUnit.MILLISECONDS)
    private fun latest() = shadowOf(ShadowSpeechRecognizer.getLatestSpeechRecognizer())
    private fun result(value: String) = Bundle().apply {
        putStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION, arrayListOf(value))
    }

    @Before fun start() {
        shadowOf(app).grantPermissions(Manifest.permission.RECORD_AUDIO)
        val service = ComponentName(app.packageName, "test.speech.RecognitionService")
        shadowOf(app.packageManager).apply {
            addServiceIfNotPresent(service)
            addIntentFilterForService(service, IntentFilter(RecognitionService.SERVICE_INTERFACE))
        }
        app.prefs.sp.edit().putBoolean(K.VOICE_CONTINUOUS, true).commit()
        voice = VoiceInput(app, app.prefs, object : VoiceInput.Callbacks {
            override fun onListening(on: Boolean) { listening += on }
            override fun onStage(stage: SpeechStage) { stages += stage }
            override fun onPhraseEnd() { ended++ }
            override fun onPartial(text: String) { this@VoiceRecoveryTest.text.add(text) }
            override fun onResult(text: String) { this@VoiceRecoveryTest.text.add(text) }
            override fun onNeedPermission() = fail("permission granted")
            override fun onUnavailable() = fail("service installed")
            override fun onError(code: Int) { errors += code }
        })
        voice.start("en-US")
        advance(20)
    }
    @After fun stop() = voice.stop()

    @Test fun rapidChoicesWaitForReleaseAndOnlyStartLastLanguage() {
        val first = latest()
        first.triggerOnPartialResults(result("hello"))
        voice.switchLanguage("es-MX")
        advance(200)
        voice.switchLanguage("ja-JP")
        advance(200)
        assertTrue(first.isDestroyed)
        assertSame(first, latest())
        assertEquals(SpeechStage.SWITCHING, stages.last())
        first.triggerOnResults(result("late"))
        first.triggerOnError(SpeechRecognizer.ERROR_SERVER_DISCONNECTED)
        advance(200)
        assertNotSame(first, latest())
        assertEquals("ja-JP", latest().lastRecognizerIntent.getStringExtra(RecognizerIntent.EXTRA_LANGUAGE))
        assertEquals(listOf("hello"), text)
        assertEquals(listOf(true), listening)
        assertTrue(errors.isEmpty())
    }

    @Test fun disconnectedAfterSwitchRecoversInTheSelectedLanguage() {
        voice.switchLanguage("es-MX")
        advance(400)
        val failed = latest()
        failed.triggerOnError(SpeechRecognizer.ERROR_SERVER_DISCONNECTED)
        assertEquals(SpeechStage.RECONNECTING, stages.last())
        assertTrue(failed.isDestroyed)
        advance(550)
        assertEquals("es-MX", latest().lastRecognizerIntent.getStringExtra(RecognizerIntent.EXTRA_LANGUAGE))
        failed.triggerOnPartialResults(result("late"))
        latest().triggerOnResults(result("hola"))
        assertEquals(listOf("hola"), text)
        assertTrue(errors.isEmpty())
    }

    @Test fun repeatedBusyAndDisconnectErrorsHaveAFiniteBudget() {
        latest().triggerOnError(SpeechRecognizer.ERROR_RECOGNIZER_BUSY)
        advance(550)
        latest().triggerOnError(SpeechRecognizer.ERROR_SERVER_DISCONNECTED)
        advance(1300)
        latest().triggerOnError(SpeechRecognizer.ERROR_SERVER_DISCONNECTED)
        advance(4000)
        assertFalse(voice.isActive)
        assertEquals(listOf(11), errors)
        assertEquals(listOf(true, false), listening)
    }

    @Test fun stopCancelsBothSwitchAndRecovery() {
        val old = latest()
        voice.switchLanguage("es-MX")
        voice.stop()
        advance(2000)
        assertSame(old, latest())
        voice.start("en-US")
        advance(20)
        val second = latest()
        second.triggerOnError(11)
        voice.stop()
        advance(2000)
        assertSame(second, latest())
        assertTrue(errors.isEmpty())
    }

    @Test fun quietRestartFinishesPartialAndIgnoresLateResults() {
        latest().triggerOnPartialResults(result("partial"))
        latest().triggerOnError(SpeechRecognizer.ERROR_NO_MATCH)
        assertEquals(1, ended)
        latest().triggerOnResults(result("stale"))
        advance(650)
        latest().triggerOnResults(result("next"))
        assertEquals(listOf("partial", "next"), text)
        assertTrue(voice.isActive)
    }

    @Test fun permissionLostDuringSwitchStopsWithoutRecording() {
        voice.switchLanguage("es-MX")
        shadowOf(app).denyPermissions(Manifest.permission.RECORD_AUDIO)
        advance(500)
        assertFalse(voice.isActive)
        assertEquals(listOf(SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS), errors)
    }

    @Test fun permanentErrorsAreNeverRetried() {
        for (code in listOf(1, 2, 3, 4, 5, 9, 10, 12, 13, 99)) {
            voice.start("en-US")
            advance(400)
            val last = latest()
            last.triggerOnError(code)
            advance(2000)
            assertSame(last, latest())
            assertEquals(code, errors.last())
            assertFalse(voice.isActive)
        }
    }
}
