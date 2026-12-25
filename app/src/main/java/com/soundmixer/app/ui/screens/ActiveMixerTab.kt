package com.soundmixer.app.ui.screens

import android.graphics.drawable.Drawable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatteryAlert
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.soundmixer.app.R
import com.soundmixer.app.audio.SystemAudioStream
import com.soundmixer.app.data.SceneIconKey
import com.soundmixer.app.data.VolumeScene
import com.soundmixer.app.ui.MixerUiState
import com.soundmixer.app.ui.components.ActiveAppMixerCard
import com.soundmixer.app.ui.components.ScenePresetsCard
import com.soundmixer.app.ui.components.SystemVolumeCard
import kotlin.math.PI
import kotlin.math.sin

@Composable
fun ActiveMixerTab(
    uiState: MixerUiState,
    loadIcon: suspend (String) -> Drawable?,
    loadAccentColor: suspend (String) -> Int?,
    onToggleSidebarMasterSwitch: (Boolean) -> Unit,
    onOpenBatterySettings: () -> Unit,
    onToggleSystemVolumeExpanded: () -> Unit,
    onSetSystemStreamVolume: (SystemAudioStream, Int) -> Unit,
    onPreviewAppVolume: (String, Int, Int) -> Unit,
    onCommitAppVolume: (String, Int, Int) -> Unit,
    onToggleMute: (String, Int) -> Unit,
    onSetIgnoreAudioFocus: (String, String, Boolean) -> Unit,
    onToggleDynamicsFallback: (String, Int) -> Unit,
    onSetAppSliderStyleRef: (String, String?) -> Unit,
    onOpenCustomStudio: () -> Unit,
    onResetSingleApp: (String, Int) -> Unit,
    onApplyScene: (VolumeScene) -> Unit,
    onSaveCurrentAsScene: (name: String, iconKey: SceneIconKey, includeMediaVolume: Boolean) -> Unit,
    onDeleteCustomScene: (VolumeScene) -> Unit,
    onOpenGuide: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val currentMediaPercent = uiState.systemStreams
        .firstOrNull { it.stream == SystemAudioStream.MEDIA }
        ?.percent
    val capturedAppCount = maxOf(uiState.activeApps.size, uiState.customizedCount)

    LazyColumn(
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier.fillMaxSize(),
    ) {
        item(key = "home_sidebar_switch") {
            HomeSidebarSwitchCard(
                uiState = uiState,
                onCheckedChange = onToggleSidebarMasterSwitch,
                onOpenBatterySettings = onOpenBatterySettings,
            )
        }

        item(key = "system_volume_card") {
            SystemVolumeCard(
                streams = uiState.systemStreams,
                expanded = uiState.isSystemVolumeExpanded,
                enableHaptics = uiState.overlayAppearance.enableHaptics,
                onToggleExpanded = onToggleSystemVolumeExpanded,
                onSetStreamVolume = onSetSystemStreamVolume,
            )
        }

        item(key = "scene_presets_card") {
            ScenePresetsCard(
                customScenes = uiState.customScenes,
                currentMediaPercent = currentMediaPercent,
                capturedAppCount = capturedAppCount,
                onApplyScene = onApplyScene,
                onSaveCurrentAsScene = onSaveCurrentAsScene,
                onDeleteCustomScene = onDeleteCustomScene,
            )
        }

        item(key = "active_apps_header") {
            Text(
                text = stringResource(R.string.section_active_apps, uiState.activeApps.size),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(top = 4.dp, start = 4.dp),
            )
        }

        if (uiState.activeApps.isEmpty()) {
            item(key = "empty_active") {
                EmptyActiveState(
                    shizukuReady = uiState.shizukuStatus.isReady,
                    onOpenGuide = onOpenGuide,
                )
            }
        } else {
            items(
                items = uiState.activeApps,
                key = { it.uid },
            ) { appItem ->
                ActiveAppMixerCard(
                    item = appItem,
                    controlsEnabled = uiState.shizukuStatus.isReady,
                    customSkins = uiState.customSkins,
                    overlayAppearance = uiState.overlayAppearance,
                    loadIcon = loadIcon,
                    loadAccentColor = loadAccentColor,
                    onPreviewVolume = { percent ->
                        onPreviewAppVolume(appItem.packageName, appItem.uid, percent)
                    },
                    onCommitVolume = { percent ->
                        onCommitAppVolume(appItem.packageName, appItem.uid, percent)
                    },
                    onToggleMute = { onToggleMute(appItem.packageName, appItem.uid) },
                    onToggleIgnoreAudioFocus = { ignore ->
                        onSetIgnoreAudioFocus(appItem.packageName, appItem.label, ignore)
                    },
                    onToggleDynamicsFallback = {
                        onToggleDynamicsFallback(appItem.packageName, appItem.uid)
                    },
                    onSetSliderStyleRef = { ref ->
                        onSetAppSliderStyleRef(appItem.packageName, ref)
                    },
                    onOpenCustomStudio = onOpenCustomStudio,
                    onResetApp = { onResetSingleApp(appItem.packageName, appItem.uid) },
                    modifier = Modifier.animateItem(),
                )
            }
        }

        item(key = "bottom_spacer") {
            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun HomeSidebarSwitchCard(
    uiState: MixerUiState,
    onCheckedChange: (Boolean) -> Unit,
    onOpenBatterySettings: () -> Unit,
) {
    val active = uiState.isSidebarActive
    val statusRes = when {
        uiState.isAutoEnablingAccessibility -> R.string.home_sidebar_status_starting
        active -> R.string.home_sidebar_status_on
        uiState.isAccessibilityRunning && !uiState.isVolumeKeyOverlayEnabled -> R.string.home_sidebar_status_paused
        uiState.canAutoEnableAccessibility -> R.string.home_sidebar_status_revive
        else -> R.string.home_sidebar_status_off
    }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = if (active) {
            MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f)
        } else {
            MaterialTheme.colorScheme.surfaceContainerLow
        },
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 12.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Tune,
                        contentDescription = null,
                        tint = if (active) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text(
                            text = stringResource(R.string.home_sidebar_switch_title),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = stringResource(statusRes),
                            style = MaterialTheme.typography.bodySmall,
                            color = if (active) {
                                MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.85f)
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (uiState.isAutoEnablingAccessibility) {
                        CircularProgressIndicator(
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(10.dp))
                    }
                    Switch(
                        checked = active,
                        enabled = !uiState.isAutoEnablingAccessibility,
                        onCheckedChange = onCheckedChange,
                    )
                }
            }

            if (!uiState.isIgnoringBatteryOptimizations) {
                HorizontalDivider(
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f),
                    modifier = Modifier.padding(horizontal = 14.dp),
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 8.dp, top = 4.dp, bottom = 4.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.BatteryAlert,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.battery_warning_inline),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    TextButton(onClick = onOpenBatterySettings) {
                        Text(
                            text = stringResource(R.string.action_fix_battery),
                            style = MaterialTheme.typography.labelMedium,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyActiveState(
    shizukuReady: Boolean,
    onOpenGuide: () -> Unit,
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 32.dp),
        ) {
            BreathingAcousticIllustration(modifier = Modifier.size(width = 132.dp, height = 88.dp))
            Spacer(Modifier.height(14.dp))
            Text(
                text = stringResource(R.string.empty_active_title),
                style = MaterialTheme.typography.titleMedium,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = stringResource(
                    if (shizukuReady) R.string.empty_active_desc else R.string.empty_shizuku_desc,
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(10.dp))
            TextButton(onClick = onOpenGuide) {
                Text(text = stringResource(R.string.action_open_quick_guide))
            }
        }
    }
}

/**
 * Minimalist line-art acoustic wave & studio console fader illustration with a gentle breathing cycle.
 */
@Composable
private fun BreathingAcousticIllustration(modifier: Modifier = Modifier) {
    val primary = MaterialTheme.colorScheme.primary
    val tertiary = MaterialTheme.colorScheme.tertiary
    val outline = MaterialTheme.colorScheme.outlineVariant

    val infiniteTransition = rememberInfiniteTransition(label = "empty_breathe")
    val breath by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "breath_progress",
    )

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val cy = h * 0.52f

        // Soft concentric acoustic halo rings breathing slowly
        val baseR = h * 0.34f
        drawCircle(
            color = primary.copy(alpha = 0.08f + 0.07f * breath),
            radius = baseR + breath * 10.dp.toPx(),
            center = Offset(w * 0.5f, cy),
            style = Stroke(width = 1.4.dp.toPx()),
        )
        drawCircle(
            color = tertiary.copy(alpha = 0.06f + 0.06f * (1f - breath)),
            radius = baseR * 0.72f + (1f - breath) * 6.dp.toPx(),
            center = Offset(w * 0.5f, cy),
            style = Stroke(width = 1.2.dp.toPx()),
        )

        // Subtle horizon baseline
        drawLine(
            color = outline.copy(alpha = 0.45f),
            start = Offset(w * 0.10f, cy),
            end = Offset(w * 0.90f, cy),
            strokeWidth = 1.dp.toPx(),
            cap = StrokeCap.Round,
        )

        // 5 minimalist studio fader / equalizer lines rising gently with staggered breathing phase
        val barCount = 5
        val spacing = w * 0.14f
        val startX = w * 0.5f - spacing * (barCount - 1) / 2f
        val baseHeights = floatArrayOf(0.28f, 0.56f, 0.74f, 0.48f, 0.32f)

        for (i in 0 until barCount) {
            val x = startX + i * spacing
            val wave = sin(breath * PI + i * 0.7).toFloat()
            val halfLen = h * (baseHeights[i] * 0.36f + wave * 0.07f)
            val barColor = if (i % 2 == 0) primary else tertiary

            // Background rail line
            drawLine(
                color = outline.copy(alpha = 0.5f),
                start = Offset(x, h * 0.16f),
                end = Offset(x, h * 0.88f),
                strokeWidth = 2.dp.toPx(),
                cap = StrokeCap.Round,
            )
            // Breathing active soundwave bar
            drawLine(
                color = barColor.copy(alpha = 0.85f),
                start = Offset(x, cy - halfLen),
                end = Offset(x, cy + halfLen),
                strokeWidth = 4.dp.toPx(),
                cap = StrokeCap.Round,
            )
            // Tiny fader cap dot at the upper crest
            drawCircle(
                color = barColor,
                radius = 4.2.dp.toPx(),
                center = Offset(x, cy - halfLen),
            )
        }
    }
}
