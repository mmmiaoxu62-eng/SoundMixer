package com.soundmixer.app.overlay

import android.view.HapticFeedbackConstants
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.soundmixer.app.data.CustomFillSurface
import com.soundmixer.app.data.CustomImageMode
import com.soundmixer.app.data.CustomSliderConfig
import com.soundmixer.app.data.CustomSliderIndicator
import com.soundmixer.app.data.CustomSliderShape
import com.soundmixer.app.data.CustomThumbStyle
import com.soundmixer.app.data.OverlayAccentPreset
import com.soundmixer.app.data.OverlaySliderStyle
import com.soundmixer.app.data.OverlayThemeMode
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.tanh

@Composable
fun resolveOverlayDarkTheme(mode: OverlayThemeMode): Boolean = when (mode) {
    OverlayThemeMode.SYSTEM -> isSystemInDarkTheme()
    OverlayThemeMode.DARK -> true
    OverlayThemeMode.LIGHT -> false
}

@Composable
fun resolveOverlayAccentPair(
    preset: OverlayAccentPreset,
    darkTheme: Boolean,
    fallbackPrimary: Color = MaterialTheme.colorScheme.primary,
    fallbackSecondary: Color = MaterialTheme.colorScheme.tertiary,
): Pair<Color, Color> {
    if (preset == OverlayAccentPreset.WALLPAPER) {
        return fallbackPrimary to fallbackSecondary
    }
    if (preset == OverlayAccentPreset.MONOCHROME) {
        return if (darkTheme) {
            Color(0xFFF1F5F9) to Color(0xFF94A3B8)
        } else {
            Color(0xFF334155) to Color(0xFF64748B)
        }
    }
    val p = preset.primaryArgb?.let { Color(it) } ?: fallbackPrimary
    val s = preset.secondaryArgb?.let { Color(it) } ?: fallbackSecondary
    return p to s
}

/**
 * Shared zero-latency vertical volume fader rendered in 14 visual styles (13 curated presets + DIY Custom Studio),
 * featuring press-to-widen (+6%), rubber-band overdrag stretch at 0%/100%,
 * clean dimmed muted state, and crisp detent haptics at 0/25/50/75/100%.
 */
