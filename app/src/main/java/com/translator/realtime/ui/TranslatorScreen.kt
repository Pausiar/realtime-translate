package com.translator.realtime.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.translator.realtime.BuildConfig
import com.translator.realtime.ModelState
import com.translator.realtime.PermissionState
import com.translator.realtime.R
import com.translator.realtime.TranslationEntry
import com.translator.realtime.TranslatorUiState
import com.translator.realtime.TranslatorViewModel
import com.translator.realtime.ui.theme.GardenTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TranslatorScreen(
    viewModel: TranslatorViewModel,
    onMicrophoneClick: () -> Unit,
    onRequestPermission: () -> Unit,
    onOpenAppSettings: () -> Unit,
    onOpenVoiceSettings: () -> Unit,
    onOpenPrivacy: () -> Unit,
    onOpenGitHub: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val audioLevel by viewModel.audioLevel.collectAsStateWithLifecycle()
    val palette = GardenTheme.palette
    val haptics = LocalHapticFeedback.current
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    var showSettings by rememberSaveable { mutableStateOf(false) }
    val view = LocalView.current

    val copiedMessage = stringResource(R.string.copied_translation)
    val historyClearedMessage = stringResource(R.string.history_cleared)
    val nothingToCopyMessage = stringResource(R.string.nothing_to_copy)

    DisposableEffect(uiState.isListening) {
        view.keepScreenOn = uiState.isListening
        onDispose { view.keepScreenOn = false }
    }

    LaunchedEffect(uiState.errorMessage) {
        val message = uiState.errorMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message)
        viewModel.dismissError()
    }

    fun copyToClipboard(text: String, confirmation: String) {
        if (text.isBlank()) {
            scope.launch { snackbarHostState.showSnackbar(nothingToCopyMessage) }
            return
        }
        clipboard.setText(AnnotatedString(text))
        scope.launch { snackbarHostState.showSnackbar(confirmation) }
    }

    Scaffold(
        containerColor = palette.paper,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = {}
    ) { scaffoldPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(scaffoldPadding)
                .windowInsetsPadding(WindowInsets.safeDrawing)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 680.dp)
                    .align(Alignment.TopCenter)
            ) {
                AppHeader(onOpenSettings = { showSettings = true })
                Hairline()

                Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(
                            start = 24.dp,
                            end = 24.dp,
                            top = 22.dp,
                            bottom = 28.dp
                        )
                    ) {
                        if (uiState.modelState == ModelState.Preparing) {
                            item {
                                ModelPreparingBlock()
                                Spacer(Modifier.height(26.dp))
                            }
                        }

                        if (uiState.permission == PermissionState.Denied ||
                            uiState.permission == PermissionState.Blocked
                        ) {
                            item {
                                PermissionNotice(
                                    blocked = uiState.permission == PermissionState.Blocked,
                                    onRequestPermission = onRequestPermission,
                                    onOpenAppSettings = onOpenAppSettings
                                )
                                Spacer(Modifier.height(26.dp))
                            }
                        }

                        item {
                            TranslationStage(uiState)
                        }

                        if (!uiState.recognitionAvailable) {
                            item {
                                Spacer(Modifier.height(22.dp))
                                NoticePanel(
                                    title = stringResource(R.string.recognition_unavailable_title),
                                    body = stringResource(R.string.recognition_unavailable_body),
                                    actionLabel = stringResource(R.string.action_open_voice_settings),
                                    onAction = onOpenVoiceSettings
                                )
                            }
                        }

                        if (uiState.modelState == ModelState.Failed) {
                            item {
                                Spacer(Modifier.height(22.dp))
                                NoticePanel(
                                    title = stringResource(R.string.model_failed_title),
                                    body = stringResource(R.string.model_failed_body),
                                    actionLabel = stringResource(R.string.action_retry),
                                    onAction = viewModel::retryModelDownload
                                )
                            }
                        }

                        if (uiState.hasText) {
                            item {
                                Spacer(Modifier.height(4.dp))
                                ActionsRow(
                                    enabled = uiState.translatedText.isNotBlank() ||
                                        uiState.partialTranslation.isNotBlank(),
                                    onRepeat = viewModel::repeatLastTranslation,
                                    onCopy = {
                                        copyToClipboard(
                                            uiState.translatedText.ifBlank {
                                                uiState.partialTranslation
                                            },
                                            copiedMessage
                                        )
                                    }
                                )
                            }
                        }

                        item {
                            Spacer(Modifier.height(30.dp))
                            HistorySection(
                                history = uiState.history,
                                onReplay = viewModel::replay,
                                onClear = {
                                    viewModel.clearHistory()
                                    scope.launch {
                                        snackbarHostState.showSnackbar(historyClearedMessage)
                                    }
                                }
                            )
                        }

                        item {
                            Spacer(Modifier.height(34.dp))
                            PrivacyFooter(onOpenPrivacy = onOpenPrivacy)
                        }
                    }
                }

                MicDock(
                    state = uiState,
                    level = audioLevel,
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        onMicrophoneClick()
                    }
                )
            }

            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(start = 16.dp, end = 16.dp, bottom = 152.dp)
            ) { data ->
                Snackbar(
                    snackbarData = data,
                    shape = RoundedCornerShape(4.dp),
                    containerColor = palette.ink,
                    contentColor = palette.paper,
                    actionColor = palette.accent2
                )
            }
        }
    }

    if (showSettings) {
        SettingsSheet(
            state = uiState,
            onDismiss = { showSettings = false },
            onAutoSpeakChange = viewModel::setAutoSpeakEnabled,
            onSpeechRateChange = viewModel::setSpeechRate,
            onRetryModel = viewModel::retryModelDownload,
            onOpenVoiceSettings = onOpenVoiceSettings,
            onOpenPrivacy = onOpenPrivacy,
            onOpenGitHub = onOpenGitHub,
            onLoadDemo = viewModel::loadDemoTranslation
        )
    }
}

