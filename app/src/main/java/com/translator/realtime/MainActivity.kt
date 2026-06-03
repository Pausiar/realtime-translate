package com.translator.realtime

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.core.content.ContextCompat
import com.translator.realtime.ui.TranslatorScreen
import com.translator.realtime.ui.theme.RealtimeTranslateTheme

class MainActivity : ComponentActivity() {

    private val viewModel: TranslatorViewModel by viewModels()

    private val requestPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        viewModel.onMicrophonePermissionChanged(isGranted)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        requestMicrophonePermission()

        setContent {
            RealtimeTranslateTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    val uiState by viewModel.uiState.collectAsState()

                    TranslatorScreen(
                        uiState = uiState,
                        onToggleListening = { viewModel.toggleListening() },
                        onAutoSpeakChanged = { viewModel.setAutoSpeakEnabled(it) },
                        onSpeechRateChanged = { viewModel.setSpeechRate(it) },
                        onRepeatLastTranslation = { viewModel.repeatLastTranslation() },
                        onStopSpeaking = { viewModel.stopSpeaking() }
                    )
                }
            }
        }
    }

    private fun requestMicrophonePermission() {
        val isGranted = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED

        if (isGranted) {
            viewModel.onMicrophonePermissionChanged(true)
        } else {
            requestPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }
}
