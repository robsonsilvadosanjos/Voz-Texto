package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.audio.AudioFileHelper
import com.example.audio.LiveSpeechState
import com.example.audio.PlayerState
import com.example.audio.RecordingState
import com.example.data.model.ConversionUiState
import com.example.data.model.LanguageOption
import com.example.ui.components.AudioPreviewBar
import com.example.ui.components.DashedUploadBox
import com.example.ui.components.GradientPillButton
import com.example.ui.components.LiveWaveformView
import com.example.ui.components.SegmentedModeCard
import com.example.ui.theme.BrandBlue
import com.example.ui.theme.BrandBlueDeep
import com.example.ui.theme.BrandCyan
import com.example.ui.theme.BrandIndigo
import com.example.ui.theme.TabularTimeStyle
import com.example.ui.viewmodel.InputTab
import com.example.ui.viewmodel.RecordMode
import com.example.ui.viewmodel.TranscribeFormState
import com.example.ui.viewmodel.TranscribeViewModel

@Composable
fun TranscribeScreen(
    viewModel: TranscribeViewModel,
    onOpenRecord: (Long) -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val form by viewModel.form.collectAsStateWithLifecycle()
    val recording by viewModel.recordingState.collectAsStateWithLifecycle()
    val player by viewModel.playerState.collectAsStateWithLifecycle()
    val liveSpeech by viewModel.liveSpeechState.collectAsStateWithLifecycle()

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            viewModel.toggleRecording()
        } else {
            onShowMessage("Permissão de microfone negada. Você ainda pode enviar arquivos de áudio.")
        }
    }

    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            viewModel.importFileFromUri(uri)
        }
    }

    LaunchedEffect(form.conversionState) {
        val state = form.conversionState
        if (state is ConversionUiState.Success) {
            viewModel.clearConversionState()
            onOpenRecord(state.recordId)
        }
    }

    LaunchedEffect(form.transientMessage) {
        form.transientMessage?.let {
            onShowMessage(it)
            viewModel.clearTransientMessage()
        }
    }

    LaunchedEffect(recording.error) {
        recording.error?.let {
            onShowMessage(it)
            viewModel.clearRecorderError()
        }
    }

    LaunchedEffect(liveSpeech.error) {
        liveSpeech.error?.let {
            onShowMessage(it)
            viewModel.clearLiveSpeechError()
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        // Gradient header backdrop inspired by electric blue-indigo studio identity
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(216.dp)
                .background(
                    Brush.linearGradient(
                        colors = listOf(BrandBlueDeep, BrandBlue, BrandIndigo)
                    )
                ),
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .statusBarsPadding()
                .padding(horizontal = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 600.dp),
            ) {
                Spacer(Modifier.height(14.dp))
                HeaderBrandRow()
                Spacer(Modifier.height(18.dp))

                // Main floating converter card
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(30.dp),
                    color = MaterialTheme.colorScheme.surface,
                    shadowElevation = 8.dp,
                    tonalElevation = 1.dp,
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(18.dp),
                    ) {
                        // Upgraded Record vs Upload mode cards
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            SegmentedModeCard(
                                label = stringResource(R.string.mode_record),
                                subtitle = "Voz ao vivo",
                                icon = Icons.Rounded.Mic,
                                selected = form.inputTab == InputTab.RECORD,
                                onClick = { viewModel.selectInputTab(InputTab.RECORD) },
                                modifier = Modifier.weight(1f),
                                testTag = "tab_record_mode",
                            )
                            SegmentedModeCard(
                                label = stringResource(R.string.mode_upload),
                                subtitle = "MP3, WAV...",
                                icon = Icons.Rounded.UploadFile,
                                selected = form.inputTab == InputTab.UPLOAD,
                                onClick = { viewModel.selectInputTab(InputTab.UPLOAD) },
                                modifier = Modifier.weight(1f),
                                testTag = "tab_upload_mode",
                            )
                        }

                        AnimatedContent(
                            targetState = form.inputTab,
                            transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(140)) },
                            label = "input_tab_content",
                        ) { tab ->
                            when (tab) {
                                InputTab.RECORD -> RecordTabContent(
                                    form = form,
                                    recording = recording,
                                    player = player,
                                    liveSpeech = liveSpeech,
                                    onSelectMode = viewModel::selectRecordMode,
                                    onMicTap = {
                                        val grantedNow = ContextCompat.checkSelfPermission(
                                            context,
                                            Manifest.permission.RECORD_AUDIO,
                                        ) == PackageManager.PERMISSION_GRANTED
                                        if (grantedNow) {
                                            viewModel.toggleRecording()
                                        } else {
                                            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                        }
                                    },
                                    onDiscard = viewModel::discardRecording,
                                    onTogglePlay = viewModel::togglePlayPause,
                                    onSeek = viewModel::seekTo,
                                    onToggleMute = viewModel::toggleMute,
                                )

                                InputTab.UPLOAD -> UploadTabContent(
                                    form = form,
                                    player = player,
                                    onPickFile = {
                                        filePickerLauncher.launch(arrayOf("audio/*", "video/*"))
                                    },
                                    onClearFile = viewModel::clearSelectedFile,
                                    onUrlChange = viewModel::updateUrlInput,
                                    onTogglePlay = viewModel::togglePlayPause,
                                    onSeek = viewModel::seekTo,
                                    onToggleMute = viewModel::toggleMute,
                                )
                            }
                        }

                        // Error banner (real error propagation)
                        AnimatedVisibility(visible = form.conversionState is ConversionUiState.Error) {
                            val err = (form.conversionState as? ConversionUiState.Error)?.message.orEmpty()
                            ErrorBannerCard(
                                message = err,
                                onDismiss = viewModel::clearConversionState,
                            )
                        }

                        // Upgraded glossy gradient CTA button
                        val isLoading = form.conversionState is ConversionUiState.Loading
                        val ctaText = when {
                            isLoading -> (form.conversionState as ConversionUiState.Loading).stageMessage
                            form.inputTab == InputTab.RECORD && form.recordMode == RecordMode.LIVE -> "Salvar ditado"
                            else -> stringResource(R.string.action_convert)
                        }

                        GradientPillButton(
                            text = ctaText,
                            onClick = viewModel::startConversion,
                            isLoading = isLoading,
                            icon = Icons.Rounded.AutoAwesome,
                            showTrailingArrow = true,
                            testTag = "convert_audio_button",
                        )
                    }
                }

                Spacer(Modifier.height(16.dp))

                // AI Options Card
                OptionsCard(
                    form = form,
                    onSelectLanguage = viewModel::selectLanguage,
                    onToggleSpeakers = viewModel::toggleDetectSpeakers,
                    onToggleSummary = viewModel::toggleGenerateSummary,
                )

                Spacer(Modifier.height(16.dp))

                // Feature reassurance pill
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Lock,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(14.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.privacy_badge),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                Spacer(Modifier.height(24.dp))
            }
        }
    }
}