@Composable
fun StyledVerticalFader(
    style: OverlaySliderStyle,
    fraction: Float,
    accentColor: Color,
    secondaryGradientColor: Color,
    isMuted: Boolean,
    barHeight: Dp,
    barWidth: Dp = style.preferredBarWidthDp.dp,
    darkTheme: Boolean = isSystemInDarkTheme(),
    useCustomAccent: Boolean = false,
    interactive: Boolean = true,
    enableHaptics: Boolean = true,
    customConfig: CustomSliderConfig = CustomSliderConfig(),
    customPhoto: ImageBitmap? = null,
    customDrawing: ImageBitmap? = null,
    customThumbPhoto: ImageBitmap? = null,
    customThumbDrawing: ImageBitmap? = null,
    embeddedBottomContent: (@Composable (coveredByFill: Boolean) -> Unit)? = null,
    onDragStart: () -> Unit = {},
    onFractionChange: (Float) -> Unit = {},
    onDragEnd: (Float) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val clamped = fraction.coerceIn(0f, 1f)
    val effectiveBarWidth = if (style == OverlaySliderStyle.CUSTOM && barWidth == style.preferredBarWidthDp.dp) {
        customConfig.clampedWidthDp.dp
    } else {
        barWidth
    }
    val scaleFactor = (effectiveBarWidth.value / 46f).coerceIn(0.55f, 1.24f)
    val view = LocalView.current

    var isPressed by remember { mutableStateOf(false) }
    // Positive = pulled past 100% top; Negative = pulled past 0% bottom
    var overdrag by remember { mutableFloatStateOf(0f) }

    val pressScaleX by animateFloatAsState(
        targetValue = if (isPressed) 1.06f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow,
        ),
        label = "fader_press_scale",
    )
    val animatedOverdrag by animateFloatAsState(
        targetValue = overdrag,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "fader_overdrag",
    )

    val currentOnDragStart by rememberUpdatedState(onDragStart)
    val currentOnFractionChange by rememberUpdatedState(onFractionChange)
    val currentOnDragEnd by rememberUpdatedState(onDragEnd)
    val currentEnableHaptics by rememberUpdatedState(enableHaptics)

    val gestureModifier = if (interactive) {
        Modifier.pointerInput(Unit) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                down.consume()
                val heightPx = size.height.toFloat().coerceAtLeast(1f)
                fun yToRawFraction(y: Float): Float = 1f - (y / heightPx)
                fun rawToOverdrag(raw: Float): Float = when {
                    raw > 1f -> (tanh(((raw - 1f) * 2.2f).toDouble()) * 0.085).toFloat()
                    raw < 0f -> -(tanh(((-raw) * 2.2f).toDouble()) * 0.085).toFloat()
                    else -> 0f
                }

                var rawFraction = yToRawFraction(down.position.y)
                var currentFraction = rawFraction.coerceIn(0f, 1f)
                var lastDetent = detentForFraction(currentFraction)
                isPressed = true
                overdrag = rawToOverdrag(rawFraction)
                currentOnDragStart()
                try {
                    currentOnFractionChange(currentFraction)
                    val pointerId = down.id
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == pointerId }
                            ?: event.changes.firstOrNull()
                        if (change == null || !change.pressed) {
                            break
                        }
                        if (change.positionChanged()) {
                            change.consume()
                            rawFraction = yToRawFraction(change.position.y)
                            currentFraction = rawFraction.coerceIn(0f, 1f)
                            overdrag = rawToOverdrag(rawFraction)
                            val detent = detentForFraction(currentFraction)
                            if (detent != null && detent != lastDetent) {
                                lastDetent = detent
                                if (currentEnableHaptics) {
                                    view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                }
                            } else if (detent == null) {
                                lastDetent = null
                            }
                            currentOnFractionChange(currentFraction)
                        }
                    }
                } finally {
                    isPressed = false
                    overdrag = 0f
                    currentOnDragEnd(currentFraction)
                }
            }
        }
    } else {
        Modifier
    }

    val stretchAbs = abs(animatedOverdrag)
    val physicsModifier = modifier.graphicsLayer {
        scaleX = pressScaleX * (1f - stretchAbs * 0.42f)
        scaleY = 1f + stretchAbs
        transformOrigin = when {
            animatedOverdrag > 0.002f -> TransformOrigin(0.5f, 1f)
            animatedOverdrag < -0.002f -> TransformOrigin(0.5f, 0f)
            else -> TransformOrigin.Center
        }
    }

    when (style) {
        OverlaySliderStyle.CUSTOM -> {
            // DIY Custom Studio Slider: custom shape, 5 fill FX, glass/neon, photo pan/zoom, drawing & 11 thumbs!
            val shape = customSliderShape(
                shape = customConfig.shape,
                cornerDp = (customConfig.clampedCornerDp * scaleFactor).dp,
            )
            val trackBg = Color(customConfig.trackArgb).copy(alpha = customConfig.clampedTrackAlpha)
            val fillTop = Color(customConfig.fillTopArgb)
            val fillBottom = Color(customConfig.fillBottomArgb)
            val borderDp = (customConfig.clampedBorderDp * scaleFactor).dp
            val borderColor = Color(customConfig.borderArgb)

            val activePhoto = if (customConfig.photoEnabled) customPhoto else null
            val activeDrawing = if (customConfig.drawingEnabled) customDrawing else null
            val showPhotoBackdrop = activePhoto != null && customConfig.photoMode == CustomImageMode.FULL_BACKDROP
            val showPhotoReveal = activePhoto != null && customConfig.photoMode == CustomImageMode.FILL_REVEAL
            val showDrawingBackdrop = activeDrawing != null && customConfig.drawingMode == CustomImageMode.FULL_BACKDROP
            val showDrawingReveal = activeDrawing != null && customConfig.drawingMode == CustomImageMode.FILL_REVEAL

            val liquidAlpha = when {
                isMuted -> 0.35f
                showPhotoReveal -> 0.22f
                showPhotoBackdrop -> 0.54f
                else -> 1f
            }
            val fillBrush = if (isMuted) {
                Brush.verticalGradient(
                    listOf(
                        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f),
                        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
                    ),
                )
            } else {
                Brush.verticalGradient(
                    listOf(fillTop.copy(alpha = liquidAlpha), fillBottom.copy(alpha = liquidAlpha)),
                )
            }

            // On-demand wave animation: ONLY allocates an InfiniteTransition when WAVE surface is selected!
            val customWavePhase = if (customConfig.fillSurface == CustomFillSurface.WAVE) {
                val waveTransition = rememberInfiniteTransition(label = "custom_wave")
                waveTransition.animateFloat(
                    initialValue = 0f,
                    targetValue = (2.0 * PI).toFloat(),
                    animationSpec = infiniteRepeatable(
                        animation = tween(durationMillis = 2200, easing = LinearEasing),
                        repeatMode = RepeatMode.Restart,
                    ),
                    label = "custom_wave_angle",
                ).value
            } else {
                0f
            }

            val photoFrameModifier = Modifier.graphicsLayer {
                val sc = customConfig.clampedPhotoScale
                scaleX = sc
                scaleY = sc
                val maxShiftX = size.width * (sc - 1f) * 0.5f + size.width * 0.25f
                val maxShiftY = size.height * (sc - 1f) * 0.5f + size.height * 0.25f
                translationX = customConfig.clampedPhotoOffsetX * maxShiftX
                translationY = customConfig.clampedPhotoOffsetY * maxShiftY
            }

            val thumbStyle = customConfig.effectiveThumbStyle
            val thumbSize = (customConfig.clampedThumbSizeDp * scaleFactor).dp
            val hasThumb = thumbStyle != CustomThumbStyle.NONE
            val wrapperWidth = if (hasThumb) maxOf(effectiveBarWidth, thumbSize + 6.dp) else effectiveBarWidth

            Box(
                contentAlignment = Alignment.BottomCenter,
                modifier = physicsModifier
                    .width(wrapperWidth)
                    .height(barHeight)
                    .then(gestureModifier),
            ) {
                // Optional outer neon halo behind the slider capsule
                if (customConfig.neonGlow && !isMuted) {
                    Box(
                        modifier = Modifier
                            .width(effectiveBarWidth)
                            .fillMaxHeight()
                            .shadow(
                                elevation = 12.dp,
                                shape = shape,
                                ambientColor = fillTop,
                                spotColor = fillTop,
                            ),
                    )
                }

                Box(
                    contentAlignment = Alignment.BottomCenter,
                    modifier = Modifier
                        .width(effectiveBarWidth)
                        .fillMaxHeight()
                        .shadow(6.dp, shape)
                        .clip(shape)
                        .background(trackBg)
                        .then(
                            if (customConfig.clampedBorderDp > 0.05f) {
                                Modifier.border(borderDp, borderColor, shape)
                            } else {
                                Modifier
                            },
                        ),
                ) {
                    // 1. Optional Full-Backdrop Photo + Vignette layer
                    if (showPhotoBackdrop) {
                        Image(
                            bitmap = activePhoto,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxSize()
                                .then(photoFrameModifier)
                                .alpha(customConfig.clampedPhotoAlpha),
                        )
                        if (customConfig.clampedPhotoVignette > 0.01f) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(Color.Black.copy(alpha = customConfig.clampedPhotoVignette)),
                            )
                        }
                    }

                    // 2. Optional Studio Gauge Ticks behind active fill
                    if (customConfig.indicator == CustomSliderIndicator.GAUGE_TICKS) {
                        Column(
                            verticalArrangement = Arrangement.SpaceEvenly,
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.fillMaxSize(),
                        ) {
                            repeat(3) {
                                Box(
                                    modifier = Modifier
                                        .width((16f * scaleFactor).dp)
                                        .height(1.2.dp)
                                        .background(Color.White.copy(alpha = 0.34f)),
                                )
                            }
                        }
                    }

                    // 3. Active Volume Reveal Layer — supports FLAT / WAVE / LASER / SEGMENTS / DOTS without stretching!
                    if (clamped > 0.005f) {
                        val revealModifier = when (customConfig.fillSurface) {
                            CustomFillSurface.WAVE -> Modifier.clipWaveFromBottom(clamped, customWavePhase, scaleFactor)
                            CustomFillSurface.SEGMENTS -> Modifier.clipSegmentsFromBottom(clamped, segmentCount = 10)
                            CustomFillSurface.DOTS -> Modifier.clipDotsFromBottom(clamped, dotCount = 11)
                            CustomFillSurface.FLAT, CustomFillSurface.LASER -> Modifier.clipFromBottom(clamped)
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .then(revealModifier),
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(fillBrush),
                            )
                            if (showPhotoReveal) {
                                Image(
                                    bitmap = activePhoto,
                                    contentDescription = null,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .then(photoFrameModifier)
                                        .alpha(if (isMuted) 0.3f else customConfig.clampedPhotoAlpha),
                                )
                                if (customConfig.clampedPhotoVignette > 0.01f) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .background(Color.Black.copy(alpha = customConfig.clampedPhotoVignette * 0.7f)),
                                    )
                                }
                            }
                            if (showDrawingReveal) {
                                Image(
                                    bitmap = activeDrawing,
                                    contentDescription = null,
                                    contentScale = ContentScale.FillBounds,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .alpha(if (isMuted) 0.35f else customConfig.clampedDrawingAlpha),
                                )
                            }
                        }
                    }

                    // 4. Optional Full-Foreground Hand Drawing layer
                    if (showDrawingBackdrop) {
                        Image(
                            bitmap = activeDrawing,
                            contentDescription = null,
                            contentScale = ContentScale.FillBounds,
                            modifier = Modifier
                                .fillMaxSize()
                                .alpha(if (isMuted) 0.4f else customConfig.clampedDrawingAlpha),
                        )
                    }

                    // 5. Crisp Glowing Laser Line across active meniscus (when fillSurface == LASER)
                    if (clamped > 0.01f && customConfig.fillSurface == CustomFillSurface.LASER) {
                        val laserOffset = (barHeight * clamped - 2.dp)
                            .coerceIn(0.dp, (barHeight - 3.dp).coerceAtLeast(0.dp))
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .offset(y = -laserOffset)
                                .fillMaxWidth()
                                .height((3f * scaleFactor).dp)
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(fillTop, Color.White, fillTop),
                                    ),
                                ),
                        )
                    }

                    // 6. Optional Crystal Glass Specular Reflection Stripe
                    if (customConfig.glassHighlight) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.CenterStart)
                                .padding(
                                    start = (5f * scaleFactor).dp,
                                    top = (12f * scaleFactor).dp,
                                    bottom = (12f * scaleFactor).dp,
                                )
                                .width((3.5f * scaleFactor).dp)
                                .fillMaxHeight()
                                .clip(CircleShape)
                                .background(
                                    Brush.verticalGradient(
                                        listOf(
                                            Color.White.copy(alpha = 0.65f),
                                            Color.White.copy(alpha = 0.14f),
                                            Color.White.copy(alpha = 0.42f),
                                        ),
                                    ),
                                ),
                        )
                    }

                    // 7. Crisp Top Level Glow Bar (for GLOW_BAR & GAUGE_TICKS when no thumb hides it)
                    if (clamped >= 0.08f &&
                        !hasThumb &&
                        customConfig.fillSurface != CustomFillSurface.LASER &&
                        (customConfig.indicator == CustomSliderIndicator.GLOW_BAR ||
                            customConfig.indicator == CustomSliderIndicator.GAUGE_TICKS)
                    ) {
                        val barOffset = (barHeight * clamped - (8f * scaleFactor).dp)
                            .coerceIn((4f * scaleFactor).dp, (barHeight - (8f * scaleFactor).dp).coerceAtLeast(4.dp))
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .offset(y = -barOffset)
                                .width((18f * scaleFactor).dp)
                                .height((3f * scaleFactor).dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.85f)),
                        )
                    }
                }

                // 8. Customizable Floating Thumb / 推杆 (10 rich styles including Photo Avatar & Finger-Drawn Charm!)
                if (hasThumb) {
                    val thumbHeight = when (thumbStyle) {
                        CustomThumbStyle.PILL_HANDLE -> (12f * scaleFactor).dp
                        CustomThumbStyle.METAL_CAP -> (thumbSize * 0.85f).coerceAtLeast(16.dp)
                        else -> thumbSize
                    }
                    val travel = (barHeight - thumbHeight).coerceAtLeast(14.dp)
                    val thumbScale by animateFloatAsState(
                        targetValue = if (isPressed) 1.12f else 1f,
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioMediumBouncy,
                            stiffness = Spring.StiffnessMedium,
                        ),
                        label = "thumb_press_scale",
                    )
                    val thumbTilt by animateFloatAsState(
                        targetValue = if (isPressed) (if (clamped > 0.5f) -5f else 5f) else 0f,
                        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                        label = "thumb_tilt",
                    )

                    CustomThumbNode(
                        thumbStyle = thumbStyle,
                        thumbSize = thumbSize,
                        barWidth = effectiveBarWidth,
                        scaleFactor = scaleFactor,
                        thumbColor = if (isMuted) MaterialTheme.colorScheme.outlineVariant else Color(customConfig.thumbArgb),
                        accentColor = if (isMuted) MaterialTheme.colorScheme.outlineVariant else fillTop,
                        glow = customConfig.thumbGlow && !isMuted,
                        thumbPhoto = customThumbPhoto,
                        thumbDrawing = customThumbDrawing,
                        modifier = Modifier
                            .offset(y = -(travel * clamped))
                            .graphicsLayer {
                                scaleX = thumbScale
                                scaleY = thumbScale
                                rotationZ = if (thumbStyle == CustomThumbStyle.METAL_CAP ||
                                    thumbStyle == CustomThumbStyle.PILL_HANDLE
                                ) {
                                    0f
                                } else {
                                    thumbTilt
                                }
                            },
                    )
                }
            }
        }

        OverlaySliderStyle.MIXER_CONSOLE -> {
            // Flagship Studio Mixer Console Fader: recessed dark track, precision dB ticks, 3D metallic cap
            val outerShape = RoundedCornerShape((16f * scaleFactor).dp)
            val capHeight = (28f * scaleFactor).dp
            val capWidth = (barWidth - (8f * scaleFactor).dp).coerceAtLeast(22.dp)
            val usableTravel = (barHeight - capHeight - (14f * scaleFactor).dp).coerceAtLeast(20.dp)
            val capOffsetFromBottom = (7f * scaleFactor).dp + usableTravel * clamped
            val activeAccent = if (isMuted) MaterialTheme.colorScheme.error.copy(alpha = 0.7f) else accentColor

            Box(
                contentAlignment = Alignment.BottomCenter,
                modifier = physicsModifier
                    .width(barWidth)
                    .height(barHeight)
                    .shadow(7.dp, outerShape)
                    .clip(outerShape)
                    .background(
                        Brush.verticalGradient(
                            if (darkTheme) {
                                listOf(Color(0xEB171A21), Color(0xF0101217))
                            } else {
                                listOf(Color(0xEB232732), Color(0xF2191C24))
                            },
                        ),
                    )
                    .border(0.9.dp, Color(0x3DFFFFFF), outerShape)
                    .then(gestureModifier),
            ) {
                // Precision console dB tick marks on both left & right sides + recessed center slot
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val padY = 12.dp.toPx() * scaleFactor
                    val slotH = (size.height - padY * 2f).coerceAtLeast(10f)
                    val cx = size.width / 2f
                    val tickCount = 9
                    for (i in 0 until tickCount) {
                        val t = i.toFloat() / (tickCount - 1)
                        val y = padY + slotH * (1f - t)
                        val isMajor = i % 2 == 0
                        val tickLen = (if (isMajor) 7f else 4f) * density * scaleFactor
                        val alpha = if (isMajor) 0.42f else 0.22f
                        val tickColor = if (!isMuted && t <= clamped) {
                            activeAccent.copy(alpha = if (isMajor) 0.85f else 0.45f)
                        } else {
                            Color.White.copy(alpha = alpha)
                        }
                        val strokeW = (if (isMajor) 1.3f else 0.9f) * density * scaleFactor
                        val marginX = 4.5f * density * scaleFactor
                        drawLine(
                            color = tickColor,
                            start = Offset(marginX, y),
                            end = Offset(marginX + tickLen, y),
                            strokeWidth = strokeW,
                        )
                        drawLine(
                            color = tickColor,
                            start = Offset(size.width - marginX - tickLen, y),
                            end = Offset(size.width - marginX, y),
                            strokeWidth = strokeW,
                        )
                    }

                    // Recessed center fader rail
                    val railW = 4.5f * density * scaleFactor
                    drawRoundRect(
                        color = Color(0xFF07080B),
                        topLeft = Offset(cx - railW / 2f, padY),
                        size = Size(railW, slotH),
                        cornerRadius = CornerRadius(railW / 2f, railW / 2f),
                    )
                    if (!isMuted && clamped > 0.005f) {
                        val litH = slotH * clamped
                        drawRoundRect(
                            color = activeAccent,
                            topLeft = Offset(cx - railW / 2f, padY + slotH - litH),
                            size = Size(railW, litH),
                            cornerRadius = CornerRadius(railW / 2f, railW / 2f),
                        )
                    }
                }

                // Brushed metallic 3D concave fader cap
                val capShape = RoundedCornerShape((7f * scaleFactor).dp)
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .offset(y = -capOffsetFromBottom)
                        .width(capWidth)
                        .height(capHeight)
                        .shadow(6.dp, capShape)
                        .clip(capShape)
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    Color(0xFFECEFF4),
                                    Color(0xFFC5CCD6),
                                    Color(0xFF9EA6B2),
                                    Color(0xFFD8DEE7),
                                ),
                            ),
                        )
                        .border(0.8.dp, Color(0x99FFFFFF), capShape),
                ) {
                    // Subtle top/bottom milled ridges & glowing center indicator line
                    Column(
                        verticalArrangement = Arrangement.SpaceEvenly,
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(vertical = (3f * scaleFactor).dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(0.55f)
                                .height(1.dp)
                                .background(Color(0x44000000)),
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(0.76f)
                                .height((2.4f * scaleFactor).dp)
                                .clip(CircleShape)
                                .background(activeAccent),
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(0.55f)
                                .height(1.dp)
                                .background(Color(0x44000000)),
                        )
                    }
                }
            }
        }

        OverlaySliderStyle.LIQUID_WAVE -> {
            // Living Animated Dual-Sine Liquid Wave inside a sleek frosted capsule
            val corner = (22f * scaleFactor).dp
            val shape = RoundedCornerShape(corner)
            val trackBg = if (darkTheme) Color(0xC81C222D) else Color(0xDCE6EDF7)
            val rimBorder = if (darkTheme) Color(0x47FFFFFF) else Color(0x38000000)

            val infiniteTransition = rememberInfiniteTransition(label = "liquid_wave_phase")
            val wavePhase by infiniteTransition.animateFloat(
                initialValue = 0f,
                targetValue = (2.0 * PI).toFloat(),
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = 2200, easing = LinearEasing),
                    repeatMode = RepeatMode.Restart,
                ),
                label = "wave_angle",
            )

            Box(
                contentAlignment = Alignment.BottomCenter,
                modifier = physicsModifier
                    .width(barWidth)
                    .height(barHeight)
                    .shadow(6.dp, shape)
                    .clip(shape)
                    .background(trackBg)
                    .border(0.9.dp, rimBorder, shape)
                    .then(gestureModifier),
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    if (clamped > 0.005f) {
                        val w = size.width
                        val h = size.height
                        val levelY = h * (1f - clamped)
                        // Wave swells naturally with volume and calms gently at 0% / 100%
                        val edgeDamp = sin(clamped * PI).toFloat().coerceIn(0.15f, 1f)
                        val amp = (2.2f + clamped * 3.8f) * density * scaleFactor * edgeDamp

                        val backWaveColor = if (isMuted) {
                            Color(0x668A93A2)
                        } else {
                            secondaryGradientColor.copy(alpha = 0.55f)
                        }
                        val frontBrush = if (isMuted) {
                            Brush.verticalGradient(listOf(Color(0x998A93A2), Color(0x886A7280)))
                        } else {
                            Brush.verticalGradient(
                                colors = listOf(accentColor, secondaryGradientColor),
                                startY = levelY,
                                endY = h,
                            )
                        }

                        // Back secondary crest wave
                        val backPath = Path().apply {
                            moveTo(0f, h)
                            val steps = 20
                            for (i in 0..steps) {
                                val x = w * i / steps
                                val y = levelY + sin((x / w) * 2.1 * PI + wavePhase * 1.15 + 1.4).toFloat() * amp * 0.85f
                                lineTo(x, y)
                            }
                            lineTo(w, h)
                            close()
                        }
                        drawPath(path = backPath, color = backWaveColor)

                        // Primary foreground liquid wave
                        val frontPath = Path().apply {
                            moveTo(0f, h)
                            val steps = 20
                            for (i in 0..steps) {
                                val x = w * i / steps
                                val y = levelY + sin((x / w) * 2.0 * PI - wavePhase).toFloat() * amp
                                lineTo(x, y)
                            }
                            lineTo(w, h)
                            close()
                        }
                        drawPath(path = frontPath, brush = frontBrush)
                    }
                }
            }
        }

        OverlaySliderStyle.IOS_CONTROL -> {
            // Wide plush iOS Control Center squircle with embedded icon & glass highlight
            val corner = (22f * scaleFactor).dp
            val shape = RoundedCornerShape(corner)
            val trackBg = if (darkTheme) Color(0xB817191F) else Color(0xB02B303A)
            val rimBorder = Color(0x4DFFFFFF)
            val fillBg = when {
                isMuted -> Color(0x888E94A0)
                useCustomAccent -> accentColor
                else -> Color(0xFAFFFFFF)
            }

            Box(
                contentAlignment = Alignment.BottomCenter,
                modifier = physicsModifier
                    .width(barWidth)
                    .height(barHeight)
                    .shadow(8.dp, shape)
                    .clip(shape)
                    .background(trackBg)
                    .border(1.dp, rimBorder, shape)
                    .then(gestureModifier),
            ) {
                if (clamped > 0.005f) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .fillMaxHeight(clamped)
                            .background(fillBg),
                    )
                }
                if (embeddedBottomContent != null) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = (12f * scaleFactor).dp),
                    ) {
                        embeddedBottomContent(clamped >= 0.22f)
                    }
                }
            }
        }

        OverlaySliderStyle.ULTRA_SLIM -> {
            // Ultra-Minimalist razor-thin vertical rail + luminous glowing orb
            val dotSize = (13f * scaleFactor).dp
            val haloSize = (22f * scaleFactor).dp
            val railW = (3.5f * scaleFactor).dp
            val travel = (barHeight - haloSize).coerceAtLeast(24.dp)
            val dotOffsetFromBottom = travel * clamped
            val activeTint = if (isMuted) MaterialTheme.colorScheme.error else accentColor
            val railBg = if (darkTheme) Color(0x88FFFFFF) else Color(0x661C222D)

            Box(
                contentAlignment = Alignment.BottomCenter,
                modifier = physicsModifier
                    .width(barWidth)
                    .height(barHeight)
                    .then(gestureModifier),
            ) {
                Box(
                    contentAlignment = Alignment.BottomCenter,
                    modifier = Modifier
                        .padding(vertical = haloSize / 2)
                        .width(railW)
                        .fillMaxHeight()
                        .shadow(3.dp, CircleShape)
                        .clip(CircleShape)
                        .background(railBg),
                ) {
                    if (!isMuted && clamped > 0.005f) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .fillMaxHeight(clamped)
                                .clip(CircleShape)
                                .background(activeTint),
                        )
                    }
                }
                // Soft concentric luminous halo + crisp indicator dot
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .offset(y = -dotOffsetFromBottom)
                        .size(haloSize)
                        .clip(CircleShape)
                        .background(activeTint.copy(alpha = if (isPressed) 0.34f else 0.18f)),
                ) {
                    Box(
                        modifier = Modifier
                            .size(dotSize)
                            .shadow(5.dp, CircleShape)
                            .clip(CircleShape)
                            .background(Color.White)
                            .padding((2.2f * scaleFactor).dp)
                            .clip(CircleShape)
                            .background(activeTint),
                    )
                }
            }
        }

        OverlaySliderStyle.DOT_MATRIX -> {
            // Soft Vertical 11-Dot Matrix Capsule
            val dotCount = 11
            val litCount = if (isMuted || clamped <= 0.005f) {
                0
            } else {
                (clamped * dotCount).roundToInt().coerceIn(1, dotCount)
            }
            val shape = CircleShape
            val trackBg = if (darkTheme) Color(0xC8161922) else Color(0xDCEAF0F8)
            val rimBorder = if (darkTheme) Color(0x40FFFFFF) else Color(0x30000000)

            Box(
                contentAlignment = Alignment.Center,
                modifier = physicsModifier
                    .width(barWidth)
                    .height(barHeight)
                    .shadow(6.dp, shape)
                    .clip(shape)
                    .background(trackBg)
                    .border(0.9.dp, rimBorder, shape)
                    .padding(vertical = (9f * scaleFactor).dp)
                    .then(gestureModifier),
            ) {
                Column(
                    verticalArrangement = Arrangement.SpaceEvenly,
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.fillMaxSize(),
                ) {
                    for (idx in (dotCount - 1) downTo 0) {
                        val isLit = idx < litCount
                        val isPeak = isLit && idx == litCount - 1
                        val t = idx.toFloat() / (dotCount - 1)
                        val dotColor = if (!isLit) {
                            if (darkTheme) Color(0x33FFFFFF) else Color(0x2E1A1E28)
                        } else {
                            lerpColor(secondaryGradientColor, accentColor, t)
                        }
                        val baseDot = (if (isPeak) 10.5f else 8.2f) * scaleFactor
                        Box(
                            modifier = Modifier
                                .size(baseDot.dp)
                                .clip(CircleShape)
                                .background(dotColor),
                        )
                    }
                }
            }
        }

        OverlaySliderStyle.ONEUI -> {
            // Samsung One UI: slim vertical rail + bold active bar + floating 3D circular knob thumb
            val knobSize = (20f * scaleFactor).dp
            val railWidth = (12f * scaleFactor).dp
            val trackHeight = (barHeight - knobSize).coerceAtLeast(24.dp)
            val thumbOffsetFromBottom = trackHeight * clamped
            val activeTint = if (isMuted) MaterialTheme.colorScheme.outlineVariant else accentColor
            val railBg = if (darkTheme) Color(0xCC242830) else Color(0xD9E6E9F0)
            val railBorder = if (darkTheme) Color(0x44FFFFFF) else Color(0x33000000)

            Box(
                contentAlignment = Alignment.BottomCenter,
                modifier = physicsModifier
                    .width(barWidth)
                    .height(barHeight)
                    .then(gestureModifier),
            ) {
                Box(
                    contentAlignment = Alignment.BottomCenter,
                    modifier = Modifier
                        .padding(vertical = knobSize / 2)
                        .width(railWidth)
                        .fillMaxHeight()
                        .shadow(4.dp, CircleShape)
                        .clip(CircleShape)
                        .background(railBg)
                        .border(0.75.dp, railBorder, CircleShape),
                ) {
                    if (clamped > 0.005f) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .fillMaxHeight(clamped)
                                .clip(CircleShape)
                                .background(activeTint),
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .offset(y = -thumbOffsetFromBottom)
                        .size(knobSize)
                        .shadow(6.dp, CircleShape)
                        .clip(CircleShape)
                        .background(Color.White)
                        .padding((4f * scaleFactor).dp)
                        .clip(CircleShape)
                        .background(activeTint),
                )
            }
        }

        OverlaySliderStyle.HYPEROS -> {
            // Xiaomi HyperOS: sleek squircle capsule with icon embedded inside the bottom
            val corner = (20f * scaleFactor).dp
            val shape = RoundedCornerShape(corner)
            val trackBg = if (darkTheme) Color(0xCC262930) else Color(0xD9E4E7EE)
            val rimBorder = if (darkTheme) Color(0x38FFFFFF) else Color(0x28000000)
            val fillBg = when {
                isMuted -> MaterialTheme.colorScheme.outlineVariant
                useCustomAccent -> accentColor
                darkTheme -> Color(0xFFF4F6FA)
                else -> accentColor
            }

            Box(
                contentAlignment = Alignment.BottomCenter,
                modifier = physicsModifier
                    .width(barWidth)
                    .height(barHeight)
                    .shadow(6.dp, shape)
                    .clip(shape)
                    .background(trackBg)
                    .border(0.75.dp, rimBorder, shape)
                    .then(gestureModifier),
            ) {
                if (clamped > 0.005f) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .fillMaxHeight(clamped)
                            .background(fillBg),
                    )
                }
                if (embeddedBottomContent != null) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = (10f * scaleFactor).dp),
                    ) {
                        embeddedBottomContent(clamped >= 0.22f)
                    }
                }
            }
        }

        OverlaySliderStyle.PIXEL -> {
            // Android 15 / Material You: full stadium pill + solid dynamic primary fill + handle
            val shape = CircleShape
            val trackBg = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.90f)
            val rimBorder = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
            val fillBg = if (isMuted) MaterialTheme.colorScheme.outlineVariant else accentColor

            Box(
                contentAlignment = Alignment.BottomCenter,
                modifier = physicsModifier
                    .width(barWidth)
                    .height(barHeight)
                    .shadow(6.dp, shape)
                    .clip(shape)
                    .background(trackBg)
                    .border(0.75.dp, rimBorder, shape)
                    .then(gestureModifier),
            ) {
                if (clamped > 0.005f) {
                    Box(
                        contentAlignment = Alignment.TopCenter,
                        modifier = Modifier
                            .fillMaxWidth()
                            .fillMaxHeight(clamped)
                            .clip(
                                RoundedCornerShape(
                                    topStart = (14f * scaleFactor).dp,
                                    topEnd = (14f * scaleFactor).dp,
                                ),
                            )
                            .background(fillBg),
                    ) {
                        if (clamped >= 0.14f) {
                            Box(
                                modifier = Modifier
                                    .padding(top = (7f * scaleFactor).dp)
                                    .width((14f * scaleFactor).dp)
                                    .height((3f * scaleFactor).dp)
                                    .clip(CircleShape)
                                    .background(Color.White.copy(alpha = 0.72f)),
                            )
                        }
                    }
                }
            }
        }

        OverlaySliderStyle.FROSTED_PILL -> {
            // Minimal Control-Center Pill: smoky translucent dark glass capsule + crisp pearlescent white fill
            val corner = (22f * scaleFactor).dp
            val shape = RoundedCornerShape(corner)
            val trackBg = Color(0x9E191C22)
            val rimBorder = Color(0x52FFFFFF)
            val fillBg = when {
                isMuted -> Color(0x888C929E)
                useCustomAccent -> accentColor
                else -> Color(0xF5FFFFFF)
            }

            Box(
                contentAlignment = Alignment.BottomCenter,
                modifier = physicsModifier
                    .width(barWidth)
                    .height(barHeight)
                    .shadow(7.dp, shape)
                    .clip(shape)
                    .background(trackBg)
                    .border(1.dp, rimBorder, shape)
                    .then(gestureModifier),
            ) {
                if (clamped > 0.005f) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .fillMaxHeight(clamped)
                            .background(fillBg),
                    )
                }
                if (embeddedBottomContent != null) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = (10f * scaleFactor).dp),
                    ) {
                        embeddedBottomContent(clamped >= 0.22f)
                    }
                }
            }
        }

        OverlaySliderStyle.CRYSTAL_GLASS -> {
            // Frosted Crystal Glass: translucent luminous tube + 1.2dp ice rim + specular left streak
            val corner = (22f * scaleFactor).dp
            val shape = RoundedCornerShape(corner)
            val glassTrack = Brush.verticalGradient(
                listOf(
                    Color(0x52FFFFFF),
                    accentColor.copy(alpha = 0.16f),
                    Color(0x47FFFFFF),
                ),
            )
            val glassBorder = Brush.verticalGradient(
                listOf(
                    Color(0xB8FFFFFF),
                    accentColor.copy(alpha = 0.45f),
                    Color(0x99FFFFFF),
                ),
            )
            val liquidBrush = if (isMuted) {
                Brush.verticalGradient(listOf(Color(0x779AA4B2), Color(0x55757E8A)))
            } else {
                Brush.verticalGradient(
                    listOf(
                        lerpColor(Color.White, accentColor, 0.45f).copy(alpha = 0.88f),
                        accentColor.copy(alpha = 0.85f),
                    ),
                )
            }

            Box(
                contentAlignment = Alignment.BottomCenter,
                modifier = physicsModifier
                    .width(barWidth)
                    .height(barHeight)
                    .shadow(5.dp, shape)
                    .clip(shape)
                    .background(if (darkTheme) Color(0x44101B29) else Color(0x3820344A))
                    .background(glassTrack)
                    .border(1.2.dp, glassBorder, shape)
                    .then(gestureModifier),
            ) {
                if (clamped > 0.005f) {
                    Box(
                        contentAlignment = Alignment.TopCenter,
                        modifier = Modifier
                            .fillMaxWidth()
                            .fillMaxHeight(clamped)
                            .background(liquidBrush),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height((2.2f * scaleFactor).dp)
                                .background(Color.White.copy(alpha = 0.85f)),
                        )
                    }
                }
                // Specular glass highlight stripe along the left edge
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .padding(
                            start = (5f * scaleFactor).dp,
                            top = (14f * scaleFactor).dp,
                            bottom = (14f * scaleFactor).dp,
                        )
                        .width((3.5f * scaleFactor).dp)
                        .fillMaxHeight()
                        .clip(CircleShape)
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    Color.White.copy(alpha = 0.62f),
                                    Color.White.copy(alpha = 0.16f),
                                    Color.White.copy(alpha = 0.42f),
                                ),
                            ),
                        ),
                )
            }
        }

        OverlaySliderStyle.LED_EQUALIZER -> {
            // Hi-Fi 10-segment LED Equalizer: stacked discrete glowing meter bars
            val segmentCount = 10
            val litCount = if (isMuted || clamped <= 0.005f) {
                0
            } else {
                (clamped * segmentCount).roundToInt().coerceIn(1, segmentCount)
            }
            val outerCorner = (16f * scaleFactor).dp
            val outerShape = RoundedCornerShape(outerCorner)

            Box(
                modifier = physicsModifier
                    .width(barWidth)
                    .height(barHeight)
                    .shadow(6.dp, outerShape)
                    .clip(outerShape)
                    .background(Color(0xC812151C))
                    .border(0.9.dp, Color(0x42FFFFFF), outerShape)
                    .padding(horizontal = (6f * scaleFactor).dp, vertical = (7f * scaleFactor).dp)
                    .then(gestureModifier),
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy((3.5f * scaleFactor).dp),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    for (seg in (segmentCount - 1) downTo 0) {
                        val isLit = seg < litCount
                        val segColor = when {
                            !isLit -> Color(0x36FFFFFF)
                            useCustomAccent -> lerpColor(
                                secondaryGradientColor,
                                accentColor,
                                seg.toFloat() / (segmentCount - 1),
                            )
                            seg >= 8 -> Color(0xFFFF6B4A) // Warm peak amber-coral
                            seg >= 5 -> Color(0xFFFFC845) // Golden-yellow mid-high
                            seg >= 2 -> Color(0xFF38E59B) // Emerald hi-fi green
                            else -> Color(0xFF28D5FF)     // Cool cyan base
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                                .clip(RoundedCornerShape((3.5f * scaleFactor).dp))
                                .background(segColor),
                        )
                    }
                }
            }
        }

        OverlaySliderStyle.CYBER_NEON -> {
            // Cyber Neon: dark obsidian chamber + glowing plasma core + laser cap
            val corner = (14f * scaleFactor).dp
            val shape = RoundedCornerShape(corner)
            val topColor = if (useCustomAccent) accentColor else Color(0xFF00F0FF)
            val midColor = if (useCustomAccent) lerpColor(accentColor, secondaryGradientColor, 0.5f) else Color(0xFF8B5CF6)
            val botColor = if (useCustomAccent) secondaryGradientColor else Color(0xFFFF2E97)

            val borderBrush = Brush.verticalGradient(
                if (isMuted) listOf(Color(0x668892A0), Color(0x44525B68))
                else listOf(topColor, midColor, botColor),
            )
            val coreBrush = if (isMuted) {
                Brush.verticalGradient(listOf(Color(0x775A6270), Color(0x663B414D)))
            } else {
                Brush.verticalGradient(listOf(topColor, midColor, botColor))
            }

            Box(
                contentAlignment = Alignment.BottomCenter,
                modifier = physicsModifier
                    .width(barWidth)
                    .height(barHeight)
                    .shadow(8.dp, shape)
                    .clip(shape)
                    .background(Color(0xD90C0E18))
                    .border(1.3.dp, borderBrush, shape)
                    .padding((3f * scaleFactor).dp)
                    .clip(RoundedCornerShape((11f * scaleFactor).dp))
                    .then(gestureModifier),
            ) {
                Column(
                    verticalArrangement = Arrangement.SpaceEvenly,
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.fillMaxSize(),
                ) {
                    repeat(5) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(0.55f)
                                .height(1.dp)
                                .background(topColor.copy(alpha = 0.18f)),
                        )
                    }
                }

                if (clamped > 0.005f) {
                    Box(
                        contentAlignment = Alignment.TopCenter,
                        modifier = Modifier
                            .fillMaxWidth()
                            .fillMaxHeight(clamped)
                            .background(coreBrush),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height((2.6f * scaleFactor).dp)
                                .background(Color.White.copy(alpha = 0.92f)),
                        )
                    }
                }
            }
        }

        OverlaySliderStyle.SIGNATURE -> {
            // SoundMixer Signature: dual-tone gradient liquid + subtle 25/50/75% gauge ticks
            val corner = (22f * scaleFactor).dp
            val shape = RoundedCornerShape(corner)
            val trackBg = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.88f)
            val rimBorder = accentColor.copy(alpha = 0.42f)
            val fillBrush = if (isMuted) {
                Brush.verticalGradient(
                    listOf(
                        MaterialTheme.colorScheme.outlineVariant,
                        MaterialTheme.colorScheme.outlineVariant,
                    ),
                )
            } else {
                Brush.verticalGradient(
                    listOf(accentColor, secondaryGradientColor),
                )
            }

            Box(
                contentAlignment = Alignment.BottomCenter,
                modifier = physicsModifier
                    .width(barWidth)
                    .height(barHeight)
                    .shadow(6.dp, shape)
                    .clip(shape)
                    .background(trackBg)
                    .border(0.9.dp, rimBorder, shape)
                    .then(gestureModifier),
            ) {
                Column(
                    verticalArrangement = Arrangement.SpaceEvenly,
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.fillMaxSize(),
                ) {
                    repeat(3) {
                        Box(
                            modifier = Modifier
                                .width((14f * scaleFactor).dp)
                                .height(1.dp)
                                .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.24f)),
                        )
                    }
                }

                if (clamped > 0.005f) {
                    Box(
                        contentAlignment = Alignment.TopCenter,
                        modifier = Modifier
                            .fillMaxWidth()
                            .fillMaxHeight(clamped)
                            .clip(
                                RoundedCornerShape(
                                    topStart = (12f * scaleFactor).dp,
                                    topEnd = (12f * scaleFactor).dp,
                                ),
                            )
                            .background(fillBrush),
                    ) {
                        if (clamped >= 0.12f) {
                            Box(
                                modifier = Modifier
                                    .padding(top = (5f * scaleFactor).dp)
                                    .width((18f * scaleFactor).dp)
                                    .height((3f * scaleFactor).dp)
                                    .clip(CircleShape)
                                    .background(Color.White.copy(alpha = 0.72f)),
                            )
                        }
                    }
                }
            }
        }
    }
}

