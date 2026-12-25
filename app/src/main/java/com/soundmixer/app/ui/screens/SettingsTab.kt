package com.soundmixer.app.ui.screens

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.LinearEasing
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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BatteryAlert
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.VerticalAlignCenter
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.soundmixer.app.BuildConfig
import com.soundmixer.app.R
import com.soundmixer.app.audio.SystemAudioStream
import com.soundmixer.app.data.AppThemeMode
import com.soundmixer.app.data.CustomSliderConfig
import com.soundmixer.app.data.OverlayAccentPreset
import com.soundmixer.app.data.OverlayAppearanceConfig
import com.soundmixer.app.data.OverlayEdgeSide
import com.soundmixer.app.data.OverlaySliderStyle
import com.soundmixer.app.data.OverlayThemeMode
import com.soundmixer.app.overlay.RollingPercentBubble
import com.soundmixer.app.overlay.StyledVerticalFader
import com.soundmixer.app.overlay.dynamicStreamIcon
import com.soundmixer.app.overlay.resolveOverlayAccentPair
import com.soundmixer.app.overlay.resolveOverlayDarkTheme
import com.soundmixer.app.ui.MixerUiState
import com.soundmixer.app.ui.components.OptionSwitchRow
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Dedicated Settings tab (bottom right, alongside Mixer & Apps):
 * 1) Accessibility Sidebar service controls
 * 2) Interactive Live Slider Playground + Theme/Accent Palette + Animated 13-Style Visual Gallery
 * 3) Phone Silhouette Position Diagram + Left/Right & Vertical Position Slider
 * 4) Tactile & Background Protection toggles (App-Icon Color, Haptics, Foreground Mode, Recents)
 * 5) Danger Zone: One-Tap Safe Reset All
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsTab(
    uiState: MixerUiState,
    customPhoto: ImageBitmap?,
    customDrawing: ImageBitmap?,
    customThumbPhoto: ImageBitmap?,
    customThumbDrawing: ImageBitmap?,
    onToggleVolumeKeyOverlay: (Boolean) -> Unit,
    onToggleVolumeKeyForegroundApp: (Boolean) -> Unit,
    onSelectOverlayStyle: (OverlaySliderStyle) -> Unit,
    onOpenCustomStudio: () -> Unit,
    onSelectOverlaySide: (OverlayEdgeSide) -> Unit,
    onChangeOverlayVerticalPercent: (Int) -> Unit,
    onSelectOverlayThemeMode: (OverlayThemeMode) -> Unit,
    onSelectAppThemeMode: (AppThemeMode) -> Unit,
    onSelectOverlayAccentPreset: (OverlayAccentPreset) -> Unit,
    onToggleUseAppIconAccent: (Boolean) -> Unit,
    onToggleEnableHaptics: (Boolean) -> Unit,
    onSelectOverlayAutoDismissMs: (Long) -> Unit,
    onToggleExcludeFromRecents: (Boolean) -> Unit,
    onOpenBatterySettings: () -> Unit,
    onToggleAutoCheckUpdates: (Boolean) -> Unit,
    onCheckUpdatesManual: () -> Unit,
    onOpenAvailableUpdateDialog: () -> Unit,
    onOpenGitHubRepo: () -> Unit,
    onAutoEnableAccessibility: () -> Unit,
    onTestFloatingOverlay: () -> Unit,
    onOpenAccessibilitySettings: () -> Unit,
    onShowResetDialog: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val appearance = uiState.overlayAppearance
    val previewDark = resolveOverlayDarkTheme(appearance.themeMode)
    val useCustomAccent = appearance.accentPreset != OverlayAccentPreset.WALLPAPER
    val (accentPrimary, accentSecondary) = resolveOverlayAccentPair(
        preset = appearance.accentPreset,
        darkTheme = previewDark,
    )

    var verticalPosSlider by remember {
        mutableFloatStateOf(appearance.clampedVerticalPercent.toFloat())
    }
    LaunchedEffect(appearance.clampedVerticalPercent) {
        verticalPosSlider = appearance.clampedVerticalPercent.toFloat()
    }

    LazyColumn(
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = modifier.fillMaxSize(),
    ) {
        // 1. Accessibility Floating Sidebar Status & Controls (20dp unified card)
        item(key = "overlay_service_card") {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Tune,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.size(20.dp),
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.overlay_card_title),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                            )
                        }
                        if (uiState.isAccessibilityRunning) {
                            Switch(
                                checked = uiState.isVolumeKeyOverlayEnabled,
                                onCheckedChange = onToggleVolumeKeyOverlay,
                            )
                        } else if (uiState.canAutoEnableAccessibility) {
                            FilledTonalButton(
                                onClick = onAutoEnableAccessibility,
                                enabled = !uiState.isAutoEnablingAccessibility,
                                shape = RoundedCornerShape(12.dp),
                            ) {
                                if (uiState.isAutoEnablingAccessibility) {
                                    CircularProgressIndicator(
                                        strokeWidth = 2.dp,
                                        modifier = Modifier.size(14.dp),
                                    )
                                    Spacer(Modifier.width(6.dp))
                                }
                                Text(
                                    stringResource(
                                        if (uiState.isAccessibilityEnabledInSettings) {
                                            R.string.action_auto_repair_accessibility
                                        } else {
                                            R.string.action_auto_enable_accessibility
                                        },
                                    ),
                                )
                            }
                        } else {
                            FilledTonalButton(
                                onClick = onOpenAccessibilitySettings,
                                shape = RoundedCornerShape(12.dp),
                            ) {
                                Text(
                                    stringResource(
                                        if (uiState.isAccessibilityEnabledInSettings) {
                                            R.string.action_reopen_accessibility
                                        } else {
                                            R.string.action_enable_accessibility
                                        },
                                    ),
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = stringResource(
                            when {
                                uiState.isAccessibilityRunning -> R.string.overlay_card_desc_enabled
                                uiState.isAccessibilityEnabledInSettings -> R.string.overlay_card_desc_stalled
                                else -> R.string.overlay_card_desc_disabled
                            },
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.85f),
                    )

                    if (!uiState.overlayLastError.isNullOrBlank()) {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = stringResource(R.string.overlay_last_error, uiState.overlayLastError),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }

                    Spacer(Modifier.height(8.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        if (uiState.isAccessibilityRunning) {
                            FilledTonalButton(
                                onClick = onTestFloatingOverlay,
                                shape = RoundedCornerShape(12.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.PlayArrow,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(stringResource(R.string.action_test_overlay))
                            }
                        }
                        TextButton(onClick = onOpenAccessibilitySettings) {
                            Text(stringResource(R.string.action_manage_accessibility))
                            Spacer(Modifier.width(4.dp))
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                                contentDescription = null,
                                modifier = Modifier.size(14.dp),
                            )
                        }
                    }
                }
            }
        }

        // 2. Interactive Live Playground + Appearance Theme + Accent Swatches + 13-Style Animated Gallery
        item(key = "style_gallery_section") {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        SettingsSectionHeader(
                            icon = Icons.Rounded.Palette,
                            title = stringResource(R.string.label_overlay_style),
                            subtitle = stringResource(R.string.desc_overlay_style_gallery),
                            modifier = Modifier.weight(1f),
                        )
                        if (uiState.isAccessibilityRunning) {
                            TextButton(onClick = onTestFloatingOverlay) {
                                Text(stringResource(R.string.action_test_overlay))
                            }
                        }
                    }

                    Spacer(Modifier.height(12.dp))

                    // Interactive Live Demo Playground — drag directly to feel press-widen, stretch & haptics!
                    InteractiveSliderPlayground(
                        style = appearance.style,
                        activeSkinName = uiState.activeCustomSkin.name,
                        darkTheme = previewDark,
                        accentPrimary = accentPrimary,
                        accentSecondary = accentSecondary,
                        useCustomAccent = useCustomAccent,
                        enableHaptics = appearance.enableHaptics,
                        customConfig = uiState.activeCustomSkin.config,
                        customPhoto = customPhoto,
                        customDrawing = customDrawing,
                        customThumbPhoto = customThumbPhoto,
                        customThumbDrawing = customThumbDrawing,
                        onOpenCustomStudio = onOpenCustomStudio,
                    )

                    Spacer(Modifier.height(14.dp))

                    // Sidebar Dark / Light / System Theme Selector
                    Text(
                        text = stringResource(R.string.label_overlay_theme_mode),
                        style = MaterialTheme.typography.labelLarge,
                    )
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OverlayThemeMode.entries.forEach { mode ->
                            FilterChip(
                                selected = appearance.themeMode == mode,
                                onClick = { onSelectOverlayThemeMode(mode) },
                                shape = RoundedCornerShape(12.dp),
                                label = { Text(stringResource(themeModeLabelRes(mode))) },
                            )
                        }
                    }

                    Spacer(Modifier.height(10.dp))

                    // Main App UI Theme Selector (System / Dark / Pure Black AMOLED / Light)
                    Text(
                        text = stringResource(R.string.label_app_theme_mode),
                        style = MaterialTheme.typography.labelLarge,
                    )
                    Spacer(Modifier.height(6.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        AppThemeMode.entries.forEach { mode ->
                            FilterChip(
                                selected = appearance.appThemeMode == mode,
                                onClick = { onSelectAppThemeMode(mode) },
                                shape = RoundedCornerShape(12.dp),
                                label = { Text(stringResource(appThemeModeLabelRes(mode))) },
                            )
                        }
                    }

                    Spacer(Modifier.height(12.dp))

                    // Accent Palette Swatch Row (Wallpaper + 6 curated color swatches)
                    Text(
                        text = stringResource(R.string.label_overlay_accent_palette),
                        style = MaterialTheme.typography.labelLarge,
                    )
                    Spacer(Modifier.height(8.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OverlayAccentPreset.entries.forEach { preset ->
                            AccentSwatchPill(
                                preset = preset,
                                selected = appearance.accentPreset == preset,
                                darkTheme = previewDark,
                                onClick = { onSelectOverlayAccentPreset(preset) },
                            )
                        }
                    }

                    Spacer(Modifier.height(14.dp))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                    Spacer(Modifier.height(14.dp))

                    // 14-Style 2-Column Live Animated Visual Gallery (isolated animation scope)
                    AnimatedStyleGalleryGrid(
                        selectedStyle = appearance.style,
                        darkTheme = previewDark,
                        accentPrimary = accentPrimary,
                        accentSecondary = accentSecondary,
                        useCustomAccent = useCustomAccent,
                        customConfig = uiState.activeCustomSkin.config,
                        customPhoto = customPhoto,
                        customDrawing = customDrawing,
                        customThumbPhoto = customThumbPhoto,
                        customThumbDrawing = customThumbDrawing,
                        onSelectStyle = { style ->
                            if (style == OverlaySliderStyle.CUSTOM && appearance.style == OverlaySliderStyle.CUSTOM) {
                                onOpenCustomStudio()
                            } else {
                                onSelectOverlayStyle(style)
                            }
                        },
                    )
                }
            }
        }

        // 3. Position Card with Live Phone Silhouette Preview
        item(key = "position_card") {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        SettingsSectionHeader(
                            icon = Icons.Rounded.VerticalAlignCenter,
                            title = stringResource(R.string.label_overlay_position),
                            subtitle = stringResource(
                                R.string.desc_overlay_position_current,
                                stringResource(
                                    if (appearance.side == OverlayEdgeSide.LEFT) R.string.side_left else R.string.side_right,
                                ),
                                verticalPosSlider.roundToInt(),
                            ),
                            modifier = Modifier.weight(1f),
                        )
                        if (uiState.isAccessibilityRunning) {
                            TextButton(onClick = onTestFloatingOverlay) {
                                Text(stringResource(R.string.action_test_overlay))
                            }
                        }
                    }

                    Spacer(Modifier.height(14.dp))

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        PhonePositionDiagram(
                            side = appearance.side,
                            verticalPercent = verticalPosSlider,
                            accentColor = accentPrimary,
                        )

                        Column(modifier = Modifier.weight(1f)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilterChip(
                                    selected = appearance.side == OverlayEdgeSide.LEFT,
                                    onClick = { onSelectOverlaySide(OverlayEdgeSide.LEFT) },
                                    shape = RoundedCornerShape(12.dp),
                                    label = { Text(stringResource(R.string.side_left)) },
                                )
                                FilterChip(
                                    selected = appearance.side == OverlayEdgeSide.RIGHT,
                                    onClick = { onSelectOverlaySide(OverlayEdgeSide.RIGHT) },
                                    shape = RoundedCornerShape(12.dp),
                                    label = { Text(stringResource(R.string.side_right)) },
                                )
                            }

                            Spacer(Modifier.height(10.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(
                                    text = stringResource(R.string.pos_top),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Slider(
                                    value = verticalPosSlider,
                                    onValueChange = { verticalPosSlider = it },
                                    onValueChangeFinished = {
                                        onChangeOverlayVerticalPercent(verticalPosSlider.roundToInt())
                                    },
                                    valueRange = 10f..90f,
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(horizontal = 6.dp),
                                )
                                Text(
                                    text = stringResource(R.string.pos_bottom),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(14.dp))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                    Spacer(Modifier.height(12.dp))

                    SettingsSectionHeader(
                        icon = Icons.Rounded.Timer,
                        title = stringResource(R.string.label_auto_dismiss_delay),
                        subtitle = stringResource(R.string.desc_auto_dismiss_delay),
                    )
                    Spacer(Modifier.height(8.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        OverlayAppearanceConfig.AUTO_DISMISS_PRESETS_MS.forEach { presetMs ->
                            FilterChip(
                                selected = appearance.clampedAutoDismissMs == presetMs,
                                onClick = { onSelectOverlayAutoDismissMs(presetMs) },
                                shape = RoundedCornerShape(12.dp),
                                label = { Text(formatAutoDismissLabel(presetMs)) },
                            )
                        }
                    }
                }
            }
        }

        // 4. Interaction, Tactile Feedback & Background Protection
        item(key = "behavior_card") {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                ) {
                    SettingsSectionHeader(
                        icon = Icons.Rounded.Shield,
                        title = stringResource(R.string.section_behavior_and_protection),
                        subtitle = null,
                    )

                    // Battery Optimization Whitelist Self-Check Row
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (uiState.isIgnoringBatteryOptimizations) {
                            MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f)
                        } else {
                            MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.65f)
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(end = 8.dp),
                            ) {
                                Icon(
                                    imageVector = if (uiState.isIgnoringBatteryOptimizations) {
                                        Icons.Rounded.BatteryChargingFull
                                    } else {
                                        Icons.Rounded.BatteryAlert
                                    },
                                    contentDescription = null,
                                    tint = if (uiState.isIgnoringBatteryOptimizations) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.tertiary
                                    },
                                    modifier = Modifier.size(20.dp),
                                )
                                Spacer(Modifier.width(8.dp))
                                Column {
                                    Text(
                                        text = stringResource(R.string.label_battery_whitelist),
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Medium,
                                    )
                                    Text(
                                        text = stringResource(
                                            if (uiState.isIgnoringBatteryOptimizations) {
                                                R.string.desc_battery_whitelist_ok
                                            } else {
                                                R.string.desc_battery_whitelist_warn
                                            },
                                        ),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            if (!uiState.isIgnoringBatteryOptimizations) {
                                FilledTonalButton(
                                    onClick = onOpenBatterySettings,
                                    shape = RoundedCornerShape(12.dp),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                ) {
                                    Text(
                                        text = stringResource(R.string.action_fix_battery),
                                        style = MaterialTheme.typography.labelMedium,
                                    )
                                }
                            }
                        }
                    }

                    OptionSwitchRow(
                        title = stringResource(R.string.label_use_app_icon_accent),
                        subtitle = stringResource(R.string.desc_use_app_icon_accent),
                        checked = appearance.useAppIconAccent,
                        enabled = true,
                        onCheckedChange = onToggleUseAppIconAccent,
                    )
                    OptionSwitchRow(
                        title = stringResource(R.string.label_enable_haptics),
                        subtitle = stringResource(R.string.desc_enable_haptics),
                        checked = appearance.enableHaptics,
                        enabled = true,
                        onCheckedChange = onToggleEnableHaptics,
                    )
                    OptionSwitchRow(
                        title = stringResource(R.string.label_volume_key_foreground_app),
                        subtitle = stringResource(R.string.desc_volume_key_foreground_app),
                        checked = uiState.isVolumeKeyForegroundApp,
                        enabled = uiState.shizukuStatus.isReady &&
                            uiState.isAccessibilityRunning &&
                            uiState.isVolumeKeyOverlayEnabled,
                        onCheckedChange = onToggleVolumeKeyForegroundApp,
                    )
                    OptionSwitchRow(
                        title = stringResource(R.string.label_exclude_from_recents),
                        subtitle = stringResource(R.string.desc_exclude_from_recents),
                        checked = appearance.excludeFromRecents,
                        enabled = true,
                        onCheckedChange = onToggleExcludeFromRecents,
                    )
                }
            }
        }

        // 5. Version & GitHub Auto-Update Card
        item(key = "update_and_about_card") {
            val upd = uiState.updateUiState
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        SettingsSectionHeader(
                            icon = Icons.Rounded.SystemUpdate,
                            title = stringResource(R.string.section_update_title),
                            subtitle = stringResource(
                                R.string.label_current_version,
                                BuildConfig.VERSION_NAME,
                            ),
                            modifier = Modifier.weight(1f),
                        )
                        if (upd.availableRelease != null) {
                            FilledTonalButton(
                                onClick = onOpenAvailableUpdateDialog,
                                shape = RoundedCornerShape(12.dp),
                            ) {
                                Text(stringResource(R.string.action_update_to, upd.availableRelease.tagName))
                            }
                        } else {
                            FilledTonalButton(
                                onClick = onCheckUpdatesManual,
                                enabled = !upd.isChecking && !upd.isDownloading,
                                shape = RoundedCornerShape(12.dp),
                            ) {
                                if (upd.isChecking) {
                                    CircularProgressIndicator(
                                        strokeWidth = 2.dp,
                                        modifier = Modifier.size(14.dp),
                                    )
                                    Spacer(Modifier.width(6.dp))
                                }
                                Text(
                                    stringResource(
                                        if (upd.isChecking) R.string.update_checking else R.string.action_check_update,
                                    ),
                                )
                            }
                        }
                    }

                    OptionSwitchRow(
                        title = stringResource(R.string.label_auto_check_updates),
                        subtitle = stringResource(R.string.desc_auto_check_updates),
                        checked = uiState.autoCheckUpdates,
                        enabled = true,
                        onCheckedChange = onToggleAutoCheckUpdates,
                    )

                    Row(
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = "${BuildConfig.GITHUB_OWNER}/${BuildConfig.GITHUB_REPO}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        TextButton(onClick = onOpenGitHubRepo) {
                            Text(stringResource(R.string.action_open_github))
                            Spacer(Modifier.width(4.dp))
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                                contentDescription = null,
                                modifier = Modifier.size(14.dp),
                            )
                        }
                    }
                }
            }
        }

        // 6. Danger Zone: Safe Reset All (keeps TopAppBar spacious & uncluttered)
        item(key = "danger_reset_card") {
            val canReset = uiState.shizukuStatus.isReady ||
                uiState.customizedCount > 0 ||
                uiState.focusModifiedCount > 0
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.42f),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.section_danger_reset_title),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = stringResource(R.string.section_danger_reset_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer.copy(alpha = 0.8f),
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    OutlinedButton(
                        onClick = onShowResetDialog,
                        enabled = canReset,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = MaterialTheme.colorScheme.error,
                        ),
                        border = BorderStroke(
                            1.dp,
                            MaterialTheme.colorScheme.error.copy(alpha = if (canReset) 0.65f else 0.25f),
                        ),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.RestartAlt,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(stringResource(R.string.action_reset_all))
                    }
                }
            }
        }

        item(key = "settings_bottom_spacer") {
            Spacer(Modifier.height(16.dp))
        }
    }
}

