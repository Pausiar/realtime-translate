package com.translator.realtime

import android.app.Application
import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import androidx.lifecycle.AndroidViewModel
import com.google.mlkit.common.model.DownloadConditions
import com.google.mlkit.nl.translate.TranslateLanguage
import com.google.mlkit.nl.translate.Translation
import com.google.mlkit.nl.translate.TranslatorOptions
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.Locale

data class TranslatorUiState(
    val isListening: Boolean = false,
    val isModelReady: Boolean = false,
    val isDownloadingModel: Boolean = false,
    val originalText: String = "",
    val translatedText: String = "",
    val partialText: String = "",
    val partialTranslation: String = "",
    val statusMessage: String = "Preparando traductor...",
    val history: List<Pair<String, String>> = emptyList()
)

class TranslatorViewModel(application: Application) : AndroidViewModel(application) {

    private val _uiState = MutableStateFlow(TranslatorUiState())
    val uiState: StateFlow<TranslatorUiState> = _uiState.asStateFlow()

    private var speechRecognizer: SpeechRecognizer? = null
    private var tts: TextToSpeech? = null
    private var isTtsReady = false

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
        _uiState.update { it.copy(isDownloadingModel = true, statusMessage = "Descargando modelo de traducción...") }

        val conditions = DownloadConditions.Builder().build()

        translator.downloadModelIfNeeded(conditions)
            .addOnSuccessListener {
                _uiState.update {
                    it.copy(
                        isModelReady = true,
                        isDownloadingModel = false,
                        statusMessage = "Listo. Pulsa el botón para empezar."
                    )
                }
            }
            .addOnFailureListener { e ->
                _uiState.update {
                    it.copy(
                        isDownloadingModel = false,
                        statusMessage = "Error descargando modelo: ${e.localizedMessage}"
                    )
                }
            }
    }

    private fun initializeTts() {
        tts = TextToSpeech(getApplication()) { status ->
            if (status == TextToSpeech.SUCCESS) {
                val result = tts?.setLanguage(Locale("es", "ES"))
                isTtsReady = result != TextToSpeech.LANG_MISSING_DATA
                        && result != TextToSpeech.LANG_NOT_SUPPORTED
            }
        }
    }

    fun toggleListening() {
        if (_uiState.value.isListening) {
            stopListening()
        } else {
            startListening()
        }
    }

    private fun startListening() {
        if (!_uiState.value.isModelReady) return

        val context = getApplication<Application>()
        if (!SpeechRecognizer.isRecognitionAvailable(context)) {
            _uiState.update { it.copy(statusMessage = "Reconocimiento de voz no disponible") }
            return
        }

        speechRecognizer = SpeechRecognizer.createSpeechRecognizer(context)
        speechRecognizer?.setRecognitionListener(createRecognitionListener())

        _uiState.update {
            it.copy(
                isListening = true,
                statusMessage = "Escuchando polaco...",
                partialText = "",
                partialTranslation = ""
            )
        }

        startRecognition()
    }

    private fun startRecognition() {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "pl-PL")
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
        }
        speechRecognizer?.startListening(intent)
    }

    private fun stopListening() {
        speechRecognizer?.stopListening()
        speechRecognizer?.destroy()
        speechRecognizer = null
        _uiState.update {
            it.copy(
                isListening = false,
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

            override fun onBeginningOfSpeech() {}

            override fun onRmsChanged(rmsdB: Float) {}

            override fun onBufferReceived(buffer: ByteArray?) {}

            override fun onEndOfSpeech() {
                _uiState.update { it.copy(statusMessage = "Procesando...") }
            }

            override fun onError(error: Int) {
                if (_uiState.value.isListening) {
                    // Auto-restart on common errors (timeout, no match)
                    when (error) {
                        SpeechRecognizer.ERROR_NO_MATCH,
                        SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> {
                            _uiState.update {
                                it.copy(
                                    statusMessage = "Escuchando polaco...",
                                    partialText = "",
                                    partialTranslation = ""
                                )
                            }
                            startRecognition()
                        }
                        else -> {
                            _uiState.update {
                                it.copy(statusMessage = "Error de reconocimiento ($error). Reintentando...")
                            }
                            startRecognition()
                        }
                    }
                }
            }

            override fun onResults(results: Bundle?) {
                val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                val text = matches?.firstOrNull() ?: ""

                if (text.isNotBlank()) {
                    translateAndSpeak(text)
                }

                _uiState.update { it.copy(partialText = "", partialTranslation = "") }

                // Restart listening for continuous mode
                if (_uiState.value.isListening) {
                    startRecognition()
                }
            }

            override fun onPartialResults(partialResults: Bundle?) {
                val matches = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                val text = matches?.firstOrNull() ?: ""

                if (text.isNotBlank()) {
                    _uiState.update { it.copy(partialText = text) }
                    translatePartial(text)
                }
            }

            override fun onEvent(eventType: Int, params: Bundle?) {}
        }
    }

    private fun translatePartial(text: String) {
        translator.translate(text)
            .addOnSuccessListener { translated ->
                _uiState.update { it.copy(partialTranslation = translated) }
            }
    }

    private fun translateAndSpeak(text: String) {
        translator.translate(text)
            .addOnSuccessListener { translated ->
                _uiState.update { state ->
                    state.copy(
                        originalText = text,
                        translatedText = translated,
                        statusMessage = "Escuchando polaco...",
                        history = state.history + (text to translated)
                    )
                }

                // Speak the translation
                if (isTtsReady) {
                    tts?.speak(translated, TextToSpeech.QUEUE_ADD, null, text.hashCode().toString())
                }
            }
            .addOnFailureListener {
                _uiState.update { it.copy(statusMessage = "Error al traducir") }
            }
    }

    override fun onCleared() {
        super.onCleared()
        speechRecognizer?.destroy()
        tts?.stop()
        tts?.shutdown()
        translator.close()
    }
}