internal fun customSliderShape(shape: CustomSliderShape, cornerDp: Dp): Shape = when (shape) {
    CustomSliderShape.ROUNDED -> RoundedCornerShape(cornerDp)
    CustomSliderShape.CHAMFER -> CutCornerShape(cornerDp.coerceAtLeast(6.dp))
    CustomSliderShape.WAVY -> GenericShape { size, _ ->
        val w = size.width
        val h = size.height
        val amp = (w * 0.095f).coerceIn(2f, 8f)
        val capR = (w * 0.34f).coerceAtMost(h * 0.16f)
        val waves = 5
        val bodyTop = capR
        val bodyBot = (h - capR).coerceAtLeast(bodyTop + 1f)
        val bodyH = bodyBot - bodyTop

        moveTo(capR, 0f)
        lineTo(w - capR, 0f)
        quadraticTo(w - amp, 0f, w - amp, bodyTop)
        val steps = 36
        for (i in 1..steps) {
            val t = i.toFloat() / steps
            val y = bodyTop + bodyH * t
            val x = w - amp + sin(t * waves * 2.0 * PI).toFloat() * amp
            lineTo(x, y)
        }
        quadraticTo(w - amp, h, w - capR, h)
        lineTo(capR, h)
        quadraticTo(amp, h, amp, bodyBot)
        for (i in steps downTo 0) {
            val t = i.toFloat() / steps
            val y = bodyTop + bodyH * t
            val x = amp - sin(t * waves * 2.0 * PI).toFloat() * amp
            lineTo(x, y)
        }
        quadraticTo(amp, 0f, capR, 0f)
        close()
    }
    CustomSliderShape.PILL_NOTCH -> GenericShape { size, _ ->
        val w = size.width
        val h = size.height
        val cut = (w * 0.42f).coerceAtMost(h * 0.22f)
        val r = (w * 0.26f).coerceAtMost(h * 0.14f)
        moveTo(r, 0f)
        lineTo(w - cut, 0f)
        lineTo(w, cut)
        lineTo(w, h - r)
        quadraticTo(w, h, w - r, h)
        lineTo(cut, h)
        lineTo(0f, h - cut)
        lineTo(0f, r)
        quadraticTo(0f, 0f, r, 0f)
        close()
    }
}

