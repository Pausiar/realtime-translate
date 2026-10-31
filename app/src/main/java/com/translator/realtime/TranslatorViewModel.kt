package com.translator.realtime

import android.app.Application
import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.google.mlkit.common.model.DownloadConditions
import com.google.mlkit.nl.translate.TranslateLanguage
import com.google.mlkit.nl.translate.Translation
import com.google.mlkit.nl.translate.Translator
import com.google.mlkit.nl.translate.TranslatorOptions
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.LinkedHashMap
import java.util.Locale

enum class PermissionState { Unknown, Granted, Denied, Blocked }

sealed interface ModelState {
    data object Preparing : ModelState
    data object Ready : ModelState
    data object Failed : ModelState
}

data class TranslationEntry(
    val id: Long,
    val source: String,
    val translation: String,
    val timestamp: Long
)

data class TranslatorUiState(
    val permission: PermissionState = PermissionState.Unknown,
    val isListening: Boolean = false,
    val isProcessingFinal: Boolean = false,
    val isTranslating: Boolean = false,
    val isSpeaking: Boolean = false,
    val modelState: ModelState = ModelState.Preparing,
    val recognitionAvailable: Boolean = true,
    val ttsAvailable: Boolean = true,
    val originalText: String = "",
    val translatedText: String = "",
    val partialText: String = "",
    val partialTranslation: String = "",
    val history: List<TranslationEntry> = emptyList(),
    val autoSpeak: Boolean = true,
    val speechRate: Float = 0.95f,
    val errorMessage: String? = null
) {
    val hasText: Boolean
        get() = originalText.isNotBlank() || partialText.isNotBlank() ||
            translatedText.isNotBlank() || partialTranslation.isNotBlank()
}

class TranslatorViewModel(application: Application) : AndroidViewModel(application) {

    private val prefs = application.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val mainHandler = Handler(Looper.getMainLooper())
    private val audioManager =
        application.getSystemService(Context.AUDIO_SERVICE) as AudioManager

    private val _ui = MutableStateFlow(
        TranslatorUiState(
            recognitionAvailable = SpeechRecognizer.isRecognitionAvailable(application),
            autoSpeak = prefs.getBoolean(KEY_AUTO_SPEAK, true),
            speechRate = prefs.getFloat(KEY_SPEECH_RATE, DEFAULT_SPEECH_RATE)
                .coerceIn(MIN_SPEECH_RATE, MAX_SPEECH_RATE)
        )
    )
    val uiState: StateFlow<TranslatorUiState> = _ui.asStateFlow()

    private val _audioLevel = MutableStateFlow(0f)
    val audioLevel: StateFlow<Float> = _audioLevel.asStateFlow()

    private var translator: Translator? = null
    private var modelReady = false
    private var modelRequestRunning = false
    private var demoPending = false

    private var speechRecognizer: SpeechRecognizer? = null
    private var isSessionActive = false
    private var isPausedForSpeech = false
    private var resumeAfterSpeech = false

    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private var ttsErrorShown = false
    private var pendingSpeech: String? = null
    private var focusRequest: AudioFocusRequest? = null

    private var restartJob: Job? = null
    private var partialDebounceJob: Job? = null
    private var partialRequestId = 0L
    private var finalRequestId = 0L
    private var lastFinalSource = ""
    private var lastFinalAt = 0L
    private var historyId = 0L
    private var lastRmsAt = 0L
    private var finalReceivedAt = 0L

