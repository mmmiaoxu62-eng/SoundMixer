package com.soundmixer.app.ui.components

import android.graphics.drawable.Drawable
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilledTonalIconToggleButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.soundmixer.app.R
import com.soundmixer.app.audio.AudioPlaybackReflect
import com.soundmixer.app.data.CustomSliderSkin
import com.soundmixer.app.data.OverlayAppearanceConfig
import com.soundmixer.app.ui.ActiveAppMixerItem
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ActiveAppMixerCard(
    item: ActiveAppMixerItem,
    controlsEnabled: Boolean,
    customSkins: List<CustomSliderSkin>,
    overlayAppearance: OverlayAppearanceConfig,
    loadIcon: suspend (String) -> Drawable?,
    loadAccentColor: suspend (String) -> Int?,
    onPreviewVolume: (Int) -> Unit,
    onCommitVolume: (Int) -> Unit,
    onToggleMute: () -> Unit,
    onToggleIgnoreAudioFocus: (Boolean) -> Unit,
    onToggleDynamicsFallback: () -> Unit,
    onSetSliderStyleRef: (String?) -> Unit,
    onOpenCustomStudio: () -> Unit,
    onResetApp: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var expanded by remember(item.packageName) { mutableStateOf(false) }
    var showStylePicker by remember(item.packageName) { mutableStateOf(false) }
    var isDragging by remember(item.packageName) { mutableStateOf(false) }
    var sliderPos by remember(item.packageName) { mutableFloatStateOf(item.volumePercent.toFloat()) }

    val extractedIconArgb by produceState<Int?>(
        initialValue = null,
        item.packageName,
        overlayAppearance.useAppIconAccent,
    ) {
        value = if (overlayAppearance.useAppIconAccent) loadAccentColor(item.packageName) else null
    }
    val sliderAccent = extractedIconArgb?.let { Color(it) } ?: MaterialTheme.colorScheme.primary

    if (showStylePicker) {
        AppSliderStylePickerDialog(
            appLabel = item.label,
            currentStyleRef = item.sliderStyleRef,
            customSkins = customSkins,
            overlayAppearance = overlayAppearance,
            onSelectStyleRef = onSetSliderStyleRef,
            onOpenCustomStudio = onOpenCustomStudio,
            onDismiss = { showStylePicker = false },
        )
    }

    LaunchedEffect(item.volumePercent, item.isMuted) {
        if (!isDragging) {
            sliderPos = item.volumePercent.toFloat()
        }
    }

    val engineName = stringResource(engineLabelRes(item.primaryEngineType))

    ElevatedCard(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.elevatedCardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
        ),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
        ) {
            // Header: Icon + Name + Status badges + Expand button
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                AppIconImage(
                    packageName = item.packageName,
                    contentDescription = item.label,
                    loadIcon = loadIcon,
                    size = 44.dp,
                )
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.label,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(4.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        StatusChip(
                            text = stringResource(
                                when {
                                    item.isPlaying -> R.string.badge_playing
                                    item.isPaused -> R.string.badge_paused
                                    else -> R.string.badge_idle
                                },
                            ),
                            containerColor = if (item.isPlaying) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant
                            },
                            contentColor = if (item.isPlaying) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                        )

                        if (item.sessionCount > 1) {
                            StatusChip(
                                text = stringResource(R.string.badge_session_count, item.sessionCount),
                                containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }

                        if (item.ignoreAudioFocus) {
                            StatusChip(
                                text = stringResource(R.string.badge_focus_ignored),
                                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                            )
                        }

                        if (!item.sliderStyleRef.isNullOrBlank()) {
                            StatusChip(
                                text = resolveStyleRefLabel(item.sliderStyleRef, customSkins),
                                containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                                contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                            )
                        }

                        if (item.isDynamicsFallbackActive) {
                            StatusChip(
                                text = stringResource(R.string.badge_dynamics_active),
                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                        } else if (item.isNativeLimited) {
                            StatusChip(
                                text = stringResource(R.string.badge_native_limited),
                                containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                                contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                                leadingWarning = true,
                            )
                        }
                    }
                }
                IconButton(onClick = { expanded = !expanded }) {
                    Icon(
                        imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                        contentDescription = stringResource(R.string.action_advanced_options),
                    )
                }
            }

            Spacer(Modifier.height(10.dp))

            // Main mixer control row: Mute button + Slider + Percentage
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                FilledTonalIconToggleButton(
                    checked = item.isMuted,
                    enabled = controlsEnabled,
                    onCheckedChange = { onToggleMute() },
                ) {
                    Icon(
                        imageVector = if (item.isMuted) {
                            Icons.AutoMirrored.Rounded.VolumeOff
                        } else {
                            Icons.AutoMirrored.Rounded.VolumeUp
                        },
                        contentDescription = stringResource(
                            if (item.isMuted) R.string.label_unmute else R.string.label_mute,
                        ),
                    )
                }
                Spacer(Modifier.width(10.dp))
                PillHorizontalSlider(
                    value = if (item.isMuted) 0f else sliderPos,
                    valueRange = 0f..100f,
                    enabled = controlsEnabled,
                    isMuted = item.isMuted,
                    accentColor = sliderAccent,
                    enableHaptics = overlayAppearance.enableHaptics,
                    height = 34.dp,
                    onValueChange = { value ->
                        isDragging = true
                        sliderPos = value
                        onPreviewVolume(value.roundToInt())
                    },
                    onValueChangeFinished = {
                        isDragging = false
                        onCommitVolume(sliderPos.roundToInt())
                    },
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(10.dp))
                Text(
                    text = if (item.isMuted) "0%" else "${sliderPos.roundToInt()}%",
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontFeatureSettings = "tnum",
                        fontWeight = FontWeight.SemiBold,
                    ),
                    color = if (item.isMuted) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    },
                    textAlign = TextAlign.End,
                    modifier = Modifier.width(42.dp),
                )
            }

            Spacer(Modifier.height(6.dp))

            // Quick 25% / 50% / 100% preset pills + fine +/-5% steps
            QuickVolumePresetRow(
                currentPercent = if (item.isMuted) 0 else sliderPos.roundToInt(),
                enabled = controlsEnabled,
                onSelectPercent = { preset ->
                    isDragging = false
                    sliderPos = preset.toFloat()
                    onCommitVolume(preset)
                },
                onStepDelta = { delta ->
                    val base = if (item.isMuted) 0 else sliderPos.roundToInt()
                    val next = (base + delta).coerceIn(0, 100)
                    isDragging = false
                    sliderPos = next.toFloat()
                    onCommitVolume(next)
                },
                modifier = Modifier.padding(start = 48.dp),
            )

            // Expandable advanced controls: Audio Focus + DynamicsProcessing fallback + Reset
            AnimatedVisibility(visible = expanded) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Spacer(Modifier.height(8.dp))
                    HorizontalDivider()
                    Spacer(Modifier.height(10.dp))

                    if (item.isNativeLimited) {
                        Surface(
                            color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.7f),
                            contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                verticalAlignment = Alignment.Top,
                                modifier = Modifier.padding(10.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.WarningAmber,
                                    contentDescription = null,
                                    modifier = Modifier
                                        .padding(top = 2.dp)
                                        .size(16.dp),
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = stringResource(R.string.desc_native_limited_hint, engineName),
                                    style = MaterialTheme.typography.bodySmall,
                                )
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                    }

                    PerAppSliderStyleRow(
                        styleRef = item.sliderStyleRef,
                        customSkins = customSkins,
                        onClick = { showStylePicker = true },
                    )

                    Spacer(Modifier.height(10.dp))

                    OptionSwitchRow(
                        title = stringResource(R.string.label_allow_simultaneous),
                        subtitle = null,
                        checked = item.ignoreAudioFocus,
                        enabled = controlsEnabled,
                        onCheckedChange = onToggleIgnoreAudioFocus,
                    )

                    Spacer(Modifier.height(6.dp))

                    OptionSwitchRow(
                        title = stringResource(R.string.label_dynamics_fallback),
                        subtitle = stringResource(R.string.desc_dynamics_hint),
                        checked = item.useDynamicsFallback,
                        enabled = controlsEnabled,
                        onCheckedChange = { onToggleDynamicsFallback() },
                    )

                    if (item.isCustomized) {
                        Spacer(Modifier.height(4.dp))
                        Row(
                            horizontalArrangement = Arrangement.End,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            TextButton(onClick = onResetApp) {
                                Icon(
                                    imageVector = Icons.Rounded.RestartAlt,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(stringResource(R.string.action_reset_app))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun OptionSwitchRow(
    title: String,
    subtitle: String?,
    checked: Boolean,
    enabled: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
            )
            if (!subtitle.isNullOrBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Switch(
            checked = checked,
            enabled = enabled,
            onCheckedChange = onCheckedChange,
        )
    }
}

@Composable
internal fun StatusChip(
    text: String,
    containerColor: Color,
    contentColor: Color,
    leadingWarning: Boolean = false,
) {
    Surface(
        color = containerColor,
        contentColor = contentColor,
        shape = RoundedCornerShape(8.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
        ) {
            if (leadingWarning) {
                Icon(
                    imageVector = Icons.Rounded.WarningAmber,
                    contentDescription = null,
                    modifier = Modifier.size(12.dp),
                )
                Spacer(Modifier.width(3.dp))
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelSmall,
            )
        }
    }
}

internal fun engineLabelRes(playerType: Int): Int = when (playerType) {
    AudioPlaybackReflect.PLAYER_TYPE_JAM_AUDIOTRACK -> R.string.engine_audiotrack
    AudioPlaybackReflect.PLAYER_TYPE_JAM_MEDIAPLAYER -> R.string.engine_mediaplayer
    AudioPlaybackReflect.PLAYER_TYPE_JAM_SOUNDPOOL -> R.string.engine_soundpool
    AudioPlaybackReflect.PLAYER_TYPE_SLES_BUFFERQUEUE,
    AudioPlaybackReflect.PLAYER_TYPE_SLES_URI_FD,
    -> R.string.engine_opensles
    AudioPlaybackReflect.PLAYER_TYPE_AAUDIO -> R.string.engine_aaudio
    AudioPlaybackReflect.PLAYER_TYPE_HW_SOURCE -> R.string.engine_hw_source
    else -> R.string.engine_unknown
}
