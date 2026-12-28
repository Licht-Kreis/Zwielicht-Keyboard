package com.metrowin.keyboard.voice

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.core.content.ContextCompat
import com.metrowin.keyboard.Prefs

enum class SpeechStage { SWITCHING, RECONNECTING, WAITING, SPEAKING, PROCESSING }

/** Uses the phone's speech service. EXTRA_PREFER_OFFLINE is a preference the provider may ignore. */
class VoiceInput(private val context: Context, private val prefs: Prefs, private val callbacks: Callbacks) {
    interface Callbacks {
        fun onListening(on: Boolean)
        fun onStage(stage: SpeechStage) {}
        fun onPhraseEnd() {}
        fun onPartial(text: String)
        fun onResult(text: String)
        fun onNeedPermission()
        fun onUnavailable()
        fun onError(code: Int)
        /** How loud it is now, in dB as the recogniser reports it (about -2 for silence to 10 for a loud voice); for the waveform. */
        fun onLevel(db: Float) {}
    }

    private var recognizer: SpeechRecognizer? = null
    private var active = false
    private var tag = "en"

    val isActive get() = active

    fun hasPermission() = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED

    private val main = Handler(Looper.getMainLooper())
    private var generation = 0L
    private var retries = 0
    private var restartAfter = 0L
    private val resume = Runnable { if (active) listen() }

    fun start(languageTag: String) {
        if (active) return
        if (!hasPermission()) { callbacks.onNeedPermission(); return }
        if (!runCatching { SpeechRecognizer.isRecognitionAvailable(context) }.getOrDefault(false)) {
            callbacks.onUnavailable()
            return
        }
        tag = languageTag
        retries = 0
        active = true
        callbacks.onListening(true)
        val delay = restartAfter - SystemClock.uptimeMillis()
        if (delay > 0) schedule(delay, SpeechStage.RECONNECTING) else listen()
    }

    /** Keep the stop button live during teardown. A second choice replaces the pending start. */
    fun switchLanguage(languageTag: String) {
        if (!active || tag == languageTag) return
        release()
        callbacks.onPhraseEnd()
        tag = languageTag
        retries = 0
        schedule(RELEASE_MS, SpeechStage.SWITCHING)
    }

    fun stop() {
        if (!active) return
        active = false
        release()
        callbacks.onListening(false)
    }

    private fun release() {
        main.removeCallbacks(resume)
        generation++
        val old = recognizer ?: return
        recognizer = null
        old.runCatching { cancel() }
        old.runCatching { destroy() }
        restartAfter = SystemClock.uptimeMillis() + RELEASE_MS
    }

    private fun schedule(delay: Long, stage: SpeechStage) {
        generation++
        main.removeCallbacks(resume)
        callbacks.onStage(stage)
        if (active) main.postDelayed(resume, delay)
    }

    private fun listen() {
        if (!active) return
        if (!hasPermission()) {
            stop()
            callbacks.onError(SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS)
            return
        }
        val attempt = ++generation
        try {
            val r = recognizer ?: SpeechRecognizer.createSpeechRecognizer(context).also { recognizer = it }
            callbacks.onStage(SpeechStage.WAITING)
            r.setRecognitionListener(listener(attempt))
            r.startListening(request())
        } catch (e: RuntimeException) {
            if (active && generation == attempt) {
                stop()
                callbacks.onError(if (e is SecurityException) SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS
                    else SpeechRecognizer.ERROR_CLIENT)
            }
        }
    }

    private fun request() = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
        putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
        putExtra(RecognizerIntent.EXTRA_LANGUAGE, tag)
        putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
        putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, prefs.voiceOffline)
        putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, context.packageName)
        // A pause to think is not the end of the text. Some recognisers ignore these; then "keep listening" starts the next phrase.
        putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, SILENCE_MS)
        putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, SILENCE_MS)
    }

    private companion object {
        const val SILENCE_MS = 4000L
        const val RELEASE_MS = 320L
    }

    private fun finishPhrase(quiet: Boolean) {
        callbacks.onPhraseEnd()
        if (prefs.voiceContinuous) {
            // Do not re-enter the recognizer from a terminal callback or spin on no-match.
            schedule(if (quiet) 600L else 100L, SpeechStage.WAITING)
        } else stop()
    }

    private fun listener(attempt: Long) = object : RecognitionListener {
        private val current get() = active && generation == attempt
        private var ended = false
        override fun onReadyForSpeech(params: Bundle?) {}
        override fun onBeginningOfSpeech() { if (current && !ended) callbacks.onStage(SpeechStage.SPEAKING) }
        override fun onRmsChanged(rmsdB: Float) { if (current && !ended && rmsdB.isFinite()) callbacks.onLevel(rmsdB) }
        override fun onBufferReceived(buffer: ByteArray?) {}
        override fun onEndOfSpeech() {
            ended = true
            if (current) callbacks.onStage(SpeechStage.PROCESSING)
        }
        override fun onEvent(eventType: Int, params: Bundle?) {}

        override fun onPartialResults(partialResults: Bundle?) {
            if (!current) return
            val text = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
            if (text.isNullOrBlank()) return
            if (!ended) callbacks.onStage(SpeechStage.SPEAKING)
            callbacks.onPartial(text)
        }

        override fun onResults(results: Bundle?) {
            if (!current) return
            val text = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
            if (!text.isNullOrBlank()) {
                retries = 0
                callbacks.onResult(text)
            }
            if (current) finishPhrase(text.isNullOrBlank())
        }

        override fun onError(error: Int) {
            if (!current) return
            if (error == SpeechRecognizer.ERROR_NO_MATCH || error == SpeechRecognizer.ERROR_SPEECH_TIMEOUT) {
                finishPhrase(quiet = true)
                return
            }
            val transient = error == SpeechRecognizer.ERROR_SERVER_DISCONNECTED ||
                error == SpeechRecognizer.ERROR_RECOGNIZER_BUSY
            if (transient && retries < 2) {
                release()
                callbacks.onPhraseEnd()
                schedule(if (retries++ == 0) 500L else 1200L, SpeechStage.RECONNECTING)
                return
            }
            stop()
            callbacks.onError(error)
        }
    }
}
