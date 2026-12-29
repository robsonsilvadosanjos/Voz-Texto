package com.example.ui

import android.app.Application
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.R
import com.example.core.AppContainer
import com.example.ui.screens.DetailScreen
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SpeakScreen
import com.example.ui.screens.TranscribeScreen
import com.example.ui.theme.BrandBlue
import com.example.ui.theme.BrandBlueDeep
import com.example.ui.theme.BrandIndigo
import com.example.ui.viewmodel.DetailViewModel
import com.example.ui.viewmodel.HistoryViewModel
import com.example.ui.viewmodel.SettingsViewModel
import com.example.ui.viewmodel.SpeakViewModel
import com.example.ui.viewmodel.TranscribeViewModel
import com.example.ui.viewmodel.VozTextoViewModelFactory
import kotlinx.coroutines.launch

enum class AppTab(
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String,
) {
    TRANSCRIBE(R.string.nav_transcribe, Icons.Rounded.Mic, Icons.Outlined.Mic, "nav_transcribe"),
    SPEAK(R.string.nav_speak, Icons.AutoMirrored.Rounded.VolumeUp, Icons.AutoMirrored.Outlined.VolumeUp, "nav_speak"),
    HISTORY(R.string.nav_history, Icons.Rounded.History, Icons.Outlined.History, "nav_history"),
    SETTINGS(R.string.nav_settings, Icons.Rounded.Settings, Icons.Outlined.Settings, "nav_settings"),
}