private fun Modifier.clipFromBottom(fraction: Float): Modifier = drawWithContent {
    val clamped = fraction.coerceIn(0f, 1f)
    val topPx = size.height * (1f - clamped)
    clipRect(left = 0f, top = topPx, right = size.width, bottom = size.height) {
        this@drawWithContent.drawContent()
    }
}

private fun Modifier.clipWaveFromBottom(
    fraction: Float,
    wavePhase: Float,
    scaleFactor: Float,
): Modifier = drawWithContent {
    val clamped = fraction.coerceIn(0f, 1f)
    val w = size.width
    val h = size.height
    val levelY = h * (1f - clamped)
    val edgeDamp = sin(clamped * PI).toFloat().coerceIn(0.18f, 1f)
    val amp = (2.6f + clamped * 3.8f) * density * scaleFactor * edgeDamp
    val wavePath = Path().apply {
        moveTo(0f, h)
        val steps = 20
        for (i in 0..steps) {
            val x = w * i / steps
            val y = (levelY + sin((x / w) * 2.0 * PI - wavePhase).toFloat() * amp).coerceIn(0f, h)
            lineTo(x, y)
        }
        lineTo(w, h)
        close()
    }
    clipPath(wavePath) {
        this@drawWithContent.drawContent()
    }
}