    private val translationCache = object : LinkedHashMap<String, String>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, String>?) =
            size > MAX_CACHE_ENTRIES
    }

    init {
        downloadModel()
        initializeTts()
    }

    fun updatePermission(state: PermissionState) {
        _ui.update { it.copy(permission = state) }
        if (state != PermissionState.Granted && _ui.value.isListening) {
            stopListening()
        }
    }

    fun toggleListening() {
        if (_ui.value.isSpeaking) {
            stopSpeakingInternal()
            return
        }
        if (_ui.value.isListening) stopListening() else startListening()
    }

    fun startListening() {
        val state = _ui.value
        if (state.permission != PermissionState.Granted || state.isListening) return
        if (!SpeechRecognizer.isRecognitionAvailable(getApplication())) {
            _ui.update { it.copy(recognitionAvailable = false) }
            return
        }
        if (!state.recognitionAvailable) {
            _ui.update { it.copy(recognitionAvailable = true) }
        }
        lastFinalSource = ""
        lastFinalAt = 0
        isPausedForSpeech = false
        resumeAfterSpeech = false
        _ui.update {
            it.copy(
                isListening = true,
                errorMessage = null,
                partialText = "",
                partialTranslation = "",
                isProcessingFinal = false
            )
        }
        startSession()
    }

    fun stopListening() {
        restartJob?.cancel()
        partialDebounceJob?.cancel()
        partialRequestId++
        isSessionActive = false
        isPausedForSpeech = false
        resumeAfterSpeech = false
        speechRecognizer?.cancel()
        _audioLevel.value = 0f
        _ui.update {
            it.copy(
                isListening = false,
                isProcessingFinal = false,
                isTranslating = false
            )
        }
        if (_ui.value.isSpeaking) stopSpeakingInternal()
    }

    private fun startSession() {
        if (!_ui.value.isListening || isPausedForSpeech) return
        val recognizer = ensureRecognizer() ?: return
        if (isSessionActive) {
            recognizer.cancel()
            isSessionActive = false
        }
        try {
            recognizer.startListening(buildRecognizerIntent())
            isSessionActive = true
        } catch (error: SecurityException) {
            Log.w(TAG, "Microphone permission revoked while starting", error)
            _ui.update { it.copy(isListening = false) }
            updatePermission(PermissionState.Denied)
        } catch (error: Exception) {
            Log.w(TAG, "Could not start speech recognition", error)
            recycleRecognizer()
            scheduleRestart(RESTART_AFTER_BUSY_MS)
        }
    }

    private fun buildRecognizerIntent() = android.content.Intent(
        RecognizerIntent.ACTION_RECOGNIZE_SPEECH
    ).apply {
        putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
        putExtra(RecognizerIntent.EXTRA_LANGUAGE, SOURCE_LANGUAGE_TAG)
        putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, SOURCE_LANGUAGE_TAG)
        putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
        putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
        putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, getApplication<Application>().packageName)
        putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, SILENCE_COMPLETE_MS.toInt())
        putExtra(
            RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS,
            SILENCE_POSSIBLY_COMPLETE_MS.toInt()
        )
        putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_MINIMUM_LENGTH_MILLIS, MINIMUM_SPEECH_MS.toInt())
    }

    private fun ensureRecognizer(): SpeechRecognizer? {
        speechRecognizer?.let { return it }
        if (!SpeechRecognizer.isRecognitionAvailable(getApplication())) {
            _ui.update { it.copy(recognitionAvailable = false) }
            return null
        }
        return SpeechRecognizer.createSpeechRecognizer(getApplication()).also {
            it.setRecognitionListener(recognitionListener)
            speechRecognizer = it
        }
    }

    private fun recycleRecognizer() {
        isSessionActive = false
        speechRecognizer?.destroy()
        speechRecognizer = null
    }

    private val recognitionListener = object : RecognitionListener {
        override fun onReadyForSpeech(params: Bundle?) {
            _ui.update { it.copy(isProcessingFinal = false) }
        }

        override fun onBeginningOfSpeech() = Unit

        override fun onRmsChanged(rmsdB: Float) {
            val now = SystemClock.elapsedRealtime()
            if (now - lastRmsAt < RMS_INTERVAL_MS) return
            lastRmsAt = now
            _audioLevel.value = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f)
        }

        override fun onBufferReceived(buffer: ByteArray?) = Unit

        override fun onEndOfSpeech() {
            _ui.update { it.copy(isProcessingFinal = true) }
            _audioLevel.value = 0f
        }

        override fun onError(error: Int) {
            isSessionActive = false
            _audioLevel.value = 0f
            handleRecognitionError(error)
        }

        override fun onResults(results: Bundle?) {
            isSessionActive = false
            _audioLevel.value = 0f
            val text = results
                ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                ?.firstOrNull()
                ?.trim()
                .orEmpty()
            _ui.update { it.copy(isProcessingFinal = false) }
            if (text.isBlank()) {
                scheduleRestart(RESTART_AFTER_SILENCE_MS)
            } else {
                finalReceivedAt = SystemClock.elapsedRealtime()
                onFinalText(text)
            }
        }

        override fun onPartialResults(partialResults: Bundle?) {
            val text = partialResults
                ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                ?.firstOrNull()
                ?.trim()
                .orEmpty()
            if (text.isNotBlank()) onPartialText(text)
        }

        override fun onEvent(eventType: Int, params: Bundle?) = Unit
    }

    private fun handleRecognitionError(error: Int) {
        if (!_ui.value.isListening || isPausedForSpeech) return
        when (error) {
            SpeechRecognizer.ERROR_NO_MATCH,
            SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> {
                _ui.update { it.copy(isProcessingFinal = false) }
                scheduleRestart(RESTART_AFTER_SILENCE_MS)
            }

            SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> {
                recycleRecognizer()
                scheduleRestart(RESTART_AFTER_BUSY_MS)
            }

            SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> {
                _ui.update { it.copy(isListening = false, isProcessingFinal = false) }
                updatePermission(PermissionState.Denied)
            }

            SpeechRecognizer.ERROR_NETWORK,
            SpeechRecognizer.ERROR_NETWORK_TIMEOUT,
            SpeechRecognizer.ERROR_SERVER -> {
                _ui.update {
                    it.copy(
                        isProcessingFinal = false,
                        errorMessage = getApplication<Application>()
                            .getString(R.string.error_network)
                    )
                }
                scheduleRestart(RESTART_AFTER_NETWORK_MS)
            }

            SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED -> {
                _ui.update {
                    it.copy(
                        isListening = false,
                        isProcessingFinal = false,
                        errorMessage = getApplication<Application>()
                            .getString(R.string.error_no_polish_voice)
                    )
                }
            }

            SpeechRecognizer.ERROR_AUDIO -> scheduleRestart(RESTART_AFTER_AUDIO_MS)
            SpeechRecognizer.ERROR_CLIENT -> scheduleRestart(RESTART_DELAY_MS)
            else -> {
                _ui.update { it.copy(isProcessingFinal = false) }
                scheduleRestart(RESTART_DELAY_MS)
            }
        }
    }

    private fun scheduleRestart(delayMs: Long = RESTART_DELAY_MS) {
        restartJob?.cancel()
        if (!_ui.value.isListening) return
        restartJob = viewModelScope.launch {
            delay(delayMs)
            if (_ui.value.isListening && !isPausedForSpeech) startSession()
        }
    }

    private fun onPartialText(text: String) {
        if (text == _ui.value.partialText) return
        _ui.update { it.copy(partialText = text) }
        val requestId = ++partialRequestId
        partialDebounceJob?.cancel()
        partialDebounceJob = viewModelScope.launch {
            delay(PARTIAL_DEBOUNCE_MS)
            if (requestId != partialRequestId) return@launch
            translationCache[text]?.let { cached ->
                if (requestId == partialRequestId) {
                    _ui.update { it.copy(partialTranslation = cached) }
                }
                return@launch
            }
            if (!modelReady) return@launch
            translateNow(
                text = text,
                onSuccess = { result ->
                    if (requestId == partialRequestId) {
                        _ui.update { it.copy(partialTranslation = result, isTranslating = false) }
                    }
                },
                onFailure = {
                    if (requestId == partialRequestId) {
                        _ui.update { it.copy(isTranslating = false) }
                    }
                }
            )
        }
    }

    private fun onFinalText(text: String) {
        val now = SystemClock.elapsedRealtime()
        if (text == lastFinalSource && now - lastFinalAt < DUPLICATE_WINDOW_MS) {
            scheduleRestart(RESTART_AFTER_SILENCE_MS)
            return
        }
        lastFinalSource = text
        lastFinalAt = now
        partialDebounceJob?.cancel()
        partialRequestId++

        _ui.update {
            it.copy(
                originalText = text,
                partialText = "",
                partialTranslation = "",
                translatedText = "",
                isProcessingFinal = true,
                isTranslating = true
            )
        }

        val requestId = ++finalRequestId
        val cached = translationCache[text]
        when {
            cached != null -> {
                _ui.update {
                    it.copy(translatedText = cached, isProcessingFinal = false, isTranslating = false)
                }
                onTranslationReady(text, cached)
            }

            !modelReady -> {
                _ui.update {
                    it.copy(
                        isProcessingFinal = false,
                        isTranslating = false,
                        errorMessage = getApplication<Application>()
                            .getString(R.string.model_failed_body)
                    )
                }
                downloadModel()
                scheduleRestart(RESTART_AFTER_ERROR_MS)
            }

            else -> translateNow(
                text = text,
                onSuccess = { result ->
                    if (requestId == finalRequestId) {
                        if (BuildConfig.DEBUG) {
                            Log.d(
                                TAG,
                                "Final to translation: ${SystemClock.elapsedRealtime() - finalReceivedAt} ms"
                            )
                        }
                        _ui.update {
                            it.copy(
                                translatedText = result,
                                isProcessingFinal = false,
                                isTranslating = false
                            )
                        }
                        onTranslationReady(text, result)
                    }
                },
                onFailure = { error ->
                    if (requestId == finalRequestId) {
                        Log.w(TAG, "Final translation failed", error)
                        _ui.update {
                            it.copy(
                                isProcessingFinal = false,
                                isTranslating = false,
                                errorMessage = getApplication<Application>()
                                    .getString(R.string.error_translation)
                            )
                        }
                        scheduleRestart(RESTART_AFTER_ERROR_MS)
                    }
                }
            )
        }
    }

    private fun onTranslationReady(source: String, translation: String) {
        val entry = TranslationEntry(
            id = ++historyId,
            source = source,
            translation = translation,
            timestamp = System.currentTimeMillis()
        )
        _ui.update { it.copy(history = (listOf(entry) + it.history).take(MAX_HISTORY_ITEMS)) }
        if (_ui.value.autoSpeak) {
            speak(translation)
        } else {
            scheduleRestart(RESTART_DELAY_MS)
        }
    }

    private fun translateNow(
        text: String,
        onSuccess: (String) -> Unit,
        onFailure: (Exception) -> Unit
    ) {
        val engine = translator
        if (engine == null) {
            onFailure(IllegalStateException("Translator not initialized"))
            return
        }
        engine.translate(text)
            .addOnSuccessListener { result ->
                synchronized(translationCache) { translationCache[text] = result }
                onSuccess(result)
            }
            .addOnFailureListener { error -> onFailure(error) }
    }

    private fun downloadModel() {
        if (modelRequestRunning) return
        modelRequestRunning = true
        if (translator == null) {
            val options = TranslatorOptions.Builder()
                .setSourceLanguage(TranslateLanguage.POLISH)
                .setTargetLanguage(TranslateLanguage.SPANISH)
                .build()
            translator = Translation.getClient(options)
        }
        _ui.update { it.copy(modelState = ModelState.Preparing) }
        translator?.downloadModelIfNeeded(DownloadConditions.Builder().build())
            ?.addOnSuccessListener {
                modelRequestRunning = false
                modelReady = true
                _ui.update { it.copy(modelState = ModelState.Ready) }
                if (demoPending) {
                    demoPending = false
                    loadDemoTranslation()
                }
            }
            ?.addOnFailureListener { error ->
                modelRequestRunning = false
                modelReady = false
                Log.w(TAG, "Translation model download failed", error)
                _ui.update { it.copy(modelState = ModelState.Failed) }
            }
    }

    fun retryModelDownload() {
        downloadModel()
    }

    private fun initializeTts() {
        if (tts != null) return
        val engine = TextToSpeech(getApplication()) { status ->
            mainHandler.post {
                if (status != TextToSpeech.SUCCESS) {
                    ttsReady = false
                    _ui.update { it.copy(ttsAvailable = false) }
                    return@post
                }
                val result = tts?.setLanguage(Locale.forLanguageTag(TTS_LANGUAGE_TAG))
                if (result == TextToSpeech.LANG_MISSING_DATA ||
                    result == TextToSpeech.LANG_NOT_SUPPORTED ||
                    result == null
                ) {
                    ttsReady = false
                    _ui.update { it.copy(ttsAvailable = false) }
                    showTtsErrorOnce()
                } else {
                    ttsReady = true
                    _ui.update { it.copy(ttsAvailable = true) }
                    tts?.setSpeechRate(_ui.value.speechRate)
                    tts?.setPitch(1.0f)
                    pendingSpeech?.let { pending ->
                        pendingSpeech = null
                        if (_ui.value.autoSpeak) speak(pending)
                    }
                }
            }
        }
        engine.setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ASSISTANCE_ACCESSIBILITY)
                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                .build()
        )
        engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) {
                mainHandler.post { _ui.update { it.copy(isSpeaking = true) } }
            }

            override fun onDone(utteranceId: String?) {
                mainHandler.post { onSpeechEnded() }
            }

            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) {
                mainHandler.post { onSpeechEnded() }
            }

            override fun onError(utteranceId: String?, errorCode: Int) {
                mainHandler.post { onSpeechEnded() }
            }

            override fun onStop(utteranceId: String?, interrupted: Boolean) {
                mainHandler.post { onSpeechEnded() }
            }
        })
        tts = engine
    }

    private fun showTtsErrorOnce() {
        if (ttsErrorShown) return
        ttsErrorShown = true
        _ui.update {
            it.copy(
                errorMessage = getApplication<Application>()
                    .getString(R.string.error_tts_unavailable)
            )
        }
    }

    fun repeatLastTranslation() {
        val text = _ui.value.translatedText.ifBlank {
            _ui.value.history.firstOrNull()?.translation.orEmpty()
        }
        if (text.isBlank()) {
            _ui.update {
                it.copy(
                    errorMessage = getApplication<Application>()
                        .getString(R.string.nothing_to_repeat)
                )
            }
            return
        }
        replay(text)
    }

    fun replay(text: String) {
        if (text.isBlank()) return
        if (!ttsReady) {
            pendingSpeech = text
            initializeTts()
            scheduleRestart(RESTART_DELAY_MS)
            return
        }
        speak(text)
    }

    private fun speak(text: String) {
        val engine = tts
        if (!ttsReady || engine == null) {
            pendingSpeech = text
            initializeTts()
            scheduleRestart(RESTART_DELAY_MS)
            return
        }
        if (_ui.value.isListening) {
            resumeAfterSpeech = true
            isPausedForSpeech = true
            restartJob?.cancel()
            isSessionActive = false
            speechRecognizer?.cancel()
        }
        requestAudioFocus()
        val result = engine.speak(text, TextToSpeech.QUEUE_FLUSH, null, UTTERANCE_ID)
        if (result != TextToSpeech.SUCCESS) {
            abandonAudioFocus()
            _ui.update { it.copy(isSpeaking = false) }
            showTtsErrorOnce()
            scheduleRestart(RESTART_AFTER_ERROR_MS)
            return
        }
        _ui.update { it.copy(isSpeaking = true) }
    }

    private fun onSpeechEnded() {
        abandonAudioFocus()
        _ui.update { it.copy(isSpeaking = false) }
        isPausedForSpeech = false
        if (resumeAfterSpeech && _ui.value.isListening) {
            resumeAfterSpeech = false
            scheduleRestart(RESUME_AFTER_SPEECH_MS)
        }
    }

    fun stopSpeaking() {
        stopSpeakingInternal()
    }

    private fun stopSpeakingInternal() {
        tts?.stop()
        abandonAudioFocus()
        _ui.update { it.copy(isSpeaking = false) }
        if (resumeAfterSpeech && _ui.value.isListening) {
            resumeAfterSpeech = false
            isPausedForSpeech = false
            scheduleRestart(RESUME_AFTER_SPEECH_MS)
        }
    }

    private fun requestAudioFocus() {
        if (focusRequest != null) return
        val request = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ASSISTANCE_ACCESSIBILITY)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build()
            )
            .setOnAudioFocusChangeListener { }
            .build()
        focusRequest = request
        audioManager.requestAudioFocus(request)
    }

    private fun abandonAudioFocus() {
        focusRequest?.let { audioManager.abandonAudioFocusRequest(it) }
        focusRequest = null
    }

    fun setAutoSpeakEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_AUTO_SPEAK, enabled).apply()
        _ui.update { it.copy(autoSpeak = enabled) }
    }

    fun setSpeechRate(rate: Float) {
        val clamped = rate.coerceIn(MIN_SPEECH_RATE, MAX_SPEECH_RATE)
        prefs.edit().putFloat(KEY_SPEECH_RATE, clamped).apply()
        tts?.setSpeechRate(clamped)
        _ui.update { it.copy(speechRate = clamped) }
    }

    fun clearHistory() {
        _ui.update { it.copy(history = emptyList()) }
    }

    fun dismissError() {
        _ui.update { it.copy(errorMessage = null) }
    }

    fun onForeground() {
        val available = SpeechRecognizer.isRecognitionAvailable(getApplication())
        if (available != _ui.value.recognitionAvailable) {
            _ui.update { it.copy(recognitionAvailable = available) }
        }
    }

    fun onBackgrounded() {
        if (_ui.value.isListening) stopListening()
        if (_ui.value.isSpeaking) stopSpeakingInternal()
    }

    fun loadDemoTranslation() {
        if (!BuildConfig.DEBUG) return
        if (!modelReady) {
            demoPending = true
            downloadModel()
            return
        }
        val sources = DEMO_SOURCES
        val results = LinkedHashMap<String, String>()
        var completed = 0
        sources.forEach { source ->
            translator?.translate(source)
                ?.addOnSuccessListener { result ->
                    results[source] = result
                    completed++
                    if (completed == sources.size) {
                        mainHandler.post { applyDemo(sources, results) }
                    }
                }
                ?.addOnFailureListener { error ->
                    Log.w(TAG, "Demo translation failed", error)
                }
        }
    }

    private fun applyDemo(sources: List<String>, results: Map<String, String>) {
        val base = System.currentTimeMillis()
        val entries = sources.mapIndexedNotNull { index, source ->
            val translation = results[source] ?: return@mapIndexedNotNull null
            TranslationEntry(
                id = ++historyId,
                source = source,
                translation = translation,
                timestamp = base - (sources.lastIndex - index) * DEMO_MINUTE_MS
            )
        }
        val current = entries.lastOrNull() ?: return
        _ui.update {
            it.copy(
                originalText = current.source,
                translatedText = current.translation,
                partialText = "",
                partialTranslation = "",
                history = (entries.reversed() + it.history).take(MAX_HISTORY_ITEMS)
            )
        }
    }

    override fun onCleared() {
        super.onCleared()
        restartJob?.cancel()
        partialDebounceJob?.cancel()
        abandonAudioFocus()
        tts?.stop()
        tts?.shutdown()
        speechRecognizer?.destroy()
        translator?.close()
    }

    private companion object {
        const val TAG = "RealtimeTranslate"
        const val PREFS_NAME = "settings"
        const val KEY_AUTO_SPEAK = "auto_speak"
        const val KEY_SPEECH_RATE = "speech_rate"

        const val SOURCE_LANGUAGE_TAG = "pl-PL"
        const val TTS_LANGUAGE_TAG = "es-ES"

        const val DEFAULT_SPEECH_RATE = 0.95f
        const val MIN_SPEECH_RATE = 0.7f
        const val MAX_SPEECH_RATE = 1.3f

        const val PARTIAL_DEBOUNCE_MS = 180L
        const val RESTART_DELAY_MS = 180L
        const val RESTART_AFTER_SILENCE_MS = 120L
        const val RESTART_AFTER_BUSY_MS = 450L
        const val RESTART_AFTER_NETWORK_MS = 1_800L
        const val RESTART_AFTER_AUDIO_MS = 700L
        const val RESTART_AFTER_ERROR_MS = 500L
        const val RESUME_AFTER_SPEECH_MS = 120L

        const val SILENCE_COMPLETE_MS = 700L
        const val SILENCE_POSSIBLY_COMPLETE_MS = 500L
        const val MINIMUM_SPEECH_MS = 800L

        const val RMS_INTERVAL_MS = 60L
        const val DUPLICATE_WINDOW_MS = 1_500L
        const val MAX_HISTORY_ITEMS = 40
        const val MAX_CACHE_ENTRIES = 16
        const val UTTERANCE_ID = "translation"
        const val DEMO_MINUTE_MS = 60_000L

        val DEMO_SOURCES = listOf(
            "Dzień dobry, czy mogę prosić rachunek?",
            "Gdzie jest najbliższa apteka?",
            "Dziękuję bardzo, do widzenia."
        )
    }
}
