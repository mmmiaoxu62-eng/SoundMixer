package com.soundmixer.app.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.soundmixer.app.R
import com.soundmixer.app.data.AppSliderStyleRef
import com.soundmixer.app.data.CustomSliderSkin
import com.soundmixer.app.data.OverlaySliderStyle
import com.soundmixer.app.data.ResolvedAppSliderStyle
import com.soundmixer.app.ui.screens.overlayStyleTitleRes

/**
 * Compact clickable row inside expanded app cards ("混音台" & "应用库") showing the app's
 * assigned slider style (default: "跟随全局") and opening the per-app style picker.
 */
@Composable
fun PerAppSliderStyleRow(
    styleRef: String?,
    customSkins: List<CustomSliderSkin>,
    onClick: () -> Unit,
) {
    val summary = resolveStyleRefLabel(styleRef, customSkins)
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.55f),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick),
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
                modifier = Modifier.weight(1f),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Palette,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.label_per_app_slider_style),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = summary,
                    style = MaterialTheme.typography.labelLarge,
                    color = if (styleRef == null) {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    } else {
                        MaterialTheme.colorScheme.primary
                    },
                )
                Icon(
                    imageVector = Icons.Rounded.ChevronRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AppSliderStylePickerDialog(
    appLabel: String,
    currentStyleRef: String?,
    customSkins: List<CustomSliderSkin>,
    onSelectStyleRef: (String?) -> Unit,
    onOpenCustomStudio: () -> Unit,
    onDismiss: () -> Unit,
) {
    val parsed = AppSliderStyleRef.parse(currentStyleRef)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.dialog_per_app_style_title, appLabel)) },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 380.dp)
                    .verticalScroll(rememberScrollState()),
            ) {
                FilterChip(
                    selected = parsed is ResolvedAppSliderStyle.FollowGlobal,
                    onClick = {
                        onSelectStyleRef(null)
                        onDismiss()
                    },
                    shape = RoundedCornerShape(12.dp),
                    label = { Text(stringResource(R.string.style_follow_global)) },
                )

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = stringResource(R.string.section_my_custom_skins),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    TextButton(
                        onClick = {
                            onDismiss()
                            onOpenCustomStudio()
                        },
                    ) {
                        Icon(Icons.Rounded.Brush, null, Modifier.size(14.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(stringResource(R.string.action_open_custom_studio))
                    }
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    customSkins.forEach { skin ->
                        val selected = parsed is ResolvedAppSliderStyle.CustomSkin && parsed.skinId == skin.id
                        FilterChip(
                            selected = selected,
                            onClick = {
                                onSelectStyleRef(AppSliderStyleRef.forSkin(skin.id))
                                onDismiss()
                            },
                            shape = RoundedCornerShape(12.dp),
                            label = { Text(skin.name) },
                        )
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))

                Text(
                    text = stringResource(R.string.section_builtin_slider_styles),
                    style = MaterialTheme.typography.labelLarge,
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    OverlaySliderStyle.entries
                        .filter { it != OverlaySliderStyle.CUSTOM }
                        .forEach { style ->
                            val selected = parsed is ResolvedAppSliderStyle.BuiltIn && parsed.style == style
                            FilterChip(
                                selected = selected,
                                onClick = {
                                    onSelectStyleRef(AppSliderStyleRef.forBuiltIn(style))
                                    onDismiss()
                                },
                                shape = RoundedCornerShape(12.dp),
                                label = { Text(stringResource(overlayStyleTitleRes(style))) },
                            )
                        }
                }
                Spacer(Modifier.height(4.dp))
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_close))
            }
        },
    )
}

@Composable
fun resolveStyleRefLabel(
    styleRef: String?,
    customSkins: List<CustomSliderSkin>,
): String = when (val parsed = AppSliderStyleRef.parse(styleRef)) {
    ResolvedAppSliderStyle.FollowGlobal -> stringResource(R.string.style_follow_global)
    is ResolvedAppSliderStyle.BuiltIn -> stringResource(overlayStyleTitleRes(parsed.style))
    is ResolvedAppSliderStyle.CustomSkin -> {
        customSkins.firstOrNull { it.id == parsed.skinId }?.name
            ?: stringResource(R.string.style_custom)
    }
}
