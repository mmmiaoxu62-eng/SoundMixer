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
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.AutoFixOff
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.soundmixer.app.R
import com.soundmixer.app.data.CustomFillSurface
import com.soundmixer.app.data.CustomImageMode
import com.soundmixer.app.data.CustomSliderCodec
import com.soundmixer.app.data.CustomSliderConfig
import com.soundmixer.app.data.CustomSliderIndicator
import com.soundmixer.app.data.CustomSliderShape
import com.soundmixer.app.data.CustomSliderSkin
import com.soundmixer.app.data.CustomSliderTemplates
import com.soundmixer.app.data.CustomThumbStyle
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
    THUMB,
    COLOR,
    PHOTO,
    DRAW,
}

private enum class ColorTarget {
    FILL_TOP,
    FILL_BOTTOM,
    TRACK,
    BORDER,
    THUMB,
}

private val QUICK_COLOR_SWATCHES = listOf(
    0xFF38BDF8L,
    0xFF3B82F6L,
    0xFF8B5CF6L,
    0xFFEC4899L,
    0xFFF43F5EL,
    0xFFF97316L,
    0xFFFACC15L,
    0xFF10B981L,
    0xFF14B8A6L,
    0xFFFFFFFFL,
    0xFF94A3B8L,
    0xFF181C24L,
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
 * Full-screen interactive DIY Custom Slider Studio v2.2:
 * - Multi-skin manager (switch / save new named skins / delete) + 4 one-tap starter templates
 * - 5 Editor Tabs: Shape & FX, Thumb (11 styles + avatar + hand-drawn charm), HSV Colors,
 *   Photo (with pinch-zoom & pan framing + vignette), and Finger Drawing Canvas!
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CustomSliderStudioDialog(
    skins: List<CustomSliderSkin>,
    activeSkin: CustomSliderSkin,
    customPhoto: ImageBitmap?,
    customDrawing: ImageBitmap?,
    customThumbPhoto: ImageBitmap?,
    customThumbDrawing: ImageBitmap?,
    darkTheme: Boolean,
    isAccessibilityRunning: Boolean,
    enableHaptics: Boolean,
    onSelectSkin: (skinId: String) -> Unit,
    onCreateNewSkin: (name: String, copyFromActive: Boolean) -> Unit,
    onRenameSkin: (skinId: String, newName: String) -> Unit,
    onImportRecipeCode: (rawCode: String) -> Unit,
    onRecipeCopied: () -> Unit,
    onDeleteSkin: (skinId: String) -> Unit,
    onUpdateConfig: (CustomSliderConfig) -> Unit,
    onImportPhotoUri: (Uri) -> Unit,
    onClearPhoto: () -> Unit,
    onSaveDrawing: (strokes: List<DrawingStroke>, keepExistingBase: Boolean) -> Unit,
    onClearDrawing: () -> Unit,
    onImportThumbPhotoUri: (Uri) -> Unit,
    onClearThumbPhoto: () -> Unit,
    onSaveThumbDrawing: (strokes: List<DrawingStroke>, keepExistingBase: Boolean) -> Unit,
    onClearThumbDrawing: () -> Unit,
    onResetCustomConfig: () -> Unit,
    onApplyAsActiveStyle: () -> Unit,
    onTestFloatingOverlay: () -> Unit,
    onDismiss: () -> Unit,
) {
    val config = activeSkin.config
    var activeSection by remember { mutableStateOf(StudioSection.SHAPE) }
    var demoFraction by remember { mutableFloatStateOf(0.68f) }
    var showNewSkinDialog by remember { mutableStateOf(false) }
    var showRenameSkinDialog by remember { mutableStateOf(false) }
    var showImportRecipeDialog by remember { mutableStateOf(false) }
    val clipboard = LocalClipboardManager.current

    // Lifted draft strokes survive Studio tab switches so unsaved drawings are never lost
    val draftBodyStrokes = remember(activeSkin.id) { mutableStateListOf<DrawingStroke>() }
    val draftThumbStrokes = remember(activeSkin.id) { mutableStateListOf<DrawingStroke>() }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) onImportPhotoUri(uri)
    }

    val thumbPhotoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) onImportThumbPhotoUri(uri)
    }

    if (showNewSkinDialog) {
        NewSkinDialog(
            onConfirm = { name, copyFromActive ->
                showNewSkinDialog = false
                onCreateNewSkin(name, copyFromActive)
            },
            onDismiss = { showNewSkinDialog = false },
        )
    }

    if (showRenameSkinDialog) {
        RenameSkinDialog(
            initialName = activeSkin.name,
            onConfirm = { newName ->
                showRenameSkinDialog = false
                onRenameSkin(activeSkin.id, newName)
            },
            onDismiss = { showRenameSkinDialog = false },
        )
    }

    if (showImportRecipeDialog) {
        ImportRecipeDialog(
            onImport = { code ->
                showImportRecipeDialog = false
                onImportRecipeCode(code)
            },
            onDismiss = { showImportRecipeDialog = false },
        )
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
                        IconButton(
                            onClick = {
                                val recipe = CustomSliderCodec.encodeRecipe(activeSkin.name, config)
                                clipboard.setText(AnnotatedString(recipe))
                                onRecipeCopied()
                            },
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Share,
                                contentDescription = stringResource(R.string.action_share_recipe),
                            )
                        }
                        IconButton(onClick = { showImportRecipeDialog = true }) {
                            Icon(
                                imageVector = Icons.Rounded.ContentPaste,
                                contentDescription = stringResource(R.string.action_import_recipe),
                            )
                        }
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
                // Saved Skins Strip (switch / create / delete)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                ) {
                    skins.forEach { skin ->
                        val isSelected = skin.id == activeSkin.id
                        FilterChip(
                            selected = isSelected,
                            onClick = { onSelectSkin(skin.id) },
                            shape = RoundedCornerShape(12.dp),
                            label = { Text(skin.name) },
                            trailingIcon = if (skins.size > 1 && skin.id != CustomSliderSkin.DEFAULT_SKIN_ID) {
                                {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = stringResource(R.string.action_delete),
                                        modifier = Modifier
                                            .size(16.dp)
                                            .clickable { onDeleteSkin(skin.id) },
                                    )
                                }
                            } else {
                                null
                            },
                        )
                    }
                    FilledTonalButton(
                        onClick = { showRenameSkinDialog = true },
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Edit,
                            contentDescription = null,
                            modifier = Modifier.size(15.dp),
                        )
                        Spacer(Modifier.width(3.dp))
                        Text(
                            text = stringResource(R.string.action_rename_skin),
                            style = MaterialTheme.typography.labelMedium,
                        )
                    }
                    FilledTonalButton(
                        onClick = { showNewSkinDialog = true },
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(Modifier.width(3.dp))
                        Text(
                            text = stringResource(R.string.action_new_custom_skin),
                            style = MaterialTheme.typography.labelMedium,
                        )
                    }
                }

                // Live Preview Stage (compact when drawing body so drawing canvas gets full space)
                if (activeSection != StudioSection.DRAW) {
                    StudioPreviewHeader(
                        config = config,
                        customPhoto = customPhoto,
                        customDrawing = customDrawing,
                        customThumbPhoto = customThumbPhoto,
                        customThumbDrawing = customThumbDrawing,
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

                // 5 Scrollable Editor Tabs
                ScrollableTabRow(
                    selectedTabIndex = activeSection.ordinal,
                    edgePadding = 12.dp,
                ) {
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

                when (activeSection) {
                    StudioSection.SHAPE -> ShapeAndFxEditorSection(
                        config = config,
                        onUpdateConfig = onUpdateConfig,
                        modifier = Modifier
                            .weight(1f)
                            .verticalScroll(rememberScrollState())
                            .padding(16.dp),
                    )

                    StudioSection.THUMB -> ThumbEditorSection(
                        config = config,
                        hasThumbPhoto = customThumbPhoto != null,
                        savedThumbDrawing = customThumbDrawing,
                        draftThumbStrokes = draftThumbStrokes,
                        onUpdateConfig = onUpdateConfig,
                        onPickThumbPhoto = {
                            thumbPhotoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                            )
                        },
                        onClearThumbPhoto = onClearThumbPhoto,
                        onSaveThumbDrawing = onSaveThumbDrawing,
                        onClearThumbDrawing = onClearThumbDrawing,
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
                        customPhoto = customPhoto,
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
                        draftStrokes = draftBodyStrokes,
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
private fun NewSkinDialog(
    onConfirm: (name: String, copyFromActive: Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    var skinName by remember { mutableStateOf("") }
    var copyActive by remember { mutableStateOf(true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.custom_new_skin_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = skinName,
                    onValueChange = { if (it.length <= 14) skinName = it },
                    placeholder = { Text(stringResource(R.string.custom_new_skin_hint)) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = stringResource(R.string.custom_new_skin_copy_current),
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Switch(
                        checked = copyActive,
                        onCheckedChange = { copyActive = it },
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = skinName.trim().isNotEmpty(),
                onClick = { onConfirm(skinName.trim(), copyActive) },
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

@Composable
private fun RenameSkinDialog(
    initialName: String,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var name by remember(initialName) { mutableStateOf(initialName) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.custom_rename_skin_title)) },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { if (it.length <= 16) name = it },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth(),
            )
        },
        confirmButton = {
            TextButton(
                enabled = name.trim().isNotEmpty(),
                onClick = { onConfirm(name.trim()) },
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

@Composable
private fun ImportRecipeDialog(
    onImport: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var rawCode by remember { mutableStateOf("") }
    val previewValid = CustomSliderCodec.decodeRecipe(rawCode) != null
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.custom_import_recipe_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.custom_import_recipe_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = rawCode,
                    onValueChange = { rawCode = it },
                    placeholder = { Text("SM2:eyJ...") },
                    minLines = 2,
                    maxLines = 4,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = previewValid,
                onClick = { onImport(rawCode.trim()) },
            ) {
                Text(stringResource(R.string.action_import_recipe))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        },
    )
}

@Composable
private fun StudioPreviewHeader(
    config: CustomSliderConfig,
    customPhoto: ImageBitmap?,
    customDrawing: ImageBitmap?,
    customThumbPhoto: ImageBitmap?,
    customThumbDrawing: ImageBitmap?,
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
            .padding(horizontal = 16.dp, vertical = 6.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(backdrop)
            .padding(horizontal = 16.dp, vertical = 10.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(18.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.width(76.dp),
            ) {
                StyledVerticalFader(
                    style = OverlaySliderStyle.CUSTOM,
                    fraction = demoFraction,
                    accentColor = Color(config.fillTopArgb),
                    secondaryGradientColor = Color(config.fillBottomArgb),
                    isMuted = false,
                    barHeight = 140.dp,
                    darkTheme = darkTheme,
                    interactive = true,
                    enableHaptics = enableHaptics,
                    customConfig = config,
                    customPhoto = customPhoto,
                    customDrawing = customDrawing,
                    customThumbPhoto = customThumbPhoto,
                    customThumbDrawing = customThumbDrawing,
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
                    Spacer(Modifier.height(8.dp))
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
private fun ShapeAndFxEditorSection(
    config: CustomSliderConfig,
    onUpdateConfig: (CustomSliderConfig) -> Unit,
    modifier: Modifier = Modifier,
) {
    // Helper preserving user's already-imported photos/drawings when applying a starter template
    fun applyTemplatePreservingMedia(tpl: CustomSliderConfig) {
        onUpdateConfig(
            tpl.copy(
                photoEnabled = config.photoEnabled,
                photoMode = config.photoMode,
                photoAlpha = config.photoAlpha,
                photoScale = config.photoScale,
                photoOffsetX = config.photoOffsetX,
                photoOffsetY = config.photoOffsetY,
                photoVignette = config.photoVignette,
                photoVersion = config.photoVersion,
                drawingEnabled = config.drawingEnabled,
                drawingMode = config.drawingMode,
                drawingAlpha = config.drawingAlpha,
                drawingVersion = config.drawingVersion,
                thumbPhotoVersion = config.thumbPhotoVersion,
                thumbDrawingVersion = config.thumbDrawingVersion,
            ),
        )
    }

    Column(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier,
    ) {
        // 4 One-Tap Inspiration Templates
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = Icons.Rounded.AutoAwesome,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(16.dp),
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = stringResource(R.string.custom_label_templates),
                style = MaterialTheme.typography.titleSmall,
            )
        }
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            FilledTonalButton(
                onClick = { applyTemplatePreservingMedia(CustomSliderTemplates.crystalPaw()) },
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
            ) { Text(stringResource(R.string.custom_tpl_crystal_paw), style = MaterialTheme.typography.labelMedium) }
            FilledTonalButton(
                onClick = { applyTemplatePreservingMedia(CustomSliderTemplates.cyberLaser()) },
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
            ) { Text(stringResource(R.string.custom_tpl_cyber_laser), style = MaterialTheme.typography.labelMedium) }
            FilledTonalButton(
                onClick = { applyTemplatePreservingMedia(CustomSliderTemplates.blackGoldFader()) },
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
            ) { Text(stringResource(R.string.custom_tpl_black_gold), style = MaterialTheme.typography.labelMedium) }
            FilledTonalButton(
                onClick = { applyTemplatePreservingMedia(CustomSliderTemplates.ledCrystal()) },
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
            ) { Text(stringResource(R.string.custom_tpl_led_crystal), style = MaterialTheme.typography.labelMedium) }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))

        Text(text = stringResource(R.string.custom_label_shape), style = MaterialTheme.typography.titleSmall)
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

        // Fill Surface FX (Flat / Wave / Laser / LED Segments / Dots)
        Text(text = stringResource(R.string.custom_label_fill_surface), style = MaterialTheme.typography.titleSmall)
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            CustomFillSurface.entries.forEach { surf ->
                FilterChip(
                    selected = config.fillSurface == surf,
                    onClick = { onUpdateConfig(config.copy(fillSurface = surf)) },
                    shape = RoundedCornerShape(12.dp),
                    label = { Text(stringResource(fillSurfaceLabelRes(surf))) },
                )
            }
        }

        OptionSwitchRow(
            title = stringResource(R.string.custom_label_glass_highlight),
            subtitle = null,
            checked = config.glassHighlight,
            enabled = true,
            onCheckedChange = { onUpdateConfig(config.copy(glassHighlight = it)) },
        )
        OptionSwitchRow(
            title = stringResource(R.string.custom_label_neon_glow),
            subtitle = null,
            checked = config.neonGlow,
            enabled = true,
            onCheckedChange = { onUpdateConfig(config.copy(neonGlow = it)) },
        )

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

        Text(text = stringResource(R.string.custom_label_indicator), style = MaterialTheme.typography.titleSmall)
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            listOf(
                CustomSliderIndicator.GLOW_BAR,
                CustomSliderIndicator.GAUGE_TICKS,
                CustomSliderIndicator.NONE,
            ).forEach { ind ->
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
private fun ThumbEditorSection(
    config: CustomSliderConfig,
    hasThumbPhoto: Boolean,
    savedThumbDrawing: ImageBitmap?,
    draftThumbStrokes: MutableList<DrawingStroke>,
    onUpdateConfig: (CustomSliderConfig) -> Unit,
    onPickThumbPhoto: () -> Unit,
    onClearThumbPhoto: () -> Unit,
    onSaveThumbDrawing: (strokes: List<DrawingStroke>, keepExistingBase: Boolean) -> Unit,
    onClearThumbDrawing: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val activeThumb = config.effectiveThumbStyle

    Column(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier,
    ) {
        Text(
            text = stringResource(R.string.custom_thumb_desc),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            CustomThumbStyle.entries.forEach { tStyle ->
                FilterChip(
                    selected = activeThumb == tStyle,
                    onClick = {
                        onUpdateConfig(
                            config.copy(
                                thumbStyle = tStyle,
                                indicator = if (tStyle == CustomThumbStyle.NONE && config.indicator == CustomSliderIndicator.KNOB) {
                                    CustomSliderIndicator.GLOW_BAR
                                } else {
                                    config.indicator
                                },
                            ),
                        )
                    },
                    shape = RoundedCornerShape(12.dp),
                    label = { Text(stringResource(thumbStyleLabelRes(tStyle))) },
                )
            }
        }

        if (activeThumb != CustomThumbStyle.NONE) {
            LabeledSliderRow(
                label = stringResource(R.string.custom_label_thumb_size, config.clampedThumbSizeDp),
                value = config.clampedThumbSizeDp.toFloat(),
                valueRange = 16f..38f,
                onValueChange = { onUpdateConfig(config.copy(thumbSizeDp = it.roundToInt())) },
            )

            OptionSwitchRow(
                title = stringResource(R.string.custom_label_thumb_glow),
                subtitle = null,
                checked = config.thumbGlow,
                enabled = true,
                onCheckedChange = { onUpdateConfig(config.copy(thumbGlow = it)) },
            )
        }

        // Photo Avatar Picker for Thumb
        if (activeThumb == CustomThumbStyle.PHOTO) {
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Button(
                    onClick = onPickThumbPhoto,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(Icons.Rounded.Image, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        stringResource(
                            if (hasThumbPhoto) R.string.action_replace_thumb_photo else R.string.action_import_thumb_photo,
                        ),
                    )
                }
                if (hasThumbPhoto) {
                    OutlinedButton(onClick = onClearThumbPhoto, shape = RoundedCornerShape(12.dp)) {
                        Text(stringResource(R.string.action_clear))
                    }
                }
            }
        }

        // Inline Mini Square Finger-Drawing Canvas for Hand-Drawn Thumb Charm!
        if (activeThumb == CustomThumbStyle.DRAWING) {
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
            ThumbMiniDrawingPad(
                savedThumbDrawing = savedThumbDrawing,
                thumbDrawingVersion = config.thumbDrawingVersion,
                strokes = draftThumbStrokes,
                onSaveThumbDrawing = onSaveThumbDrawing,
                onClearThumbDrawing = onClearThumbDrawing,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ThumbMiniDrawingPad(
    savedThumbDrawing: ImageBitmap?,
    thumbDrawingVersion: Long,
    strokes: MutableList<DrawingStroke>,
    onSaveThumbDrawing: (strokes: List<DrawingStroke>, keepExistingBase: Boolean) -> Unit,
    onClearThumbDrawing: () -> Unit,
) {
    var activeStroke by remember { mutableStateOf<DrawingStroke?>(null) }
    var keepBase by remember(thumbDrawingVersion) { mutableStateOf(savedThumbDrawing != null) }
    var brushColor by remember { mutableLongStateOf(0xFFFF7AA2L) }
    var brushRatio by remember { mutableFloatStateOf(0.085f) }
    var eraser by remember { mutableStateOf(false) }

    Row(
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.Top,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(136.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(Color(0xFF1A1E28))
                .border(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.65f), RoundedCornerShape(20.dp))
                .pointerInput(brushColor, brushRatio, eraser) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        down.consume()
                        val w = size.width.toFloat().coerceAtLeast(1f)
                        val h = size.height.toFloat().coerceAtLeast(1f)
                        fun norm(x: Float, y: Float) = NormalizedPoint((x / w).coerceIn(0f, 1f), (y / h).coerceIn(0f, 1f))
                        val pts = mutableListOf(norm(down.position.x, down.position.y))
                        activeStroke = DrawingStroke(pts.toList(), brushColor, brushRatio, eraser)
                        val pid = down.id
                        while (true) {
                            val ev = awaitPointerEvent()
                            val ch = ev.changes.firstOrNull { it.id == pid } ?: ev.changes.firstOrNull()
                            if (ch == null || !ch.pressed) break
                            if (ch.positionChanged()) {
                                ch.consume()
                                pts.add(norm(ch.position.x, ch.position.y))
                                activeStroke = DrawingStroke(pts.toList(), brushColor, brushRatio, eraser)
                            }
                        }
                        activeStroke?.let { strokes.add(it) }
                        activeStroke = null
                    }
                },
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen },
            ) {
                if (keepBase && savedThumbDrawing != null) {
                    Image(
                        bitmap = savedThumbDrawing,
                        contentDescription = null,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val all = if (activeStroke != null) strokes + activeStroke!! else strokes
                    for (s in all) drawVectorStroke(s)
                }
            }
        }

        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.weight(1f),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FilterChip(
                    selected = !eraser,
                    onClick = { eraser = false },
                    shape = RoundedCornerShape(12.dp),
                    label = { Text(stringResource(R.string.custom_tool_brush)) },
                )
                FilterChip(
                    selected = eraser,
                    onClick = { eraser = true },
                    shape = RoundedCornerShape(12.dp),
                    label = { Text(stringResource(R.string.custom_tool_eraser)) },
                )
            }
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                BRUSH_COLOR_SWATCHES.forEach { argb ->
                    val chosen = !eraser && brushColor == argb
                    Box(
                        modifier = Modifier
                            .size(24.dp)
                            .clip(CircleShape)
                            .border(
                                width = if (chosen) 2.dp else 1.dp,
                                color = if (chosen) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                                shape = CircleShape,
                            )
                            .padding(2.dp)
                            .clip(CircleShape)
                            .background(Color(argb))
                            .clickable {
                                eraser = false
                                brushColor = argb
                            },
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedButton(
                    onClick = { if (strokes.isNotEmpty()) strokes.removeAt(strokes.lastIndex) },
                    enabled = strokes.isNotEmpty(),
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                ) { Text(stringResource(R.string.action_undo), style = MaterialTheme.typography.labelMedium) }
                OutlinedButton(
                    onClick = {
                        strokes.clear()
                        keepBase = false
                        onClearThumbDrawing()
                    },
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                ) { Text(stringResource(R.string.action_clear), style = MaterialTheme.typography.labelMedium) }
            }
            Button(
                onClick = {
                    onSaveThumbDrawing(strokes.toList(), keepBase)
                    strokes.clear()
                    keepBase = true
                },
                enabled = strokes.isNotEmpty(),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(stringResource(R.string.action_save_thumb_drawing))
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
        ColorTarget.THUMB -> config.thumbArgb
    }

    fun applyArgb(newArgb: Long) {
        val updated = when (target) {
            ColorTarget.FILL_TOP -> config.copy(fillTopArgb = newArgb)
            ColorTarget.FILL_BOTTOM -> config.copy(fillBottomArgb = newArgb)
            ColorTarget.TRACK -> config.copy(trackArgb = newArgb)
            ColorTarget.BORDER -> config.copy(borderArgb = newArgb)
            ColorTarget.THUMB -> config.copy(thumbArgb = newArgb)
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
                            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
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
    customPhoto: ImageBitmap?,
    onPickPhoto: () -> Unit,
    onUpdateConfig: (CustomSliderConfig) -> Unit,
    onClearPhoto: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val hasPhoto = customPhoto != null
    Column(
        verticalArrangement = Arrangement.spacedBy(12.dp),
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
                Icon(Icons.Rounded.Image, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(
                    stringResource(
                        if (hasPhoto) R.string.action_replace_photo else R.string.action_import_photo,
                    ),
                )
            }
            if (hasPhoto) {
                OutlinedButton(onClick = onClearPhoto, shape = RoundedCornerShape(12.dp)) {
                    Icon(Icons.Rounded.DeleteOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(stringResource(R.string.action_clear))
                }
            }
        }

        if (customPhoto != null) {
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

            // Interactive Pinch-Zoom & Drag-Pan Photo Framing Box!
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                ) {
                    val frameShape = customSliderShape(config.shape, (config.clampedCornerDp * 1.4f).dp)
                    Box(
                        modifier = Modifier
                            .width(72.dp)
                            .height(172.dp)
                            .clip(frameShape)
                            .background(Color(config.trackArgb))
                            .border(1.5.dp, MaterialTheme.colorScheme.primary, frameShape)
                            .pointerInput(config) {
                                detectTransformGestures { _, pan, zoom, _ ->
                                    val nextScale = (config.clampedPhotoScale * zoom).coerceIn(1f, 3f)
                                    val dx = (pan.x / size.width.coerceAtLeast(1)) * 1.6f
                                    val dy = (pan.y / size.height.coerceAtLeast(1)) * 1.6f
                                    onUpdateConfig(
                                        config.copy(
                                            photoScale = nextScale,
                                            photoOffsetX = (config.clampedPhotoOffsetX + dx).coerceIn(-1f, 1f),
                                            photoOffsetY = (config.clampedPhotoOffsetY + dy).coerceIn(-1f, 1f),
                                        ),
                                    )
                                }
                            },
                    ) {
                        Image(
                            bitmap = customPhoto,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer {
                                    val sc = config.clampedPhotoScale
                                    scaleX = sc
                                    scaleY = sc
                                    val maxX = size.width * (sc - 1f) * 0.5f + size.width * 0.25f
                                    val maxY = size.height * (sc - 1f) * 0.5f + size.height * 0.25f
                                    translationX = config.clampedPhotoOffsetX * maxX
                                    translationY = config.clampedPhotoOffsetY * maxY
                                },
                        )
                    }

                    Column(
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(
                            text = stringResource(R.string.custom_photo_framing_title),
                            style = MaterialTheme.typography.titleSmall,
                        )
                        Text(
                            text = stringResource(R.string.custom_photo_framing_hint),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        LabeledSliderRow(
                            label = stringResource(
                                R.string.custom_label_photo_zoom,
                                (config.clampedPhotoScale * 100f).roundToInt(),
                            ),
                            value = config.clampedPhotoScale,
                            valueRange = 1f..3f,
                            onValueChange = { onUpdateConfig(config.copy(photoScale = it)) },
                        )
                        TextButton(
                            onClick = {
                                onUpdateConfig(
                                    config.copy(photoScale = 1f, photoOffsetX = 0f, photoOffsetY = 0f),
                                )
                            },
                        ) {
                            Text(stringResource(R.string.action_reset_photo_framing))
                        }
                    }
                }
            }

            Text(text = stringResource(R.string.custom_label_image_mode), style = MaterialTheme.typography.titleSmall)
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

            LabeledSliderRow(
                label = stringResource(
                    R.string.custom_label_photo_vignette,
                    (config.clampedPhotoVignette * 100f).roundToInt(),
                ),
                value = config.clampedPhotoVignette,
                valueRange = 0f..0.65f,
                onValueChange = { onUpdateConfig(config.copy(photoVignette = it)) },
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DrawingEditorSection(
    config: CustomSliderConfig,
    customPhoto: ImageBitmap?,
    savedDrawing: ImageBitmap?,
    draftStrokes: MutableList<DrawingStroke>,
    onUpdateConfig: (CustomSliderConfig) -> Unit,
    onSaveDrawing: (strokes: List<DrawingStroke>, keepExistingBase: Boolean) -> Unit,
    onClearDrawing: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val strokes = draftStrokes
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
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.width(142.dp),
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .width(136.dp)
                    .height(330.dp)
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
                            activeStroke?.let { finished -> strokes.add(finished) }
                            activeStroke = null
                        }
                    },
            ) {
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
                        for (stroke in allStrokes) drawVectorStroke(stroke)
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

        Column(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState()),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FilterChip(
                    selected = !eraserMode,
                    onClick = { eraserMode = false },
                    shape = RoundedCornerShape(12.dp),
                    leadingIcon = { Icon(Icons.Rounded.Brush, null, Modifier.size(15.dp)) },
                    label = { Text(stringResource(R.string.custom_tool_brush)) },
                )
                FilterChip(
                    selected = eraserMode,
                    onClick = { eraserMode = true },
                    shape = RoundedCornerShape(12.dp),
                    leadingIcon = { Icon(Icons.Rounded.AutoFixOff, null, Modifier.size(15.dp)) },
                    label = { Text(stringResource(R.string.custom_tool_eraser)) },
                )
            }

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

            LabeledSliderRow(
                label = stringResource(R.string.custom_label_brush_size, (brushSizePxRatio * 100f).roundToInt()),
                value = brushSizePxRatio,
                valueRange = 0.02f..0.16f,
                onValueChange = { brushSizePxRatio = it },
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = { if (strokes.isNotEmpty()) strokes.removeAt(strokes.lastIndex) },
                    enabled = strokes.isNotEmpty(),
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                ) {
                    Icon(Icons.AutoMirrored.Rounded.Undo, null, Modifier.size(16.dp))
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
                    Icon(Icons.Rounded.DeleteOutline, null, Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(stringResource(R.string.action_clear))
                }
            }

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
        style = Stroke(width = strokeW, cap = StrokeCap.Round, join = StrokeJoin.Round),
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
    StudioSection.THUMB -> Icons.Rounded.TouchApp
    StudioSection.COLOR -> Icons.Rounded.Palette
    StudioSection.PHOTO -> Icons.Rounded.Image
    StudioSection.DRAW -> Icons.Rounded.Brush
}

private fun studioSectionLabelRes(section: StudioSection): Int = when (section) {
    StudioSection.SHAPE -> R.string.custom_tab_shape
    StudioSection.THUMB -> R.string.custom_tab_thumb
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

private fun fillSurfaceLabelRes(surface: CustomFillSurface): Int = when (surface) {
    CustomFillSurface.FLAT -> R.string.custom_surface_flat
    CustomFillSurface.WAVE -> R.string.custom_surface_wave
    CustomFillSurface.LASER -> R.string.custom_surface_laser
    CustomFillSurface.SEGMENTS -> R.string.custom_surface_segments
    CustomFillSurface.DOTS -> R.string.custom_surface_dots
}

private fun thumbStyleLabelRes(thumb: CustomThumbStyle): Int = when (thumb) {
    CustomThumbStyle.NONE -> R.string.custom_thumb_none
    CustomThumbStyle.KNOB -> R.string.custom_thumb_knob
    CustomThumbStyle.METAL_CAP -> R.string.custom_thumb_metal_cap
    CustomThumbStyle.PILL_HANDLE -> R.string.custom_thumb_pill_handle
    CustomThumbStyle.DIAMOND -> R.string.custom_thumb_diamond
    CustomThumbStyle.HEART -> R.string.custom_thumb_heart
    CustomThumbStyle.STAR -> R.string.custom_thumb_star
    CustomThumbStyle.MUSIC_NOTE -> R.string.custom_thumb_music_note
    CustomThumbStyle.PAW -> R.string.custom_thumb_paw
    CustomThumbStyle.PHOTO -> R.string.custom_thumb_photo
    CustomThumbStyle.DRAWING -> R.string.custom_thumb_drawing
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
    ColorTarget.THUMB -> R.string.custom_color_thumb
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
