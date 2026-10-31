package com.translator.realtime

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.core.content.ContextCompat
import com.translator.realtime.ui.TranslatorScreen
import com.translator.realtime.ui.theme.RealtimeTranslateTheme

class MainActivity : ComponentActivity() {

    private val viewModel: TranslatorViewModel by viewModels()
    private var startAfterPermission = false

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            viewModel.updatePermission(PermissionState.Granted)
            if (startAfterPermission) {
                startAfterPermission = false
                viewModel.startListening()
            }
        } else {
            startAfterPermission = false
            val blocked = !shouldShowRequestPermissionRationale(Manifest.permission.RECORD_AUDIO)
            viewModel.updatePermission(
                if (blocked) PermissionState.Blocked else PermissionState.Denied
            )
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        viewModel.updatePermission(readPermissionState())
        if (BuildConfig.DEBUG && intent.getBooleanExtra(EXTRA_DEMO, false)) {
            viewModel.loadDemoTranslation()
        }

        setContent {
            RealtimeTranslateTheme {
                TranslatorScreen(
                    viewModel = viewModel,
                    onMicrophoneClick = ::onMicrophoneClick,
                    onRequestPermission = ::requestMicrophonePermission,
                    onOpenAppSettings = ::openAppSettings,
                    onOpenVoiceSettings = ::openVoiceSettings,
                    onOpenPrivacy = ::openPrivacy,
                    onOpenGitHub = ::openGitHub
                )
            }
        }
    }

    override fun onStart() {
        super.onStart()
        viewModel.onForeground()
        val state = readPermissionState()
        viewModel.updatePermission(state)
        if (state == PermissionState.Granted && startAfterPermission) {
            startAfterPermission = false
            viewModel.startListening()
        }
    }

    override fun onStop() {
        viewModel.onBackgrounded()
        super.onStop()
    }

    private fun onMicrophoneClick() {
        when (readPermissionState()) {
            PermissionState.Granted -> viewModel.toggleListening()
            PermissionState.Blocked -> {
                startAfterPermission = true
                openAppSettings()
            }

            else -> {
                startAfterPermission = true
                requestMicrophonePermission()
            }
        }
    }

    private fun requestMicrophonePermission() {
        val granted = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            viewModel.updatePermission(PermissionState.Granted)
            if (startAfterPermission) {
                startAfterPermission = false
                viewModel.startListening()
            }
            return
        }
        val state = readPermissionState()
        if (state == PermissionState.Blocked) {
            startAfterPermission = true
            openAppSettings()
            return
        }
        prefs().edit().putBoolean(KEY_ASKED_MICROPHONE, true).apply()
        permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
    }

    private fun readPermissionState(): PermissionState {
        val granted = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) return PermissionState.Granted
        val asked = prefs().getBoolean(KEY_ASKED_MICROPHONE, false)
        if (!asked) return PermissionState.Unknown
        return if (shouldShowRequestPermissionRationale(Manifest.permission.RECORD_AUDIO)) {
            PermissionState.Denied
        } else {
            PermissionState.Blocked
        }
    }

    private fun prefs() = getSharedPreferences("settings", MODE_PRIVATE)

    private fun openAppSettings() {
        val intent = Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.fromParts("package", packageName, null)
        )
        startActivity(intent)
    }

    private fun openVoiceSettings() {
        val intents = listOf(
            Intent(Settings.ACTION_VOICE_INPUT_SETTINGS),
            Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS),
            Intent(Settings.ACTION_SETTINGS)
        )
        for (intent in intents) {
            try {
                startActivity(intent)
                return
            } catch (_: ActivityNotFoundException) {
                // Try the next settings screen.
            }
        }
    }

    private fun openPrivacy() {
        startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(PRIVACY_URL)))
    }

    private fun openGitHub() {
        startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(GITHUB_URL)))
    }

    private companion object {
        const val EXTRA_DEMO = "com.translator.realtime.DEMO"
        const val KEY_ASKED_MICROPHONE = "asked_microphone"
        const val PRIVACY_URL = "https://pausiar.github.io/realtime-translate/privacidad.html"
        const val GITHUB_URL = "https://github.com/Pausiar/realtime-translate"
    }
}
