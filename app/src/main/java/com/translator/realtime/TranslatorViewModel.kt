package com.translator.realtime

import android.Manifest
import android.app.Application
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.google.mlkit.common.model.DownloadConditions
import com.google.mlkit.nl.translate.TranslateLanguage
import com.google.mlkit.nl.translate.Translation
import com.google.mlkit.nl.translate.TranslatorOptions
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.Locale

private const val POLISH_LANGUAGE_TAG = "pl-PL"
private const val PARTIAL_DEBOUNCE_MS = 650L
private const val RESTART_DELAY_MS = 700L
private const val MAX_HISTORY_ITEMS = 24

data class TranslatorUiState(
    val isListening: Boolean = false,
    val isModelReady: Boolean = false,
    val isDownloadingModel: Boolean = false,
    val hasMicrophonePermission: Boolean = false,
    val isTranslating: Boolean = false,
    val isSpeaking: Boolean = false,
    val isAutoSpeakEnabled: Boolean = true,
    val speechRate: Float = 0.92f,
    val originalText: String = "",
    val translatedText: String = "",
    val partialText: String = "",
    val partialTranslation: String = "",
    val statusMessage: String = "Preparando traductor...",
    val history: List<Pair<String, String>> = emptyList()
)

class TranslatorViewModel(application: Application) : AndroidViewModel(application) {

    private val _uiState = MutableStateFlow(
        TranslatorUiState(hasMicrophonePermission = hasMicrophonePermission())
    )
    val uiState: StateFlow<TranslatorUiState> = _uiState.asStateFlow()

    private var speechRecognizer: SpeechRecognizer? = null
    private var tts: TextToSpeech? = null
    private var isTtsReady = false
    private var partialTranslationJob: Job? = null
    private var recognitionRestartJob: Job? = null
    private var lastPartialRequest = ""
    private var lastFinalSource = ""
    private var lastSpokenTranslation = ""

    private val translatorOptions = TranslatorOptions.Builder()
        .setSourceLanguage(TranslateLanguage.POLISH)
        .setTargetLanguage(TranslateLanguage.SPANISH)
        .build()
    private val translator = Translation.getClient(translatorOptions)

    init {
        initializeTranslator()
        initializeTts()
    }

    private fun initializeTranslator() {
        _uiState.update {
            it.copy(
                isDownloadingModel = true,
                statusMessage = "Descargando modelo IA polaco → español..."
            )
        }

        val conditions = DownloadConditions.Builder().build()
        translator.downloadModelIfNeeded(conditions)
            .addOnSuccessListener {
                _uiState.update {
                    it.copy(
                        isModelReady = true,
                        isDownloadingModel = false,
                        statusMessage = if (it.hasMicrophonePermission) {
                            "Modelo listo. Pulsa escuchar."
                        } else {
                            "Modelo listo. Concede permiso de micrófono para empezar."
                        }
                    )
                }
            }
            .addOnFailureListener { error ->
                _uiState.update {
                    it.copy(
                        isDownloadingModel = false,
                        statusMessage = "No se pudo descargar el modelo: ${error.localizedMessage ?: "revisa internet"}"
                    )
                }
            }
    }

    private fun initializeTts() {
        tts = TextToSpeech(getApplication<Application>()) { status ->
            if (status == TextToSpeech.SUCCESS) {
                configureSpanishTts()
            } else {
                _uiState.update { it.copy(statusMessage = "TextToSpeech no está disponible en este dispositivo") }
            }
        }
    }

    private fun configureSpanishTts() {
        val engine = tts ?: return
        val preferred = Locale("es", "ES")
        val preferredResult = engine.setLanguage(preferred)
        isTtsReady = preferredResult != TextToSpeech.LANG_MISSING_DATA &&
            preferredResult != TextToSpeech.LANG_NOT_SUPPORTED

        if (!isTtsReady) {
            val fallbackResult = engine.setLanguage(Locale("es"))
            isTtsReady = fallbackResult != TextToSpeech.LANG_MISSING_DATA &&
                fallbackResult != TextToSpeech.LANG_NOT_SUPPORTED
        }

        engine.setSpeechRate(_uiState.value.speechRate)
        engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) {
                _uiState.update { it.copy(isSpeaking = true, statusMessage = "Reproduciendo traducción...") }
            }

            override fun onDone(utteranceId: String?) {
                _uiState.update { state ->
                    state.copy(
                        isSpeaking = false,
                        statusMessage = if (state.isListening) "Escuchando polaco..." else "Listo."
                    )
                }
            }