private fun Modifier.clipSegmentsFromBottom(
    fraction: Float,
    segmentCount: Int,
): Modifier = drawWithContent {
    val clamped = fraction.coerceIn(0f, 1f)
    val litCount = (clamped * segmentCount).roundToInt().coerceIn(0, segmentCount)
    if (litCount <= 0) return@drawWithContent
    val padX = 4.dp.toPx()
    val padY = 5.dp.toPx()
    val gapY = 3.2.dp.toPx()
    val availH = (size.height - padY * 2f).coerceAtLeast(10f)
    val segH = ((availH - gapY * (segmentCount - 1)) / segmentCount).coerceAtLeast(2f)
    val segPath = Path().apply {
        for (seg in 0 until litCount) {
            val bottom = size.height - padY - seg * (segH + gapY)
            val top = bottom - segH
            addRoundRect(
                androidx.compose.ui.geometry.RoundRect(
                    left = padX,
                    top = top,
                    right = size.width - padX,
                    bottom = bottom,
                    cornerRadius = CornerRadius(3.5.dp.toPx(), 3.5.dp.toPx()),
                ),
            )
        }
    }
    clipPath(segPath) {
        this@drawWithContent.drawContent()
    }
}

private fun Modifier.clipDotsFromBottom(
    fraction: Float,
    dotCount: Int,
): Modifier = drawWithContent {
    val clamped = fraction.coerceIn(0f, 1f)
    val litCount = (clamped * dotCount).roundToInt().coerceIn(0, dotCount)
    if (litCount <= 0) return@drawWithContent
    val padY = 7.dp.toPx()
    val availH = (size.height - padY * 2f).coerceAtLeast(10f)
    val stepY = availH / dotCount
    val r = (minOf(size.width * 0.28f, stepY * 0.36f)).coerceAtLeast(2f)
    val cx = size.width / 2f
    val dotsPath = Path().apply {
        for (i in 0 until litCount) {
            val cy = size.height - padY - stepY * (i + 0.5f)
            addOval(androidx.compose.ui.geometry.Rect(cx - r, cy - r, cx + r, cy + r))
        }
    }
    clipPath(dotsPath) {
        this@drawWithContent.drawContent()
    }
}

