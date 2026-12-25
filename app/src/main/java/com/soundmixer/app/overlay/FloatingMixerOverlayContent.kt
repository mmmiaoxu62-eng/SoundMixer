package com.soundmixer.app.overlay

import android.graphics.drawable.Drawable
import android.media.AudioManager
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeDown
import androidx.compose.material.icons.automirrored.rounded.VolumeMute
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material.icons.rounded.WorkOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.soundmixer.app.R
import com.soundmixer.app.audio.AudioPlaybackReflect
import com.soundmixer.app.audio.SystemAudioStream
import com.soundmixer.app.audio.SystemStreamVolume
import com.soundmixer.app.data.AppSliderStyleRef
import com.soundmixer.app.data.CustomSliderConfig
import com.soundmixer.app.data.CustomSliderSkin
import com.soundmixer.app.data.CustomThumbStyle
import com.soundmixer.app.data.MixerRepository
import com.soundmixer.app.data.OverlayAccentPreset
import com.soundmixer.app.data.OverlayEdgeSide
import com.soundmixer.app.data.OverlaySliderStyle
import com.soundmixer.app.data.ResolvedAppSliderStyle
import com.soundmixer.app.data.SceneIconKey
import com.soundmixer.app.data.VolumeScene
import com.soundmixer.app.ui.ActiveAppMixerItem
import com.soundmixer.app.ui.components.AppIconImage
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * Refined transparent floating volume sidebar HUD:
 * - Zero boxy card backdrop; whisper-thin edge gradient protects legibility on pure-white screens
 * - Spring slide-in / slide-out from chosen edge + staggered 30ms pillar reveal on expansion
 * - Clean "Slider + Icon" silhouette: percentage floats with rolling tabular digits only while
 *   actively dragging or adjusting, and labels appear only when expanded
 * - Per-app dominant icon accent colors, 4-tier dynamic volume icons with Crossfade,
 *   and Media-first default collapsed mode when foreground-app priority is OFF
 */
