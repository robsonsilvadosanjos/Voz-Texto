package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.audio.AudioFileHelper
import com.example.audio.PlayerState
import com.example.ui.theme.BrandBlue
import com.example.ui.theme.BrandBlueDeep
import com.example.ui.theme.BrandCyan
import com.example.ui.theme.BrandIndigo
import com.example.ui.theme.TabularTimeStyle

@Composable
fun GradientPillButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    isLoading: Boolean = false,
    icon: ImageVector? = Icons.Rounded.AutoAwesome,
    showTrailingArrow: Boolean = false,
    testTag: String = "gradient_cta_button",
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed && enabled && !isLoading) 0.97f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow, dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "cta_scale",
    )
    val elevation by animateDpAsState(
        targetValue = when {
            !enabled -> 0.dp
            isPressed -> 4.dp
            else -> 12.dp
        },
        label = "cta_elevation",
    )

    val shape = RoundedCornerShape(29.dp)
    val gradient = Brush.horizontalGradient(
        colors = if (enabled) {
            listOf(BrandBlueDeep, BrandBlue, BrandIndigo)
        } else {
            listOf(
                MaterialTheme.colorScheme.surfaceVariant,
                MaterialTheme.colorScheme.surfaceVariant,
            )
        }
    )
    val gloss = Brush.verticalGradient(
        colors = listOf(
            Color.White.copy(alpha = if (enabled) 0.22f else 0f),
            Color.Transparent,
            Color.Black.copy(alpha = if (enabled) 0.08f else 0f),
        )
    )
    val contentColor = if (enabled) Color.White else MaterialTheme.colorScheme.onSurfaceVariant

    Box(
        modifier = modifier
            .fillMaxWidth()
            .scale(scale)
            .height(58.dp)
            .shadow(
                elevation = elevation,
                shape = shape,
                ambientColor = BrandBlue.copy(alpha = 0.5f),
                spotColor = BrandIndigo.copy(alpha = 0.55f),
            )
            .clip(shape)
            .background(gradient)
            .background(gloss)
            .then(
                if (enabled) {
                    Modifier.border(
                        width = 1.dp,
                        color = Color.White.copy(alpha = 0.25f),
                        shape = shape,
                    )
                } else {
                    Modifier
                }
            )
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(color = Color.White.copy(alpha = 0.25f)),
                enabled = enabled && !isLoading,
                onClick = onClick,
            )
            .testTag(testTag),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
        ) {
            if (isLoading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    color = contentColor,
                    strokeWidth = 2.4.dp,
                )
                Spacer(Modifier.width(12.dp))
            } else if (icon != null) {
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(
                            if (enabled) Color.White.copy(alpha = 0.2f) else Color.Transparent
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = contentColor,
                        modifier = Modifier.size(18.dp),
                    )
                }
                Spacer(Modifier.width(10.dp))
            }

            Text(
                text = text,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )

            if (showTrailingArrow && enabled && !isLoading) {
                Spacer(Modifier.width(10.dp))
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                    contentDescription = null,
                    tint = contentColor.copy(alpha = 0.92f),
                    modifier = Modifier.size(19.dp),
                )
            }
        }
    }
}

@Composable
fun LiveWaveformView(
    amplitudes: List<Float>,
    isActive: Boolean,
    modifier: Modifier = Modifier,
    activeColor: Color = BrandBlue,
    accentColor: Color = BrandCyan,
) {
    val inactiveColor = MaterialTheme.colorScheme.outline
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(56.dp),
    ) {
        val count = amplitudes.size.coerceAtLeast(1)
        val totalSpacing = size.width * 0.42f
        val barWidth = ((size.width - totalSpacing) / count).coerceAtLeast(3.dp.toPx())
        val gap = if (count > 1) (size.width - barWidth * count) / (count - 1) else 0f
        val centerY = size.height / 2f

        amplitudes.forEachIndexed { idx, amp ->
            val clamped = amp.coerceIn(0.08f, 1f)
            val barHeight = (size.height * clamped).coerceAtLeast(6.dp.toPx())
            val x = idx * (barWidth + gap)
            val fraction = idx.toFloat() / count.toFloat()
            val color = if (isActive) {
                Color(
                    red = activeColor.red + (accentColor.red - activeColor.red) * fraction,
                    green = activeColor.green + (accentColor.green - activeColor.green) * fraction,
                    blue = activeColor.blue + (accentColor.blue - activeColor.blue) * fraction,
                    alpha = 0.45f + 0.55f * clamped,
                )
            } else {
                inactiveColor.copy(alpha = 0.65f)
            }
            drawRoundRect(
                color = color,
                topLeft = Offset(x, centerY - barHeight / 2f),
                size = Size(barWidth, barHeight),
                cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f),
            )
        }
    }
}