@Composable
private fun AppHeader(onOpenSettings: () -> Unit) {
    val palette = GardenTheme.palette
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 24.dp, end = 14.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(R.string.app_name),
                style = MaterialTheme.typography.titleLarge,
                color = palette.ink
            )
            Text(
                text = stringResource(R.string.app_tagline),
                style = MaterialTheme.typography.labelMedium,
                color = palette.muted
            )
        }
        IconButton(onClick = onOpenSettings) {
            Icon(
                painter = painterResource(R.drawable.ic_settings),
                contentDescription = stringResource(R.string.action_settings),
                tint = palette.ink2,
                modifier = Modifier.size(22.dp)
            )
        }
    }
}

@Composable
private fun TranslationStage(state: TranslatorUiState) {
    val palette = GardenTheme.palette
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 180.dp)
    ) {
        if (!state.hasText) {
            Text(
                text = stringResource(R.string.panel_idle_headline),
                style = MaterialTheme.typography.displaySmall,
                color = palette.ink,
                modifier = Modifier.widthIn(max = 420.dp)
            )
            Spacer(Modifier.height(14.dp))
            Text(
                text = stringResource(R.string.panel_idle_body),
                style = MaterialTheme.typography.bodyLarge,
                color = palette.ink2,
                modifier = Modifier.widthIn(max = 440.dp)
            )
        } else {
            val showingPartial = state.partialText.isNotBlank()
            val source = if (showingPartial) state.partialText else state.originalText
            val translation = if (showingPartial) {
                state.partialTranslation
            } else {
                state.translatedText
            }
            val emptySource = stringResource(R.string.panel_source_empty)

            Text(
                text = stringResource(R.string.label_source),
                style = MaterialTheme.typography.labelMedium,
                color = palette.muted
            )
            Spacer(Modifier.height(7.dp))
            Text(
                text = source.ifBlank { emptySource },
                style = MaterialTheme.typography.bodyLarge.copy(
                    fontSize = 19.sp,
                    lineHeight = 29.sp
                ),
                color = palette.ink2,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(18.dp))
            Hairline()
            Spacer(Modifier.height(18.dp))
            Text(
                text = stringResource(R.string.label_target),
                style = MaterialTheme.typography.labelMedium,
                color = palette.muted
            )
            Spacer(Modifier.height(7.dp))
            if (translation.isNotBlank()) {
                SelectionContainer {
                    Text(
                        text = translation,
                        style = MaterialTheme.typography.displayMedium,
                        color = palette.ink,
                        modifier = Modifier
                            .fillMaxWidth()
                            .semantics { liveRegion = LiveRegionMode.Polite }
                    )
                }
            } else {
                Text(
                    text = if (state.isProcessingFinal || state.isTranslating) {
                        stringResource(R.string.panel_translating)
                    } else {
                        stringResource(R.string.panel_partial_placeholder)
                    },
                    style = MaterialTheme.typography.displayMedium,
                    color = palette.muted
                )
            }
        }
    }
}