            @Deprecated("Deprecated in Android SDK")
            override fun onError(utteranceId: String?) {
                _uiState.update { it.copy(isSpeaking = false, statusMessage = "No se pudo reproducir la voz") }
            }
        })
    }

    fun onMicrophonePermissionChanged(isGranted: Boolean) {
        _uiState.update {
            it.copy(
                hasMicrophonePermission = isGranted,
                statusMessage = when {
                    !isGranted -> "Permiso de micrófono denegado. Actívalo para escuchar."
                    it.isModelReady -> "Modelo listo. Pulsa escuchar."
                    it.isDownloadingModel -> it.statusMessage
                    else -> "Preparando traductor..."
                }
            )
        }
    }

    fun toggleListening() {
        if (_uiState.value.isListening) stopListening() else startListening()
    }

    fun setAutoSpeakEnabled(enabled: Boolean) {
        _uiState.update { it.copy(isAutoSpeakEnabled = enabled) }
        if (!enabled) stopSpeaking()
    }

    fun setSpeechRate(rate: Float) {
        val safeRate = rate.coerceIn(0.65f, 1.25f)
        _uiState.update { it.copy(speechRate = safeRate) }
        tts?.setSpeechRate(safeRate)
    }

    fun repeatLastTranslation() {
        speak(_uiState.value.translatedText, force = true)
    }

    fun stopSpeaking() {
        tts?.stop()
        _uiState.update { state ->
            state.copy(
                isSpeaking = false,
                statusMessage = if (state.isListening) "Escuchando polaco..." else "Lectura detenida."
            )
        }
    }

    private fun startListening() {
        if (!_uiState.value.isModelReady) {
            _uiState.update { it.copy(statusMessage = "Espera a que termine la descarga del modelo") }
            return
        }

        if (!hasMicrophonePermission()) {
            onMicrophonePermissionChanged(false)
            return
        }

        val context = getApplication<Application>()
        if (!SpeechRecognizer.isRecognitionAvailable(context)) {
            _uiState.update { it.copy(statusMessage = "Reconocimiento de voz no disponible en este dispositivo") }
            return
        }

        destroyRecognizer()
        speechRecognizer = SpeechRecognizer.createSpeechRecognizer(context).apply {
            setRecognitionListener(createRecognitionListener())
        }

        _uiState.update {
            it.copy(
                isListening = true,
                hasMicrophonePermission = true,
                statusMessage = "Escuchando polaco...",
                partialText = "",
                partialTranslation = ""
            )
        }
        startRecognitionSafely()
    }

    private fun startRecognitionSafely() {
        if (!_uiState.value.isListening || speechRecognizer == null) return
        runCatching {
            speechRecognizer?.startListening(recognizerIntent())
        }.onFailure {
            _uiState.update { state -> state.copy(statusMessage = "Reiniciando micrófono...") }
            scheduleRecognitionRestart()
        }
    }

    private fun recognizerIntent() = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
        putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
        putExtra(RecognizerIntent.EXTRA_LANGUAGE, POLISH_LANGUAGE_TAG)
        putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, POLISH_LANGUAGE_TAG)
        putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
        putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
        putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 1_200L)
        putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 900L)
    }

    private fun stopListening() {
        recognitionRestartJob?.cancel()
        partialTranslationJob?.cancel()
        speechRecognizer?.stopListening()
        destroyRecognizer()
        _uiState.update {
            it.copy(
                isListening = false,
                isTranslating = false,
                statusMessage = "Detenido. Pulsa para escuchar.",
                partialText = "",
                partialTranslation = ""
            )
        }
    }

    private fun createRecognitionListener(): RecognitionListener {
        return object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
                _uiState.update { it.copy(statusMessage = "Escuchando polaco...") }
            }

            override fun onBeginningOfSpeech() {
                _uiState.update { it.copy(statusMessage = "Detectando voz polaca...") }
            }

            override fun onRmsChanged(rmsdB: Float) = Unit
            override fun onBufferReceived(buffer: ByteArray?) = Unit

            override fun onEndOfSpeech() {
                _uiState.update { it.copy(statusMessage = "Traduciendo...") }
            }

            override fun onError(error: Int) {
                val message = recognitionErrorMessage(error)
                if (_uiState.value.isListening && error.isRecoverableRecognitionError()) {
                    _uiState.update {
                        it.copy(
                            statusMessage = "$message Reintentando...",
                            partialText = "",
                            partialTranslation = ""
                        )
                    }
                    scheduleRecognitionRestart()
                } else {
                    _uiState.update { it.copy(isListening = false, statusMessage = message) }
                }
            }

            override fun onResults(results: Bundle?) {
                val text = results.bestRecognitionText()
                partialTranslationJob?.cancel()
                _uiState.update { it.copy(partialText = "", partialTranslation = "") }

                if (text.isNotBlank()) translateFinal(text)
                if (_uiState.value.isListening) scheduleRecognitionRestart()
            }

            override fun onPartialResults(partialResults: Bundle?) {
                val text = partialResults.bestRecognitionText()
                if (text.isNotBlank()) {
                    _uiState.update { it.copy(partialText = text) }
                    translatePartialDebounced(text)
                }
            }

            override fun onEvent(eventType: Int, params: Bundle?) = Unit
        }
    }

    private fun translatePartialDebounced(text: String) {
        val normalized = text.normalizedForComparison()
        if (normalized.length < 4 || normalized == lastPartialRequest) return
        lastPartialRequest = normalized
        partialTranslationJob?.cancel()
        partialTranslationJob = viewModelScope.launch {
            delay(PARTIAL_DEBOUNCE_MS)
            if (!_uiState.value.isListening) return@launch
            _uiState.update { it.copy(isTranslating = true, statusMessage = "Traduciendo parcial...") }
            translator.translate(text)
                .addOnSuccessListener { translated ->
                    _uiState.update {
                        it.copy(
                            partialTranslation = translated,
                            isTranslating = false,
                            statusMessage = "Escuchando polaco..."
                        )
                    }
                }
                .addOnFailureListener {
                    _uiState.update { it.copy(isTranslating = false, statusMessage = "No se pudo traducir el parcial") }
                }
        }
    }

    private fun translateFinal(text: String) {
        val normalizedSource = text.normalizedForComparison()
        if (normalizedSource.isBlank() || normalizedSource == lastFinalSource) return
        lastFinalSource = normalizedSource

        _uiState.update { it.copy(isTranslating = true, statusMessage = "Traduciendo frase...") }
        translator.translate(text)
            .addOnSuccessListener { translated ->
                val cleanTranslation = translated.trim()
                _uiState.update { state ->
                    state.copy(
                        originalText = text,
                        translatedText = cleanTranslation,
                        isTranslating = false,
                        statusMessage = if (state.isAutoSpeakEnabled) "Traducción lista. Reproduciendo..." else "Traducción lista.",
                        history = (listOf(text to cleanTranslation) + state.history)
                            .distinctBy { it.first.normalizedForComparison() }
                            .take(MAX_HISTORY_ITEMS)
                    )
                }
                if (_uiState.value.isAutoSpeakEnabled) speak(cleanTranslation)
            }
            .addOnFailureListener { error ->
                _uiState.update {
                    it.copy(
                        isTranslating = false,
                        statusMessage = "Error al traducir: ${error.localizedMessage ?: "inténtalo de nuevo"}"
                    )
                }
            }
    }

    private fun speak(text: String, force: Boolean = false) {
        val normalized = text.normalizedForComparison()
        if (!isTtsReady || normalized.isBlank()) return
        if (!force && normalized == lastSpokenTranslation) return
        lastSpokenTranslation = normalized
        tts?.setSpeechRate(_uiState.value.speechRate)
        tts?.speak(text.trim(), TextToSpeech.QUEUE_FLUSH, null, "translation-${System.nanoTime()}")
    }

    private fun scheduleRecognitionRestart() {
        recognitionRestartJob?.cancel()
        recognitionRestartJob = viewModelScope.launch {
            delay(RESTART_DELAY_MS)
            if (_uiState.value.isListening) startRecognitionSafely()
        }
    }

    private fun recognitionErrorMessage(error: Int): String = when (error) {
        SpeechRecognizer.ERROR_AUDIO -> "Error de audio del micrófono."
        SpeechRecognizer.ERROR_CLIENT -> "El reconocedor se reinició."
        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Permiso de micrófono insuficiente."
        SpeechRecognizer.ERROR_NETWORK -> "Error de red durante el reconocimiento."
        SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "Tiempo de red agotado."
        SpeechRecognizer.ERROR_NO_MATCH -> "No se entendió la frase."
        SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "El reconocedor está ocupado."
        SpeechRecognizer.ERROR_SERVER -> "Error del servicio de reconocimiento."
        SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "No se detectó voz."
        else -> "Error de reconocimiento ($error)."
    }

    private fun Int.isRecoverableRecognitionError(): Boolean = this in setOf(
        SpeechRecognizer.ERROR_AUDIO,
        SpeechRecognizer.ERROR_CLIENT,
        SpeechRecognizer.ERROR_NETWORK,
        SpeechRecognizer.ERROR_NETWORK_TIMEOUT,
        SpeechRecognizer.ERROR_NO_MATCH,
        SpeechRecognizer.ERROR_RECOGNIZER_BUSY,
        SpeechRecognizer.ERROR_SERVER,
        SpeechRecognizer.ERROR_SPEECH_TIMEOUT
    )

    private fun Bundle?.bestRecognitionText(): String = this
        ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
        ?.firstOrNull()
        ?.trim()
        .orEmpty()

    private fun String.normalizedForComparison(): String = trim().lowercase(Locale.ROOT)
        .replace(Regex("\\s+"), " ")

    private fun hasMicrophonePermission(): Boolean = ContextCompat.checkSelfPermission(
        getApplication<Application>(),
        Manifest.permission.RECORD_AUDIO
    ) == PackageManager.PERMISSION_GRANTED

    private fun destroyRecognizer() {
        speechRecognizer?.destroy()
        speechRecognizer = null
    }

    override fun onCleared() {
        recognitionRestartJob?.cancel()
        partialTranslationJob?.cancel()
        destroyRecognizer()
        tts?.stop()
        tts?.shutdown()
        translator.close()
        super.onCleared()
    }
}
