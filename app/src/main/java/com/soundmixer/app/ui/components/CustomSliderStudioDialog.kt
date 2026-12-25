package com.soundmixer.app.ui.components

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.AutoFixOff
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.soundmixer.app.R
import com.soundmixer.app.data.CustomImageMode
import com.soundmixer.app.data.CustomSliderConfig
import com.soundmixer.app.data.CustomSliderIndicator
import com.soundmixer.app.data.CustomSliderShape
import com.soundmixer.app.data.DrawingStroke
import com.soundmixer.app.data.NormalizedPoint
import com.soundmixer.app.data.OverlaySliderStyle
import com.soundmixer.app.overlay.StyledVerticalFader
import com.soundmixer.app.overlay.customSliderShape
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

private enum class StudioSection {
    SHAPE,
    COLOR,
    PHOTO,
    DRAW,
}

private enum class ColorTarget {
    FILL_TOP,
    FILL_BOTTOM,
    TRACK,
    BORDER,
}

private val QUICK_COLOR_SWATCHES = listOf(
    0xFF38BDF8L, // Sky Cyan
    0xFF3B82F6L, // Ocean Blue
    0xFF8B5CF6L, // Violet
    0xFFEC4899L, // Pink
    0xFFF43F5EL, // Coral Red
    0xFFF97316L, // Sunset Orange
    0xFFFACC15L, // Warm Gold
    0xFF10B981L, // Emerald
    0xFF14B8A6L, // Teal
    0xFFFFFFFFL, // Pure White
    0xFF94A3B8L, // Cool Silver
    0xFF181C24L, // Deep Obsidian
)

private val BRUSH_COLOR_SWATCHES = listOf(
    0xFFFFFFFFL,
    0xFF11141AL,
    0xFFFF3B5CL,
    0xFFFF7AA2L,
    0xFFFF9F1CL,
    0xFFFFE047L,
    0xFF2EE59DL,
    0xFF00E5FFL,
    0xFF4D8BFFL,
    0xFFB366FFL,
)