@Composable
private fun HeaderBrandRow() {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(RoundedCornerShape(15.dp))
                    .background(Color.White.copy(alpha = 0.2f))
                    .border(1.dp, Color.White.copy(alpha = 0.28f), RoundedCornerShape(15.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.GraphicEq,
                    contentDescription = "VozTexto",
                    tint = Color.White,
                    modifier = Modifier.size(27.dp),
                )
            }
            Column {
                Text(
                    text = stringResource(R.string.app_name),
                    style = MaterialTheme.typography.headlineMedium,
                    color = Color.White,
                )
                Text(
                    text = stringResource(R.string.hero_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.9f),
                )
            }
        }
    }
}

@Composable
private fun RecordTabContent(
    form: TranscribeFormState,
    recording: RecordingState,
    player: PlayerState,
    liveSpeech: LiveSpeechState,
    onSelectMode: (RecordMode) -> Unit,
    onMicTap: () -> Unit,
    onDiscard: () -> Unit,
    onTogglePlay: () -> Unit,
    onSeek: (Long) -> Unit,
    onToggleMute: () -> Unit,
) {
    val isLive = form.recordMode == RecordMode.LIVE
    val isActive = if (isLive) liveSpeech.isListening else recording.isRecording

    val infiniteTransition = rememberInfiniteTransition(label = "mic_pulse")
    val outerPulse by infiniteTransition.animateFloat(
        initialValue = 0.96f,
        targetValue = if (isActive) 1.24f else 1.06f,
        animationSpec = infiniteRepeatable(
            animation = tween(if (isActive) 900 else 2200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "outer_pulse",
    )
    val innerPulse by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = if (isActive) 1.12f else 1.03f,
        animationSpec = infiniteRepeatable(
            animation = tween(if (isActive) 700 else 2200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "inner_pulse",
    )

    val micInteraction = remember { MutableInteractionSource() }
    val micPressed by micInteraction.collectIsPressedAsState()
    val micScale by animateFloatAsState(
        targetValue = if (micPressed) 0.91f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow, dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "mic_press_scale",
    )

    val activeRed = MaterialTheme.colorScheme.error
    val orbBrush = if (isActive) {
        Brush.verticalGradient(listOf(Color(0xFFF87171), activeRed, Color(0xFFB91C1C)))
    } else {
        Brush.verticalGradient(listOf(BrandCyan, BrandBlue, BrandBlueDeep))
    }
    val ringColor = if (isActive) activeRed else BrandBlue

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // Sleek pill-track segmented selector for recording modes
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                RecordModePill(
                    label = stringResource(R.string.record_source_mic),
                    icon = Icons.Rounded.Mic,
                    selected = form.recordMode == RecordMode.MIC,
                    onClick = { onSelectMode(RecordMode.MIC) },
                    modifier = Modifier.weight(1f),
                    testTag = "chip_mode_mic",
                )
                RecordModePill(
                    label = stringResource(R.string.record_source_meeting),
                    icon = Icons.Rounded.Groups,
                    selected = form.recordMode == RecordMode.MEETING,
                    onClick = { onSelectMode(RecordMode.MEETING) },
                    modifier = Modifier.weight(1f),
                    testTag = "chip_mode_meeting",
                )
                RecordModePill(
                    label = stringResource(R.string.record_source_live),
                    icon = Icons.Rounded.RecordVoiceOver,
                    selected = form.recordMode == RecordMode.LIVE,
                    onClick = { onSelectMode(RecordMode.LIVE) },
                    modifier = Modifier.weight(1f),
                    testTag = "chip_mode_live",
                )
            }
        }

        // Dimensional hero studio microphone orb with breathing halo rings
        Box(
            modifier = Modifier
                .padding(top = 6.dp, bottom = 2.dp)
                .size(144.dp),
            contentAlignment = Alignment.Center,
        ) {
            // Outer breathing halo
            Box(
                modifier = Modifier
                    .size(126.dp)
                    .scale(outerPulse)
                    .clip(CircleShape)
                    .background(ringColor.copy(alpha = if (isActive) 0.14f else 0.08f)),
            )
            // Inner halo ring
            Box(
                modifier = Modifier
                    .size(110.dp)
                    .scale(innerPulse)
                    .clip(CircleShape)
                    .background(ringColor.copy(alpha = if (isActive) 0.22f else 0.13f))
                    .border(
                        width = 1.dp,
                        color = ringColor.copy(alpha = if (isActive) 0.35f else 0.2f),
                        shape = CircleShape,
                    ),
            )
            // Specular glowing tactile orb
            Box(
                modifier = Modifier
                    .size(90.dp)
                    .scale(micScale)
                    .shadow(
                        elevation = if (micPressed) 6.dp else 16.dp,
                        shape = CircleShape,
                        ambientColor = ringColor.copy(alpha = 0.55f),
                        spotColor = if (isActive) activeRed else BrandIndigo,
                    )
                    .clip(CircleShape)
                    .background(orbBrush)
                    .border(
                        width = 2.dp,
                        brush = Brush.verticalGradient(
                            listOf(Color.White.copy(alpha = 0.55f), Color.White.copy(alpha = 0.08f))
                        ),
                        shape = CircleShape,
                    )
                    .clickable(
                        interactionSource = micInteraction,
                        indication = ripple(color = Color.White.copy(alpha = 0.3f), bounded = true),
                        onClick = onMicTap,
                    )
                    .testTag("record_toggle_button"),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = if (isActive) Icons.Rounded.Stop else Icons.Rounded.Mic,
                    contentDescription = if (isActive) "Parar gravação" else "Iniciar gravação",
                    tint = Color.White,
                    modifier = Modifier.size(40.dp),
                )
            }
        }

        // Tactile live/ready pill badge
        Surface(
            shape = CircleShape,
            color = if (isActive) {
                MaterialTheme.colorScheme.errorContainer
            } else {
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
            },
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(if (isActive) activeRed else BrandBlue),
                )
                Text(
                    text = when {
                        isLive && liveSpeech.isListening -> "Ouvindo ao vivo..."
                        isLive -> "Toque para ditar"
                        isActive -> "Gravando • toque para parar"
                        else -> "Toque para gravar"
                    },
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = if (isActive) activeRed else MaterialTheme.colorScheme.primary,
                )
            }
        }

        if (isLive) {
            val liveCombined = listOf(liveSpeech.confirmedText, liveSpeech.partialText)
                .filter { it.isNotBlank() }
                .joinToString(" ")

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Prévia ao vivo",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        if (liveCombined.isNotBlank()) {
                            IconButton(
                                onClick = onDiscard,
                                modifier = Modifier.testTag("clear_live_text_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = "Limpar texto",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                    Text(
                        text = liveCombined.ifBlank {
                            "O texto ditado aparecerá aqui instantaneamente enquanto você fala."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (liveCombined.isNotBlank()) {
                            MaterialTheme.colorScheme.onSurface
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                    )
                }
            }
        } else {
            Text(
                text = AudioFileHelper.formatDuration(recording.elapsedMs),
                style = TabularTimeStyle.copy(
                    fontSize = MaterialTheme.typography.headlineSmall.fontSize,
                    fontWeight = FontWeight.SemiBold,
                ),
                color = if (isActive) activeRed else MaterialTheme.colorScheme.onSurface,
            )

            LiveWaveformView(
                amplitudes = recording.amplitudes,
                isActive = isActive,
            )

            val recordedFile = recording.outputFile
            if (!isActive && recordedFile != null && recordedFile.exists()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    AudioPreviewBar(
                        playerState = player,
                        onTogglePlay = onTogglePlay,
                        onSeek = onSeek,
                        onToggleMute = onToggleMute,
                        modifier = Modifier.weight(1f),
                    )
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.7f),
                    ) {
                        IconButton(
                            onClick = onDiscard,
                            modifier = Modifier.testTag("discard_recording_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = "Descartar gravação",
                                tint = activeRed,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }
            } else {
                Text(
                    text = when {
                        isActive -> "Captação em alta clareza para transcrição precisa."
                        form.recordMode == RecordMode.MEETING -> "Modo reunião otimizado para separar múltiplos locutores."
                        else -> "Grave uma nota, aula ou entrevista para transcrever."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

@Composable
private fun RecordModePill(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    testTag: String = "",
) {
    val elevation by animateDpAsState(
        targetValue = if (selected) 4.dp else 0.dp,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "mode_pill_elev",
    )
    val bgColor by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.surface else Color.Transparent,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "mode_pill_bg",
    )
    val contentColor by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
        label = "mode_pill_fg",
    )
    val shape = RoundedCornerShape(16.dp)

    Box(
        modifier = modifier
            .height(48.dp)
            .shadow(
                elevation = elevation,
                shape = shape,
                ambientColor = BrandBlue.copy(alpha = 0.25f),
                spotColor = BrandBlue.copy(alpha = 0.25f),
            )
            .clip(shape)
            .background(bgColor)
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp)
            .testTag(testTag),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(16.dp),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    fontSize = MaterialTheme.typography.labelMedium.fontSize,
                ),
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun UploadTabContent(
    form: TranscribeFormState,
    player: PlayerState,
    onPickFile: () -> Unit,
    onClearFile: () -> Unit,
    onUrlChange: (String) -> Unit,
    onTogglePlay: () -> Unit,
    onSeek: (Long) -> Unit,
    onToggleMute: () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        val selectedFile = form.selectedFile
        if (selectedFile == null) {
            DashedUploadBox(
                onClick = onPickFile,
                modifier = Modifier.testTag("upload_file_zone"),
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (form.isImportingFile) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(32.dp),
                            strokeWidth = 2.8.dp,
                        )
                        Text(
                            text = "Preparando arquivo...",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .size(56.dp)
                                .shadow(8.dp, RoundedCornerShape(18.dp), ambientColor = BrandBlue, spotColor = BrandIndigo)
                                .clip(RoundedCornerShape(18.dp))
                                .background(Brush.linearGradient(listOf(BrandCyan, BrandBlue, BrandIndigo))),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CloudUpload,
                                contentDescription = "Selecionar arquivo",
                                tint = Color.White,
                                modifier = Modifier.size(28.dp),
                            )
                        }
                        Text(
                            text = stringResource(R.string.upload_drop_title),
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.Center,
                        )
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surface,
                            shadowElevation = 2.dp,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AudioFile,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp),
                                )
                                Text(
                                    text = stringResource(R.string.action_choose_file),
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }
                        Text(
                            text = stringResource(R.string.upload_drop_subtitle),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }
        } else {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .shadow(4.dp, RoundedCornerShape(13.dp), ambientColor = BrandBlue, spotColor = BrandIndigo)
                                .clip(RoundedCornerShape(13.dp))
                                .background(Brush.linearGradient(listOf(BrandBlueDeep, BrandBlue, BrandIndigo))),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AudioFile,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = selectedFile.displayName,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "${AudioFileHelper.formatFileSize(selectedFile.sizeBytes)} • ${selectedFile.mimeType.substringAfter('/').uppercase()}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        IconButton(
                            onClick = onClearFile,
                            modifier = Modifier.testTag("remove_selected_file_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Remover arquivo",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    AudioPreviewBar(
                        playerState = player,
                        onTogglePlay = onTogglePlay,
                        onSeek = onSeek,
                        onToggleMute = onToggleMute,
                    )
                }
            }
        }

        // Divider "ou"
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            HorizontalDivider(modifier = Modifier.weight(1f), color = MaterialTheme.colorScheme.outlineVariant)
            Text(
                text = stringResource(R.string.upload_or_divider),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            HorizontalDivider(modifier = Modifier.weight(1f), color = MaterialTheme.colorScheme.outlineVariant)
        }

        // Direct audio link field
        OutlinedTextField(
            value = form.urlInput,
            onValueChange = onUrlChange,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("audio_url_input"),
            singleLine = true,
            leadingIcon = {
                Icon(
                    imageVector = Icons.Rounded.Link,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                )
            },
            trailingIcon = {
                if (form.urlInput.isNotBlank()) {
                    IconButton(onClick = { onUrlChange("") }) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Limpar link",
                        )
                    }
                }
            },
            placeholder = {
                Text(
                    text = stringResource(R.string.upload_url_hint),
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            },
            supportingText = {
                Text(
                    text = stringResource(R.string.upload_url_helper),
                    style = MaterialTheme.typography.bodySmall,
                )
            },
            shape = RoundedCornerShape(16.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = MaterialTheme.colorScheme.primary,
                unfocusedBorderColor = MaterialTheme.colorScheme.outline,
            ),
        )
    }
}