@Composable
private fun ModelPreparingBlock() {
    val palette = GardenTheme.palette
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = stringResource(R.string.model_preparing),
            style = MaterialTheme.typography.labelLarge,
            color = palette.ink2
        )
        Spacer(Modifier.height(9.dp))
        LinearProgressIndicator(
            modifier = Modifier
                .fillMaxWidth()
                .height(2.dp),
            color = palette.accent,
            trackColor = palette.paper3
        )
        Spacer(Modifier.height(9.dp))
        Text(
            text = stringResource(R.string.model_preparing_note),
            style = MaterialTheme.typography.bodySmall,
            color = palette.muted
        )
    }
}

@Composable
private fun PermissionNotice(
    blocked: Boolean,
    onRequestPermission: () -> Unit,
    onOpenAppSettings: () -> Unit
) {
    NoticePanel(
        title = stringResource(R.string.permission_title),
        body = stringResource(
            if (blocked) R.string.permission_denied_body else R.string.permission_body
        ),
        actionLabel = stringResource(
            if (blocked) R.string.action_open_app_settings else R.string.action_grant_microphone
        ),
        onAction = if (blocked) onOpenAppSettings else onRequestPermission
    )
}

@Composable
private fun NoticePanel(
    title: String,
    body: String,
    actionLabel: String,
    onAction: () -> Unit
) {
    val palette = GardenTheme.palette
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(4.dp))
            .background(palette.paper2)
            .padding(20.dp)
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.headlineSmall,
            color = palette.ink
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = body,
            style = MaterialTheme.typography.bodyMedium,
            color = palette.ink2
        )
        Spacer(Modifier.height(14.dp))
        OutlinedButton(
            onClick = onAction,
            shape = CircleShape,
            border = androidx.compose.foundation.BorderStroke(1.dp, palette.rule2),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.ink),
            modifier = Modifier.heightIn(min = 48.dp)
        ) {
            Text(text = actionLabel, style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
private fun ActionsRow(
    enabled: Boolean,
    onRepeat: () -> Unit,
    onCopy: () -> Unit
) {
    val palette = GardenTheme.palette
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        ActionButton(
            icon = R.drawable.ic_replay,
            label = stringResource(R.string.action_replay),
            enabled = enabled,
            onClick = onRepeat
        )
        ActionButton(
            icon = R.drawable.ic_copy,
            label = stringResource(R.string.action_copy),
            enabled = enabled,
            onClick = onCopy
        )
    }
}

@Composable
private fun ActionButton(
    icon: Int,
    label: String,
    enabled: Boolean,
    onClick: () -> Unit
) {
    val palette = GardenTheme.palette
    TextButton(
        onClick = onClick,
        enabled = enabled,
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
        modifier = Modifier.heightIn(min = 48.dp),
        colors = ButtonDefaults.textButtonColors(
            contentColor = palette.ink2,
            disabledContentColor = palette.muted.copy(alpha = 0.55f)
        )
    ) {
        Icon(
            painter = painterResource(icon),
            contentDescription = null,
            tint = palette.ink2,
            modifier = Modifier.size(18.dp)
        )
        Spacer(Modifier.size(8.dp))
        Text(text = label, style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
private fun HistorySection(
    history: List<TranslationEntry>,
    onReplay: (String) -> Unit,
    onClear: () -> Unit
) {
    val palette = GardenTheme.palette
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = stringResource(R.string.history_title),
                style = MaterialTheme.typography.headlineMedium,
                color = palette.ink,
                modifier = Modifier.weight(1f)
            )
            if (history.isNotEmpty()) {
                TextButton(
                    onClick = onClear,
                    contentPadding = PaddingValues(horizontal = 12.dp),
                    colors = ButtonDefaults.textButtonColors(contentColor = palette.muted)
                ) {
                    Text(
                        text = stringResource(R.string.action_clear_history),
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        }
        Spacer(Modifier.height(4.dp))
        Hairline()
        if (history.isEmpty()) {
            Spacer(Modifier.height(16.dp))
            Text(
                text = stringResource(R.string.history_empty),
                style = MaterialTheme.typography.bodyMedium,
                color = palette.muted,
                modifier = Modifier.widthIn(max = 460.dp)
            )
        } else {
            history.forEach { entry ->
                HistoryRow(entry = entry, onReplay = onReplay)
                Hairline()
            }
        }
    }
}

@Composable
private fun HistoryRow(entry: TranslationEntry, onReplay: (String) -> Unit) {
    val palette = GardenTheme.palette
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 12.dp, bottom = 14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = timeFormatter.format(Date(entry.timestamp)),
                style = MaterialTheme.typography.labelSmall,
                color = palette.muted,
                modifier = Modifier.weight(1f)
            )
            IconButton(
                onClick = { onReplay(entry.translation) },
                modifier = Modifier.size(48.dp)
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_replay),
                    contentDescription = stringResource(R.string.history_replay_item),
                    tint = palette.rule2,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
        Spacer(Modifier.height(2.dp))
        Text(
            text = entry.source,
            style = MaterialTheme.typography.bodyMedium,
            color = palette.ink2
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = entry.translation,
            style = MaterialTheme.typography.titleLarge,
            color = palette.ink
        )
    }
}

@Composable
private fun PrivacyFooter(onOpenPrivacy: () -> Unit) {
    val palette = GardenTheme.palette
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = stringResource(R.string.settings_privacy_body),
            style = MaterialTheme.typography.bodySmall,
            color = palette.muted,
            modifier = Modifier.widthIn(max = 460.dp)
        )
        TextButton(
            onClick = onOpenPrivacy,
            contentPadding = PaddingValues(horizontal = 0.dp, vertical = 8.dp),
            colors = ButtonDefaults.textButtonColors(contentColor = palette.ink2)
        ) {
            Text(
                text = stringResource(R.string.settings_privacy_link),
                style = MaterialTheme.typography.labelLarge,
                textDecoration = TextDecoration.Underline
            )
        }
    }
}

