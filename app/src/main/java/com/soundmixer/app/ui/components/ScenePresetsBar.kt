package com.soundmixer.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.WorkOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.soundmixer.app.R
import com.soundmixer.app.data.SceneIconKey
import com.soundmixer.app.data.VolumeScene

/**
 * Compact one-tap volume scene presets strip displayed on the Mixer tab.
 * Includes 3 ready-to-use built-in scenes plus any user-saved custom snapshots.
 */
@Composable
fun ScenePresetsCard(
    customScenes: List<VolumeScene>,
    currentMediaPercent: Int?,
    capturedAppCount: Int,
    onApplyScene: (VolumeScene) -> Unit,
    onSaveCurrentAsScene: (name: String, iconKey: SceneIconKey, includeMediaVolume: Boolean) -> Unit,
    onDeleteCustomScene: (VolumeScene) -> Unit,
    modifier: Modifier = Modifier,
) {
    val builtIns = VolumeScene.builtInScenes(
        stealthName = stringResource(R.string.scene_builtin_stealth),
        nightName = stringResource(R.string.scene_builtin_night),
        restoreName = stringResource(R.string.scene_builtin_restore),
    )
    var showSaveDialog by remember { mutableStateOf(false) }
    var pendingDeleteScene by remember { mutableStateOf<VolumeScene?>(null) }

    if (showSaveDialog) {
        SaveSceneDialog(
            currentMediaPercent = currentMediaPercent,
            capturedAppCount = capturedAppCount,
            onConfirm = { name, iconKey, includeMedia ->
                showSaveDialog = false
                onSaveCurrentAsScene(name, iconKey, includeMedia)
            },
            onDismiss = { showSaveDialog = false },
        )
    }

    pendingDeleteScene?.let { scene ->
        AlertDialog(
            onDismissRequest = { pendingDeleteScene = null },
            title = { Text(stringResource(R.string.scene_delete_title)) },
            text = { Text(stringResource(R.string.scene_delete_message, scene.name)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        pendingDeleteScene = null
                        onDeleteCustomScene(scene)
                    },
                ) {
                    Text(
                        text = stringResource(R.string.action_delete),
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteScene = null }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.section_scene_presets),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                TextButton(onClick = { showSaveDialog = true }) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(3.dp))
                    Text(stringResource(R.string.action_save_current_scene))
                }
            }

            Spacer(Modifier.height(4.dp))

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
            ) {
                // Custom user scenes appear first for immediate access
                customScenes.forEach { scene ->
                    ScenePresetPill(
                        scene = scene,
                        onClick = { onApplyScene(scene) },
                        onDelete = { pendingDeleteScene = scene },
                    )
                }
                builtIns.forEach { scene ->
                    ScenePresetPill(
                        scene = scene,
                        onClick = { onApplyScene(scene) },
                        onDelete = null,
                    )
                }
            }
        }
    }
}

@Composable
private fun ScenePresetPill(
    scene: VolumeScene,
    onClick: () -> Unit,
    onDelete: (() -> Unit)?,
) {
    val isCustom = !scene.isBuiltIn
    val shape = RoundedCornerShape(12.dp)
    Surface(
        onClick = onClick,
        shape = shape,
        color = if (isCustom) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
        } else {
            MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.72f)
        },
        border = BorderStroke(
            width = 1.dp,
            color = if (isCustom) {
                MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
            } else {
                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
            },
        ),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(
                start = 10.dp,
                end = if (onDelete != null) 6.dp else 12.dp,
                top = 7.dp,
                bottom = 7.dp,
            ),
        ) {
            Icon(
                imageVector = sceneIconVector(scene.iconKey),
                contentDescription = null,
                tint = if (isCustom) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                modifier = Modifier.size(16.dp),
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = scene.name,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            if (isCustom && scene.appRules.isNotEmpty()) {
                Spacer(Modifier.width(4.dp))
                Text(
                    text = "(${scene.appRules.size})",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            if (onDelete != null) {
                Spacer(Modifier.width(4.dp))
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = stringResource(R.string.action_delete),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f),
                    modifier = Modifier
                        .size(18.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(onClick = onDelete)
                        .padding(2.dp),
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SaveSceneDialog(
    currentMediaPercent: Int?,
    capturedAppCount: Int,
    onConfirm: (name: String, iconKey: SceneIconKey, includeMediaVolume: Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    var sceneName by remember { mutableStateOf("") }
    var selectedIcon by remember { mutableStateOf(SceneIconKey.GAME) }
    var includeMedia by remember { mutableStateOf(true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.scene_save_dialog_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = stringResource(R.string.scene_save_dialog_desc, capturedAppCount),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = sceneName,
                    onValueChange = { if (it.length <= 16) sceneName = it },
                    placeholder = { Text(stringResource(R.string.scene_name_hint)) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(
                    text = stringResource(R.string.scene_pick_icon),
                    style = MaterialTheme.typography.labelMedium,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    SceneIconKey.entries.forEach { iconKey ->
                        FilterChip(
                            selected = selectedIcon == iconKey,
                            onClick = { selectedIcon = iconKey },
                            shape = RoundedCornerShape(12.dp),
                            leadingIcon = {
                                Icon(
                                    imageVector = sceneIconVector(iconKey),
                                    contentDescription = null,
                                    modifier = Modifier.size(15.dp),
                                )
                            },
                            label = { Text(stringResource(sceneIconLabelRes(iconKey))) },
                        )
                    }
                }
                if (currentMediaPercent != null) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { includeMedia = !includeMedia },
                    ) {
                        Checkbox(
                            checked = includeMedia,
                            onCheckedChange = { includeMedia = it },
                        )
                        Text(
                            text = stringResource(R.string.scene_include_media_volume, currentMediaPercent),
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = sceneName.trim().isNotEmpty(),
                onClick = { onConfirm(sceneName.trim(), selectedIcon, includeMedia) },
            ) {
                Text(stringResource(R.string.action_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        },
    )
}

private fun sceneIconVector(key: SceneIconKey): ImageVector = when (key) {
    SceneIconKey.TUNE -> Icons.Rounded.Tune
    SceneIconKey.GAME -> Icons.Rounded.SportsEsports
    SceneIconKey.MUSIC -> Icons.Rounded.Headphones
    SceneIconKey.BEDTIME -> Icons.Rounded.Bedtime
    SceneIconKey.MUTE -> Icons.AutoMirrored.Rounded.VolumeOff
    SceneIconKey.WORK -> Icons.Rounded.WorkOutline
}

private fun sceneIconLabelRes(key: SceneIconKey): Int = when (key) {
    SceneIconKey.TUNE -> R.string.scene_icon_tune
    SceneIconKey.GAME -> R.string.scene_icon_game
    SceneIconKey.MUSIC -> R.string.scene_icon_music
    SceneIconKey.BEDTIME -> R.string.scene_icon_bedtime
    SceneIconKey.MUTE -> R.string.scene_icon_mute
    SceneIconKey.WORK -> R.string.scene_icon_work
}
