package com.translator.realtime.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.translator.realtime.TranslatorUiState

@Composable
fun TranslatorScreen(
    uiState: TranslatorUiState,
    onToggleListening: () -> Unit,
    onAutoSpeakChanged: (Boolean) -> Unit,
    onSpeechRateChanged: (Float) -> Unit,
    onRepeatLastTranslation: () -> Unit,
    onStopSpeaking: () -> Unit,
    modifier: Modifier = Modifier
) {
    Scaffold(
        modifier = modifier.fillMaxSize(),
        floatingActionButton = {
            ListenButton(
                isListening = uiState.isListening,
                isEnabled = uiState.isModelReady && uiState.hasMicrophonePermission && !uiState.isDownloadingModel,
                onClick = onToggleListening
            )
        }
    ) { innerPadding ->
        val listState = rememberLazyListState()
        LaunchedEffect(uiState.history.size) {
            if (uiState.history.isNotEmpty()) listState.animateScrollToItem(0)
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "Realtime Translate",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "🇵🇱 Polaco → Español 🇪🇸",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 2.dp, bottom = 10.dp)
            )

            StatusIndicator(
                message = uiState.statusMessage,
                isListening = uiState.isListening,
                isDownloading = uiState.isDownloadingModel,
                isTranslating = uiState.isTranslating,
                isSpeaking = uiState.isSpeaking,
                isModelReady = uiState.isModelReady
            )

            Spacer(modifier = Modifier.height(12.dp))

            ControlsCard(
                uiState = uiState,
                onAutoSpeakChanged = onAutoSpeakChanged,
                onSpeechRateChanged = onSpeechRateChanged,
                onRepeatLastTranslation = onRepeatLastTranslation,
                onStopSpeaking = onStopSpeaking
            )

            Spacer(modifier = Modifier.height(12.dp))

            AnimatedVisibility(
                visible = uiState.partialText.isNotBlank(),
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                LiveTranslationCard(
                    originalText = uiState.partialText,
                    translatedText = uiState.partialTranslation
                )
            }

            if (uiState.originalText.isNotBlank() || uiState.translatedText.isNotBlank()) {
                Spacer(modifier = Modifier.height(12.dp))
                CurrentTranslationCard(
                    originalText = uiState.originalText,
                    translatedText = uiState.translatedText
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Historial de sesión",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "${uiState.history.size}",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (uiState.history.isEmpty()) {
                    item {
                        EmptyHistoryCard(
                            hasPermission = uiState.hasMicrophonePermission,
                            isModelReady = uiState.isModelReady
                        )
                    }
                }
                items(uiState.history) { (original, translated) ->
                    TranslationCard(originalText = original, translatedText = translated)
                }
                item { Spacer(modifier = Modifier.height(76.dp)) }
            }
        }
    }
}

@Composable
private fun StatusIndicator(
    message: String,
    isListening: Boolean,
    isDownloading: Boolean,
    isTranslating: Boolean,
    isSpeaking: Boolean,
    isModelReady: Boolean
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)),
        shape = RoundedCornerShape(18.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                when {
                    isDownloading || isTranslating -> CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    isListening -> PulsingDot()
                    isSpeaking -> Icon(Icons.Filled.VolumeUp, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    else -> Box(
                        modifier = Modifier
                            .size(10.dp)
                            .background(if (isModelReady) Color(0xFF35C46A) else Color(0xFFFFB300), CircleShape)
                    )
                }
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(modifier = Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StatusChip(text = if (isModelReady) "Modelo listo" else "Modelo pendiente")
                StatusChip(text = if (isListening) "Escuchando" else "Pausado")
                if (isSpeaking) StatusChip(text = "Voz activa")
            }
        }
    }
}

@Composable
private fun StatusChip(text: String) {
    AssistChip(onClick = {}, label = { Text(text = text) })
}