@Composable
private fun MicDock(
    state: TranslatorUiState,
    level: Float,
    onClick: () -> Unit
) {
    val palette = GardenTheme.palette
    val playing = state.isSpeaking
    val traceActive = state.isListening && !playing

    val hint = when {
        state.permission == PermissionState.Blocked ->
            stringResource(R.string.action_open_app_settings)
        playing -> stringResource(R.string.mic_hint_speaking)
        state.isListening -> stringResource(R.string.mic_hint_listening)
        else -> stringResource(R.string.mic_hint_idle)
    }
    val status = when {
        playing -> stringResource(R.string.status_speaking)
        state.isListening && (state.isProcessingFinal || state.isTranslating) ->
            stringResource(R.string.status_processing)
        state.isListening -> stringResource(R.string.status_listening)
        state.modelState == ModelState.Preparing -> stringResource(R.string.status_model)
        else -> stringResource(R.string.status_ready)
    }
    val activeColor = if (state.isListening || playing) palette.accent else palette.ink2

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 24.dp, end = 24.dp, top = 10.dp, bottom = 14.dp)
    ) {
        LiveTrace(level = level, active = traceActive)
        Spacer(Modifier.height(12.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = hint,
                    style = MaterialTheme.typography.labelLarge,
                    color = activeColor
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    text = status,
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.muted
                )
            }
            Spacer(Modifier.size(16.dp))
            MicButton(
                listening = state.isListening,
                contentDescription = stringResource(
                    if (state.isListening) R.string.mic_stop else R.string.mic_start
                ),
                onClick = onClick
            )
        }
    }
}

