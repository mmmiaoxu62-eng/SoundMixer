package com.soundmixer.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.Check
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.soundmixer.app.R
import com.soundmixer.app.data.AppSliderStyleRef
import com.soundmixer.app.data.CustomSliderConfig
import com.soundmixer.app.data.CustomSliderSkin
import com.soundmixer.app.data.OverlayAccentPreset
import com.soundmixer.app.data.OverlayAppearanceConfig
import com.soundmixer.app.data.OverlaySliderStyle
import com.soundmixer.app.data.ResolvedAppSliderStyle
import com.soundmixer.app.overlay.StyledVerticalFader
import com.soundmixer.app.overlay.resolveOverlayAccentPair
import com.soundmixer.app.overlay.resolveOverlayDarkTheme
import com.soundmixer.app.ui.screens.overlayStyleTitleRes

/**
 * Compact clickable row inside expanded app cards ("混音台" & "应用库") showing the app's
 * assigned slider style (default: "跟随全局") and opening the visual per-app style picker.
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

/**
 * Visual mini-slider thumbnail picker for assigning an individual app its own DIY skin
 * or any of the 13 built-in styles (instead of plain text chips).
 */
@Composable
fun AppSliderStylePickerDialog(
    appLabel: String,
    currentStyleRef: String?,
    customSkins: List<CustomSliderSkin>,
    overlayAppearance: OverlayAppearanceConfig = OverlayAppearanceConfig(),
    onSelectStyleRef: (String?) -> Unit,
    onOpenCustomStudio: () -> Unit,
    onDismiss: () -> Unit,
) {
    val parsed = AppSliderStyleRef.parse(currentStyleRef)
    val darkTheme = resolveOverlayDarkTheme(overlayAppearance.themeMode)
    val useCustomAccent = overlayAppearance.accentPreset != OverlayAccentPreset.WALLPAPER
    val (accentPrimary, accentSecondary) = resolveOverlayAccentPair(
        preset = overlayAppearance.accentPreset,
        darkTheme = darkTheme,
    )

    val builtInStyles = OverlaySliderStyle.entries.filter { it != OverlaySliderStyle.CUSTOM }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.dialog_per_app_style_title, appLabel)) },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp)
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

                // 3-column visual preview grid for saved DIY skins
                customSkins.chunked(3).forEach { rowSkins ->
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        rowSkins.forEach { skin ->
                            val selected = parsed is ResolvedAppSliderStyle.CustomSkin && parsed.skinId == skin.id
                            MiniSliderStyleCard(
                                label = skin.name,
                                style = OverlaySliderStyle.CUSTOM,
                                customConfig = skin.config,
                                selected = selected,
                                darkTheme = darkTheme,
                                accentPrimary = accentPrimary,
                                accentSecondary = accentSecondary,
                                useCustomAccent = useCustomAccent,
                                onClick = {
                                    onSelectStyleRef(AppSliderStyleRef.forSkin(skin.id))
                                    onDismiss()
                                },
                                modifier = Modifier.weight(1f),
                            )
                        }
                        repeat(3 - rowSkins.size) {
                            Spacer(Modifier.weight(1f))
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))

                Text(
                    text = stringResource(R.string.section_builtin_slider_styles),
                    style = MaterialTheme.typography.labelLarge,
                )

                // 3-column visual preview grid for 13 built-in styles
                builtInStyles.chunked(3).forEach { rowStyles ->
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        rowStyles.forEach { style ->
                            val selected = parsed is ResolvedAppSliderStyle.BuiltIn && parsed.style == style
                            MiniSliderStyleCard(
                                label = stringResource(overlayStyleTitleRes(style)),
                                style = style,
                                customConfig = CustomSliderConfig(),
                                selected = selected,
                                darkTheme = darkTheme,
                                accentPrimary = accentPrimary,
                                accentSecondary = accentSecondary,
                                useCustomAccent = useCustomAccent,
                                onClick = {
                                    onSelectStyleRef(AppSliderStyleRef.forBuiltIn(style))
                                    onDismiss()
                                },
                                modifier = Modifier.weight(1f),
                            )
                        }
                        repeat(3 - rowStyles.size) {
                            Spacer(Modifier.weight(1f))
                        }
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
private fun MiniSliderStyleCard(
    label: String,
    style: OverlaySliderStyle,
    customConfig: CustomSliderConfig,
    selected: Boolean,
    darkTheme: Boolean,
    accentPrimary: Color,
    accentSecondary: Color,
    useCustomAccent: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val stageBrush = Brush.linearGradient(
        colors = if (darkTheme) {
            listOf(Color(0xFF1A2538), Color(0xFF28223D))
        } else {
            listOf(Color(0xFFDCEBFF), Color(0xFFEBDDFB))
        },
    )
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = if (selected) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.42f)
        } else {
            MaterialTheme.colorScheme.surfaceContainerLow
        },
        border = BorderStroke(
            width = if (selected) 1.8.dp else 0.8.dp,
            color = if (selected) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
            },
        ),
        modifier = modifier,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 7.dp),
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(64.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(stageBrush),
            ) {
                StyledVerticalFader(
                    style = style,
                    fraction = 0.66f,
                    accentColor = accentPrimary,
                    secondaryGradientColor = accentSecondary,
                    isMuted = false,
                    barHeight = 50.dp,
                    barWidth = when (style) {
                        OverlaySliderStyle.IOS_CONTROL -> 22.dp
                        OverlaySliderStyle.ULTRA_SLIM -> 15.dp
                        OverlaySliderStyle.CUSTOM -> (customConfig.clampedWidthDp * 0.45f).dp.coerceIn(14.dp, 26.dp)
                        else -> 20.dp
                    },
                    darkTheme = darkTheme,
                    useCustomAccent = useCustomAccent,
                    interactive = false,
                    enableHaptics = false,
                    customConfig = customConfig,
                )
                if (selected) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(4.dp)
                            .size(16.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(11.dp),
                        )
                    }
                }
            }
            Spacer(Modifier.height(5.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
            )
        }
    }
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
