package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.navigationBarsPadding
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
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Summarize
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.audio.AudioFileHelper
import com.example.data.model.SpeakerSegment
import com.example.data.model.TranscriptionRecord
import com.example.ui.components.GradientPillButton
import com.example.ui.theme.BrandBlue
import com.example.ui.theme.BrandBlueDeep
import com.example.ui.theme.BrandIndigo
import com.example.ui.theme.SpeakerColors
import com.example.ui.theme.TabularTimeStyle
import com.example.ui.viewmodel.DetailViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private enum class DetailTab(val label: String, val icon: ImageVector) {
    SPEAKERS("Locutores", Icons.Rounded.Groups),
    TEXT("Texto", Icons.Rounded.Description),
    SUMMARY("Resumo", Icons.Rounded.Summarize),
}

@Composable
fun DetailScreen(
    viewModel: DetailViewModel,
    onBack: () -> Unit,
    onListenInTts: (String) -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val record = state.record

    val copiedNotice = stringResource(R.string.detail_copied_notice)
    var selectedTab by remember { mutableStateOf(DetailTab.SPEAKERS) }
    var editableTitle by rememberSaveable { mutableStateOf("") }
    var editableText by rememberSaveable { mutableStateOf("") }
    var initializedForId by rememberSaveable { mutableLongStateOf(-1L) }
    var showDeleteDialog by remember { mutableStateOf(false) }

    LaunchedEffect(record?.id) {
        if (record != null && record.id != initializedForId) {
            editableTitle = record.title
            editableText = record.fullText
            selectedTab = when {
                record.sourceType.isTts -> DetailTab.TEXT
                record.segments.size > 1 -> DetailTab.SPEAKERS
                record.summary.isNotBlank() -> DetailTab.SPEAKERS
                else -> DetailTab.TEXT
            }
            initializedForId = record.id
        }
    }

    LaunchedEffect(state.notice) {
        state.notice?.let {
            onShowMessage(it)
            viewModel.clearNotice()
        }
    }

    LaunchedEffect(state.error) {
        state.error?.let {
            onShowMessage(it)
            viewModel.clearNotice()
        }
    }

    val exportTxtLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/plain"),
    ) { uri ->
        val rec = record ?: return@rememberLauncherForActivityResult
        if (uri != null) {
            scope.launch {
                val content = AudioFileHelper.buildExportText(
                    rec.copy(title = editableTitle.ifBlank { rec.title }, fullText = editableText.ifBlank { rec.fullText })
                )
                val result = withContext(Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.openOutputStream(uri)?.use { out ->
                            out.write(content.toByteArray(Charsets.UTF_8))
                        } ?: throw IllegalStateException("Não foi possível salvar o arquivo.")
                    }
                }
                result.fold(
                    onSuccess = { onShowMessage("Arquivo .TXT exportado com sucesso!") },
                    onFailure = { err -> onShowMessage(err.localizedMessage ?: "Falha ao exportar.") },
                )
            }
        }
    }

    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = { Text(stringResource(R.string.delete_confirm_title)) },
            text = { Text(stringResource(R.string.delete_confirm_body)) },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteDialog = false
                        viewModel.deleteRecord(onBack)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    shape = RoundedCornerShape(14.dp),
                ) {
                    Text(stringResource(R.string.action_delete))
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        // Gradient top header matching the unified VozTexto identity
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(Brush.linearGradient(listOf(BrandBlueDeep, BrandBlue, BrandIndigo))),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = Color.White.copy(alpha = 0.18f),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.28f)),
                    ) {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier.testTag("detail_back_button"),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = stringResource(R.string.action_back),
                                tint = Color.White,
                            )
                        }
                    }

                    Text(
                        text = record?.title ?: "Detalhes",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )

                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = Color.White.copy(alpha = 0.18f),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.28f)),
                    ) {
                        IconButton(
                            onClick = { showDeleteDialog = true },
                            enabled = record != null,
                            modifier = Modifier.testTag("detail_delete_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = stringResource(R.string.action_delete),
                                tint = Color.White,
                            )
                        }
                    }
                }

                if (record != null) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        HeaderMetaPill(text = record.sourceType.displayLabel)
                        HeaderMetaPill(text = record.detectedLanguage, icon = Icons.Rounded.Translate)
                        if (record.durationMs > 0L) {
                            HeaderMetaPill(
                                text = AudioFileHelper.formatDuration(record.durationMs),
                                icon = Icons.Rounded.Schedule,
                            )
                        }
                    }
                }
            }
        }

        if (record == null) {
            Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        } else {
            val speakerColorMap = remember(record.segments) {
                val map = mutableMapOf<String, Color>()
                record.segments.forEach { seg ->
                    if (!map.containsKey(seg.speaker)) {
                        map[seg.speaker] = SpeakerColors[map.size % SpeakerColors.size]
                    }
                }
                map
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 640.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    // Elevated pill-track segmented sub-tabs
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(4.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            DetailTab.entries.forEach { tab ->
                                val selected = selectedTab == tab
                                val elev by animateDpAsState(if (selected) 4.dp else 0.dp, label = "dt_elev")
                                val bgColor by animateColorAsState(
                                    if (selected) MaterialTheme.colorScheme.surface else Color.Transparent,
                                    label = "dt_bg",
                                )
                                val fgColor by animateColorAsState(
                                    if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    label = "dt_fg",
                                )
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .shadow(elev, RoundedCornerShape(16.dp), ambientColor = BrandBlue.copy(alpha = 0.25f))
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(bgColor)
                                        .clickable { selectedTab = tab }
                                        .testTag("detail_tab_${tab.name.lowercase()}"),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                                    ) {
                                        Icon(
                                            imageVector = tab.icon,
                                            contentDescription = null,
                                            tint = fgColor,
                                            modifier = Modifier.size(16.dp),
                                        )
                                        Text(
                                            text = tab.label,
                                            style = MaterialTheme.typography.labelLarge.copy(
                                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                            ),
                                            color = fgColor,
                                        )
                                    }
                                }
                            }
                        }
                    }

                    AnimatedContent(
                        targetState = selectedTab,
                        transitionSpec = { fadeIn() togetherWith fadeOut() },
                        label = "detail_tab_body",
                    ) { tab ->
                        when (tab) {
                            DetailTab.SPEAKERS -> SpeakersTabBody(
                                segments = record.segments,
                                fallbackText = record.fullText,
                                colorMap = speakerColorMap,
                            )

                            DetailTab.TEXT -> EditableTextTabBody(
                                title = editableTitle,
                                text = editableText,
                                onTitleChange = { editableTitle = it },
                                onTextChange = { editableText = it },
                                onSave = { viewModel.saveEdits(editableTitle, editableText) },
                            )

                            DetailTab.SUMMARY -> SummaryTabBody(
                                record = record,
                                isSummarizing = state.isSummarizing,
                                onGenerateSummary = {
                                    viewModel.regenerateSummary(editableText.ifBlank { record.fullText })
                                },
                            )
                        }
                    }

                    Spacer(Modifier.height(8.dp))
                }
            }

            // Floating rounded bottom action dock
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.background)
                    .navigationBarsPadding()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                contentAlignment = Alignment.Center,
            ) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 520.dp)
                        .shadow(
                            elevation = 12.dp,
                            shape = RoundedCornerShape(26.dp),
                            ambientColor = BrandBlue.copy(alpha = 0.2f),
                            spotColor = BrandIndigo.copy(alpha = 0.22f),
                        ),
                    shape = RoundedCornerShape(26.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 6.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        BottomToolAction(
                            icon = Icons.Rounded.ContentCopy,
                            label = stringResource(R.string.action_copy),
                            testTag = "detail_copy_button",
                            modifier = Modifier.weight(1f),
                            onClick = {
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                cm?.setPrimaryClip(ClipData.newPlainText(record.title, editableText.ifBlank { record.fullText }))
                                onShowMessage(copiedNotice)
                            },
                        )
                        BottomToolAction(
                            icon = Icons.Rounded.Download,
                            label = ".TXT",
                            testTag = "detail_export_txt_button",
                            modifier = Modifier.weight(1f),
                            onClick = {
                                val safeName = editableTitle.ifBlank { "transcricao" }
                                    .replace(Regex("[^a-zA-Z0-9_-]"), "_")
                                    .take(30)
                                exportTxtLauncher.launch("${safeName}.txt")
                            },
                        )
                        BottomToolAction(
                            icon = Icons.Rounded.Share,
                            label = stringResource(R.string.action_share),
                            testTag = "detail_share_button",
                            modifier = Modifier.weight(1f),
                            onClick = {
                                val shareText = AudioFileHelper.buildExportText(
                                    record.copy(
                                        title = editableTitle.ifBlank { record.title },
                                        fullText = editableText.ifBlank { record.fullText },
                                    )
                                )
                                val intent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_SUBJECT, record.title)
                                    putExtra(Intent.EXTRA_TEXT, shareText)
                                }
                                runCatching {
                                    context.startActivity(Intent.createChooser(intent, "Compartilhar transcrição"))
                                }.onFailure {
                                    onShowMessage("Nenhum app disponível para compartilhar.")
                                }
                            },
                        )
                        BottomToolAction(
                            icon = Icons.AutoMirrored.Rounded.VolumeUp,
                            label = stringResource(R.string.action_listen),
                            testTag = "detail_listen_button",
                            highlighted = true,
                            modifier = Modifier.weight(1f),
                            onClick = { onListenInTts(editableText.ifBlank { record.fullText }) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HeaderMetaPill(
    text: String,
    icon: ImageVector? = null,
) {
    Surface(
        shape = CircleShape,
        color = Color.White.copy(alpha = 0.18f),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.24f)),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            if (icon != null) {
                Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(12.dp))
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = Color.White,
            )
        }
    }
}