@Composable
private fun OptionsCard(
    form: TranscribeFormState,
    onSelectLanguage: (LanguageOption) -> Unit,
    onToggleSpeakers: (Boolean) -> Unit,
    onToggleSummary: (Boolean) -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = "Opções de transcrição",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )

            Text(
                text = stringResource(R.string.opt_language),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                LanguageOption.entries.forEach { lang ->
                    LanguagePillButton(
                        label = lang.label,
                        selected = form.selectedLanguage == lang,
                        onClick = { onSelectLanguage(lang) },
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            ToggleOptionRow(
                title = stringResource(R.string.opt_speakers),
                subtitle = "Separa cada pessoa com marcação de tempo",
                checked = form.detectSpeakers,
                onCheckedChange = onToggleSpeakers,
                testTag = "switch_detect_speakers",
            )

            ToggleOptionRow(
                title = stringResource(R.string.opt_summary),
                subtitle = "Extrai visão geral e pontos principais com IA",
                checked = form.generateSummary,
                onCheckedChange = onToggleSummary,
                testTag = "switch_generate_summary",
            )
        }
    }
}

@Composable
private fun LanguagePillButton(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val bgBrush = if (selected) {
        Brush.horizontalGradient(listOf(BrandBlueDeep, BrandBlue, BrandIndigo))
    } else {
        Brush.horizontalGradient(
            listOf(
                MaterialTheme.colorScheme.surfaceContainerLow,
                MaterialTheme.colorScheme.surfaceContainerLow,
            )
        )
    }
    val textColor = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
    val shape = CircleShape

    Box(
        modifier = Modifier
            .height(48.dp)
            .padding(vertical = 4.dp)
            .shadow(
                elevation = if (selected) 4.dp else 0.dp,
                shape = shape,
                ambientColor = BrandBlue.copy(alpha = 0.35f),
                spotColor = BrandIndigo.copy(alpha = 0.35f),
            )
            .clip(shape)
            .background(bgBrush)
            .border(
                width = 1.dp,
                color = if (selected) Color.Transparent else MaterialTheme.colorScheme.outlineVariant,
                shape = shape,
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge.copy(
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                fontSize = MaterialTheme.typography.labelMedium.fontSize,
            ),
            color = textColor,
            maxLines = 1,
        )
    }
}

@Composable
private fun ToggleOptionRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 4.dp, horizontal = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = MaterialTheme.colorScheme.primary,
            ),
            modifier = Modifier.testTag(testTag),
        )
    }
}

@Composable
private fun ErrorBannerCard(
    message: String,
    onDismiss: () -> Unit,
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("conversion_error_banner"),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.errorContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.35f)),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.ErrorOutline,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error,
                modifier = Modifier.size(20.dp),
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onErrorContainer,
                modifier = Modifier.weight(1f),
            )
            IconButton(onClick = onDismiss) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Fechar erro",
                    tint = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}