@Composable
fun AudioPreviewBar(
    playerState: PlayerState,
    onTogglePlay: () -> Unit,
    onSeek: (Long) -> Unit,
    onToggleMute: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val duration = playerState.durationMs.coerceAtLeast(1L)
    val sliderValue = (playerState.currentPositionMs.toFloat() / duration.toFloat()).coerceIn(0f, 1f)

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(
                onClick = onTogglePlay,
                modifier = Modifier.testTag("audio_preview_play_button"),
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .shadow(4.dp, CircleShape, ambientColor = BrandBlue, spotColor = BrandBlue)
                        .clip(CircleShape)
                        .background(Brush.linearGradient(listOf(BrandBlueDeep, BrandBlue, BrandCyan))),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = if (playerState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = if (playerState.isPlaying) "Pausar prévia" else "Reproduzir prévia",
                        tint = Color.White,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }

            Text(
                text = "${AudioFileHelper.formatDuration(playerState.currentPositionMs)} / ${AudioFileHelper.formatDuration(playerState.durationMs)}",
                style = TabularTimeStyle,
                color = MaterialTheme.colorScheme.onSurface,
            )

            Spacer(Modifier.width(8.dp))

            Slider(
                value = sliderValue,
                onValueChange = { fraction -> onSeek((fraction * duration).toLong()) },
                modifier = Modifier.weight(1f),
                colors = SliderDefaults.colors(
                    thumbColor = MaterialTheme.colorScheme.primary,
                    activeTrackColor = MaterialTheme.colorScheme.primary,
                    inactiveTrackColor = MaterialTheme.colorScheme.outline,
                ),
            )

            IconButton(
                onClick = onToggleMute,
                modifier = Modifier.testTag("audio_preview_mute_button"),
            ) {
                Icon(
                    imageVector = if (playerState.isMuted) {
                        Icons.AutoMirrored.Rounded.VolumeOff
                    } else {
                        Icons.AutoMirrored.Rounded.VolumeUp
                    },
                    contentDescription = if (playerState.isMuted) "Ativar som" else "Silenciar",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}

@Composable
fun SegmentedModeCard(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    testTag: String = "",
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val scale by animateFloatAsState(
        targetValue = when {
            isPressed -> 0.96f
            selected -> 1f
            else -> 0.99f
        },
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow, dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "seg_scale",
    )
    val elevation by animateDpAsState(
        targetValue = if (selected) 8.dp else 0.dp,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "seg_elevation",
    )
    val bgColor by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.surfaceContainerLow,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "seg_bg",
    )
    val iconTint by animateColorAsState(
        targetValue = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
        label = "seg_icon_tint",
    )
    val textColor by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
        label = "seg_text",
    )

    val shape = RoundedCornerShape(22.dp)
    val borderBrush = if (selected) {
        Brush.linearGradient(listOf(BrandBlue, BrandIndigo))
    } else {
        Brush.linearGradient(
            listOf(
                MaterialTheme.colorScheme.outlineVariant,
                MaterialTheme.colorScheme.outlineVariant,
            )
        )
    }

    Box(
        modifier = modifier
            .scale(scale)
            .shadow(
                elevation = elevation,
                shape = shape,
                ambientColor = BrandBlue.copy(alpha = 0.28f),
                spotColor = BrandIndigo.copy(alpha = 0.3f),
            )
            .clip(shape)
            .background(bgColor)
            .border(
                width = if (selected) 1.8.dp else 1.dp,
                brush = borderBrush,
                shape = shape,
            )
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(color = BrandBlue.copy(alpha = 0.16f)),
                onClick = onClick,
            )
            .padding(horizontal = 12.dp, vertical = 12.dp)
            .testTag(testTag),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(13.dp))
                    .background(
                        if (selected) {
                            Brush.linearGradient(listOf(BrandBlueDeep, BrandBlue, BrandIndigo))
                        } else {
                            Brush.linearGradient(
                                listOf(
                                    MaterialTheme.colorScheme.surfaceContainerHigh,
                                    MaterialTheme.colorScheme.surfaceContainerHigh,
                                )
                            )
                        }
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(21.dp),
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                    ),
                    color = textColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
fun DashedUploadBox(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 22.dp,
    content: @Composable () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.985f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label = "upload_scale",
    )
    val strokeColor by animateColorAsState(
        targetValue = if (isPressed) BrandBlue else MaterialTheme.colorScheme.primary.copy(alpha = 0.4f),
        label = "upload_stroke",
    )
    val bgColor by animateColorAsState(
        targetValue = if (isPressed) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
        } else {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.24f)
        },
        label = "upload_bg",
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .scale(scale)
            .clip(RoundedCornerShape(cornerRadius))
            .background(bgColor)
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(color = BrandBlue.copy(alpha = 0.14f)),
                onClick = onClick,
            )
            .padding(2.dp),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.matchParentSize()) {
            val radiusPx = cornerRadius.toPx()
            drawRoundRect(
                color = strokeColor,
                topLeft = Offset(3f, 3f),
                size = Size(size.width - 6f, size.height - 6f),
                cornerRadius = CornerRadius(radiusPx, radiusPx),
                style = Stroke(
                    width = 1.8.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(18f, 12f), 0f),
                ),
            )
        }
        Box(
            modifier = Modifier.padding(PaddingValues(horizontal = 20.dp, vertical = 24.dp)),
            contentAlignment = Alignment.Center,
        ) {
            content()
        }
    }
}

@Composable
fun CompactIconAction(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = MaterialTheme.colorScheme.primary,
    testTag: String = "",
) {
    Box(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(14.dp))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple(),
                onClick = onClick,
            )
            .padding(horizontal = 10.dp, vertical = 8.dp)
            .testTag(testTag),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = tint,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = tint,
            )
        }
    }
}
