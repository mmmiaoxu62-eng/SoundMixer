package com.soundmixer.app.ui.components

import android.view.HapticFeedbackConstants
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

/**
 * Flagship thick-pill horizontal volume fader for the main UI cards (System Volume, Active Mixer,
 * App Library) so the in-app experience visually matches the floating vertical sidebar.
 *
 * Uses separate horizontal-drag and tap gesture detectors so vertical LazyColumn scrolling
 * stays 100% smooth and unblocked when touching over a slider card.
 */
@Composable
fun PillHorizontalSlider(
    value: Float,
    valueRange: ClosedFloatingPointRange<Float> = 0f..100f,
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    isMuted: Boolean = false,
    accentColor: Color = MaterialTheme.colorScheme.primary,
    trackColor: Color = MaterialTheme.colorScheme.surfaceContainerHighest,
    enableHaptics: Boolean = true,
    height: Dp = 32.dp,
) {
    val minVal = valueRange.start
    val maxVal = valueRange.endInclusive.coerceAtLeast(minVal + 0.001f)
    val span = maxVal - minVal
    val normalizedTarget = ((value - minVal) / span).coerceIn(0f, 1f)

    var isDragging by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(normalizedTarget) }
    var widthPx by remember { mutableIntStateOf(1) }
    var lastDetentBucket by remember { mutableIntStateOf(-1) }

    val view = LocalView.current
    val currentOnValueChange by rememberUpdatedState(onValueChange)
    val currentOnFinished by rememberUpdatedState(onValueChangeFinished)
    val currentEnabled by rememberUpdatedState(enabled)
    val currentHaptics by rememberUpdatedState(enableHaptics)

    val animatedFraction by animateFloatAsState(
        targetValue = if (isMuted && !isDragging) 0f else normalizedTarget,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "pill_slider_fill",
    )
    val visualFraction = if (isDragging) dragFraction else animatedFraction

    val pressScaleY by animateFloatAsState(
        targetValue = if (isDragging) 1.09f else 1f,
        animationSpec = spring(dampingRatio = 0.65f, stiffness = Spring.StiffnessMedium),
        label = "pill_slider_press",
    )

    val outlineColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
    val tickColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.24f)
    val effectiveAccent = if (isMuted && !isDragging) {
        MaterialTheme.colorScheme.error.copy(alpha = 0.55f)
    } else {
        accentColor
    }

    fun emitDetentIfNeeded(fraction: Float) {
        if (!currentHaptics) return
        val pct = (fraction * 100f).roundToInt()
        val bucket = when {
            pct <= 0 -> 0
            pct >= 100 -> 4
            pct in 24..26 -> 1
            pct in 49..51 -> 2
            pct in 74..76 -> 3
            else -> -1
        }
        if (bucket != -1 && bucket != lastDetentBucket) {
            lastDetentBucket = bucket
            view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
        } else if (bucket == -1) {
            lastDetentBucket = -1
        }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .alpha(if (enabled) 1f else 0.45f)
            .onSizeChanged { sz -> widthPx = sz.width.coerceAtLeast(1) }
            .graphicsLayer {
                scaleY = pressScaleY
            }
            .pointerInput(minVal, maxVal) {
                detectTapGestures { offset ->
                    if (!currentEnabled) return@detectTapGestures
                    val f = (offset.x / widthPx.toFloat()).coerceIn(0f, 1f)
                    dragFraction = f
                    emitDetentIfNeeded(f)
                    currentOnValueChange(minVal + f * span)
                    currentOnFinished()
                }
            }
            .pointerInput(minVal, maxVal) {
                detectHorizontalDragGestures(
                    onDragStart = { offset ->
                        if (!currentEnabled) return@detectHorizontalDragGestures
                        isDragging = true
                        val f = (offset.x / widthPx.toFloat()).coerceIn(0f, 1f)
                        dragFraction = f
                        emitDetentIfNeeded(f)
                        currentOnValueChange(minVal + f * span)
                    },
                    onHorizontalDrag = { change, _ ->
                        if (!currentEnabled) return@detectHorizontalDragGestures
                        change.consume()
                        val f = (change.position.x / widthPx.toFloat()).coerceIn(0f, 1f)
                        dragFraction = f
                        emitDetentIfNeeded(f)
                        currentOnValueChange(minVal + f * span)
                    },
                    onDragEnd = {
                        if (!isDragging) return@detectHorizontalDragGestures
                        isDragging = false
                        currentOnFinished()
                    },
                    onDragCancel = {
                        if (!isDragging) return@detectHorizontalDragGestures
                        isDragging = false
                        currentOnFinished()
                    },
                )
            },
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val radius = h / 2f
            val corner = CornerRadius(radius, radius)

            // Recessed pill track
            drawRoundRect(
                color = trackColor,
                size = size,
                cornerRadius = corner,
            )

            // Subtle quarter-step studio ticks at 25% / 50% / 75%
            for (q in 1..3) {
                val tx = w * (q * 0.25f)
                drawLine(
                    color = tickColor,
                    start = Offset(tx, h * 0.34f),
                    end = Offset(tx, h * 0.66f),
                    strokeWidth = 1.2.dp.toPx(),
                )
            }

            // Smooth horizontal gradient fill clipped cleanly to the rounded pill
            val fillW = (w * visualFraction).coerceIn(0f, w)
            if (fillW > 1f) {
                clipRect(left = 0f, top = 0f, right = fillW, bottom = h) {
                    drawRoundRect(
                        brush = Brush.horizontalGradient(
                            colors = listOf(
                                effectiveAccent.copy(alpha = 0.80f),
                                effectiveAccent,
                            ),
                            startX = 0f,
                            endX = w,
                        ),
                        size = size,
                        cornerRadius = corner,
                    )
                    // Subtle top glass specular highlight
                    drawRoundRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                Color.White.copy(alpha = 0.24f),
                                Color.Transparent,
                            ),
                            startY = 0f,
                            endY = h * 0.55f,
                        ),
                        size = Size(w, h * 0.55f),
                        cornerRadius = corner,
                    )
                }

                // Crisp tactile handle indicator bar near the active edge
                if (fillW > 14.dp.toPx()) {
                    val barX = (fillW - 7.dp.toPx()).coerceIn(radius * 0.5f, w - 7.dp.toPx())
                    val barHalfH = h * 0.23f
                    drawRoundRect(
                        color = Color.White.copy(alpha = if (isDragging) 0.96f else 0.78f),
                        topLeft = Offset(barX - 1.5.dp.toPx(), h / 2f - barHalfH),
                        size = Size(3.dp.toPx(), barHalfH * 2f),
                        cornerRadius = CornerRadius(1.5.dp.toPx(), 1.5.dp.toPx()),
                    )
                }
            }

            // Crisp hairline border
            drawRoundRect(
                color = outlineColor,
                size = size,
                cornerRadius = corner,
                style = Stroke(width = 0.8.dp.toPx()),
            )
        }
    }
}