@Composable
private fun SpeakersTabBody(
    segments: List<SpeakerSegment>,
    fallbackText: String,
    colorMap: Map<String, Color>,
) {
    val displaySegments = if (segments.isNotEmpty()) {
        segments
    } else {
        listOf(SpeakerSegment("Locutor 1", "00:00", fallbackText))
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        displaySegments.forEach { seg ->
            val accent = colorMap[seg.speaker] ?: BrandBlue
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = 2.dp,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(CircleShape)
                                    .background(accent.copy(alpha = 0.14f))
                                    .border(1.dp, accent.copy(alpha = 0.35f), CircleShape),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = seg.speaker.take(1).uppercase(),
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                    color = accent,
                                )
                            }
                            Text(
                                text = seg.speaker,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = accent,
                            )
                        }

                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surfaceContainer,
                        ) {
                            Text(
                                text = seg.timestamp,
                                style = TabularTimeStyle.copy(fontSize = MaterialTheme.typography.labelSmall.fontSize),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
                            )
                        }
                    }

                    Text(
                        text = seg.text,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        }
    }
}

@Composable
private fun EditableTextTabBody(
    title: String,
    text: String,
    onTitleChange: (String) -> Unit,
    onTextChange: (String) -> Unit,
    onSave: () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 2.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            OutlinedTextField(
                value = title,
                onValueChange = onTitleChange,
                label = { Text("Título") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().testTag("detail_title_input"),
            )

            OutlinedTextField(
                value = text,
                onValueChange = onTextChange,
                label = { Text("Transcrição completa (editável)") },
                minLines = 8,
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                ),
                modifier = Modifier.fillMaxWidth().testTag("detail_text_editor"),
            )

            GradientPillButton(
                text = stringResource(R.string.action_save_changes),
                onClick = onSave,
                icon = Icons.Rounded.Check,
                testTag = "detail_save_edits_button",
            )
        }
    }
}