/**
 * Interactive full-size demo fader stage where users can directly drag, feel press-widen,
 * rubber-band overdrag stretch at 0%/100%, detent haptics, and mute state live!
 */
@Composable
private fun InteractiveSliderPlayground(
    style: OverlaySliderStyle,
    activeSkinName: String,
    darkTheme: Boolean,
    accentPrimary: Color,
    accentSecondary: Color,
    useCustomAccent: Boolean,
    enableHaptics: Boolean,
    customConfig: CustomSliderConfig,
    customPhoto: ImageBitmap?,
    customDrawing: ImageBitmap?,
    customThumbPhoto: ImageBitmap?,
    customThumbDrawing: ImageBitmap?,
    onOpenCustomStudio: () -> Unit,
) {
    var demoFraction by remember { mutableFloatStateOf(0.68f) }
    var demoDragging by remember { mutableStateOf(false) }
    var demoMuted by remember { mutableStateOf(false) }
    val displayPercent = if (demoMuted && !demoDragging) 0 else (demoFraction * 100f).roundToInt()

    val stageBackdrop = Brush.linearGradient(
        colors = if (darkTheme) {
            listOf(Color(0xFF141E30), Color(0xFF24243E), Color(0xFF172E36))
        } else {
            listOf(Color(0xFFD8E9FF), Color(0xFFEBDDFB), Color(0xFFD4F3EA))
        },
    )
    val floatingPillBg = if (darkTheme) Color(0xAD1A1D24) else Color(0xE0F8F9FD)
    val floatingPillBorder = BorderStroke(
        0.75.dp,
        if (darkTheme) Color(0x36FFFFFF) else Color(0x22000000),
    )

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(stageBackdrop)
            .padding(horizontal = 16.dp, vertical = 14.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(18.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.width(68.dp),
            ) {
                RollingPercentBubble(
                    percent = displayPercent,
                    visible = demoDragging || demoMuted,
                    accentColor = accentPrimary,
                    isMuted = demoMuted && !demoDragging,
                    backgroundColor = floatingPillBg,
                    border = floatingPillBorder,
                )
                Spacer(Modifier.height(4.dp))
                StyledVerticalFader(
                    style = style,
                    fraction = if (demoMuted && !demoDragging) 0f else demoFraction,
                    accentColor = accentPrimary,
                    secondaryGradientColor = accentSecondary,
                    isMuted = demoMuted && !demoDragging,
                    barHeight = 142.dp,
                    darkTheme = darkTheme,
                    useCustomAccent = useCustomAccent,
                    interactive = true,
                    enableHaptics = enableHaptics,
                    customConfig = customConfig,
                    customPhoto = customPhoto,
                    customDrawing = customDrawing,
                    customThumbPhoto = customThumbPhoto,
                    customThumbDrawing = customThumbDrawing,
                    embeddedBottomContent = if (style.embedsBottomIcon) {
                        { covered ->
                            val iconTint = when {
                                demoMuted && !demoDragging -> MaterialTheme.colorScheme.error
                                (style == OverlaySliderStyle.FROSTED_PILL || style == OverlaySliderStyle.IOS_CONTROL) && !useCustomAccent -> {
                                    if (covered) Color(0xFF1A1D24) else Color.White
                                }
                                covered -> if (darkTheme && !useCustomAccent) Color(0xFF15181C) else Color.White
                                else -> Color.White.copy(alpha = 0.85f)
                            }
                            Crossfade(
                                targetState = dynamicStreamIcon(
                                    SystemAudioStream.MEDIA,
                                    displayPercent,
                                    demoMuted && !demoDragging,
                                ),
                                animationSpec = tween(160),
                                label = "playground_icon",
                            ) { iconVec ->
                                Icon(
                                    imageVector = iconVec,
                                    contentDescription = null,
                                    tint = iconTint,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    } else {
                        null
                    },
                    onDragStart = {
                        demoDragging = true
                        demoMuted = false
                    },
                    onFractionChange = { next -> demoFraction = next },
                    onDragEnd = { finalF ->
                        demoDragging = false
                        demoFraction = finalF
                    },
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (style == OverlaySliderStyle.CUSTOM) {
                        "${stringResource(overlayStyleTitleRes(style))} · $activeSkinName"
                    } else {
                        stringResource(overlayStyleTitleRes(style))
                    },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = if (darkTheme) Color.White else Color(0xFF131720),
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = stringResource(styleSubtitleRes(style)),
                    style = MaterialTheme.typography.bodySmall,
                    color = if (darkTheme) Color(0xCCEEF2F8) else Color(0xCC2C3340),
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = stringResource(R.string.hint_drag_playground),
                    style = MaterialTheme.typography.labelSmall,
                    color = if (darkTheme) Color(0x99DCE4F0) else Color(0x99353E4D),
                )
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilledTonalButton(
                        onClick = { demoMuted = !demoMuted },
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    ) {
                        Icon(
                            imageVector = if (demoMuted) {
                                Icons.AutoMirrored.Rounded.VolumeUp
                            } else {
                                Icons.AutoMirrored.Rounded.VolumeOff
                            },
                            contentDescription = null,
                            modifier = Modifier.size(15.dp),
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = stringResource(
                                if (demoMuted) R.string.action_preview_unmute else R.string.action_preview_mute,
                            ),
                            style = MaterialTheme.typography.labelMedium,
                        )
                    }
                    FilledTonalButton(
                        onClick = onOpenCustomStudio,
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Brush,
                            contentDescription = null,
                            modifier = Modifier.size(15.dp),
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = stringResource(R.string.action_open_custom_studio),
                            style = MaterialTheme.typography.labelMedium,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PhonePositionDiagram(
    side: OverlayEdgeSide,
    verticalPercent: Float,
    accentColor: Color,
) {
    val normalizedY = ((verticalPercent.coerceIn(10f, 90f) - 10f) / 80f)
    val animatedY by animateFloatAsState(
        targetValue = normalizedY,
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label = "phone_preview_y",
    )
    val phoneHeight = 148.dp
    val pillHeight = 40.dp
    val topMargin = 20.dp
    val bottomMargin = 18.dp
    val travel = phoneHeight - topMargin - bottomMargin - pillHeight

    Box(
        modifier = Modifier
            .width(78.dp)
            .height(phoneHeight)
            .clip(RoundedCornerShape(20.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHighest)
            .border(2.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f), RoundedCornerShape(20.dp)),
    ) {
        // Dynamic island / earpiece pill at top
        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 6.dp)
                .width(22.dp)
                .height(4.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)),
        )

        // Subtle mock screen content lines
        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .align(Alignment.Center)
                .padding(horizontal = 16.dp),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.85f)
                    .height(6.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.12f)),
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.60f)
                    .height(6.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.10f)),
            )
        }

        // Animated sidebar indicator anchored to Left or Right edge
        val edgeAlignment = if (side == OverlayEdgeSide.LEFT) Alignment.TopStart else Alignment.TopEnd
        Box(
            modifier = Modifier
                .align(edgeAlignment)
                .padding(horizontal = 5.dp)
                .offset(y = topMargin + travel * animatedY)
                .width(8.dp)
                .height(pillHeight)
                .clip(CircleShape)
                .background(accentColor),
        )

        // Bottom gesture home bar
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 5.dp)
                .width(26.dp)
                .height(3.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)),
        )
    }
}

