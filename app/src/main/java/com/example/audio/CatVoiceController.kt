package com.example.audio

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import com.example.model.SpeechLanguageHint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.Locale
import java.util.UUID
import kotlin.math.sin

class CatVoiceController(
    private val context: Context,
    private val scope: CoroutineScope,
) {
    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private var speechRecognizer: SpeechRecognizer? = null
    private var mouthAnimJob: Job? = null

    private val _isListening = MutableStateFlow(false)
    val isListening: StateFlow<Boolean> = _isListening.asStateFlow()

    private val _isSpeaking = MutableStateFlow(false)
    val isSpeaking: StateFlow<Boolean> = _isSpeaking.asStateFlow()

    private val _mouthOpenAmount = MutableStateFlow(0f)
    val mouthOpenAmount: StateFlow<Float> = _mouthOpenAmount.asStateFlow()

    private val _partialTranscript = MutableStateFlow("")
    val partialTranscript: StateFlow<String> = _partialTranscript.asStateFlow()

    private val _micLevel = MutableStateFlow(0f)
    val micLevel: StateFlow<Float> = _micLevel.asStateFlow()

    init {
        tts = TextToSpeech(context.applicationContext) { status ->
            ttsReady = (status == TextToSpeech.SUCCESS)
            if (ttsReady) {
                tts?.setPitch(1.38f)
                tts?.setSpeechRate(1.06f)
                tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {
                        _isSpeaking.value = true
                        startMouthPulse()
                    }

                    override fun onDone(utteranceId: String?) {
                        stopMouthPulse()
                    }

                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) {
                        stopMouthPulse()
                    }

                    override fun onError(utteranceId: String?, errorCode: Int) {
                        stopMouthPulse()
                    }
                })
            }
        }
    }

    fun startListening(
        hint: SpeechLanguageHint,
        preferOffline: Boolean,
        onResult: (String) -> Unit,
        onError: (String) -> Unit,
    ) {
        if (!SpeechRecognizer.isRecognitionAvailable(context)) {
            onError("Speech recognition service unavailable on this device. You can type below!")
            return
        }

        stopSpeaking()
        _partialTranscript.value = ""
        _isListening.value = true

        try {
            speechRecognizer?.destroy()
            val recognizer = SpeechRecognizer.createSpeechRecognizer(context)
            speechRecognizer = recognizer
            recognizer.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {}
                override fun onBeginningOfSpeech() {}
                override fun onRmsChanged(rmsdB: Float) {
                    _micLevel.value = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f)
                }

                override fun onBufferReceived(buffer: ByteArray?) {}
                override fun onEndOfSpeech() {
                    _isListening.value = false
                    _micLevel.value = 0f
                }

                override fun onError(error: Int) {
                    _isListening.value = false
                    _micLevel.value = 0f
                    val msg = when (error) {
                        SpeechRecognizer.ERROR_NO_MATCH -> "Didn't catch that — try speaking clearly or use the chat box."
                        SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "No speech detected. Tap the mic and speak!"
                        SpeechRecognizer.ERROR_AUDIO -> "Microphone audio error."
                        SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
                            "Speech service offline — try English/device offline language or type your message."
                        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Microphone permission is required."
                        else -> "Speech recognition error ($error)."
                    }
                    onError(msg)
                }

                override fun onResults(results: Bundle?) {
                    _isListening.value = false
                    _micLevel.value = 0f
                    val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    val best = matches?.firstOrNull()?.trim().orEmpty()
                    if (best.isNotEmpty()) {
                        _partialTranscript.value = best
                        onResult(best)
                    } else {
                        onError("Could not recognize speech. Please try again.")
                    }
                }

                override fun onPartialResults(partialResults: Bundle?) {
                    val partial = partialResults
                        ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull()
                    if (!partial.isNullOrBlank()) {
                        _partialTranscript.value = partial
                    }
                }

                override fun onEvent(eventType: Int, params: Bundle?) {}
            })

            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
                hint.bcp47?.let { tag ->
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE, tag)
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, tag)
                }
                if (preferOffline) {
                    putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
                }
            }
            recognizer.startListening(intent)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to start SpeechRecognizer", e)
            _isListening.value = false
            onError("Could not start microphone recognition.")
        }
    }

    fun stopListening() {
        _isListening.value = false
        _micLevel.value = 0f
        try {
            speechRecognizer?.stopListening()
        } catch (_: Exception) {
        }
    }

    fun speak(text: String, languageTag: String, pitch: Float = 1.38f, rate: Float = 1.06f) {
        val engine = tts ?: return
        if (!ttsReady) {
            // Animate mouth briefly even if TTS engine is still warming up
            simulateBriefMouthAnimation(text)
            return
        }

        val targetLocale = Locale.forLanguageTag(languageTag)
        val availability = engine.isLanguageAvailable(targetLocale)
        when {
            availability >= TextToSpeech.LANG_AVAILABLE -> engine.language = targetLocale
            languageTag.startsWith("bho") || languageTag.startsWith("hi") -> {
                val hi = Locale.forLanguageTag("hi-IN")
                if (engine.isLanguageAvailable(hi) >= TextToSpeech.LANG_AVAILABLE) {
                    engine.language = hi
                }
            }
            else -> engine.language = Locale.US
        }

        engine.setPitch(pitch)
        engine.setSpeechRate(rate)
        val utteranceId = UUID.randomUUID().toString()
        engine.speak(text, TextToSpeech.QUEUE_FLUSH, null, utteranceId)
    }

    fun stopSpeaking() {
        try {
            tts?.stop()
        } catch (_: Exception) {
        }
        stopMouthPulse()
    }

    private fun startMouthPulse() {
        mouthAnimJob?.cancel()
        mouthAnimJob = scope.launch(Dispatchers.Default) {
            var phase = 0f
            while (isActive && _isSpeaking.value) {
                phase += 0.36f
                val wave = ((sin(phase) * 0.45f + sin(phase * 2.1f) * 0.35f) + 0.55f).coerceIn(0.08f, 1f)
                _mouthOpenAmount.value = wave
                delay(35L)
            }
            _mouthOpenAmount.value = 0f
        }
    }

    private fun stopMouthPulse() {
        mouthAnimJob?.cancel()
        _isSpeaking.value = false
        _mouthOpenAmount.value = 0f
    }

    private fun simulateBriefMouthAnimation(text: String) {
        mouthAnimJob?.cancel()
        _isSpeaking.value = true
        mouthAnimJob = scope.launch(Dispatchers.Default) {
            val steps = (text.length.coerceIn(10, 60))
            repeat(steps) { idx ->
                _mouthOpenAmount.value = ((sin(idx * 0.65f) * 0.5f) + 0.5f).coerceIn(0.1f, 0.95f)
                delay(55L)
            }
            _isSpeaking.value = false
            _mouthOpenAmount.value = 0f
        }
    }

    fun release() {
        stopMouthPulse()
        try {
            speechRecognizer?.destroy()
        } catch (_: Exception) {
        }
        try {
            tts?.stop()
            tts?.shutdown()
        } catch (_: Exception) {
        }
    }

    companion object {
        private const val TAG = "CatVoiceController"
    }
}