@Composable
private fun SummaryTabBody(
    record: TranscriptionRecord,
    isSummarizing: Boolean,
    onGenerateSummary: () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 2.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .shadow(6.dp, RoundedCornerShape(12.dp), ambientColor = BrandBlue, spotColor = BrandIndigo)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Brush.linearGradient(listOf(BrandBlue, BrandIndigo))),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(20.dp),
                    )
                }
                Text(
                    text = "Resumo inteligente",
                    style = MaterialTheme.typography.titleMedium,
                )
            }

            if (record.summary.isBlank()) {
                Text(
                    text = stringResource(R.string.detail_no_summary),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                Text(
                    text = record.summary,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }

            if (record.keyPoints.isNotEmpty()) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Text(
                    text = stringResource(R.string.detail_key_points),
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.primary,
                )
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    record.keyPoints.forEach { point ->
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.Top,
                        ) {
                            Box(
                                modifier = Modifier
                                    .padding(top = 7.dp)
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(Brush.linearGradient(listOf(BrandBlue, BrandIndigo))),
                            )
                            Text(
                                text = point,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }

            GradientPillButton(
                text = if (isSummarizing) {
                    "Gerando resumo com IA..."
                } else if (record.summary.isBlank()) {
                    stringResource(R.string.detail_generate_summary)
                } else {
                    "Atualizar resumo com IA"
                },
                onClick = onGenerateSummary,
                isLoading = isSummarizing,
                icon = Icons.Rounded.AutoAwesome,
                testTag = "detail_generate_summary_button",
            )
        }
    }
}

@Composable
private fun BottomToolAction(
    icon: ImageVector,
    label: String,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    highlighted: Boolean = false,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.93f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow, dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "detail_tool_scale",
    )
    val shape = RoundedCornerShape(20.dp)
    val tint = if (highlighted) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
    val bgBrush = if (highlighted) {
        Brush.horizontalGradient(listOf(BrandBlueDeep, BrandBlue, BrandIndigo))
    } else {
        Brush.horizontalGradient(listOf(Color.Transparent, Color.Transparent))
    }

    Column(
        modifier = modifier
            .height(56.dp)
            .scale(scale)
            .shadow(
                elevation = if (highlighted) 6.dp else 0.dp,
                shape = shape,
                ambientColor = BrandBlue.copy(alpha = 0.4f),
                spotColor = BrandIndigo.copy(alpha = 0.4f),
            )
            .clip(shape)
            .background(bgBrush)
            .clickable(
                interactionSource = interaction,
                indication = ripple(
                    color = if (highlighted) Color.White.copy(alpha = 0.25f) else BrandBlue.copy(alpha = 0.14f)
                ),
                onClick = onClick,
            )
            .padding(horizontal = 6.dp)
            .testTag(testTag),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = tint,
            modifier = Modifier.size(20.dp),
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = if (highlighted) FontWeight.Bold else FontWeight.Medium,
            ),
            color = tint,
            maxLines = 1,
        )
    }
}