@Composable
private fun AccentSwatchPill(
    preset: OverlayAccentPreset,
    selected: Boolean,
    darkTheme: Boolean,
    onClick: () -> Unit,
) {
    if (preset == OverlayAccentPreset.WALLPAPER) {
        FilterChip(
            selected = selected,
            onClick = onClick,
            shape = RoundedCornerShape(12.dp),
            leadingIcon = {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    modifier = Modifier.size(15.dp),
                )
            },
            label = { Text(stringResource(R.string.accent_wallpaper)) },
        )
    } else {
        val (swatchPrimary, swatchSecondary) = resolveOverlayAccentPair(
            preset = preset,
            darkTheme = darkTheme,
        )
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .border(
                    width = if (selected) 2.2.dp else 1.dp,
                    color = if (selected) {
                        MaterialTheme.colorScheme.onSurface
                    } else {
                        MaterialTheme.colorScheme.outlineVariant
                    },
                    shape = CircleShape,
                )
                .padding(3.dp)
                .clip(CircleShape)
                .background(Brush.linearGradient(listOf(swatchPrimary, swatchSecondary)))
                .clickable(onClick = onClick),
        ) {
            if (selected) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = null,
                    tint = if (preset == OverlayAccentPreset.MONOCHROME && darkTheme) Color(0xFF1A1D24) else Color.White,
                    modifier = Modifier.size(14.dp),
                )
            }
        }
    }
}