@Composable
private fun ControlsCard(
    uiState: TranslatorUiState,
    onAutoSpeakChanged: (Boolean) -> Unit,
    onSpeechRateChanged: (Float) -> Unit,
    onRepeatLastTranslation: () -> Unit,
    onStopSpeaking: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.GraphicEq, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(modifier = Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(text = "Lectura automática", fontWeight = FontWeight.SemiBold)
                    Text(
                        text = "Reproduce cada traducción nueva sin repetir frases iguales.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(checked = uiState.isAutoSpeakEnabled, onCheckedChange = onAutoSpeakChanged)
            }

            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = "Velocidad de voz: ${String.format("%.2f", uiState.speechRate)}x",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Slider(
                value = uiState.speechRate,
                onValueChange = onSpeechRateChanged,
                valueRange = 0.65f..1.25f
            )

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                Button(
                    onClick = onRepeatLastTranslation,
                    enabled = uiState.translatedText.isNotBlank(),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Filled.Replay, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Repetir")
                }
                FilledTonalButton(
                    onClick = onStopSpeaking,
                    enabled = uiState.isSpeaking,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Filled.Stop, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Parar voz")
                }
            }
        }
    }
}

@Composable
private fun PulsingDot() {
    val infiniteTransition = rememberInfiniteTransition(label = "pulse")
    val scale by infiniteTransition.animateFloat(
        initialValue = 0.8f,
        targetValue = 1.25f,
        animationSpec = infiniteRepeatable(animation = tween(600), repeatMode = RepeatMode.Reverse),
        label = "pulseScale"
    )

    Box(
        modifier = Modifier
            .size(12.dp)
            .scale(scale)
            .background(Color(0xFFE53935), CircleShape)
    )
}

@Composable
private fun LiveTranslationCard(originalText: String, translatedText: String) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)),
        shape = RoundedCornerShape(18.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text("En directo", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "🎤 $originalText",
                style = MaterialTheme.typography.bodyMedium,
                fontStyle = FontStyle.Italic,
                color = MaterialTheme.colorScheme.onPrimaryContainer
            )
            if (translatedText.isNotBlank()) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "→ $translatedText",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

@Composable
private fun CurrentTranslationCard(originalText: String, translatedText: String) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.58f)),
        shape = RoundedCornerShape(18.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Última traducción", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.secondary)
            Text(text = originalText.ifBlank { "—" }, style = MaterialTheme.typography.bodyMedium)
            Text(
                text = translatedText.ifBlank { "—" },
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSecondaryContainer
            )
        }
    }
}

@Composable
private fun EmptyHistoryCard(hasPermission: Boolean, isModelReady: Boolean) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f))
    ) {
        Text(
            text = when {
                !hasPermission -> "Concede el permiso de micrófono para empezar a transcribir polaco."
                !isModelReady -> "El modelo de traducción se está preparando."
                else -> "Pulsa el micrófono y habla en polaco para ver aquí tus traducciones."
            },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(16.dp)
        )
    }
}

@Composable
private fun TranslationCard(originalText: String, translatedText: String) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(
                text = originalText,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(5.dp))
            Text(
                text = translatedText,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun ListenButton(isListening: Boolean, isEnabled: Boolean, onClick: () -> Unit) {
    val infiniteTransition = rememberInfiniteTransition(label = "btnPulse")
    val scale by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = if (isListening) 1.1f else 1f,
        animationSpec = infiniteRepeatable(animation = tween(800), repeatMode = RepeatMode.Reverse),
        label = "btnScale"
    )

    FloatingActionButton(
        onClick = { if (isEnabled) onClick() },
        modifier = Modifier
            .size(76.dp)
            .scale(scale),
        shape = CircleShape,
        containerColor = when {
            !isEnabled -> MaterialTheme.colorScheme.surfaceVariant
            isListening -> Color(0xFFE53935)
            else -> MaterialTheme.colorScheme.primary
        },
        elevation = FloatingActionButtonDefaults.elevation(defaultElevation = 8.dp)
    ) {
        Icon(
            imageVector = if (isListening) Icons.Filled.MicOff else Icons.Filled.Mic,
            contentDescription = if (isListening) "Detener escucha" else "Empezar escucha",
            tint = if (isEnabled) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(34.dp)
        )
    }
}