@Composable
private fun LiveTrace(level: Float, active: Boolean) {
    val palette = GardenTheme.palette
    val samples = remember { mutableStateListOf<Float>().apply { repeat(48) { add(0f) } } }
    val currentLevel by rememberUpdatedState(level)

    LaunchedEffect(active) {
        if (!active) {
            for (index in samples.indices) samples[index] = 0f
            return@LaunchedEffect
        }
        while (true) {
            samples.removeAt(0)
            samples.add(currentLevel.coerceIn(0f, 1f))
            delay(55)
        }
    }

    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(30.dp)
    ) {
        val mid = size.height / 2f
        drawLine(
            color = palette.rule,
            start = Offset(0f, mid),
            end = Offset(size.width, mid),
            strokeWidth = 1.dp.toPx()
        )
        if (!active) return@Canvas

        val step = size.width / (samples.size - 1).toFloat()
        val maxAmplitude = size.height / 2f - 3.dp.toPx()
        val path = Path()
        samples.forEachIndexed { index, value ->
            val x = index * step
            val y = mid - value * maxAmplitude
            if (index == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        drawPath(
            path = path,
            color = palette.accent.copy(alpha = 0.9f),
            style = androidx.compose.ui.graphics.drawscope.Stroke(
                width = 2.dp.toPx(),
                cap = StrokeCap.Round
            )
        )
    }
}

@Composable
private fun MicButton(
    listening: Boolean,
    contentDescription: String,
    onClick: () -> Unit
) {
    val palette = GardenTheme.palette
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.94f else 1f,
        animationSpec = tween(durationMillis = 120),
        label = "micScale"
    )

    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = palette.accent,
        contentColor = palette.onAccent,
        interactionSource = interactionSource,
        modifier = Modifier
            .size(76.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .semantics { this.contentDescription = contentDescription }
    ) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Icon(
                painter = painterResource(
                    if (listening) R.drawable.ic_stop else R.drawable.ic_mic
                ),
                contentDescription = null,
                modifier = Modifier.size(30.dp)
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SettingsSheet(
    state: TranslatorUiState,
    onDismiss: () -> Unit,
    onAutoSpeakChange: (Boolean) -> Unit,
    onSpeechRateChange: (Float) -> Unit,
    onRetryModel: () -> Unit,
    onOpenVoiceSettings: () -> Unit,
    onOpenPrivacy: () -> Unit,
    onOpenGitHub: () -> Unit,
    onLoadDemo: () -> Unit
) {
    val palette = GardenTheme.palette
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val rateLabel = String.format(Locale.forLanguageTag("es-ES"), "%.2f", state.speechRate)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = palette.paper,
        contentColor = palette.ink,
        scrimColor = palette.ink.copy(alpha = 0.45f),
        shape = RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp),
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(top = 12.dp, bottom = 4.dp)
                    .size(width = 36.dp, height = 3.dp)
                    .clip(CircleShape)
                    .background(palette.rule2)
            )
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(start = 24.dp, end = 24.dp, bottom = 24.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = stringResource(R.string.settings_title),
                    style = MaterialTheme.typography.headlineMedium,
                    color = palette.ink,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = onDismiss) {
                    Icon(
                        painter = painterResource(R.drawable.ic_close),
                        contentDescription = stringResource(R.string.action_close),
                        tint = palette.ink2
                    )
                }
            }

            SettingsSection(title = stringResource(R.string.settings_voice_title)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .toggleable(
                            value = state.autoSpeak,
                            onValueChange = onAutoSpeakChange
                        )
                        .padding(vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.settings_auto_speak),
                            style = MaterialTheme.typography.bodyLarge,
                            color = palette.ink
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = stringResource(R.string.settings_auto_speak_note),
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.muted
                        )
                    }
                    Spacer(Modifier.size(16.dp))
                    Switch(
                        checked = state.autoSpeak,
                        onCheckedChange = null,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = palette.onAccent,
                            checkedTrackColor = palette.accent,
                            checkedBorderColor = palette.accent,
                            uncheckedThumbColor = palette.muted,
                            uncheckedTrackColor = palette.paper3,
                            uncheckedBorderColor = palette.rule2
                        )
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 16.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.settings_speed),
                        style = MaterialTheme.typography.bodyLarge,
                        color = palette.ink,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = stringResource(R.string.settings_speed_value, rateLabel),
                        style = MaterialTheme.typography.labelLarge,
                        color = palette.ink2
                    )
                }
                Slider(
                    value = state.speechRate,
                    onValueChange = onSpeechRateChange,
                    valueRange = 0.7f..1.3f,
                    steps = 11,
                    colors = SliderDefaults.colors(
                        thumbColor = palette.accent,
                        activeTrackColor = palette.accent,
                        inactiveTrackColor = palette.paper3
                    )
                )
                Row(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = stringResource(R.string.settings_slower),
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.muted,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = stringResource(R.string.settings_faster),
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.muted
                    )
                }

                if (!state.ttsAvailable) {
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = stringResource(R.string.error_tts_unavailable),
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.muted
                    )
                    TextButton(
                        onClick = onOpenVoiceSettings,
                        contentPadding = PaddingValues(horizontal = 0.dp, vertical = 8.dp),
                        colors = ButtonDefaults.textButtonColors(contentColor = palette.ink2)
                    ) {
                        Text(
                            text = stringResource(R.string.action_open_voice_settings),
                            style = MaterialTheme.typography.labelLarge,
                            textDecoration = TextDecoration.Underline
                        )
                    }
                }
            }

            SettingsSection(title = stringResource(R.string.settings_languages_title)) {
                SettingRow(
                    label = stringResource(R.string.settings_source),
                    value = stringResource(R.string.label_source)
                )
                Hairline()
                SettingRow(
                    label = stringResource(R.string.settings_target),
                    value = stringResource(R.string.label_target)
                )
                Spacer(Modifier.height(12.dp))
                Text(
                    text = stringResource(R.string.settings_languages_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.muted
                )
            }

            SettingsSection(title = stringResource(R.string.settings_model_title)) {
                SettingRow(
                    label = stringResource(R.string.settings_model_title),
                    value = when (state.modelState) {
                        ModelState.Ready -> stringResource(R.string.settings_model_ready)
                        ModelState.Preparing -> stringResource(R.string.model_preparing)
                        ModelState.Failed -> stringResource(R.string.settings_model_missing)
                    }
                )
                if (state.modelState == ModelState.Failed) {
                    Spacer(Modifier.height(8.dp))
                    TextButton(
                        onClick = onRetryModel,
                        contentPadding = PaddingValues(horizontal = 0.dp, vertical = 8.dp),
                        colors = ButtonDefaults.textButtonColors(contentColor = palette.ink2)
                    ) {
                        Text(
                            text = stringResource(R.string.action_retry),
                            style = MaterialTheme.typography.labelLarge,
                            textDecoration = TextDecoration.Underline
                        )
                    }
                }
            }

            SettingsSection(title = stringResource(R.string.settings_privacy_title)) {
                Text(
                    text = stringResource(R.string.settings_privacy_body),
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.ink2
                )
                TextButton(
                    onClick = onOpenPrivacy,
                    contentPadding = PaddingValues(horizontal = 0.dp, vertical = 8.dp),
                    colors = ButtonDefaults.textButtonColors(contentColor = palette.ink2)
                ) {
                    Text(
                        text = stringResource(R.string.settings_privacy_link),
                        style = MaterialTheme.typography.labelLarge,
                        textDecoration = TextDecoration.Underline
                    )
                }
            }

            SettingsSection(title = stringResource(R.string.settings_about_title)) {
                SettingRow(
                    label = stringResource(R.string.settings_version, BuildConfig.VERSION_NAME),
                    value = ""
                )
                TextButton(
                    onClick = onOpenGitHub,
                    contentPadding = PaddingValues(horizontal = 0.dp, vertical = 8.dp),
                    colors = ButtonDefaults.textButtonColors(contentColor = palette.ink2)
                ) {
                    Text(
                        text = stringResource(R.string.settings_github),
                        style = MaterialTheme.typography.labelLarge,
                        textDecoration = TextDecoration.Underline
                    )
                }
                if (BuildConfig.DEBUG) {
                    Spacer(Modifier.height(8.dp))
                    TextButton(
                        onClick = {
                            onLoadDemo()
                            onDismiss()
                        },
                        contentPadding = PaddingValues(horizontal = 0.dp, vertical = 8.dp),
                        colors = ButtonDefaults.textButtonColors(contentColor = palette.ink2)
                    ) {
                        Text(
                            text = stringResource(R.string.settings_demo),
                            style = MaterialTheme.typography.labelLarge,
                            textDecoration = TextDecoration.Underline
                        )
                    }
                    Text(
                        text = stringResource(R.string.settings_demo_note),
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.muted
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingsSection(title: String, content: @Composable () -> Unit) {
    val palette = GardenTheme.palette
    Spacer(Modifier.height(18.dp))
    Text(
        text = title,
        style = MaterialTheme.typography.headlineSmall,
        color = palette.ink
    )
    Spacer(Modifier.height(6.dp))
    Hairline()
    Spacer(Modifier.height(8.dp))
    content()
}

@Composable
private fun SettingRow(label: String, value: String) {
    val palette = GardenTheme.palette
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            color = palette.ink2,
            modifier = Modifier.weight(1f)
        )
        if (value.isNotBlank()) {
            Text(
                text = value,
                style = MaterialTheme.typography.bodyLarge,
                color = palette.ink
            )
        }
    }
}

@Composable
private fun Hairline(color: Color = GardenTheme.palette.rule) {
    HorizontalDivider(thickness = 1.dp, color = color)
}

private val timeFormatter = SimpleDateFormat("HH:mm", Locale.getDefault())
