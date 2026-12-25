package com.soundmixer.app.ui.components

import android.graphics.drawable.Drawable
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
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
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalIconToggleButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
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
import com.soundmixer.app.data.CustomSliderSkin
import com.soundmixer.app.data.OverlayAppearanceConfig
import com.soundmixer.app.ui.LibraryAppItem
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LibraryAppRow(
    item: LibraryAppItem,
    shizukuReady: Boolean,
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
        expanded,
        overlayAppearance.useAppIconAccent,
    ) {
        value = if (expanded && overlayAppearance.useAppIconAccent) {
            loadAccentColor(item.packageName)
        } else {
            null
        }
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

    val containerColor = if (item.isCustomized) {
        MaterialTheme.colorScheme.surfaceContainerHigh
    } else {
        MaterialTheme.colorScheme.surfaceContainerLowest
    }

    OutlinedCard(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.outlinedCardColors(containerColor = containerColor),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { expanded = !expanded }
                    .padding(horizontal = 14.dp, vertical = 12.dp),
            ) {
                AppIconImage(
                    packageName = item.packageName,
                    contentDescription = item.label,
                    loadIcon = loadIcon,
                    size = 40.dp,
                )
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.label,
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = item.packageName,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(4.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        val summaryText = when {
                            item.isMuted -> stringResource(R.string.label_saved_muted)
                            item.volumePercent != 100 -> stringResource(R.string.label_saved_volume, item.volumePercent)
                            else -> stringResource(R.string.label_default_volume)
                        }
                        StatusChip(
                            text = summaryText,
                            containerColor = if (item.isMuted) {
                                MaterialTheme.colorScheme.errorContainer
                            } else if (item.volumePercent != 100) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant
                            },
                            contentColor = if (item.isMuted) {
                                MaterialTheme.colorScheme.onErrorContainer
                            } else if (item.volumePercent != 100) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                        )

                        if (item.ignoreAudioFocus) {
                            StatusChip(
                                text = stringResource(R.string.badge_focus_ignored),
                                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                            )
                        }

                        if (item.isCurrentlyActive) {
                            StatusChip(
                                text = stringResource(R.string.badge_playing),
                                containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                                contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                            )
                        }

                        if (!item.sliderStyleRef.isNullOrBlank()) {
                            StatusChip(
                                text = resolveStyleRefLabel(item.sliderStyleRef, customSkins),
                                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                            )
                        }
                    }
                }
                Icon(
                    imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            AnimatedVisibility(visible = expanded) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 14.dp, end = 14.dp, bottom = 12.dp),
                ) {
                    HorizontalDivider()
                    Spacer(Modifier.height(10.dp))

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        FilledTonalIconToggleButton(
                            checked = item.isMuted,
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
                            isMuted = item.isMuted,
                            accentColor = sliderAccent,
                            enableHaptics = overlayAppearance.enableHaptics,
                            height = 32.dp,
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
                            textAlign = TextAlign.End,
                            modifier = Modifier.width(42.dp),
                        )
                    }

                    Spacer(Modifier.height(6.dp))

                    QuickVolumePresetRow(
                        currentPercent = if (item.isMuted) 0 else sliderPos.roundToInt(),
                        enabled = true,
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

                    Spacer(Modifier.height(10.dp))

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
                        enabled = shizukuReady,
                        onCheckedChange = onToggleIgnoreAudioFocus,
                    )

                    Spacer(Modifier.height(6.dp))

                    OptionSwitchRow(
                        title = stringResource(R.string.label_dynamics_fallback),
                        subtitle = stringResource(R.string.desc_dynamics_hint),
                        checked = item.useDynamicsFallback,
                        enabled = true,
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