@Composable
private fun SettingsSectionHeader(
    icon: ImageVector,
    title: String,
    subtitle: String?,
    modifier: Modifier = Modifier,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(19.dp),
        )
        Spacer(Modifier.width(8.dp))
        Column {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun AnimatedStyleGalleryGrid(
    selectedStyle: OverlaySliderStyle,
    darkTheme: Boolean,
    accentPrimary: Color,
    accentSecondary: Color,
    useCustomAccent: Boolean,
    customConfig: CustomSliderConfig,
    customPhoto: ImageBitmap?,
    customDrawing: ImageBitmap?,
    customThumbPhoto: ImageBitmap?,
    customThumbDrawing: ImageBitmap?,
    onSelectStyle: (OverlaySliderStyle) -> Unit,
) {
    val styleRows = remember { OverlaySliderStyle.entries.chunked(2) }
    val galleryTransition = rememberInfiniteTransition(label = "gallery_motion")
    val galleryPhase by galleryTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 4200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "gallery_wave",
    )

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        styleRows.forEachIndexed { rowIdx, rowStyles ->
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                rowStyles.forEachIndexed { colIdx, style ->
                    val cardIndex = rowIdx * 2 + colIdx
                    val animatedLevel = (0.58f + 0.24f * sin(galleryPhase + cardIndex * 0.72f))
                        .coerceIn(0.26f, 0.88f)
                    SliderStylePreviewCard(
                        style = style,
                        selected = selectedStyle == style,
                        previewFraction = animatedLevel,
                        darkTheme = darkTheme,
                        accentPrimary = accentPrimary,
                        accentSecondary = accentSecondary,
                        useCustomAccent = useCustomAccent,
                        customConfig = customConfig,
                        customPhoto = customPhoto,
                        customDrawing = customDrawing,
                        customThumbPhoto = customThumbPhoto,
                        customThumbDrawing = customThumbDrawing,
                        onClick = { onSelectStyle(style) },
                        modifier = Modifier.weight(1f),
                    )
                }
                if (rowStyles.size == 1) {
                    Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun SliderStylePreviewCard(
    style: OverlaySliderStyle,
    selected: Boolean,
    previewFraction: Float,
    darkTheme: Boolean,
    accentPrimary: Color,
    accentSecondary: Color,
    useCustomAccent: Boolean,
    customConfig: CustomSliderConfig,
    customPhoto: ImageBitmap?,
    customDrawing: ImageBitmap?,
    customThumbPhoto: ImageBitmap?,
    customThumbDrawing: ImageBitmap?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val cardBorder = if (selected) {
        BorderStroke(2.dp, MaterialTheme.colorScheme.primary)
    } else {
        BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))
    }
    val cardColor = if (selected) {
        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.28f)
    } else {
        MaterialTheme.colorScheme.surfaceContainer
    }
    val wallpaperBrush = Brush.linearGradient(
        colors = if (darkTheme) {
            listOf(Color(0xFF1A2538), Color(0xFF28223D), Color(0xFF1D3338))
        } else {
            listOf(Color(0xFFDCEBFF), Color(0xFFEBDDFB), Color(0xFFD8F3EC))
        },
    )

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(20.dp),
        color = cardColor,
        border = cardBorder,
        modifier = modifier,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(102.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(wallpaperBrush),
            ) {
                StyledVerticalFader(
                    style = style,
                    fraction = previewFraction,
                    accentColor = accentPrimary,
                    secondaryGradientColor = accentSecondary,
                    isMuted = false,
                    barHeight = 80.dp,
                    barWidth = when (style) {
                        OverlaySliderStyle.IOS_CONTROL -> 34.dp
                        OverlaySliderStyle.ULTRA_SLIM -> 24.dp
                        OverlaySliderStyle.CUSTOM -> (customConfig.clampedWidthDp * 0.65f).dp
                        else -> 30.dp
                    },
                    darkTheme = darkTheme,
                    useCustomAccent = useCustomAccent,
                    interactive = false,
                    enableHaptics = false,
                    customConfig = customConfig,
                    customPhoto = customPhoto,
                    customDrawing = customDrawing,
                    customThumbPhoto = customThumbPhoto,
                    customThumbDrawing = customThumbDrawing,
                    embeddedBottomContent = if (style.embedsBottomIcon) {
                        { coveredByFill ->
                            val iconTint = when {
                                (style == OverlaySliderStyle.FROSTED_PILL || style == OverlaySliderStyle.IOS_CONTROL) && !useCustomAccent -> {
                                    if (coveredByFill) Color(0xFF1A1D24) else Color.White
                                }
                                coveredByFill -> if (darkTheme && !useCustomAccent) Color(0xFF15181C) else Color.White
                                else -> Color.White.copy(alpha = 0.85f)
                            }
                            Icon(
                                imageVector = Icons.Rounded.MusicNote,
                                contentDescription = null,
                                tint = iconTint,
                                modifier = Modifier.size(14.dp),
                            )
                        }
                    } else {
                        null
                    },
                )

                if (selected) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(6.dp)
                            .size(20.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(13.dp),
                        )
                    }
                }
            }

            Spacer(Modifier.height(8.dp))
            Text(
                text = stringResource(overlayStyleTitleRes(style)),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = stringResource(styleSubtitleRes(style)),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

private fun formatAutoDismissLabel(delayMs: Long): String {
    val tenths = (delayMs / 100L).toInt()
    return if (tenths % 10 == 0) {
        "${tenths / 10}s"
    } else {
        "${tenths / 10}.${tenths % 10}s"
    }
}

private fun themeModeLabelRes(mode: OverlayThemeMode): Int = when (mode) {
    OverlayThemeMode.SYSTEM -> R.string.theme_mode_system
    OverlayThemeMode.DARK -> R.string.theme_mode_dark
    OverlayThemeMode.LIGHT -> R.string.theme_mode_light
}

private fun appThemeModeLabelRes(mode: AppThemeMode): Int = when (mode) {
    AppThemeMode.SYSTEM -> R.string.theme_mode_system
    AppThemeMode.DARK -> R.string.theme_mode_dark
    AppThemeMode.AMOLED -> R.string.theme_mode_amoled
    AppThemeMode.LIGHT -> R.string.theme_mode_light
}

internal fun overlayStyleTitleRes(style: OverlaySliderStyle): Int = when (style) {
    OverlaySliderStyle.CUSTOM -> R.string.style_custom
    OverlaySliderStyle.MIXER_CONSOLE -> R.string.style_mixer_console
    OverlaySliderStyle.SIGNATURE -> R.string.style_signature
    OverlaySliderStyle.LIQUID_WAVE -> R.string.style_liquid_wave
    OverlaySliderStyle.IOS_CONTROL -> R.string.style_ios_control
    OverlaySliderStyle.PIXEL -> R.string.style_pixel
    OverlaySliderStyle.HYPEROS -> R.string.style_hyperos
    OverlaySliderStyle.ONEUI -> R.string.style_oneui
    OverlaySliderStyle.ULTRA_SLIM -> R.string.style_ultra_slim
    OverlaySliderStyle.DOT_MATRIX -> R.string.style_dot_matrix
    OverlaySliderStyle.LED_EQUALIZER -> R.string.style_led_equalizer
    OverlaySliderStyle.CRYSTAL_GLASS -> R.string.style_crystal_glass
    OverlaySliderStyle.FROSTED_PILL -> R.string.style_frosted_pill
    OverlaySliderStyle.CYBER_NEON -> R.string.style_cyber_neon
}

private fun styleSubtitleRes(style: OverlaySliderStyle): Int = when (style) {
    OverlaySliderStyle.CUSTOM -> R.string.style_desc_custom
    OverlaySliderStyle.MIXER_CONSOLE -> R.string.style_desc_mixer_console
    OverlaySliderStyle.SIGNATURE -> R.string.style_desc_signature
    OverlaySliderStyle.LIQUID_WAVE -> R.string.style_desc_liquid_wave
    OverlaySliderStyle.IOS_CONTROL -> R.string.style_desc_ios_control
    OverlaySliderStyle.PIXEL -> R.string.style_desc_pixel
    OverlaySliderStyle.HYPEROS -> R.string.style_desc_hyperos
    OverlaySliderStyle.ONEUI -> R.string.style_desc_oneui
    OverlaySliderStyle.ULTRA_SLIM -> R.string.style_desc_ultra_slim
    OverlaySliderStyle.DOT_MATRIX -> R.string.style_desc_dot_matrix
    OverlaySliderStyle.LED_EQUALIZER -> R.string.style_desc_led_equalizer
    OverlaySliderStyle.CRYSTAL_GLASS -> R.string.style_desc_crystal_glass
    OverlaySliderStyle.FROSTED_PILL -> R.string.style_desc_frosted_pill
    OverlaySliderStyle.CYBER_NEON -> R.string.style_desc_cyber_neon
}