@Composable
private fun CustomThumbNode(
    thumbStyle: CustomThumbStyle,
    thumbSize: Dp,
    barWidth: Dp,
    scaleFactor: Float,
    thumbColor: Color,
    accentColor: Color,
    glow: Boolean,
    thumbPhoto: ImageBitmap?,
    thumbDrawing: ImageBitmap?,
    modifier: Modifier = Modifier,
) {
    val glowShadow = if (glow) 10.dp else 5.dp
    val glowTint = if (glow) accentColor else Color.Black

    when (thumbStyle) {
        CustomThumbStyle.NONE -> Unit

        CustomThumbStyle.KNOB -> {
            Box(
                modifier = modifier
                    .size(thumbSize)
                    .shadow(glowShadow, CircleShape, ambientColor = glowTint, spotColor = glowTint)
                    .clip(CircleShape)
                    .background(thumbColor)
                    .padding((thumbSize * 0.2f).coerceAtLeast(3.dp))
                    .clip(CircleShape)
                    .background(accentColor),
            )
        }

        CustomThumbStyle.METAL_CAP -> {
            val capShape = RoundedCornerShape((7f * scaleFactor).dp)
            val capW = (barWidth + (4f * scaleFactor).dp).coerceAtLeast(thumbSize)
            val capH = (thumbSize * 0.85f).coerceAtLeast(16.dp)
            Box(
                contentAlignment = Alignment.Center,
                modifier = modifier
                    .width(capW)
                    .height(capH)
                    .shadow(glowShadow, capShape, ambientColor = glowTint, spotColor = glowTint)
                    .clip(capShape)
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                Color(0xFFF1F4F8),
                                Color(0xFFC5CCD6),
                                Color(0xFF9EA6B2),
                                Color(0xFFDCE2EB),
                            ),
                        ),
                    )
                    .border(0.9.dp, Color(0xAAFFFFFF), capShape),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.75f)
                        .height((2.5f * scaleFactor).dp)
                        .clip(CircleShape)
                        .background(accentColor),
                )
            }
        }

        CustomThumbStyle.PILL_HANDLE -> {
            val handleW = (barWidth + (8f * scaleFactor).dp).coerceAtLeast(thumbSize + 6.dp)
            val handleH = (12f * scaleFactor).dp
            Box(
                contentAlignment = Alignment.Center,
                modifier = modifier
                    .width(handleW)
                    .height(handleH)
                    .shadow(glowShadow, CircleShape, ambientColor = glowTint, spotColor = glowTint)
                    .clip(CircleShape)
                    .background(thumbColor)
                    .border(1.dp, accentColor.copy(alpha = 0.7f), CircleShape),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.45f)
                        .height(2.dp)
                        .clip(CircleShape)
                        .background(accentColor),
                )
            }
        }

        CustomThumbStyle.DIAMOND -> {
            val inner = (thumbSize * 0.76f).coerceAtLeast(14.dp)
            val diamondShape = RoundedCornerShape((4f * scaleFactor).dp)
            Box(
                contentAlignment = Alignment.Center,
                modifier = modifier.size(thumbSize),
            ) {
                Box(
                    modifier = Modifier
                        .size(inner)
                        .graphicsLayer { rotationZ = 45f }
                        .shadow(glowShadow, diamondShape, ambientColor = glowTint, spotColor = glowTint)
                        .clip(diamondShape)
                        .background(Brush.linearGradient(listOf(thumbColor, accentColor)))
                        .border(1.1.dp, Color.White.copy(alpha = 0.85f), diamondShape),
                )
            }
        }

        CustomThumbStyle.HEART -> {
            Box(
                contentAlignment = Alignment.Center,
                modifier = modifier
                    .size(thumbSize)
                    .shadow(glowShadow, CircleShape, ambientColor = glowTint, spotColor = glowTint)
                    .clip(CircleShape)
                    .background(thumbColor.copy(alpha = 0.94f))
                    .border(1.dp, accentColor.copy(alpha = 0.6f), CircleShape),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Favorite,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(thumbSize * 0.62f),
                )
            }
        }

        CustomThumbStyle.STAR -> {
            Box(
                contentAlignment = Alignment.Center,
                modifier = modifier
                    .size(thumbSize)
                    .shadow(glowShadow, CircleShape, ambientColor = glowTint, spotColor = glowTint)
                    .clip(CircleShape)
                    .background(thumbColor.copy(alpha = 0.94f))
                    .border(1.dp, accentColor.copy(alpha = 0.6f), CircleShape),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Star,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(thumbSize * 0.66f),
                )
            }
        }

        CustomThumbStyle.MUSIC_NOTE -> {
            Box(
                contentAlignment = Alignment.Center,
                modifier = modifier
                    .size(thumbSize)
                    .shadow(glowShadow, CircleShape, ambientColor = glowTint, spotColor = glowTint)
                    .clip(CircleShape)
                    .background(thumbColor.copy(alpha = 0.94f))
                    .border(1.dp, accentColor.copy(alpha = 0.6f), CircleShape),
            ) {
                Icon(
                    imageVector = Icons.Rounded.MusicNote,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(thumbSize * 0.62f),
                )
            }
        }

        CustomThumbStyle.PAW -> {
            // Adorable vector cat paw badge drawn cleanly in Compose Canvas
            Box(
                contentAlignment = Alignment.Center,
                modifier = modifier
                    .size(thumbSize)
                    .shadow(glowShadow, CircleShape, ambientColor = glowTint, spotColor = glowTint)
                    .clip(CircleShape)
                    .background(thumbColor.copy(alpha = 0.95f))
                    .border(1.dp, accentColor.copy(alpha = 0.55f), CircleShape),
            ) {
                Canvas(modifier = Modifier.size(thumbSize * 0.72f)) {
                    val w = size.width
                    val h = size.height
                    // Main central palm pad
                    drawOval(
                        color = accentColor,
                        topLeft = Offset(w * 0.24f, h * 0.45f),
                        size = Size(w * 0.52f, h * 0.40f),
                    )
                    // 4 cute toe beans arched across top
                    val toeR = w * 0.105f
                    drawCircle(color = accentColor, radius = toeR, center = Offset(w * 0.19f, h * 0.42f))
                    drawCircle(color = accentColor, radius = toeR * 1.06f, center = Offset(w * 0.39f, h * 0.24f))
                    drawCircle(color = accentColor, radius = toeR * 1.06f, center = Offset(w * 0.61f, h * 0.24f))
                    drawCircle(color = accentColor, radius = toeR, center = Offset(w * 0.81f, h * 0.42f))
                }
            }
        }

        CustomThumbStyle.PHOTO -> {
            Box(
                contentAlignment = Alignment.Center,
                modifier = modifier
                    .size(thumbSize)
                    .shadow(glowShadow, CircleShape, ambientColor = glowTint, spotColor = glowTint)
                    .clip(CircleShape)
                    .background(thumbColor)
                    .border(1.8.dp, if (glow) accentColor else Color.White, CircleShape),
            ) {
                if (thumbPhoto != null) {
                    Image(
                        bitmap = thumbPhoto,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxSize(0.55f)
                            .clip(CircleShape)
                            .background(accentColor),
                    )
                }
            }
        }

        CustomThumbStyle.DRAWING -> {
            Box(
                contentAlignment = Alignment.Center,
                modifier = modifier
                    .size(thumbSize + 4.dp)
                    .then(
                        if (glow) {
                            Modifier.shadow(8.dp, CircleShape, ambientColor = glowTint, spotColor = glowTint)
                        } else {
                            Modifier
                        },
                    ),
            ) {
                if (thumbDrawing != null) {
                    Image(
                        bitmap = thumbDrawing,
                        contentDescription = null,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .size(thumbSize * 0.72f)
                            .clip(CircleShape)
                            .background(accentColor.copy(alpha = 0.8f)),
                    )
                }
            }
        }
    }
}

private fun detentForFraction(fraction: Float): Int? {
    val pct = (fraction * 100f).roundToInt()
    return when {
        pct == 0 -> 0
        pct in 24..26 -> 25
        pct in 49..51 -> 50
        pct in 74..76 -> 75
        pct == 100 -> 100
        else -> null
    }
}

private fun lerpColor(start: Color, end: Color, t: Float): Color {
    val c = t.coerceIn(0f, 1f)
    return Color(
        red = start.red + (end.red - start.red) * c,
        green = start.green + (end.green - start.green) * c,
        blue = start.blue + (end.blue - start.blue) * c,
        alpha = start.alpha + (end.alpha - start.alpha) * c,
    )
}