@Composable
fun FloatingMixerOverlayContent(
    repository: MixerRepository,
    overlayVisibleFlow: StateFlow<Boolean>,
    initialExpanded: Boolean = false,
    onPillarCountChanged: (Int) -> Unit,
    onUserInteraction: () -> Unit,
    onDraggingChanged: (Boolean) -> Unit,
    onOpenMainApp: () -> Unit,
    onDismiss: () -> Unit,
) {
    val shizukuStatus by repository.shizukuStatus.collectAsState()
    val systemStreams by repository.systemStreams.collectAsState()
    val ringerMode by repository.ringerMode.collectAsState()
    val activePlayers by repository.activePlayers.collectAsState()
    val installedApps by repository.installedApps.collectAsState()
    val effectiveRules by repository.effectiveRules.collectAsState()
    val appearance by repository.overlayAppearance.collectAsState()
    val customSkins by repository.customSkins.collectAsState()
    val activeCustomSkinId by repository.activeCustomSkinId.collectAsState()
    val customScenes by repository.customScenes.collectAsState()
    val foregroundAppPriority by repository.volumeKeyForegroundApp.collectAsState()
    val overlayVisible by overlayVisibleFlow.collectAsState()
    val scope = rememberCoroutineScope()

    val activeSkin = remember(customSkins, activeCustomSkinId) {
        customSkins.firstOrNull { it.id == activeCustomSkinId }
            ?: customSkins.firstOrNull()
            ?: CustomSliderSkin(id = CustomSliderSkin.DEFAULT_SKIN_ID, name = "My Slider")
    }
    val customConfig = activeSkin.config

    val isCustomStyle = appearance.style == OverlaySliderStyle.CUSTOM
    val customPhoto by produceState<ImageBitmap?>(
        initialValue = null,
        isCustomStyle,
        activeSkin.id,
        customConfig.photoEnabled,
        customConfig.photoVersion,
    ) {
        value = if (isCustomStyle && customConfig.photoEnabled) {
            repository.loadCustomPhotoBitmap(activeSkin.id, customConfig.photoVersion)?.asImageBitmap()
        } else {
            null
        }
    }
    val customDrawing by produceState<ImageBitmap?>(
        initialValue = null,
        isCustomStyle,
        activeSkin.id,
        customConfig.drawingEnabled,
        customConfig.drawingVersion,
    ) {
        value = if (isCustomStyle && customConfig.drawingEnabled) {
            repository.loadCustomDrawingBitmap(activeSkin.id, customConfig.drawingVersion)?.asImageBitmap()
        } else {
            null
        }
    }
    val customThumbPhoto by produceState<ImageBitmap?>(
        initialValue = null,
        isCustomStyle,
        activeSkin.id,
        customConfig.thumbStyle,
        customConfig.thumbPhotoVersion,
    ) {
        value = if (isCustomStyle &&
            customConfig.effectiveThumbStyle == CustomThumbStyle.PHOTO &&
            customConfig.thumbPhotoVersion > 0L
        ) {
            repository.loadCustomThumbPhotoBitmap(activeSkin.id, customConfig.thumbPhotoVersion)?.asImageBitmap()
        } else {
            null
        }
    }
    val customThumbDrawing by produceState<ImageBitmap?>(
        initialValue = null,
        isCustomStyle,
        activeSkin.id,
        customConfig.thumbStyle,
        customConfig.thumbDrawingVersion,
    ) {
        value = if (isCustomStyle &&
            customConfig.effectiveThumbStyle == CustomThumbStyle.DRAWING &&
            customConfig.thumbDrawingVersion > 0L
        ) {
            repository.loadCustomThumbDrawingBitmap(activeSkin.id, customConfig.thumbDrawingVersion)?.asImageBitmap()
        } else {
            null
        }
    }

    var isExpanded by remember(initialExpanded) { mutableStateOf(initialExpanded) }
    var showScenesStrip by remember { mutableStateOf(false) }
    var singleMediaBubbleVisible by remember { mutableStateOf(false) }
    var singleMediaPercent by remember { mutableIntStateOf(0) }
    var singleMediaMuted by remember { mutableStateOf(false) }

    // Smooth GPU-accelerated slide+fade that preserves constant WindowManager WRAP_CONTENT height
    val revealProgress = remember { Animatable(0f) }
    LaunchedEffect(overlayVisible) {
        if (overlayVisible) {
            revealProgress.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = 0.78f,
                    stiffness = Spring.StiffnessMediumLow,
                ),
            )
        } else {
            revealProgress.animateTo(
                targetValue = 0f,
                animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing),
            )
        }
    }

    val installedByUid = remember(installedApps) { installedApps.groupBy { it.uid } }

    val activeItems = remember(activePlayers, installedByUid, effectiveRules) {
        activePlayers
            .groupBy { it.uid }
            .map { (uid, uidPlayers) ->
                val primaryPid = uidPlayers.firstOrNull {
                    it.playerState == AudioPlaybackReflect.PLAYER_STATE_STARTED
                }?.pid ?: uidPlayers.first().pid
                val appInfo = repository.resolveAppForUid(uid, installedByUid, primaryPid)
                val rule = effectiveRules[appInfo.packageName]
                val isPlaying = uidPlayers.any { it.playerState == AudioPlaybackReflect.PLAYER_STATE_STARTED }
                val isPaused = !isPlaying && uidPlayers.any { it.playerState == AudioPlaybackReflect.PLAYER_STATE_PAUSED }
                val limited = uidPlayers.firstOrNull { it.isNativeLimited }
                ActiveAppMixerItem(
                    uid = uid,
                    packageName = appInfo.packageName,
                    label = appInfo.label,
                    sessionCount = uidPlayers.size,
                    isPlaying = isPlaying,
                    isPaused = isPaused,
                    isNativeLimited = limited != null,
                    primaryEngineType = limited?.playerType ?: uidPlayers.first().playerType,
                    isDynamicsFallbackActive = uidPlayers.any { it.isDynamicsFallbackActive },
                    volumePercent = rule?.normalizedVolumePercent ?: 100,
                    isMuted = rule?.isMuted ?: false,
                    ignoreAudioFocus = rule?.ignoreAudioFocus ?: false,
                    useDynamicsFallback = rule?.useDynamicsFallback ?: false,
                    isCustomized = rule != null && !rule.isDefault,
                    sliderStyleRef = rule?.sliderStyleRef,
                )
            }
            .sortedWith(
                compareByDescending<ActiveAppMixerItem> { it.isPlaying }
                    .thenByDescending { it.isPaused }
                    .thenBy(String.CASE_INSENSITIVE_ORDER) { it.label },
            )
    }

    val mediaStream = systemStreams.firstOrNull { it.stream == SystemAudioStream.MEDIA }
    val showApps = shizukuStatus.isReady && (isExpanded || foregroundAppPriority)
    val visibleApps = if (showApps) activeItems else emptyList()

    val extraSystemStreams = remember(systemStreams, isExpanded) {
        if (!isExpanded) {
            emptyList()
        } else {
            listOf(
                SystemAudioStream.RING,
                SystemAudioStream.ALARM,
                SystemAudioStream.VOICE_CALL,
            ).mapNotNull { target -> systemStreams.firstOrNull { it.stream == target } }
        }
    }

    val displayedSystemCount = (if (mediaStream != null) 1 else 0) + extraSystemStreams.size
    val totalPillars = (displayedSystemCount + visibleApps.size).coerceAtLeast(1)

    LaunchedEffect(totalPillars) {
        onPillarCountChanged(totalPillars)
    }

    val screenHeightDp = LocalConfiguration.current.screenHeightDp
    val isLandscapeCompact = screenHeightDp < 440
    val barHeight: Dp = when {
        isLandscapeCompact -> 116.dp
        appearance.style.embedsBottomIcon -> 178.dp
        else -> 162.dp
    }
    val verticalGap = if (isLandscapeCompact) 6.dp else 10.dp
    val pillarSpacing = if (isLandscapeCompact) 8.dp else 10.dp

    val darkTheme = resolveOverlayDarkTheme(appearance.themeMode)
    val useCustomAccent = appearance.accentPreset != OverlayAccentPreset.WALLPAPER
    val (globalPrimary, globalSecondary) = resolveOverlayAccentPair(
        preset = appearance.accentPreset,
        darkTheme = darkTheme,
    )

    val floatingPillBg = if (darkTheme) Color(0xAD1A1D24) else Color(0xE0F8F9FD)
    val floatingPillBorder = BorderStroke(
        width = 0.75.dp,
        color = if (darkTheme) Color(0x36FFFFFF) else Color(0x22000000),
    )

    val isRightSide = appearance.side == OverlayEdgeSide.RIGHT
    // Soft edge-anchored shadow fade (~9% dark fading to transparent) so white sliders remain crisp on white pages
    val edgeContrastScrim = Brush.horizontalGradient(
        colors = if (isRightSide) {
            listOf(Color.Transparent, Color(0x0D000000), Color(0x18000000))
        } else {
            listOf(Color(0x18000000), Color(0x0D000000), Color.Transparent)
        },
    )

    val horizontalEdgePadding = if (isRightSide) {
        Modifier.padding(
            end = if (isLandscapeCompact) 6.dp else 10.dp,
            start = if (isLandscapeCompact) 6.dp else 8.dp,
            top = verticalGap,
            bottom = verticalGap,
        )
    } else {
        Modifier.padding(
            start = if (isLandscapeCompact) 6.dp else 10.dp,
            end = if (isLandscapeCompact) 6.dp else 8.dp,
            top = verticalGap,
            bottom = verticalGap,
        )
    }

    val pillarScrollState = rememberScrollState()
    val builtInScenes = VolumeScene.builtInScenes(
        stealthName = stringResource(R.string.scene_builtin_stealth),
        nightName = stringResource(R.string.scene_builtin_night),
        restoreName = stringResource(R.string.scene_builtin_restore),
    )
    val allOverlayScenes = remember(customScenes, builtInScenes) { customScenes + builtInScenes }

    LaunchedEffect(totalPillars) {
        if (totalPillars == 1) {
            showScenesStrip = false
        }
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer {
                val p = revealProgress.value.coerceIn(0f, 1.15f)
                alpha = p.coerceIn(0f, 1f)
                val slideOffset = (1f - revealProgress.value) * size.width
                translationX = if (isRightSide) slideOffset else -slideOffset
            }
            .background(edgeContrastScrim)
            .then(horizontalEdgePadding),
    ) {
        // Single-pillar Media-only mode: unified 38dp top slot swaps Ringer -> Rolling % during drag (zero dead gap!)
        if (totalPillars == 1) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.height(38.dp),
            ) {
                Crossfade(
                    targetState = singleMediaBubbleVisible,
                    animationSpec = tween(150),
                    label = "single_pillar_top_slot",
                ) { showBubble ->
                    if (showBubble) {
                        RollingPercentBubble(
                            percent = singleMediaPercent,
                            visible = true,
                            accentColor = globalPrimary,
                            isMuted = singleMediaMuted,
                            backgroundColor = floatingPillBg,
                            border = floatingPillBorder,
                        )
                    } else {
                        FloatingCircleAction(
                            backgroundColor = floatingPillBg,
                            border = floatingPillBorder,
                            onClick = {
                                onUserInteraction()
                                repository.cycleRingerMode()
                            },
                        ) {
                            RingerModeIcon(ringerMode = ringerMode)
                        }
                    }
                }
            }
            Spacer(Modifier.height(verticalGap))
        }

        // Side-by-side floating vertical pillars with staggered entrance + GPU scroll edge fade
        Row(
            horizontalArrangement = Arrangement.spacedBy(pillarSpacing, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.Top,
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                .drawWithContent {
                    drawContent()
                    val fadePx = 18.dp.toPx().coerceAtMost(size.width * 0.25f)
                    if (pillarScrollState.canScrollBackward && fadePx > 1f) {
                        drawRect(
                            brush = Brush.horizontalGradient(
                                colors = listOf(Color.Transparent, Color.Black),
                                startX = 0f,
                                endX = fadePx,
                            ),
                            topLeft = Offset.Zero,
                            size = Size(fadePx, size.height),
                            blendMode = BlendMode.DstIn,
                        )
                    }
                    if (pillarScrollState.canScrollForward && fadePx > 1f) {
                        drawRect(
                            brush = Brush.horizontalGradient(
                                colors = listOf(Color.Black, Color.Transparent),
                                startX = size.width - fadePx,
                                endX = size.width,
                            ),
                            topLeft = Offset(size.width - fadePx, 0f),
                            size = Size(fadePx, size.height),
                            blendMode = BlendMode.DstIn,
                        )
                    }
                }
                .horizontalScroll(pillarScrollState),
        ) {
            if (mediaStream != null) {
                SystemStreamVerticalPillar(
                    streamVolume = mediaStream,
                    style = appearance.style,
                    barHeight = barHeight,
                    darkTheme = darkTheme,
                    primaryAccent = globalPrimary,
                    secondaryAccent = globalSecondary,
                    useCustomAccent = useCustomAccent,
                    enableHaptics = appearance.enableHaptics,
                    customConfig = customConfig,
                    customPhoto = customPhoto,
                    customDrawing = customDrawing,
                    customThumbPhoto = customThumbPhoto,
                    customThumbDrawing = customThumbDrawing,
                    showInlineBubble = totalPillars > 1,
                    showBottomLabel = isExpanded,
                    floatingPillBg = floatingPillBg,
                    floatingPillBorder = floatingPillBorder,
                    onBubbleStateChanged = { visible, pct, muted ->
                        singleMediaBubbleVisible = visible
                        singleMediaPercent = pct
                        singleMediaMuted = muted
                    },
                    onDraggingChanged = onDraggingChanged,
                    onUserInteraction = onUserInteraction,
                    onSetVolumeIndex = { idx ->
                        repository.setSystemStreamVolume(mediaStream.stream, idx)
                    },
                )
            }

            visibleApps.forEachIndexed { idx, item ->
                key(item.packageName) {
                    StaggeredPillarEntrance(staggerIndex = idx + 1) {
                        AppVerticalPillar(
                            item = item,
                            globalStyle = appearance.style,
                            screenHeightDp = screenHeightDp,
                            darkTheme = darkTheme,
                            fallbackAccent = globalSecondary,
                            secondaryAccent = globalPrimary,
                            useCustomAccent = useCustomAccent,
                            useAppIconAccent = appearance.useAppIconAccent,
                            enableHaptics = appearance.enableHaptics,
                            customSkins = customSkins,
                            globalSkin = activeSkin,
                            globalCustomPhoto = customPhoto,
                            globalCustomDrawing = customDrawing,
                            globalCustomThumbPhoto = customThumbPhoto,
                            globalCustomThumbDrawing = customThumbDrawing,
                            repository = repository,
                            showBottomLabel = isExpanded || totalPillars > 1,
                            floatingPillBg = floatingPillBg,
                            floatingPillBorder = floatingPillBorder,
                            loadIcon = repository::loadAppIcon,
                            loadAccentColor = repository::loadAppAccentColor,
                            onDraggingChanged = onDraggingChanged,
                            onUserInteraction = onUserInteraction,
                            onPreviewVolume = { pct ->
                                repository.previewAppVolume(item.packageName, item.uid, pct)
                            },
                            onCommitVolume = { pct ->
                                scope.launch {
                                    repository.commitAppVolume(item.packageName, item.uid, pct)
                                }
                            },
                            onToggleMute = {
                                onUserInteraction()
                                scope.launch {
                                    repository.toggleMute(item.packageName, item.uid)
                                }
                            },
                        )
                    }
                }
            }

            extraSystemStreams.forEachIndexed { idx, streamVol ->
                key(streamVol.stream) {
                    StaggeredPillarEntrance(staggerIndex = visibleApps.size + idx + 1) {
                        val streamAccent = if (useCustomAccent) {
                            globalPrimary
                        } else {
                            when (streamVol.stream) {
                                SystemAudioStream.RING -> MaterialTheme.colorScheme.tertiary
                                SystemAudioStream.ALARM -> MaterialTheme.colorScheme.secondary
                                else -> MaterialTheme.colorScheme.primary
                            }
                        }
                        SystemStreamVerticalPillar(
                            streamVolume = streamVol,
                            style = appearance.style,
                            barHeight = barHeight,
                            darkTheme = darkTheme,
                            primaryAccent = streamAccent,
                            secondaryAccent = globalSecondary,
                            useCustomAccent = useCustomAccent,
                            enableHaptics = appearance.enableHaptics,
                            customConfig = customConfig,
                            customPhoto = customPhoto,
                            customDrawing = customDrawing,
                            customThumbPhoto = customThumbPhoto,
                            customThumbDrawing = customThumbDrawing,
                            showInlineBubble = true,
                            showBottomLabel = true,
                            floatingPillBg = floatingPillBg,
                            floatingPillBorder = floatingPillBorder,
                            onDraggingChanged = onDraggingChanged,
                            onUserInteraction = onUserInteraction,
                            onSetVolumeIndex = { idxVal ->
                                repository.setSystemStreamVolume(streamVol.stream, idxVal)
                            },
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(verticalGap))

        // Optional floating one-tap scene strip toggled from the expanded control pill
        AnimatedVisibility(
            visible = showScenesStrip && totalPillars > 1,
            enter = fadeIn(tween(150)) + slideInVertically(tween(160)) { it / 2 },
            exit = fadeOut(tween(120)),
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp)
                    .horizontalScroll(rememberScrollState()),
            ) {
                allOverlayScenes.forEach { scene ->
                    Surface(
                        onClick = {
                            onUserInteraction()
                            showScenesStrip = false
                            scope.launch { repository.applyScene(scene) }
                        },
                        shape = CircleShape,
                        color = floatingPillBg,
                        shadowElevation = 4.dp,
                        border = floatingPillBorder,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                        ) {
                            Icon(
                                imageVector = overlaySceneIcon(scene.iconKey),
                                contentDescription = null,
                                tint = globalPrimary,
                                modifier = Modifier.size(13.dp),
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = scene.name,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
        }

        // Bottom floating controls: minimalist `...` circle when single-pillar, compact pill bar when expanded
        if (totalPillars == 1) {
            FloatingCircleAction(
                backgroundColor = floatingPillBg,
                border = floatingPillBorder,
                onClick = {
                    onUserInteraction()
                    isExpanded = !isExpanded
                },
            ) {
                Icon(
                    imageVector = Icons.Rounded.MoreHoriz,
                    contentDescription = stringResource(R.string.overlay_expand_streams),
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(20.dp),
                )
            }
        } else {
            Surface(
                shape = CircleShape,
                color = floatingPillBg,
                shadowElevation = 5.dp,
                border = floatingPillBorder,
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
                ) {
                    IconButton(
                        onClick = {
                            onUserInteraction()
                            repository.cycleRingerMode()
                        },
                        modifier = Modifier.size(32.dp),
                    ) {
                        RingerModeIcon(ringerMode = ringerMode)
                    }
                    IconButton(
                        onClick = {
                            onUserInteraction()
                            showScenesStrip = !showScenesStrip
                        },
                        modifier = Modifier.size(32.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = stringResource(R.string.overlay_quick_scenes),
                            tint = if (showScenesStrip) {
                                globalPrimary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    IconButton(
                        onClick = {
                            onUserInteraction()
                            isExpanded = !isExpanded
                        },
                        modifier = Modifier.size(32.dp),
                    ) {
                        Icon(
                            imageVector = if (isExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.MoreHoriz,
                            contentDescription = stringResource(
                                if (isExpanded) R.string.overlay_collapse_streams else R.string.overlay_expand_streams,
                            ),
                            tint = if (isExpanded) {
                                globalPrimary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    IconButton(
                        onClick = onOpenMainApp,
                        modifier = Modifier.size(32.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Settings,
                            contentDescription = stringResource(R.string.overlay_open_app),
                            tint = if (shizukuStatus.isReady) {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            } else {
                                MaterialTheme.colorScheme.error
                            },
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.size(32.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = stringResource(R.string.action_close),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StaggeredPillarEntrance(
    staggerIndex: Int,
    content: @Composable () -> Unit,
) {
    val progress = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        delay((staggerIndex.coerceAtMost(6) * 30L))
        progress.animateTo(
            targetValue = 1f,
            animationSpec = spring(
                dampingRatio = 0.82f,
                stiffness = Spring.StiffnessMediumLow,
            ),
        )
    }
    Box(
        modifier = Modifier.graphicsLayer {
            alpha = progress.value
            val inv = 1f - progress.value
            translationX = inv * 14.dp.toPx()
            scaleX = 0.92f + 0.08f * progress.value
            scaleY = 0.94f + 0.06f * progress.value
        },
    ) {
        content()
    }
}

/**
 * Rolling tabular-numeral percentage bubble shown ONLY during active drag or brief volume adjustment.
 */
@Composable
fun RollingPercentBubble(
    percent: Int,
    visible: Boolean,
    accentColor: Color,
    isMuted: Boolean,
    backgroundColor: Color,
    border: BorderStroke,
    showWarningIcon: Boolean = false,
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier.height(22.dp),
    ) {
        AnimatedVisibility(
            visible = visible,
            enter = fadeIn(tween(120)) + slideInVertically(tween(150)) { it / 3 },
            exit = fadeOut(tween(240)),
        ) {
            Surface(
                shape = CircleShape,
                color = backgroundColor,
                shadowElevation = 3.dp,
                border = border,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                ) {
                    if (showWarningIcon) {
                        Icon(
                            imageVector = Icons.Rounded.WarningAmber,
                            contentDescription = stringResource(R.string.badge_native_limited),
                            tint = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.size(10.dp),
                        )
                        Spacer(Modifier.width(2.dp))
                    }
                    AnimatedContent(
                        targetState = if (isMuted) 0 else percent,
                        transitionSpec = {
                            val dir = if (targetState >= initialState) -1 else 1
                            (slideInVertically(tween(110)) { dir * it / 2 } + fadeIn(tween(90))) togetherWith
                                (slideOutVertically(tween(110)) { -dir * it / 2 } + fadeOut(tween(90)))
                        },
                        label = "rolling_percent",
                    ) { value ->
                        Text(
                            text = "$value%",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFeatureSettings = "tnum",
                                fontWeight = FontWeight.SemiBold,
                            ),
                            color = if (isMuted) MaterialTheme.colorScheme.error else accentColor,
                            maxLines = 1,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FloatingCircleAction(
    backgroundColor: Color,
    border: BorderStroke,
    onClick: () -> Unit,
    content: @Composable () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = backgroundColor,
        shadowElevation = 5.dp,
        border = border,
        modifier = Modifier.size(38.dp),
    ) {
        Box(contentAlignment = Alignment.Center) {
            content()
        }
    }
}

@Composable
private fun RingerModeIcon(ringerMode: Int) {
    Crossfade(
        targetState = ringerMode,
        animationSpec = tween(180),
        label = "ringer_icon_crossfade",
    ) { mode ->
        val icon = when (mode) {
            AudioManager.RINGER_MODE_VIBRATE -> Icons.Rounded.Vibration
            AudioManager.RINGER_MODE_SILENT -> Icons.Rounded.NotificationsOff
            else -> Icons.Rounded.NotificationsActive
        }
        val tint = when (mode) {
            AudioManager.RINGER_MODE_SILENT -> MaterialTheme.colorScheme.error
            AudioManager.RINGER_MODE_VIBRATE -> MaterialTheme.colorScheme.tertiary
            else -> MaterialTheme.colorScheme.primary
        }
        Icon(
            imageVector = icon,
            contentDescription = stringResource(R.string.overlay_cycle_ringer_mode),
            tint = tint,
            modifier = Modifier.size(18.dp),
        )
    }
}

@Composable
private fun SystemStreamVerticalPillar(
    streamVolume: SystemStreamVolume,
    style: OverlaySliderStyle,
    barHeight: Dp,
    darkTheme: Boolean,
    primaryAccent: Color,
    secondaryAccent: Color,
    useCustomAccent: Boolean,
    enableHaptics: Boolean,
    customConfig: CustomSliderConfig,
    customPhoto: ImageBitmap?,
    customDrawing: ImageBitmap?,
    customThumbPhoto: ImageBitmap?,
    customThumbDrawing: ImageBitmap?,
    showInlineBubble: Boolean,
    showBottomLabel: Boolean,
    floatingPillBg: Color,
    floatingPillBorder: BorderStroke,
    onBubbleStateChanged: ((visible: Boolean, percent: Int, muted: Boolean) -> Unit)? = null,
    onDraggingChanged: (Boolean) -> Unit,
    onUserInteraction: () -> Unit,
    onSetVolumeIndex: (Int) -> Unit,
) {
    val range = (streamVolume.max - streamVolume.min).coerceAtLeast(1)
    var isDragging by remember(streamVolume.stream) { mutableStateOf(false) }
    var recentlyAdjusted by remember(streamVolume.stream) { mutableStateOf(false) }
    var fraction by remember(streamVolume.stream) { mutableFloatStateOf(streamVolume.fraction) }
    var lastSentIndex by remember(streamVolume.stream) { mutableIntStateOf(streamVolume.current) }
    var initialized by remember(streamVolume.stream) { mutableStateOf(false) }
    var lastNonZeroIndex by remember(streamVolume.stream) {
        mutableIntStateOf(streamVolume.current.coerceAtLeast(streamVolume.min + 1))
    }

    LaunchedEffect(streamVolume.current) {
        if (streamVolume.current > streamVolume.min) {
            lastNonZeroIndex = streamVolume.current
        }
        if (!isDragging) {
            fraction = streamVolume.fraction
            lastSentIndex = streamVolume.current
        }
        if (initialized) {
            recentlyAdjusted = true
            delay(1100L)
            recentlyAdjusted = false
        } else {
            initialized = true
        }
    }

    val animatedFraction by animateFloatAsState(
        targetValue = fraction,
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label = "stream_${streamVolume.stream.name}",
    )
    val visualFraction = if (isDragging) fraction else animatedFraction
    val displayPercent = (fraction * 100f).roundToInt().coerceIn(0, 100)
    val isMuted = displayPercent == 0
    val bubbleVisible = isDragging || recentlyAdjusted

    LaunchedEffect(bubbleVisible, displayPercent, isMuted) {
        onBubbleStateChanged?.invoke(bubbleVisible, displayPercent, isMuted)
    }

    val streamIcon = dynamicStreamIcon(streamVolume.stream, displayPercent, isMuted)
    val streamLabel = stringResource(overlayStreamLabelRes(streamVolume.stream))

    val onToggleStreamMute = {
        onUserInteraction()
        val target = if (streamVolume.current > streamVolume.min) {
            streamVolume.min
        } else {
            lastNonZeroIndex.coerceIn(streamVolume.min + 1, streamVolume.max)
        }
        lastSentIndex = target
        onSetVolumeIndex(target)
    }

    val pillarWidth = if (style == OverlaySliderStyle.CUSTOM) {
        maxOf(
            PILLAR_WIDTH_DP,
            customConfig.clampedWidthDp + 10,
            if (customConfig.effectiveThumbStyle != CustomThumbStyle.NONE) customConfig.clampedThumbSizeDp + 12 else PILLAR_WIDTH_DP,
        )
    } else {
        PILLAR_WIDTH_DP
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.width(pillarWidth.dp),
    ) {
        if (showInlineBubble) {
            RollingPercentBubble(
                percent = displayPercent,
                visible = bubbleVisible,
                accentColor = primaryAccent,
                isMuted = isMuted,
                backgroundColor = floatingPillBg,
                border = floatingPillBorder,
            )
            Spacer(Modifier.height(4.dp))
        }

        StyledVerticalFader(
            style = style,
            fraction = visualFraction,
            accentColor = primaryAccent,
            secondaryGradientColor = secondaryAccent,
            isMuted = isMuted,
            barHeight = barHeight,
            darkTheme = darkTheme,
            useCustomAccent = useCustomAccent,
            enableHaptics = enableHaptics,
            customConfig = customConfig,
            customPhoto = customPhoto,
            customDrawing = customDrawing,
            customThumbPhoto = customThumbPhoto,
            customThumbDrawing = customThumbDrawing,
            embeddedBottomContent = if (style.embedsBottomIcon) {
                { coveredByFill ->
                    val iconTint = when {
                        isMuted -> MaterialTheme.colorScheme.error
                        (style == OverlaySliderStyle.FROSTED_PILL || style == OverlaySliderStyle.IOS_CONTROL) && !useCustomAccent -> {
                            if (coveredByFill) Color(0xFF1A1D24) else Color.White.copy(alpha = 0.92f)
                        }
                        coveredByFill -> if (darkTheme && !useCustomAccent) Color(0xFF15181C) else Color.White
                        else -> Color.White.copy(alpha = 0.85f)
                    }
                    Crossfade(
                        targetState = streamIcon,
                        animationSpec = tween(160),
                        label = "embedded_stream_icon",
                    ) { iconVec ->
                        Icon(
                            imageVector = iconVec,
                            contentDescription = streamLabel,
                            tint = iconTint,
                            modifier = Modifier.size(19.dp),
                        )
                    }
                }
            } else {
                null
            },
            onDragStart = {
                isDragging = true
                onDraggingChanged(true)
                onUserInteraction()
            },
            onFractionChange = { nextFraction ->
                fraction = nextFraction
                onUserInteraction()
                val idx = (streamVolume.min + nextFraction * range).roundToInt()
                    .coerceIn(streamVolume.min, streamVolume.max)
                if (idx != lastSentIndex) {
                    lastSentIndex = idx
                    onSetVolumeIndex(idx)
                }
            },
            onDragEnd = { finalFraction ->
                isDragging = false
                onDraggingChanged(false)
                onUserInteraction()
                val idx = (streamVolume.min + finalFraction * range).roundToInt()
                    .coerceIn(streamVolume.min, streamVolume.max)
                lastSentIndex = idx
                onSetVolumeIndex(idx)
            },
        )

        if (!style.embedsBottomIcon) {
            Spacer(Modifier.height(7.dp))
            Surface(
                onClick = onToggleStreamMute,
                shape = CircleShape,
                color = if (isMuted) {
                    MaterialTheme.colorScheme.errorContainer
                } else {
                    floatingPillBg
                },
                shadowElevation = 4.dp,
                border = floatingPillBorder,
                modifier = Modifier.size(34.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Crossfade(
                        targetState = streamIcon,
                        animationSpec = tween(160),
                        label = "circle_stream_icon",
                    ) { iconVec ->
                        Icon(
                            imageVector = iconVec,
                            contentDescription = streamLabel,
                            tint = if (isMuted) {
                                MaterialTheme.colorScheme.onErrorContainer
                            } else {
                                primaryAccent
                            },
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        }

        if (showBottomLabel) {
            Spacer(Modifier.height(4.dp))
            Text(
                text = streamLabel,
                fontSize = 10.sp,
                lineHeight = 12.sp,
                fontWeight = FontWeight.Medium,
                color = if (darkTheme) Color(0xE6F4F6FA) else Color(0xE615181F),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .clip(CircleShape)
                    .background(floatingPillBg.copy(alpha = 0.72f))
                    .then(if (style.embedsBottomIcon) Modifier.clickable(onClick = onToggleStreamMute) else Modifier)
                    .padding(horizontal = 6.dp, vertical = 1.dp),
            )
        }
    }
}

@Composable
private fun AppVerticalPillar(
    item: ActiveAppMixerItem,
    globalStyle: OverlaySliderStyle,
    screenHeightDp: Int,
    darkTheme: Boolean,
    fallbackAccent: Color,
    secondaryAccent: Color,
    useCustomAccent: Boolean,
    useAppIconAccent: Boolean,
    enableHaptics: Boolean,
    customSkins: List<CustomSliderSkin>,
    globalSkin: CustomSliderSkin,
    globalCustomPhoto: ImageBitmap?,
    globalCustomDrawing: ImageBitmap?,
    globalCustomThumbPhoto: ImageBitmap?,
    globalCustomThumbDrawing: ImageBitmap?,
    repository: MixerRepository,
    showBottomLabel: Boolean,
    floatingPillBg: Color,
    floatingPillBorder: BorderStroke,
    loadIcon: suspend (String) -> Drawable?,
    loadAccentColor: suspend (String) -> Int?,
    onDraggingChanged: (Boolean) -> Unit,
    onUserInteraction: () -> Unit,
    onPreviewVolume: (Int) -> Unit,
    onCommitVolume: (Int) -> Unit,
    onToggleMute: () -> Unit,
) {
    val resolvedStyle = remember(item.sliderStyleRef) { AppSliderStyleRef.parse(item.sliderStyleRef) }
    val style = when (resolvedStyle) {
        ResolvedAppSliderStyle.FollowGlobal -> globalStyle
        is ResolvedAppSliderStyle.BuiltIn -> resolvedStyle.style
        is ResolvedAppSliderStyle.CustomSkin -> OverlaySliderStyle.CUSTOM
    }
    val effectiveSkin = when (resolvedStyle) {
        is ResolvedAppSliderStyle.CustomSkin -> {
            customSkins.firstOrNull { it.id == resolvedStyle.skinId } ?: globalSkin
        }
        else -> globalSkin
    }
    val customConfig = effectiveSkin.config
    val canReuseGlobalBitmaps = globalStyle == OverlaySliderStyle.CUSTOM && effectiveSkin.id == globalSkin.id
    val needOwnCustomBitmaps = style == OverlaySliderStyle.CUSTOM && !canReuseGlobalBitmaps

    val ownPhoto by produceState<ImageBitmap?>(
        initialValue = null,
        needOwnCustomBitmaps,
        effectiveSkin.id,
        customConfig.photoEnabled,
        customConfig.photoVersion,
    ) {
        value = if (needOwnCustomBitmaps && customConfig.photoEnabled) {
            repository.loadCustomPhotoBitmap(effectiveSkin.id, customConfig.photoVersion)?.asImageBitmap()
        } else {
            null
        }
    }
    val ownDrawing by produceState<ImageBitmap?>(
        initialValue = null,
        needOwnCustomBitmaps,
        effectiveSkin.id,
        customConfig.drawingEnabled,
        customConfig.drawingVersion,
    ) {
        value = if (needOwnCustomBitmaps && customConfig.drawingEnabled) {
            repository.loadCustomDrawingBitmap(effectiveSkin.id, customConfig.drawingVersion)?.asImageBitmap()
        } else {
            null
        }
    }
    val ownThumbPhoto by produceState<ImageBitmap?>(
        initialValue = null,
        needOwnCustomBitmaps,
        effectiveSkin.id,
        customConfig.thumbStyle,
        customConfig.thumbPhotoVersion,
    ) {
        value = if (needOwnCustomBitmaps &&
            customConfig.effectiveThumbStyle == CustomThumbStyle.PHOTO &&
            customConfig.thumbPhotoVersion > 0L
        ) {
            repository.loadCustomThumbPhotoBitmap(effectiveSkin.id, customConfig.thumbPhotoVersion)?.asImageBitmap()
        } else {
            null
        }
    }
    val ownThumbDrawing by produceState<ImageBitmap?>(
        initialValue = null,
        needOwnCustomBitmaps,
        effectiveSkin.id,
        customConfig.thumbStyle,
        customConfig.thumbDrawingVersion,
    ) {
        value = if (needOwnCustomBitmaps &&
            customConfig.effectiveThumbStyle == CustomThumbStyle.DRAWING &&
            customConfig.thumbDrawingVersion > 0L
        ) {
            repository.loadCustomThumbDrawingBitmap(effectiveSkin.id, customConfig.thumbDrawingVersion)?.asImageBitmap()
        } else {
            null
        }
    }

    val customPhoto = if (canReuseGlobalBitmaps) globalCustomPhoto else ownPhoto
    val customDrawing = if (canReuseGlobalBitmaps) globalCustomDrawing else ownDrawing
    val customThumbPhoto = if (canReuseGlobalBitmaps) globalCustomThumbPhoto else ownThumbPhoto
    val customThumbDrawing = if (canReuseGlobalBitmaps) globalCustomThumbDrawing else ownThumbDrawing

    val barHeight: Dp = when {
        screenHeightDp < 440 -> 116.dp
        style.embedsBottomIcon -> 178.dp
        else -> 162.dp
    }
    val pillarWidth = if (style == OverlaySliderStyle.CUSTOM) {
        maxOf(
            PILLAR_WIDTH_DP,
            customConfig.clampedWidthDp + 10,
            if (customConfig.effectiveThumbStyle != CustomThumbStyle.NONE) customConfig.clampedThumbSizeDp + 12 else PILLAR_WIDTH_DP,
        )
    } else {
        PILLAR_WIDTH_DP
    }
    var isDragging by remember(item.packageName) { mutableStateOf(false) }
    var recentlyAdjusted by remember(item.packageName) { mutableStateOf(false) }
    var initialized by remember(item.packageName) { mutableStateOf(false) }
    var fraction by remember(item.packageName) {
        mutableFloatStateOf(if (item.isMuted) 0f else item.volumePercent / 100f)
    }

    val extractedIconArgb by produceState<Int?>(initialValue = null, item.packageName, useAppIconAccent) {
        value = if (useAppIconAccent) loadAccentColor(item.packageName) else null
    }
    val appAccent = extractedIconArgb?.let { Color(it) } ?: fallbackAccent
    val appSecondary = extractedIconArgb?.let { Color(it).copy(alpha = 0.72f) } ?: secondaryAccent

    LaunchedEffect(item.volumePercent, item.isMuted) {
        if (!isDragging) {
            fraction = if (item.isMuted) 0f else item.volumePercent / 100f
        }
        if (initialized) {
            recentlyAdjusted = true
            delay(1100L)
            recentlyAdjusted = false
        } else {
            initialized = true
        }
    }

    val effectiveFraction = if (item.isMuted && !isDragging) 0f else fraction
    val animatedFraction by animateFloatAsState(
        targetValue = effectiveFraction,
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label = "app_${item.packageName}",
    )
    val visualFraction = if (isDragging) effectiveFraction else animatedFraction
    val displayPercent = (effectiveFraction * 100f).roundToInt().coerceIn(0, 100)
    val showMuted = item.isMuted && !isDragging

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.width(pillarWidth.dp),
    ) {
        RollingPercentBubble(
            percent = displayPercent,
            visible = isDragging || recentlyAdjusted,
            accentColor = appAccent,
            isMuted = showMuted,
            backgroundColor = floatingPillBg,
            border = floatingPillBorder,
            showWarningIcon = item.isNativeLimited && !item.isDynamicsFallbackActive,
        )
        Spacer(Modifier.height(4.dp))

        StyledVerticalFader(
            style = style,
            fraction = visualFraction,
            accentColor = appAccent,
            secondaryGradientColor = appSecondary,
            isMuted = showMuted,
            barHeight = barHeight,
            darkTheme = darkTheme,
            useCustomAccent = useCustomAccent || extractedIconArgb != null,
            enableHaptics = enableHaptics,
            customConfig = customConfig,
            customPhoto = customPhoto,
            customDrawing = customDrawing,
            customThumbPhoto = customThumbPhoto,
            customThumbDrawing = customThumbDrawing,
            embeddedBottomContent = if (style.embedsBottomIcon) {
                { _ ->
                    Box(contentAlignment = Alignment.Center) {
                        AppIconImage(
                            packageName = item.packageName,
                            contentDescription = item.label,
                            loadIcon = loadIcon,
                            size = 26.dp,
                            modifier = Modifier.alpha(if (showMuted) 0.4f else 1f),
                        )
                        if (showMuted) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.VolumeOff,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(14.dp),
                            )
                        }
                    }
                }
            } else {
                null
            },
            onDragStart = {
                isDragging = true
                onDraggingChanged(true)
                onUserInteraction()
            },
            onFractionChange = { nextFraction ->
                fraction = nextFraction
                onUserInteraction()
                onPreviewVolume((nextFraction * 100f).roundToInt())
            },
            onDragEnd = { finalFraction ->
                isDragging = false
                onDraggingChanged(false)
                onUserInteraction()
                onCommitVolume((finalFraction * 100f).roundToInt())
            },
        )

        if (!style.embedsBottomIcon) {
            Spacer(Modifier.height(7.dp))
            Surface(
                onClick = onToggleMute,
                shape = RoundedCornerShape(12.dp),
                color = floatingPillBg,
                shadowElevation = 4.dp,
                border = floatingPillBorder,
                modifier = Modifier.size(34.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    AppIconImage(
                        packageName = item.packageName,
                        contentDescription = item.label,
                        loadIcon = loadIcon,
                        size = 28.dp,
                        modifier = Modifier.alpha(if (showMuted) 0.4f else 1f),
                    )
                    if (showMuted) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .size(15.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.error),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.VolumeOff,
                                contentDescription = stringResource(R.string.label_unmute),
                                tint = MaterialTheme.colorScheme.onError,
                                modifier = Modifier.size(9.dp),
                            )
                        }
                    }
                }
            }
        }

        if (showBottomLabel) {
            Spacer(Modifier.height(4.dp))
            Text(
                text = item.label,
                fontSize = 10.sp,
                lineHeight = 12.sp,
                fontWeight = FontWeight.Medium,
                color = if (darkTheme) Color(0xE6F4F6FA) else Color(0xE615181F),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .clip(CircleShape)
                    .background(floatingPillBg.copy(alpha = 0.72f))
                    .then(if (style.embedsBottomIcon) Modifier.clickable(onClick = onToggleMute) else Modifier)
                    .padding(horizontal = 6.dp, vertical = 1.dp),
            )
        }
    }
}

fun dynamicStreamIcon(stream: SystemAudioStream, percent: Int, isMuted: Boolean): ImageVector {
    return when (stream) {
        SystemAudioStream.MEDIA -> when {
            isMuted || percent <= 0 -> Icons.AutoMirrored.Rounded.VolumeOff
            percent <= 33 -> Icons.AutoMirrored.Rounded.VolumeMute
            percent <= 66 -> Icons.AutoMirrored.Rounded.VolumeDown
            else -> Icons.AutoMirrored.Rounded.VolumeUp
        }
        SystemAudioStream.RING -> if (isMuted || percent <= 0) {
            Icons.Rounded.NotificationsOff
        } else {
            Icons.Rounded.Notifications
        }
        SystemAudioStream.ALARM -> Icons.Rounded.Alarm
        SystemAudioStream.VOICE_CALL -> Icons.Rounded.Call
    }
}

private fun overlayStreamLabelRes(stream: SystemAudioStream): Int = when (stream) {
    SystemAudioStream.MEDIA -> R.string.stream_media
    SystemAudioStream.RING -> R.string.stream_ring
    SystemAudioStream.ALARM -> R.string.stream_alarm
    SystemAudioStream.VOICE_CALL -> R.string.stream_voice_call
}

private fun overlaySceneIcon(key: SceneIconKey): ImageVector = when (key) {
    SceneIconKey.TUNE -> Icons.Rounded.Tune
    SceneIconKey.GAME -> Icons.Rounded.SportsEsports
    SceneIconKey.MUSIC -> Icons.Rounded.Headphones
    SceneIconKey.BEDTIME -> Icons.Rounded.Bedtime
    SceneIconKey.MUTE -> Icons.AutoMirrored.Rounded.VolumeOff
    SceneIconKey.WORK -> Icons.Rounded.WorkOutline
}

internal const val PILLAR_WIDTH_DP = 60
