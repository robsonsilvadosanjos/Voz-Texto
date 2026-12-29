package com.example.ui.screens

import android.content.ClipboardManager
import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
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
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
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
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.model.NarrationUiState
import com.example.ui.components.GradientPillButton
import com.example.ui.components.LiveWaveformView
import com.example.ui.theme.BrandBlue
import com.example.ui.theme.BrandBlueDeep
import com.example.ui.theme.BrandCyan
import com.example.ui.theme.BrandIndigo
import com.example.ui.theme.TabularTimeStyle
import com.example.ui.viewmodel.SpeakViewModel
import java.util.Locale
import kotlin.math.abs
import kotlin.math.sin

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SpeakScreen(
    viewModel: SpeakViewModel,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val form by viewModel.form.collectAsStateWithLifecycle()
    val ttsState by viewModel.ttsState.collectAsStateWithLifecycle()

    var voiceMenuExpanded by remember { mutableStateOf(false) }

    val saveMp3Launcher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("audio/mpeg"),
    ) { uri ->
        if (uri != null) {
            viewModel.exportMp3ToUri(uri)
        }
    }

    LaunchedEffect(form.statusNotice) {
        form.statusNotice?.let {
            onShowMessage(it)
            viewModel.clearStatusNotice()
        }
    }

    LaunchedEffect(ttsState.error) {
        ttsState.error?.let {
            onShowMessage(it)
            viewModel.clearTtsError()
        }
    }

    val waveAnim = rememberInfiniteTransition(label = "tts_wave")
    val wavePhase by waveAnim.animateFloat(
        initialValue = 0f,
        targetValue = 6.28f,
        animationSpec = infiniteRepeatable(
            animation = tween(1400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "tts_wave_phase",
    )

    val animatedAmplitudes = remember(ttsState.isSpeaking, wavePhase) {
        List(28) { idx ->
            if (ttsState.isSpeaking) {
                (0.2f + 0.72f * abs(sin(wavePhase + idx * 0.48f))).coerceIn(0.12f, 1f)
            } else {
                0.14f
            }
        }
    }

    val wordCount = remember(form.text) {
        form.text.trim().split(Regex("\\s+")).count { it.isNotBlank() }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(206.dp)
                .background(
                    Brush.linearGradient(listOf(BrandIndigo, BrandBlue, BrandCyan))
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
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Spacer(Modifier.height(10.dp))

                // Header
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
                            imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                            contentDescription = "Texto para áudio",
                            tint = Color.White,
                            modifier = Modifier.size(25.dp),
                        )
                    }
                    Column {
                        Text(
                            text = stringResource(R.string.tts_title),
                            style = MaterialTheme.typography.headlineMedium,
                            color = Color.White,
                        )
                        Text(
                            text = stringResource(R.string.tts_subtitle),
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.9f),
                        )
                    }
                }

                // Main text input studio card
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
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        // Upgraded shortcut pill buttons
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            SoftPillActionChip(
                                label = "Última transcrição",
                                icon = Icons.Rounded.History,
                                onClick = viewModel::loadLatestTranscript,
                                testTag = "tts_load_last_chip",
                            )
                            SoftPillActionChip(
                                label = "Colar",
                                icon = Icons.Rounded.ContentPaste,
                                onClick = {
                                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                    val clip = cm?.primaryClip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.coerceToText(context)?.toString().orEmpty()
                                    if (clip.isNotBlank()) {
                                        viewModel.updateText(clip)
                                    } else {
                                        onShowMessage("Área de transferência vazia.")
                                    }
                                },
                                testTag = "tts_paste_chip",
                            )
                            if (form.text.isNotBlank()) {
                                SoftPillActionChip(
                                    label = "Limpar",
                                    icon = Icons.Rounded.Close,
                                    onClick = { viewModel.updateText("") },
                                    isDestructive = true,
                                )
                            }
                        }

                        OutlinedTextField(
                            value = form.text,
                            onValueChange = viewModel::updateText,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(180.dp)
                                .testTag("tts_text_input"),
                            placeholder = {
                                Text(
                                    text = stringResource(R.string.tts_input_hint),
                                    style = MaterialTheme.typography.bodyMedium,
                                )
                            },
                            shape = RoundedCornerShape(18.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = MaterialTheme.colorScheme.primary,
                                unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                            ),
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "$wordCount palavras • ${form.text.length} car.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )

                            val isPolishing = form.narrationState is NarrationUiState.Loading
                            val canPolish = !isPolishing && form.text.isNotBlank()
                            Box(
                                modifier = Modifier
                                    .height(48.dp)
                                    .padding(vertical = 4.dp)
                                    .shadow(
                                        elevation = if (canPolish) 4.dp else 0.dp,
                                        shape = CircleShape,
                                        ambientColor = BrandIndigo.copy(alpha = 0.35f),
                                        spotColor = BrandBlue.copy(alpha = 0.35f),
                                    )
                                    .clip(CircleShape)
                                    .background(
                                        if (canPolish) {
                                            Brush.horizontalGradient(listOf(BrandIndigo, BrandBlue))
                                        } else {
                                            Brush.horizontalGradient(
                                                listOf(
                                                    MaterialTheme.colorScheme.surfaceContainerHigh,
                                                    MaterialTheme.colorScheme.surfaceContainerHigh,
                                                )
                                            )
                                        }
                                    )
                                    .clickable(enabled = canPolish, onClick = viewModel::polishForNarration)
                                    .padding(horizontal = 14.dp)
                                    .testTag("tts_polish_button"),
                                contentAlignment = Alignment.Center,
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    if (isPolishing) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(14.dp),
                                            strokeWidth = 2.dp,
                                            color = MaterialTheme.colorScheme.primary,
                                        )
                                    } else {
                                        Icon(
                                            imageVector = Icons.Rounded.AutoAwesome,
                                            contentDescription = null,
                                            modifier = Modifier.size(15.dp),
                                            tint = if (canPolish) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    Text(
                                        text = if (isPolishing) "Refinando..." else stringResource(R.string.action_polish_script),
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                        color = if (canPolish) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }

                        AnimatedVisibility(visible = form.narrationState is NarrationUiState.Error) {
                            val err = (form.narrationState as? NarrationUiState.Error)?.message.orEmpty()
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.errorContainer,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.35f)),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = 12.dp, top = 8.dp, bottom = 8.dp, end = 4.dp),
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
                                        text = err,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onErrorContainer,
                                        modifier = Modifier.weight(1f),
                                    )
                                    IconButton(
                                        onClick = viewModel::clearNarrationError,
                                        modifier = Modifier.testTag("tts_dismiss_error_button"),
                                    ) {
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

                        // Live speaking waveform
                        AnimatedVisibility(visible = ttsState.isSpeaking) {
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                ) {
                                    LiveWaveformView(
                                        amplitudes = animatedAmplitudes,
                                        isActive = true,
                                        modifier = Modifier.height(42.dp),
                                    )
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = "Reproduzindo em voz alta...",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                }
                            }
                        }

                        // Primary glossy gradient CTA
                        GradientPillButton(
                            text = if (ttsState.isSpeaking) {
                                stringResource(R.string.action_stop_audio)
                            } else {
                                stringResource(R.string.action_speak_now)
                            },
                            onClick = viewModel::toggleSpeak,
                            enabled = ttsState.isReady && (form.text.isNotBlank() || ttsState.isSpeaking),
                            icon = if (ttsState.isSpeaking) Icons.Rounded.Stop else Icons.Rounded.GraphicEq,
                            showTrailingArrow = !ttsState.isSpeaking,
                            testTag = "tts_play_button",
                        )

                        // Elevated secondary MP3 320kbps export pill button
                        val isSavingMp3 = ttsState.isExporting || form.isEncodingMp3
                        val canExport = ttsState.isReady && form.text.isNotBlank() && !isSavingMp3
                        val exportInteraction = remember { MutableInteractionSource() }
                        val exportPressed by exportInteraction.collectIsPressedAsState()
                        val exportScale by animateFloatAsState(
                            targetValue = if (exportPressed && canExport) 0.97f else 1f,
                            animationSpec = spring(stiffness = Spring.StiffnessMediumLow, dampingRatio = Spring.DampingRatioMediumBouncy),
                            label = "export_mp3_scale",
                        )

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .scale(exportScale)
                                .height(54.dp)
                                .clip(RoundedCornerShape(27.dp))
                                .background(
                                    if (canExport) {
                                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
                                    } else {
                                        MaterialTheme.colorScheme.surfaceContainerHigh
                                    }
                                )
                                .border(
                                    width = 1.4.dp,
                                    color = if (canExport) {
                                        MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                                    } else {
                                        MaterialTheme.colorScheme.outlineVariant
                                    },
                                    shape = RoundedCornerShape(27.dp),
                                )
                                .clickable(
                                    interactionSource = exportInteraction,
                                    indication = ripple(color = BrandBlue.copy(alpha = 0.16f)),
                                    enabled = canExport,
                                    onClick = {
                                        saveMp3Launcher.launch("voztexto_audio_${System.currentTimeMillis()}.mp3")
                                    },
                                )
                                .testTag("tts_export_mp3_button"),
                            contentAlignment = Alignment.Center,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                if (isSavingMp3) {
                                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.2.dp)
                                    Text(
                                        text = "Convertendo para MP3...",
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                } else {
                                    Box(
                                        modifier = Modifier
                                            .size(28.dp)
                                            .clip(CircleShape)
                                            .background(
                                                if (canExport) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                                            ),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Download,
                                            contentDescription = null,
                                            tint = Color.White,
                                            modifier = Modifier.size(16.dp),
                                        )
                                    }
                                    Text(
                                        text = stringResource(R.string.action_save_audio),
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        color = if (canExport) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    Surface(
                                        shape = CircleShape,
                                        color = if (canExport) {
                                            MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                                        } else {
                                            MaterialTheme.colorScheme.outlineVariant
                                        },
                                    ) {
                                        Text(
                                            text = "${form.mp3BitrateKbps} kbps",
                                            style = TabularTimeStyle.copy(
                                                fontSize = MaterialTheme.typography.labelSmall.fontSize,
                                                fontWeight = FontWeight.Bold,
                                            ),
                                            color = if (canExport) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Voice controls card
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
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        Text(
                            text = "Configurações de voz",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )

                        ExposedDropdownMenuBox(
                            expanded = voiceMenuExpanded,
                            onExpandedChange = { voiceMenuExpanded = !voiceMenuExpanded },
                        ) {
                            OutlinedTextField(
                                value = form.selectedVoice?.displayName ?: if (ttsState.isReady) {
                                    "Voz padrão do sistema"
                                } else {
                                    "Carregando vozes..."
                                },
                                onValueChange = {},
                                readOnly = true,
                                label = { Text(stringResource(R.string.tts_voice_label)) },
                                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = voiceMenuExpanded) },
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable)
                                    .testTag("tts_voice_selector"),
                            )
                            ExposedDropdownMenu(
                                expanded = voiceMenuExpanded,
                                onDismissRequest = { voiceMenuExpanded = false },
                            ) {
                                ttsState.voices.forEach { voice ->
                                    DropdownMenuItem(
                                        text = { Text(voice.displayName) },
                                        onClick = {
                                            viewModel.selectVoice(voice)
                                            voiceMenuExpanded = false
                                        },
                                    )
                                }
                            }
                        }

                        // Speed slider
                        Column {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = stringResource(R.string.tts_speed_label),
                                    style = MaterialTheme.typography.titleSmall,
                                )
                                Surface(
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                ) {
                                    Text(
                                        text = String.format(Locale.US, "%.2fx", form.speechRate),
                                        style = TabularTimeStyle,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
                                    )
                                }
                            }
                            Slider(
                                value = form.speechRate,
                                onValueChange = viewModel::updateSpeechRate,
                                valueRange = 0.5f..2.0f,
                                colors = SliderDefaults.colors(
                                    thumbColor = BrandBlue,
                                    activeTrackColor = BrandBlueDeep,
                                ),
                                modifier = Modifier.testTag("tts_speed_slider"),
                            )
                        }

                        // Pitch slider
                        Column {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = stringResource(R.string.tts_pitch_label),
                                    style = MaterialTheme.typography.titleSmall,
                                )
                                Surface(
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.secondaryContainer,
                                ) {
                                    Text(
                                        text = String.format(Locale.US, "%.2fx", form.pitch),
                                        style = TabularTimeStyle,
                                        color = MaterialTheme.colorScheme.secondary,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
                                    )
                                }
                            }
                            Slider(
                                value = form.pitch,
                                onValueChange = viewModel::updatePitch,
                                valueRange = 0.5f..1.5f,
                                colors = SliderDefaults.colors(
                                    thumbColor = BrandIndigo,
                                    activeTrackColor = BrandIndigo,
                                ),
                                modifier = Modifier.testTag("tts_pitch_slider"),
                            )
                        }
                    }
                }

                Spacer(Modifier.height(20.dp))
            }
        }
    }
}

@Composable
private fun SoftPillActionChip(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
    isDestructive: Boolean = false,
    testTag: String = "",
) {
    val bgColor = if (isDestructive) {
        MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.65f)
    } else {
        MaterialTheme.colorScheme.surfaceContainerLow
    }
    val fgColor = if (isDestructive) {
        MaterialTheme.colorScheme.error
    } else {
        MaterialTheme.colorScheme.primary
    }
    val borderColor = if (isDestructive) {
        MaterialTheme.colorScheme.error.copy(alpha = 0.28f)
    } else {
        MaterialTheme.colorScheme.outlineVariant
    }

    Box(
        modifier = Modifier
            .height(48.dp)
            .padding(vertical = 4.dp)
            .clip(CircleShape)
            .background(bgColor)
            .border(1.dp, borderColor, CircleShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp)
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
                tint = fgColor,
                modifier = Modifier.size(15.dp),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = fgColor,
                maxLines = 1,
            )
        }
    }
}