@Composable
fun VozTextoApp(
    container: AppContainer,
    modifier: Modifier = Modifier,
    darkTheme: Boolean = isSystemInDarkTheme(),
) {
    val application = LocalContext.current.applicationContext as Application
    val baseFactory = remember(container) { VozTextoViewModelFactory(application, container) }

    val transcribeViewModel: TranscribeViewModel = viewModel(factory = baseFactory)
    val speakViewModel: SpeakViewModel = viewModel(factory = baseFactory)
    val historyViewModel: HistoryViewModel = viewModel(factory = baseFactory)
    val settingsViewModel: SettingsViewModel = viewModel(factory = baseFactory)

    var activeTab by remember { mutableStateOf(AppTab.TRANSCRIBE) }
    var activeDetailId by remember { mutableStateOf<Long?>(null) }

    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    val showMessage: (String) -> Unit = { msg ->
        scope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(msg)
        }
    }

    val openDetail: (Long) -> Unit = { id ->
        activeDetailId = id
    }

    // All top-level screens & detail screen share vibrant blue-indigo headers
    val view = LocalView.current
    SideEffect {
        val window = (view.context as? android.app.Activity)?.window ?: return@SideEffect
        WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = false
        WindowCompat.getInsetsController(window, view).isAppearanceLightNavigationBars = !darkTheme
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        val detailId = activeDetailId
        if (detailId != null) {
            val detailFactory = remember(container, detailId) {
                VozTextoViewModelFactory(application, container, detailRecordId = detailId)
            }
            val detailViewModel: DetailViewModel = viewModel(
                key = "detail_$detailId",
                factory = detailFactory,
            )
            Scaffold(
                snackbarHost = { SnackbarHost(snackbarHostState) },
                contentWindowInsets = WindowInsets(0, 0, 0, 0),
            ) { innerPadding ->
                DetailScreen(
                    viewModel = detailViewModel,
                    onBack = { activeDetailId = null },
                    onListenInTts = { textToSpeak ->
                        speakViewModel.preloadText(textToSpeak)
                        activeDetailId = null
                        activeTab = AppTab.SPEAK
                    },
                    onShowMessage = showMessage,
                    modifier = Modifier.padding(innerPadding),
                )
            }
        } else if (useRail) {
            Scaffold(
                snackbarHost = { SnackbarHost(snackbarHostState) },
                contentWindowInsets = WindowInsets(0, 0, 0, 0),
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                ) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier
                            .fillMaxHeight()
                            .width(88.dp),
                    ) {
                        Spacer(Modifier.weight(1f))
                        Column(
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.padding(horizontal = 8.dp),
                        ) {
                            AppTab.entries.forEach { tab ->
                                StyledRailNavButton(
                                    tab = tab,
                                    selected = activeTab == tab,
                                    onClick = { activeTab = tab },
                                )
                            }
                        }
                        Spacer(Modifier.weight(1f))
                    }
                    Box(modifier = Modifier.weight(1f)) {
                        when (activeTab) {
                            AppTab.TRANSCRIBE -> TranscribeScreen(
                                viewModel = transcribeViewModel,
                                onOpenRecord = openDetail,
                                onShowMessage = showMessage,
                            )
                            AppTab.SPEAK -> SpeakScreen(
                                viewModel = speakViewModel,
                                onShowMessage = showMessage,
                            )
                            AppTab.HISTORY -> HistoryScreen(
                                viewModel = historyViewModel,
                                onOpenRecord = openDetail,
                                onGoToTranscribe = { activeTab = AppTab.TRANSCRIBE },
                            )
                            AppTab.SETTINGS -> SettingsScreen(
                                viewModel = settingsViewModel,
                                onShowMessage = showMessage,
                            )
                        }
                    }
                }
            }
        } else {
            Scaffold(
                containerColor = MaterialTheme.colorScheme.background,
                snackbarHost = { SnackbarHost(snackbarHostState) },
                contentWindowInsets = WindowInsets(0, 0, 0, 0),
                bottomBar = {
                    FloatingBottomNavDock(
                        activeTab = activeTab,
                        onSelectTab = { activeTab = it },
                    )
                },
            ) { innerPadding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                ) {
                    when (activeTab) {
                        AppTab.TRANSCRIBE -> TranscribeScreen(
                            viewModel = transcribeViewModel,
                            onOpenRecord = openDetail,
                            onShowMessage = showMessage,
                        )
                        AppTab.SPEAK -> SpeakScreen(
                            viewModel = speakViewModel,
                            onShowMessage = showMessage,
                        )
                        AppTab.HISTORY -> HistoryScreen(
                            viewModel = historyViewModel,
                            onOpenRecord = openDetail,
                            onGoToTranscribe = { activeTab = AppTab.TRANSCRIBE },
                        )
                        AppTab.SETTINGS -> SettingsScreen(
                            viewModel = settingsViewModel,
                            onShowMessage = showMessage,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FloatingBottomNavDock(
    activeTab: AppTab,
    onSelectTab: (AppTab) -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.background)
            .navigationBarsPadding()
            .padding(horizontal = 12.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 520.dp)
                .shadow(
                    elevation = 14.dp,
                    shape = RoundedCornerShape(28.dp),
                    ambientColor = BrandBlue.copy(alpha = 0.22f),
                    spotColor = BrandIndigo.copy(alpha = 0.24f),
                ),
            shape = RoundedCornerShape(28.dp),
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
                AppTab.entries.forEach { tab ->
                    StyledDockTabButton(
                        tab = tab,
                        selected = activeTab == tab,
                        onClick = { onSelectTab(tab) },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

@Composable
private fun StyledDockTabButton(
    tab: AppTab,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.94f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow, dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "dock_tab_scale",
    )
    val elevation by animateDpAsState(
        targetValue = if (selected) 8.dp else 0.dp,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "dock_tab_elev",
    )
    val contentColor by animateColorAsState(
        targetValue = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
        label = "dock_tab_fg",
    )
    val shape = RoundedCornerShape(22.dp)
    val bgBrush = if (selected) {
        Brush.horizontalGradient(listOf(BrandBlueDeep, BrandBlue, BrandIndigo))
    } else {
        Brush.horizontalGradient(listOf(Color.Transparent, Color.Transparent))
    }

    Box(
        modifier = modifier
            .height(58.dp)
            .scale(scale)
            .shadow(
                elevation = elevation,
                shape = shape,
                ambientColor = BrandBlue.copy(alpha = 0.45f),
                spotColor = BrandIndigo.copy(alpha = 0.45f),
            )
            .clip(shape)
            .background(bgBrush)
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(
                    color = if (selected) Color.White.copy(alpha = 0.24f) else BrandBlue.copy(alpha = 0.14f)
                ),
                onClick = onClick,
            )
            .testTag(tab.testTag),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Icon(
                imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                contentDescription = stringResource(tab.labelRes),
                tint = contentColor,
                modifier = Modifier.size(22.dp),
            )
            Text(
                text = stringResource(tab.labelRes),
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                ),
                color = contentColor,
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}

@Composable
private fun StyledRailNavButton(
    tab: AppTab,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val contentColor by animateColorAsState(
        targetValue = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
        label = "rail_fg",
    )
    val shape = RoundedCornerShape(18.dp)
    val bgBrush = if (selected) {
        Brush.verticalGradient(listOf(BrandBlueDeep, BrandBlue, BrandIndigo))
    } else {
        Brush.verticalGradient(listOf(Color.Transparent, Color.Transparent))
    }

    Box(
        modifier = Modifier
            .width(72.dp)
            .height(64.dp)
            .shadow(
                elevation = if (selected) 8.dp else 0.dp,
                shape = shape,
                ambientColor = BrandBlue.copy(alpha = 0.4f),
                spotColor = BrandIndigo.copy(alpha = 0.4f),
            )
            .clip(shape)
            .background(bgBrush)
            .clickable(onClick = onClick)
            .testTag(tab.testTag),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Icon(
                imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                contentDescription = stringResource(tab.labelRes),
                tint = contentColor,
                modifier = Modifier.size(22.dp),
            )
            Text(
                text = stringResource(tab.labelRes),
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                ),
                color = contentColor,
                maxLines = 1,
            )
        }
    }
}