/**
 * Full-screen interactive DIY Custom Slider Studio:
 * - Shape, width, corner radius, indicator & border customization
 * - Dual-gradient fill, track & border colors with swatches + full HSV picker
 * - Zero-permission system Photo Picker import (Reveal-with-volume or Full-backdrop)
 * - Built-in finger drawing canvas with smooth Bézier strokes, eraser, undo & save!
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CustomSliderStudioDialog(
    config: CustomSliderConfig,
    customPhoto: ImageBitmap?,
    customDrawing: ImageBitmap?,
    darkTheme: Boolean,
    isAccessibilityRunning: Boolean,
    enableHaptics: Boolean,
    onUpdateConfig: (CustomSliderConfig) -> Unit,
    onImportPhotoUri: (Uri) -> Unit,
    onClearPhoto: () -> Unit,
    onSaveDrawing: (strokes: List<DrawingStroke>, keepExistingBase: Boolean) -> Unit,
    onClearDrawing: () -> Unit,
    onResetCustomConfig: () -> Unit,
    onApplyAsActiveStyle: () -> Unit,
    onTestFloatingOverlay: () -> Unit,
    onDismiss: () -> Unit,
) {
    var activeSection by remember { mutableStateOf(StudioSection.SHAPE) }
    var demoFraction by remember { mutableFloatStateOf(0.68f) }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) {
            onImportPhotoUri(uri)
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = true,
            dismissOnClickOutside = false,
        ),
    ) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text(stringResource(R.string.custom_studio_title)) },
                    navigationIcon = {
                        IconButton(onClick = onDismiss) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = stringResource(R.string.action_close),
                            )
                        }
                    },
                    actions = {
                        IconButton(onClick = onResetCustomConfig) {
                            Icon(
                                imageVector = Icons.Rounded.RestartAlt,
                                contentDescription = stringResource(R.string.action_reset_custom_slider),
                            )
                        }
                        TextButton(
                            onClick = {
                                onApplyAsActiveStyle()
                                onDismiss()
                            },
                        ) {
                            Text(
                                text = stringResource(R.string.action_apply_custom_style),
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    },
                )
            },
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                // Keep live draggable preview compact on Draw tab so the finger canvas has full room
                if (activeSection != StudioSection.DRAW) {
                    StudioPreviewHeader(
                        config = config,
                        customPhoto = customPhoto,
                        customDrawing = customDrawing,
                        darkTheme = darkTheme,
                        enableHaptics = enableHaptics,
                        demoFraction = demoFraction,
                        isAccessibilityRunning = isAccessibilityRunning,
                        onDemoFractionChange = { demoFraction = it },
                        onApplyAndTest = {
                            onApplyAsActiveStyle()
                            onTestFloatingOverlay()
                        },
                    )
                }

                // 4-Section Editor Tab Bar
                TabRow(selectedTabIndex = activeSection.ordinal) {
                    StudioSection.entries.forEach { section ->
                        Tab(
                            selected = activeSection == section,
                            onClick = { activeSection = section },
                            text = { Text(stringResource(studioSectionLabelRes(section))) },
                            icon = {
                                Icon(
                                    imageVector = studioSectionIcon(section),
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                            },
                        )
                    }
                }

                // Section content
                when (activeSection) {
                    StudioSection.SHAPE -> ShapeEditorSection(
                        config = config,
                        onUpdateConfig = onUpdateConfig,
                        modifier = Modifier
                            .weight(1f)
                            .verticalScroll(rememberScrollState())
                            .padding(16.dp),
                    )

                    StudioSection.COLOR -> ColorEditorSection(
                        config = config,
                        onUpdateConfig = onUpdateConfig,
                        modifier = Modifier
                            .weight(1f)
                            .verticalScroll(rememberScrollState())
                            .padding(16.dp),
                    )

                    StudioSection.PHOTO -> PhotoEditorSection(
                        config = config,
                        hasPhoto = customPhoto != null,
                        onPickPhoto = {
                            photoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                            )
                        },
                        onUpdateConfig = onUpdateConfig,
                        onClearPhoto = onClearPhoto,
                        modifier = Modifier
                            .weight(1f)
                            .verticalScroll(rememberScrollState())
                            .padding(16.dp),
                    )

                    StudioSection.DRAW -> DrawingEditorSection(
                        config = config,
                        customPhoto = customPhoto,
                        savedDrawing = customDrawing,
                        onUpdateConfig = onUpdateConfig,
                        onSaveDrawing = onSaveDrawing,
                        onClearDrawing = onClearDrawing,
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun StudioPreviewHeader(
    config: CustomSliderConfig,
    customPhoto: ImageBitmap?,
    customDrawing: ImageBitmap?,
    darkTheme: Boolean,
    enableHaptics: Boolean,
    demoFraction: Float,
    isAccessibilityRunning: Boolean,
    onDemoFractionChange: (Float) -> Unit,
    onApplyAndTest: () -> Unit,
) {
    val backdrop = Brush.linearGradient(
        colors = if (darkTheme) {
            listOf(Color(0xFF141E30), Color(0xFF24243E), Color(0xFF172E36))
        } else {
            listOf(Color(0xFFDCEBFF), Color(0xFFEBDDFB), Color(0xFFD8F3EC))
        },
    )

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(backdrop)
            .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(20.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.width(74.dp),
            ) {
                StyledVerticalFader(
                    style = OverlaySliderStyle.CUSTOM,
                    fraction = demoFraction,
                    accentColor = Color(config.fillTopArgb),
                    secondaryGradientColor = Color(config.fillBottomArgb),
                    isMuted = false,
                    barHeight = 148.dp,
                    darkTheme = darkTheme,
                    interactive = true,
                    enableHaptics = enableHaptics,
                    customConfig = config,
                    customPhoto = customPhoto,
                    customDrawing = customDrawing,
                    onFractionChange = onDemoFractionChange,
                    onDragEnd = onDemoFractionChange,
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(
                        R.string.custom_studio_preview_percent,
                        (demoFraction * 100f).roundToInt(),
                    ),
                    style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                    fontWeight = FontWeight.Bold,
                    color = if (darkTheme) Color.White else Color(0xFF131720),
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = stringResource(R.string.custom_studio_preview_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = if (darkTheme) Color(0xCCEEF2F8) else Color(0xCC2C3340),
                )
                if (isAccessibilityRunning) {
                    Spacer(Modifier.height(10.dp))
                    FilledTonalButton(
                        onClick = onApplyAndTest,
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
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
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ShapeEditorSection(
    config: CustomSliderConfig,
    onUpdateConfig: (CustomSliderConfig) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = modifier,
    ) {
        Text(
            text = stringResource(R.string.custom_label_shape),
            style = MaterialTheme.typography.titleSmall,
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            CustomSliderShape.entries.forEach { shape ->
                FilterChip(
                    selected = config.shape == shape,
                    onClick = { onUpdateConfig(config.copy(shape = shape)) },
                    shape = RoundedCornerShape(12.dp),
                    label = { Text(stringResource(shapeLabelRes(shape))) },
                )
            }
        }

        LabeledSliderRow(
            label = stringResource(R.string.custom_label_width, config.clampedWidthDp),
            value = config.clampedWidthDp.toFloat(),
            valueRange = 24f..58f,
            onValueChange = { onUpdateConfig(config.copy(widthDp = it.roundToInt())) },
        )

        if (config.shape == CustomSliderShape.ROUNDED || config.shape == CustomSliderShape.CHAMFER) {
            LabeledSliderRow(
                label = stringResource(R.string.custom_label_corner, config.clampedCornerDp),
                value = config.clampedCornerDp.toFloat(),
                valueRange = 0f..29f,
                onValueChange = { onUpdateConfig(config.copy(cornerRadiusDp = it.roundToInt())) },
            )
        }

        LabeledSliderRow(
            label = stringResource(
                R.string.custom_label_border_width,
                (config.clampedBorderDp * 10f).roundToInt() / 10f,
            ),
            value = config.clampedBorderDp,
            valueRange = 0f..3f,
            onValueChange = { onUpdateConfig(config.copy(borderWidthDp = it)) },
        )

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))

        Text(
            text = stringResource(R.string.custom_label_indicator),
            style = MaterialTheme.typography.titleSmall,
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            CustomSliderIndicator.entries.forEach { ind ->
                FilterChip(
                    selected = config.indicator == ind,
                    onClick = { onUpdateConfig(config.copy(indicator = ind)) },
                    shape = RoundedCornerShape(12.dp),
                    label = { Text(stringResource(indicatorLabelRes(ind))) },
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ColorEditorSection(
    config: CustomSliderConfig,
    onUpdateConfig: (CustomSliderConfig) -> Unit,
    modifier: Modifier = Modifier,
) {
    var target by remember { mutableStateOf(ColorTarget.FILL_TOP) }

    val selectedArgb = when (target) {
        ColorTarget.FILL_TOP -> config.fillTopArgb
        ColorTarget.FILL_BOTTOM -> config.fillBottomArgb
        ColorTarget.TRACK -> config.trackArgb
        ColorTarget.BORDER -> config.borderArgb
    }

    fun applyArgb(newArgb: Long) {
        val updated = when (target) {
            ColorTarget.FILL_TOP -> config.copy(fillTopArgb = newArgb)
            ColorTarget.FILL_BOTTOM -> config.copy(fillBottomArgb = newArgb)
            ColorTarget.TRACK -> config.copy(trackArgb = newArgb)
            ColorTarget.BORDER -> config.copy(borderArgb = newArgb)
        }
        onUpdateConfig(updated)
    }

    val hsv = remember(selectedArgb) { argbToHsv(selectedArgb) }
    var hue by remember(target, selectedArgb) { mutableFloatStateOf(hsv[0]) }
    var sat by remember(target, selectedArgb) { mutableFloatStateOf(hsv[1]) }
    var value by remember(target, selectedArgb) { mutableFloatStateOf(hsv[2]) }
    val preserveAlpha = if (target == ColorTarget.BORDER) 0x99 else 0xFF

    Column(
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = modifier,
    ) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            ColorTarget.entries.forEach { t ->
                FilterChip(
                    selected = target == t,
                    onClick = { target = t },
                    shape = RoundedCornerShape(12.dp),
                    label = { Text(stringResource(colorTargetLabelRes(t))) },
                )
            }
        }

        // Quick Swatch Palette
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            QUICK_COLOR_SWATCHES.forEach { swatchArgb ->
                val isSelected = (swatchArgb and 0x00FFFFFFL) == (selectedArgb and 0x00FFFFFFL)
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .border(
                            width = if (isSelected) 2.4.dp else 1.dp,
                            color = if (isSelected) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.outlineVariant
                            },
                            shape = CircleShape,
                        )
                        .padding(3.dp)
                        .clip(CircleShape)
                        .background(Color(swatchArgb))
                        .clickable {
                            val finalArgb = ((preserveAlpha.toLong() shl 24) or (swatchArgb and 0x00FFFFFFL))
                            applyArgb(finalArgb)
                        },
                ) {
                    if (isSelected) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = null,
                            tint = if (swatchArgb == 0xFFFFFFFFL || swatchArgb == 0xFFFACC15L) Color.Black else Color.White,
                            modifier = Modifier.size(14.dp),
                        )
                    }
                }
            }
        }

        // Rainbow Hue bar preview
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(CircleShape)
                .background(
                    Brush.horizontalGradient(
                        listOf(
                            Color(0xFFFF0000),
                            Color(0xFFFFFF00),
                            Color(0xFF00FF00),
                            Color(0xFF00FFFF),
                            Color(0xFF0000FF),
                            Color(0xFFFF00FF),
                            Color(0xFFFF0000),
                        ),
                    ),
                ),
        )

        LabeledSliderRow(
            label = stringResource(R.string.custom_label_hue, hue.roundToInt()),
            value = hue,
            valueRange = 0f..360f,
            onValueChange = { nextH ->
                hue = nextH
                applyArgb(hsvToArgb(nextH, sat, value, preserveAlpha))
            },
        )
        LabeledSliderRow(
            label = stringResource(R.string.custom_label_saturation, (sat * 100f).roundToInt()),
            value = sat,
            valueRange = 0f..1f,
            onValueChange = { nextS ->
                sat = nextS
                applyArgb(hsvToArgb(hue, nextS, value, preserveAlpha))
            },
        )
        LabeledSliderRow(
            label = stringResource(R.string.custom_label_brightness, (value * 100f).roundToInt()),
            value = value,
            valueRange = 0.08f..1f,
            onValueChange = { nextV ->
                value = nextV
                applyArgb(hsvToArgb(hue, sat, nextV, preserveAlpha))
            },
        )

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))

        LabeledSliderRow(
            label = stringResource(R.string.custom_label_track_alpha, (config.clampedTrackAlpha * 100f).roundToInt()),
            value = config.clampedTrackAlpha,
            valueRange = 0.15f..1f,
            onValueChange = { onUpdateConfig(config.copy(trackAlpha = it)) },
        )
    }
}

@Composable
private fun PhotoEditorSection(
    config: CustomSliderConfig,
    hasPhoto: Boolean,
    onPickPhoto: () -> Unit,
    onUpdateConfig: (CustomSliderConfig) -> Unit,
    onClearPhoto: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = modifier,
    ) {
        Text(
            text = stringResource(R.string.custom_photo_desc),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Button(
                onClick = onPickPhoto,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.weight(1f),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Image,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    stringResource(
                        if (hasPhoto) R.string.action_replace_photo else R.string.action_import_photo,
                    ),
                )
            }
            if (hasPhoto) {
                OutlinedButton(
                    onClick = onClearPhoto,
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(stringResource(R.string.action_clear))
                }
            }
        }

        if (hasPhoto) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = stringResource(R.string.custom_label_enable_photo),
                    style = MaterialTheme.typography.bodyMedium,
                )
                Switch(
                    checked = config.photoEnabled,
                    onCheckedChange = { onUpdateConfig(config.copy(photoEnabled = it)) },
                )
            }

            Text(
                text = stringResource(R.string.custom_label_image_mode),
                style = MaterialTheme.typography.titleSmall,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = config.photoMode == CustomImageMode.FILL_REVEAL,
                    onClick = { onUpdateConfig(config.copy(photoMode = CustomImageMode.FILL_REVEAL)) },
                    shape = RoundedCornerShape(12.dp),
                    label = { Text(stringResource(R.string.custom_mode_fill_reveal)) },
                )
                FilterChip(
                    selected = config.photoMode == CustomImageMode.FULL_BACKDROP,
                    onClick = { onUpdateConfig(config.copy(photoMode = CustomImageMode.FULL_BACKDROP)) },
                    shape = RoundedCornerShape(12.dp),
                    label = { Text(stringResource(R.string.custom_mode_backdrop)) },
                )
            }

            LabeledSliderRow(
                label = stringResource(R.string.custom_label_photo_alpha, (config.clampedPhotoAlpha * 100f).roundToInt()),
                value = config.clampedPhotoAlpha,
                valueRange = 0.25f..1f,
                onValueChange = { onUpdateConfig(config.copy(photoAlpha = it)) },
            )
        }
    }
}

/**
 * Interactive vertical finger-drawing studio clipped to the user's exact slider shape.
 * Supports smooth Bézier strokes, eraser, undo, clear, photo tracing underlay, and PNG bake.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DrawingEditorSection(
    config: CustomSliderConfig,
    customPhoto: ImageBitmap?,
    savedDrawing: ImageBitmap?,
    onUpdateConfig: (CustomSliderConfig) -> Unit,
    onSaveDrawing: (strokes: List<DrawingStroke>, keepExistingBase: Boolean) -> Unit,
    onClearDrawing: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val strokes = remember { mutableStateListOf<DrawingStroke>() }
    var activeStroke by remember { mutableStateOf<DrawingStroke?>(null) }
    var keepBaseDrawing by remember(config.drawingVersion) { mutableStateOf(savedDrawing != null) }
    var selectedColorArgb by remember { mutableLongStateOf(0xFFFFFFFFL) }
    var brushSizePxRatio by remember { mutableFloatStateOf(0.055f) }
    var eraserMode by remember { mutableStateOf(false) }
    var savedToastCount by remember { mutableIntStateOf(0) }

    val canvasShape = customSliderShape(
        shape = config.shape,
        cornerDp = (config.clampedCornerDp * 2.4f).dp,
    )

    Row(
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        modifier = modifier.fillMaxSize(),
    ) {
        // Left: Large Finger-Drawing Canvas matching real slider aspect ratio (~1 : 2.8)
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.width(142.dp),
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .width(136.dp)
                    .height(340.dp)
                    .clip(canvasShape)
                    .background(Color(config.trackArgb).copy(alpha = 0.92f))
                    .border(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.65f), canvasShape)
                    .pointerInput(selectedColorArgb, brushSizePxRatio, eraserMode) {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            down.consume()
                            val w = size.width.toFloat().coerceAtLeast(1f)
                            val h = size.height.toFloat().coerceAtLeast(1f)
                            fun norm(x: Float, y: Float) = NormalizedPoint(
                                (x / w).coerceIn(0f, 1f),
                                (y / h).coerceIn(0f, 1f),
                            )
                            val points = mutableListOf(norm(down.position.x, down.position.y))
                            activeStroke = DrawingStroke(
                                points = points.toList(),
                                colorArgb = selectedColorArgb,
                                widthRatio = brushSizePxRatio,
                                isEraser = eraserMode,
                            )
                            val pointerId = down.id
                            while (true) {
                                val event = awaitPointerEvent()
                                val change = event.changes.firstOrNull { it.id == pointerId }
                                    ?: event.changes.firstOrNull()
                                if (change == null || !change.pressed) break
                                if (change.positionChanged()) {
                                    change.consume()
                                    points.add(norm(change.position.x, change.position.y))
                                    activeStroke = DrawingStroke(
                                        points = points.toList(),
                                        colorArgb = selectedColorArgb,
                                        widthRatio = brushSizePxRatio,
                                        isEraser = eraserMode,
                                    )
                                }
                            }
                            activeStroke?.let { finished ->
                                strokes.add(finished)
                            }
                            activeStroke = null
                        }
                    },
            ) {
                // Dim photo guide underneath when photo is present so user can trace/doodle on top!
                if (config.photoEnabled && customPhoto != null) {
                    Image(
                        bitmap = customPhoto,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize()
                            .alpha(0.32f),
                    )
                }

                // Offscreen composited drawing layer (supports live eraser punching through saved base + strokes!)
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen },
                ) {
                    if (keepBaseDrawing && savedDrawing != null) {
                        Image(
                            bitmap = savedDrawing,
                            contentDescription = null,
                            contentScale = ContentScale.FillBounds,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val allStrokes = if (activeStroke != null) strokes + activeStroke!! else strokes
                        for (stroke in allStrokes) {
                            drawVectorStroke(stroke)
                        }
                    }
                }
            }

            Spacer(Modifier.height(6.dp))
            Text(
                text = if (savedToastCount > 0 && strokes.isEmpty()) {
                    stringResource(R.string.custom_draw_saved_hint)
                } else {
                    stringResource(R.string.custom_draw_canvas_hint)
                },
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        // Right: Brush palette, tools, mode & Save action
        Column(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState()),
        ) {
            // Brush / Eraser + Undo / Clear
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FilterChip(
                    selected = !eraserMode,
                    onClick = { eraserMode = false },
                    shape = RoundedCornerShape(12.dp),
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.Brush,
                            contentDescription = null,
                            modifier = Modifier.size(15.dp),
                        )
                    },
                    label = { Text(stringResource(R.string.custom_tool_brush)) },
                )
                FilterChip(
                    selected = eraserMode,
                    onClick = { eraserMode = true },
                    shape = RoundedCornerShape(12.dp),
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.AutoFixOff,
                            contentDescription = null,
                            modifier = Modifier.size(15.dp),
                        )
                    },
                    label = { Text(stringResource(R.string.custom_tool_eraser)) },
                )
            }

            // Brush Color Swatches
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(7.dp),
                verticalArrangement = Arrangement.spacedBy(7.dp),
            ) {
                BRUSH_COLOR_SWATCHES.forEach { argb ->
                    val chosen = !eraserMode && selectedColorArgb == argb
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .border(
                                width = if (chosen) 2.2.dp else 1.dp,
                                color = if (chosen) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                                shape = CircleShape,
                            )
                            .padding(2.dp)
                            .clip(CircleShape)
                            .background(Color(argb))
                            .clickable {
                                eraserMode = false
                                selectedColorArgb = argb
                            },
                    ) {
                        if (chosen) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = null,
                                tint = if (argb == 0xFFFFFFFFL || argb == 0xFFFFE047L) Color.Black else Color.White,
                                modifier = Modifier.size(12.dp),
                            )
                        }
                    }
                }
            }

            // Brush thickness slider
            LabeledSliderRow(
                label = stringResource(R.string.custom_label_brush_size, (brushSizePxRatio * 100f).roundToInt()),
                value = brushSizePxRatio,
                valueRange = 0.02f..0.16f,
                onValueChange = { brushSizePxRatio = it },
            )

            // Undo & Clear
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = { if (strokes.isNotEmpty()) strokes.removeAt(strokes.lastIndex) },
                    enabled = strokes.isNotEmpty(),
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Undo,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(stringResource(R.string.action_undo))
                }
                OutlinedButton(
                    onClick = {
                        strokes.clear()
                        keepBaseDrawing = false
                        onClearDrawing()
                    },
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(stringResource(R.string.action_clear))
                }
            }

            // Save button
            Button(
                onClick = {
                    onSaveDrawing(strokes.toList(), keepBaseDrawing)
                    strokes.clear()
                    keepBaseDrawing = true
                    savedToastCount++
                },
                enabled = strokes.isNotEmpty(),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(stringResource(R.string.action_save_drawing))
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))

            // Display Mode & Enable Switch
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = stringResource(R.string.custom_label_enable_drawing),
                    style = MaterialTheme.typography.bodySmall,
                )
                Switch(
                    checked = config.drawingEnabled,
                    onCheckedChange = { onUpdateConfig(config.copy(drawingEnabled = it)) },
                )
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                FilterChip(
                    selected = config.drawingMode == CustomImageMode.FILL_REVEAL,
                    onClick = { onUpdateConfig(config.copy(drawingMode = CustomImageMode.FILL_REVEAL)) },
                    shape = RoundedCornerShape(12.dp),
                    label = { Text(stringResource(R.string.custom_mode_fill_reveal)) },
                )
                FilterChip(
                    selected = config.drawingMode == CustomImageMode.FULL_BACKDROP,
                    onClick = { onUpdateConfig(config.copy(drawingMode = CustomImageMode.FULL_BACKDROP)) },
                    shape = RoundedCornerShape(12.dp),
                    label = { Text(stringResource(R.string.custom_mode_draw_overlay)) },
                )
            }
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawVectorStroke(stroke: DrawingStroke) {
    if (stroke.points.isEmpty()) return
    val strokeW = (stroke.widthRatio * size.width).coerceIn(2f, 44f)
    val blendMode = if (stroke.isEraser) BlendMode.Clear else BlendMode.SrcOver
    val color = if (stroke.isEraser) Color.Transparent else Color(stroke.colorArgb)

    if (stroke.points.size == 1) {
        val p = stroke.points.first()
        drawCircle(
            color = color,
            radius = strokeW / 2f,
            center = androidx.compose.ui.geometry.Offset(p.x * size.width, p.y * size.height),
            blendMode = blendMode,
        )
        return
    }
    val path = Path().apply {
        val first = stroke.points.first()
        var prevX = first.x * size.width
        var prevY = first.y * size.height
        moveTo(prevX, prevY)
        for (i in 1 until stroke.points.size) {
            val curr = stroke.points[i]
            val currX = curr.x * size.width
            val currY = curr.y * size.height
            quadraticTo(prevX, prevY, (prevX + currX) / 2f, (prevY + currY) / 2f)
            prevX = currX
            prevY = currY
        }
        lineTo(prevX, prevY)
    }
    drawPath(
        path = path,
        color = color,
        style = Stroke(
            width = strokeW,
            cap = StrokeCap.Round,
            join = StrokeJoin.Round,
        ),
        blendMode = blendMode,
    )
}

@Composable
private fun LabeledSliderRow(
    label: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Slider(
            value = value.coerceIn(valueRange.start, valueRange.endInclusive),
            onValueChange = onValueChange,
            valueRange = valueRange,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

private fun studioSectionIcon(section: StudioSection) = when (section) {
    StudioSection.SHAPE -> Icons.Rounded.Category
    StudioSection.COLOR -> Icons.Rounded.Palette
    StudioSection.PHOTO -> Icons.Rounded.Image
    StudioSection.DRAW -> Icons.Rounded.Brush
}

private fun studioSectionLabelRes(section: StudioSection): Int = when (section) {
    StudioSection.SHAPE -> R.string.custom_tab_shape
    StudioSection.COLOR -> R.string.custom_tab_color
    StudioSection.PHOTO -> R.string.custom_tab_photo
    StudioSection.DRAW -> R.string.custom_tab_draw
}

private fun shapeLabelRes(shape: CustomSliderShape): Int = when (shape) {
    CustomSliderShape.ROUNDED -> R.string.custom_shape_rounded
    CustomSliderShape.CHAMFER -> R.string.custom_shape_chamfer
    CustomSliderShape.WAVY -> R.string.custom_shape_wavy
    CustomSliderShape.PILL_NOTCH -> R.string.custom_shape_notch
}

private fun indicatorLabelRes(indicator: CustomSliderIndicator): Int = when (indicator) {
    CustomSliderIndicator.GLOW_BAR -> R.string.custom_ind_glow_bar
    CustomSliderIndicator.GAUGE_TICKS -> R.string.custom_ind_gauge_ticks
    CustomSliderIndicator.KNOB -> R.string.custom_ind_knob
    CustomSliderIndicator.NONE -> R.string.custom_ind_none
}

private fun colorTargetLabelRes(target: ColorTarget): Int = when (target) {
    ColorTarget.FILL_TOP -> R.string.custom_color_fill_top
    ColorTarget.FILL_BOTTOM -> R.string.custom_color_fill_bottom
    ColorTarget.TRACK -> R.string.custom_color_track
    ColorTarget.BORDER -> R.string.custom_color_border
}

private fun argbToHsv(argb: Long): FloatArray {
    val r = ((argb ushr 16) and 0xFFL) / 255f
    val g = ((argb ushr 8) and 0xFFL) / 255f
    val b = (argb and 0xFFL) / 255f
    val cMax = max(r, max(g, b))
    val cMin = min(r, min(g, b))
    val delta = cMax - cMin
    val h = when {
        delta < 1e-5f -> 0f
        cMax == r -> 60f * (((g - b) / delta) % 6f)
        cMax == g -> 60f * (((b - r) / delta) + 2f)
        else -> 60f * (((r - g) / delta) + 4f)
    }.let { if (it < 0f) it + 360f else it }
    val s = if (cMax < 1e-5f) 0f else delta / cMax
    return floatArrayOf(h, s, cMax)
}

private fun hsvToArgb(h: Float, s: Float, v: Float, alpha: Int = 0xFF): Long {
    val c = v * s
    val x = c * (1f - abs(((h / 60f) % 2f) - 1f))
    val m = v - c
    val (r1, g1, b1) = when {
        h < 60f -> Triple(c, x, 0f)
        h < 120f -> Triple(x, c, 0f)
        h < 180f -> Triple(0f, c, x)
        h < 240f -> Triple(0f, x, c)
        h < 300f -> Triple(x, 0f, c)
        else -> Triple(c, 0f, x)
    }
    val r = ((r1 + m) * 255f).roundToInt().coerceIn(0, 255)
    val g = ((g1 + m) * 255f).roundToInt().coerceIn(0, 255)
    val b = ((b1 + m) * 255f).roundToInt().coerceIn(0, 255)
    return ((alpha.toLong() and 0xFFL) shl 24) or
        ((r.toLong() and 0xFFL) shl 16) or
        ((g.toLong() and 0xFFL) shl 8) or
        (b.toLong() and 0xFFL)
}
