package com.soundmixer.app.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MediumTopAppBar
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.soundmixer.app.R
import com.soundmixer.app.data.CustomThumbStyle
import com.soundmixer.app.data.OverlaySliderStyle
import com.soundmixer.app.overlay.resolveOverlayDarkTheme
import com.soundmixer.app.ui.MixerTab
import com.soundmixer.app.ui.MixerUiEvent
import com.soundmixer.app.ui.MixerViewModel
import com.soundmixer.app.ui.components.CustomSliderStudioDialog
import com.soundmixer.app.ui.components.GuideAndOverlaySheet
import com.soundmixer.app.ui.components.ResetConfirmDialog
import com.soundmixer.app.ui.components.ShizukuStatusBanner
import com.soundmixer.app.ui.components.UpdateAvailableDialog
import com.soundmixer.app.update.GitHubUpdateManager

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MixerMainScreen(
    viewModel: MixerViewModel,
    modifier: Modifier = Modifier,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    var overflowMenuExpanded by remember { mutableStateOf(false) }

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            val msg = when (event) {
                MixerUiEvent.ResetCompleted -> context.getString(R.string.snackbar_reset_done)
                is MixerUiEvent.ResetPartialPendingFocus -> context.getString(
                    R.string.snackbar_reset_partial_focus,
                    event.pendingCount,
                )
                is MixerUiEvent.FocusUpdated -> {
                    val res = if (event.enabled) {
                        R.string.snackbar_focus_updated_on
                    } else {
                        R.string.snackbar_focus_updated_off
                    }
                    context.getString(res, event.appLabel)
                }
                is MixerUiEvent.FocusFailed -> context.getString(
                    R.string.snackbar_focus_failed,
                    event.appLabel,
                )
                MixerUiEvent.AccessibilityAutoEnabled -> context.getString(
                    R.string.snackbar_a11y_auto_enabled,
                )
                MixerUiEvent.AccessibilityAutoRestored -> context.getString(
                    R.string.snackbar_a11y_auto_restored,
                )
                MixerUiEvent.AccessibilityAutoEnableFallback -> context.getString(
                    R.string.snackbar_a11y_auto_fallback,
                )
                is MixerUiEvent.SceneApplied -> context.getString(
                    R.string.snackbar_scene_applied,
                    event.sceneName,
                )
                is MixerUiEvent.SceneSaved -> context.getString(
                    R.string.snackbar_scene_saved,
                    event.sceneName,
                )
                is MixerUiEvent.SceneDeleted -> context.getString(
                    R.string.snackbar_scene_deleted,
                    event.sceneName,
                )
                is MixerUiEvent.UpdateUpToDate -> context.getString(
                    R.string.snackbar_update_up_to_date,
                    event.currentVersion,
                )
                is MixerUiEvent.UpdateError -> context.getString(
                    R.string.snackbar_update_error,
                    event.detail,
                )
                MixerUiEvent.CustomPhotoImported -> context.getString(
                    R.string.snackbar_custom_photo_imported,
                )
                MixerUiEvent.CustomPhotoImportFailed -> context.getString(
                    R.string.snackbar_custom_photo_failed,
                )
                MixerUiEvent.CustomDrawingSaved -> context.getString(
                    R.string.snackbar_custom_drawing_saved,
                )
                MixerUiEvent.RecipeCopied -> context.getString(
                    R.string.snackbar_recipe_copied,
                )
                is MixerUiEvent.RecipeImported -> context.getString(
                    R.string.snackbar_recipe_imported,
                    event.skinName,
                )
                MixerUiEvent.RecipeImportInvalid -> context.getString(
                    R.string.snackbar_recipe_invalid,
                )
            }
            snackbarHostState.showSnackbar(msg)
        }
    }

    val activeSkin = uiState.activeCustomSkin
    val activeConfig = activeSkin.config
    val needCustomBitmaps = uiState.selectedTab == MixerTab.SETTINGS || uiState.showCustomStudio
    val customPhoto by produceState<ImageBitmap?>(
        initialValue = null,
        needCustomBitmaps,
        activeSkin.id,
        activeConfig.photoVersion,
        activeConfig.photoEnabled,
        uiState.showCustomStudio,
    ) {
        value = if (needCustomBitmaps &&
            (activeConfig.photoEnabled || uiState.showCustomStudio)
        ) {
            viewModel.loadCustomPhotoBitmap(activeSkin.id, activeConfig.photoVersion)?.asImageBitmap()
        } else {
            null
        }
    }
    val customDrawing by produceState<ImageBitmap?>(
        initialValue = null,
        needCustomBitmaps,
        activeSkin.id,
        activeConfig.drawingVersion,
        activeConfig.drawingEnabled,
        uiState.showCustomStudio,
    ) {
        value = if (needCustomBitmaps &&
            (activeConfig.drawingEnabled || uiState.showCustomStudio)
        ) {
            viewModel.loadCustomDrawingBitmap(activeSkin.id, activeConfig.drawingVersion)?.asImageBitmap()
        } else {
            null
        }
    }
    val customThumbPhoto by produceState<ImageBitmap?>(
        initialValue = null,
        needCustomBitmaps,
        activeSkin.id,
        activeConfig.thumbStyle,
        activeConfig.thumbPhotoVersion,
        uiState.showCustomStudio,
    ) {
        value = if (needCustomBitmaps &&
            activeConfig.thumbPhotoVersion > 0L &&
            (activeConfig.effectiveThumbStyle == CustomThumbStyle.PHOTO || uiState.showCustomStudio)
        ) {
            viewModel.loadCustomThumbPhotoBitmap(activeSkin.id, activeConfig.thumbPhotoVersion)?.asImageBitmap()
        } else {
            null
        }
    }
    val customThumbDrawing by produceState<ImageBitmap?>(
        initialValue = null,
        needCustomBitmaps,
        activeSkin.id,
        activeConfig.thumbStyle,
        activeConfig.thumbDrawingVersion,
        uiState.showCustomStudio,
    ) {
        value = if (needCustomBitmaps &&
            activeConfig.thumbDrawingVersion > 0L &&
            (activeConfig.effectiveThumbStyle == CustomThumbStyle.DRAWING || uiState.showCustomStudio)
        ) {
            viewModel.loadCustomThumbDrawingBitmap(activeSkin.id, activeConfig.thumbDrawingVersion)?.asImageBitmap()
        } else {
            null
        }
    }

    if (uiState.showCustomStudio) {
        CustomSliderStudioDialog(
            skins = uiState.customSkins,
            activeSkin = activeSkin,
            customPhoto = customPhoto,
            customDrawing = customDrawing,
            customThumbPhoto = customThumbPhoto,
            customThumbDrawing = customThumbDrawing,
            darkTheme = resolveOverlayDarkTheme(uiState.overlayAppearance.themeMode),
            isAccessibilityRunning = uiState.isAccessibilityRunning,
            enableHaptics = uiState.overlayAppearance.enableHaptics,
            onSelectSkin = viewModel::onSelectCustomSkin,
            onCreateNewSkin = viewModel::onCreateCustomSkin,
            onRenameSkin = viewModel::onRenameCustomSkin,
            onImportRecipeCode = viewModel::onImportCustomSkinRecipe,
            onRecipeCopied = viewModel::onRecipeCopied,
            onDeleteSkin = viewModel::onDeleteCustomSkin,
            onUpdateConfig = viewModel::onUpdateCustomSliderConfig,
            onImportPhotoUri = viewModel::onImportCustomPhoto,
            onClearPhoto = viewModel::onClearCustomPhoto,
            onSaveDrawing = viewModel::onSaveCustomDrawing,
            onClearDrawing = viewModel::onClearCustomDrawing,
            onImportThumbPhotoUri = viewModel::onImportCustomThumbPhoto,
            onClearThumbPhoto = viewModel::onClearCustomThumbPhoto,
            onSaveThumbDrawing = viewModel::onSaveCustomThumbDrawing,
            onClearThumbDrawing = viewModel::onClearCustomThumbDrawing,
            onResetCustomConfig = viewModel::onResetCustomSliderConfig,
            onApplyAsActiveStyle = { viewModel.onSelectOverlayStyle(OverlaySliderStyle.CUSTOM) },
            onTestFloatingOverlay = viewModel::onTestFloatingOverlay,
            onDismiss = viewModel::onDismissCustomStudio,
        )
    }

    if (uiState.showResetConfirmDialog) {
        ResetConfirmDialog(
            customizedCount = uiState.customizedCount,
            focusModifiedCount = uiState.focusModifiedCount,
            onConfirm = viewModel::onConfirmResetAll,
            onDismiss = viewModel::onDismissResetDialog,
        )
    }

    if (uiState.showGuideSheet) {
        GuideAndOverlaySheet(
            onOpenShizuku = { viewModel.onOpenShizuku(context) },
            onDismiss = viewModel::onDismissGuideSheet,
        )
    }

    if (uiState.updateUiState.showDialog && uiState.updateUiState.availableRelease != null) {
        UpdateAvailableDialog(
            state = uiState.updateUiState,
            onStartDownload = { viewModel.onStartUpdateDownload(context) },
            onCancelDownload = viewModel::onCancelUpdateDownload,
            onInstallNow = { viewModel.onInstallDownloadedApk(context) },
            onOpenInBrowser = { url -> viewModel.onOpenBrowserUrl(context, url) },
            onIgnoreVersion = viewModel::onIgnoreAvailableUpdate,
            onDismiss = viewModel::onDismissUpdateDialog,
        )
    }

    val topBarTitleRes = when (uiState.selectedTab) {
        MixerTab.MIXER -> R.string.app_name
        MixerTab.LIBRARY -> R.string.tab_library
        MixerTab.SETTINGS -> R.string.tab_settings
    }
    val canReset = uiState.shizukuStatus.isReady ||
        uiState.customizedCount > 0 ||
        uiState.focusModifiedCount > 0

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .nestedScroll(scrollBehavior.nestedScrollConnection),
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            MediumTopAppBar(
                title = {
                    Text(text = stringResource(topBarTitleRes))
                },
                scrollBehavior = scrollBehavior,
                actions = {
                    if (uiState.shizukuStatus.isReady) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.85f),
                            modifier = Modifier.padding(end = 4.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(7.dp)
                                        .clip(CircleShape)
                                        .background(Color(0xFF22C55E)),
                                )
                                Spacer(Modifier.width(5.dp))
                                Text(
                                    text = stringResource(R.string.shizuku_pill_ready),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                )
                            }
                        }
                    }
                    IconButton(onClick = viewModel::onShowGuideSheet) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.HelpOutline,
                            contentDescription = stringResource(R.string.action_guide_and_overlay),
                        )
                    }
                    IconButton(onClick = viewModel::onRefresh) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = stringResource(R.string.action_refresh),
                        )
                    }
                    Box {
                        IconButton(onClick = { overflowMenuExpanded = true }) {
                            Icon(
                                imageVector = Icons.Rounded.MoreVert,
                                contentDescription = stringResource(R.string.action_more_options),
                            )
                        }
                        DropdownMenu(
                            expanded = overflowMenuExpanded,
                            onDismissRequest = { overflowMenuExpanded = false },
                        ) {
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = stringResource(R.string.action_reset_all),
                                        color = if (canReset) {
                                            MaterialTheme.colorScheme.error
                                        } else {
                                            MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
                                        },
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Rounded.RestartAlt,
                                        contentDescription = null,
                                        tint = if (canReset) {
                                            MaterialTheme.colorScheme.error
                                        } else {
                                            MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
                                        },
                                    )
                                },
                                enabled = canReset,
                                onClick = {
                                    overflowMenuExpanded = false
                                    viewModel.onShowResetDialog()
                                },
                            )
                        }
                    }
                },
            )
        },
        bottomBar = {
            NavigationBar {
                NavigationBarItem(
                    selected = uiState.selectedTab == MixerTab.MIXER,
                    onClick = { viewModel.onSelectTab(MixerTab.MIXER) },
                    icon = {
                        BadgedBox(
                            badge = {
                                if (uiState.activeApps.isNotEmpty()) {
                                    Badge { Text(uiState.activeApps.size.toString()) }
                                }
                            },
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Tune,
                                contentDescription = stringResource(R.string.tab_mixer),
                            )
                        }
                    },
                    label = { Text(stringResource(R.string.tab_mixer)) },
                )
                NavigationBarItem(
                    selected = uiState.selectedTab == MixerTab.LIBRARY,
                    onClick = { viewModel.onSelectTab(MixerTab.LIBRARY) },
                    icon = {
                        BadgedBox(
                            badge = {
                                if (uiState.customizedCount > 0) {
                                    Badge { Text(uiState.customizedCount.toString()) }
                                }
                            },
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Apps,
                                contentDescription = stringResource(R.string.tab_library),
                            )
                        }
                    },
                    label = { Text(stringResource(R.string.tab_library)) },
                )
                NavigationBarItem(
                    selected = uiState.selectedTab == MixerTab.SETTINGS,
                    onClick = { viewModel.onSelectTab(MixerTab.SETTINGS) },
                    icon = {
                        BadgedBox(
                            badge = {
                                if (uiState.updateUiState.availableRelease != null) {
                                    Badge(containerColor = MaterialTheme.colorScheme.error)
                                } else if (uiState.isSidebarActive) {
                                    Badge()
                                }
                            },
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Settings,
                                contentDescription = stringResource(R.string.tab_settings),
                            )
                        }
                    },
                    label = { Text(stringResource(R.string.tab_settings)) },
                )
            }
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            AnimatedVisibility(visible = !uiState.shizukuStatus.isReady) {
                ShizukuStatusBanner(
                    status = uiState.shizukuStatus,
                    onRequestPermission = viewModel::onRequestShizukuPermission,
                    onOpenShizuku = { viewModel.onOpenShizuku(context) },
                    onReconnect = viewModel::onRefresh,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                )
            }

            Crossfade(
                targetState = uiState.selectedTab,
                animationSpec = tween(durationMillis = 180),
                label = "main_tab_crossfade",
                modifier = Modifier.weight(1f),
            ) { tab ->
                when (tab) {
                    MixerTab.MIXER -> ActiveMixerTab(
                        uiState = uiState,
                        loadIcon = viewModel::loadAppIcon,
                        loadAccentColor = viewModel::loadAppAccentColor,
                        onToggleSidebarMasterSwitch = { enabled ->
                            viewModel.onToggleSidebarMasterSwitch(context, enabled)
                        },
                        onOpenBatterySettings = {
                            viewModel.onOpenBatteryOptimizationSettings(context)
                        },
                        onToggleSystemVolumeExpanded = viewModel::onToggleSystemVolumeExpanded,
                        onSetSystemStreamVolume = viewModel::onSetSystemStreamVolume,
                        onPreviewAppVolume = viewModel::onPreviewAppVolume,
                        onCommitAppVolume = viewModel::onCommitAppVolume,
                        onToggleMute = viewModel::onToggleMute,
                        onSetIgnoreAudioFocus = viewModel::onSetIgnoreAudioFocus,
                        onToggleDynamicsFallback = viewModel::onToggleDynamicsFallback,
                        onSetAppSliderStyleRef = viewModel::onSetAppSliderStyleRef,
                        onOpenCustomStudio = viewModel::onOpenCustomStudio,
                        onResetSingleApp = viewModel::onResetSingleApp,
                        onApplyScene = viewModel::onApplyScene,
                        onSaveCurrentAsScene = viewModel::onSaveCurrentAsScene,
                        onDeleteCustomScene = viewModel::onDeleteCustomScene,
                        onOpenGuide = viewModel::onShowGuideSheet,
                    )

                    MixerTab.LIBRARY -> AppLibraryTab(
                        uiState = uiState,
                        loadIcon = viewModel::loadAppIcon,
                        loadAccentColor = viewModel::loadAppAccentColor,
                        onSearchQueryChanged = viewModel::onSearchQueryChanged,
                        onToggleOnlyCustomized = viewModel::onToggleOnlyCustomized,
                        onToggleShowSystemApps = viewModel::onToggleShowSystemApps,
                        onPreviewAppVolume = viewModel::onPreviewAppVolume,
                        onCommitAppVolume = viewModel::onCommitAppVolume,
                        onToggleMute = viewModel::onToggleMute,
                        onSetIgnoreAudioFocus = viewModel::onSetIgnoreAudioFocus,
                        onToggleDynamicsFallback = viewModel::onToggleDynamicsFallback,
                        onSetAppSliderStyleRef = viewModel::onSetAppSliderStyleRef,
                        onOpenCustomStudio = viewModel::onOpenCustomStudio,
                        onResetSingleApp = viewModel::onResetSingleApp,
                    )

                    MixerTab.SETTINGS -> SettingsTab(
                        uiState = uiState,
                        customPhoto = customPhoto,
                        customDrawing = customDrawing,
                        customThumbPhoto = customThumbPhoto,
                        customThumbDrawing = customThumbDrawing,
                        onToggleVolumeKeyOverlay = viewModel::onToggleVolumeKeyOverlay,
                        onToggleVolumeKeyForegroundApp = viewModel::onToggleVolumeKeyForegroundApp,
                        onSelectOverlayStyle = viewModel::onSelectOverlayStyle,
                        onOpenCustomStudio = viewModel::onOpenCustomStudio,
                        onSelectOverlaySide = viewModel::onSelectOverlaySide,
                        onChangeOverlayVerticalPercent = viewModel::onChangeOverlayVerticalPercent,
                        onSelectOverlayThemeMode = viewModel::onSelectOverlayThemeMode,
                        onSelectAppThemeMode = viewModel::onSelectAppThemeMode,
                        onSelectOverlayAccentPreset = viewModel::onSelectOverlayAccentPreset,
                        onToggleUseAppIconAccent = viewModel::onToggleUseAppIconAccent,
                        onToggleEnableHaptics = viewModel::onToggleEnableHaptics,
                        onSelectOverlayAutoDismissMs = viewModel::onSelectOverlayAutoDismissMs,
                        onToggleExcludeFromRecents = viewModel::onToggleExcludeFromRecents,
                        onOpenBatterySettings = {
                            viewModel.onOpenBatteryOptimizationSettings(context)
                        },
                        onToggleAutoCheckUpdates = viewModel::onToggleAutoCheckUpdates,
                        onCheckUpdatesManual = viewModel::onCheckUpdatesManual,
                        onOpenAvailableUpdateDialog = viewModel::onOpenAvailableUpdateDialog,
                        onOpenGitHubRepo = { viewModel.onOpenBrowserUrl(context, GitHubUpdateManager.repoHtmlUrl) },
                        onAutoEnableAccessibility = { viewModel.onAutoEnableAccessibility(context) },
                        onTestFloatingOverlay = viewModel::onTestFloatingOverlay,
                        onOpenAccessibilitySettings = { viewModel.onOpenAccessibilitySettings(context) },
                        onShowResetDialog = viewModel::onShowResetDialog,
                    )
                }
            }
        }
    }
}
