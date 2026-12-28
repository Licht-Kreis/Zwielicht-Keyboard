package com.metrowin.keyboard.voice

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.core.content.ContextCompat
import com.metrowin.keyboard.Prefs

enum class SpeechStage { WAITING, SPEAKING, PROCESSING }

/**
 * Dictation with the speech recogniser of the phone. With "offline only" on, it asks for on-device recognition, so the sound does
 * not leave the phone (if the phone has the language downloaded). In continuous mode it keeps listening until stopped.
 */
class VoiceInput(private val context: Context, private val prefs: Prefs, private val callbacks: Callbacks) {
    interface Callbacks {
        fun onListening(on: Boolean)
        fun onStage(stage: SpeechStage) {}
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

    fun start(languageTag: String) {
        if (active) return
        if (!SpeechRecognizer.isRecognitionAvailable(context)) { callbacks.onUnavailable(); return }
        if (!hasPermission()) { callbacks.onNeedPermission(); return }
        tag = languageTag
        active = true
        callbacks.onListening(true)
        listen()
    }

    fun stop() {
        if (!active) return
        active = false
        val old = recognizer
        recognizer = null
        old?.runCatching { cancel() }
        old?.runCatching { destroy() }
        callbacks.onListening(false)
    }

    private fun listen() {
        val r = recognizer ?: SpeechRecognizer.createSpeechRecognizer(context).also { recognizer = it }
        callbacks.onStage(SpeechStage.WAITING)
        r.setRecognitionListener(listener(r))
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, tag)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, prefs.voiceOffline)
            putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, context.packageName)
            // A pause to think is not the end of the text. Some recognisers ignore these; then "keep listening" starts the next phrase.
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, SILENCE_MS)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, SILENCE_MS)
        }
        r.startListening(intent)
    }

    private companion object { const val SILENCE_MS = 4000L }

    // A destroyed service can still deliver queued callbacks. Only its own session
    // may update the UI, commit text or restart continuous recognition.
    private fun listener(owner: SpeechRecognizer) = object : RecognitionListener {
        private val current get() = active && recognizer === owner
        private var ended = false
        override fun onReadyForSpeech(params: Bundle?) {}
        override fun onBeginningOfSpeech() { if (current) callbacks.onStage(SpeechStage.SPEAKING) }
        override fun onRmsChanged(rmsdB: Float) { if (current && !ended) callbacks.onLevel(rmsdB) }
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
            if (!text.isNullOrBlank()) callbacks.onResult(text)
            if (current) { if (prefs.voiceContinuous) listen() else stop() }
        }

        override fun onError(error: Int) {
            if (!current) return
            // Silence is not a failure in continuous mode: just listen again.
            val quiet = error == SpeechRecognizer.ERROR_NO_MATCH || error == SpeechRecognizer.ERROR_SPEECH_TIMEOUT
            if (active && prefs.voiceContinuous && quiet) { listen(); return }
            stop()
            if (!quiet) callbacks.onError(error)
        }
    }
}
