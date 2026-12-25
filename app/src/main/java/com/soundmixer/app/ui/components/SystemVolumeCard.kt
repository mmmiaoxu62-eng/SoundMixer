package com.soundmixer.app.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.soundmixer.app.R
import com.soundmixer.app.audio.SystemAudioStream
import com.soundmixer.app.audio.SystemStreamVolume
import kotlin.math.roundToInt

@Composable
fun SystemVolumeCard(
    streams: List<SystemStreamVolume>,
    expanded: Boolean,
    enableHaptics: Boolean,
    onToggleExpanded: () -> Unit,
    onSetStreamVolume: (SystemAudioStream, Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val mediaStream = streams.firstOrNull { it.stream == SystemAudioStream.MEDIA }
    val otherStreams = streams.filter { it.stream != SystemAudioStream.MEDIA }

    ElevatedCard(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.elevatedCardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ),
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
                Text(
                    text = stringResource(R.string.system_volume_title),
                    style = MaterialTheme.typography.titleMedium,
                )
                TextButton(onClick = onToggleExpanded) {
                    Text(
                        text = stringResource(
                            if (expanded) R.string.system_volume_collapse else R.string.system_volume_expand,
                        ),
                    )
                    Spacer(Modifier.width(4.dp))
                    Icon(
                        imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }

            if (mediaStream != null) {
                SystemStreamSliderRow(
                    streamVolume = mediaStream,
                    accentColor = MaterialTheme.colorScheme.primary,
                    enableHaptics = enableHaptics,
                    onSetVolume = { onSetStreamVolume(mediaStream.stream, it) },
                )
            }

            AnimatedVisibility(visible = expanded) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    otherStreams.forEach { streamVolume ->
                        Spacer(Modifier.height(8.dp))
                        val accent = when (streamVolume.stream) {
                            SystemAudioStream.RING -> MaterialTheme.colorScheme.tertiary
                            SystemAudioStream.ALARM -> MaterialTheme.colorScheme.secondary
                            else -> MaterialTheme.colorScheme.primary
                        }
                        SystemStreamSliderRow(
                            streamVolume = streamVolume,
                            accentColor = accent,
                            enableHaptics = enableHaptics,
                            onSetVolume = { onSetStreamVolume(streamVolume.stream, it) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SystemStreamSliderRow(
    streamVolume: SystemStreamVolume,
    accentColor: Color,
    enableHaptics: Boolean,
    onSetVolume: (Int) -> Unit,
) {
    val label = stringResource(streamLabelRes(streamVolume.stream))
    val icon = streamIcon(streamVolume.stream)
    var isDragging by remember(streamVolume.stream) { mutableStateOf(false) }
    var sliderPos by remember(streamVolume.stream) { mutableFloatStateOf(streamVolume.current.toFloat()) }
    var lastSentIndex by remember(streamVolume.stream) { mutableIntStateOf(streamVolume.current) }

    LaunchedEffect(streamVolume.current) {
        if (!isDragging) {
            sliderPos = streamVolume.current.toFloat()
            lastSentIndex = streamVolume.current
        }
    }

    val minVal = streamVolume.min.toFloat()
    val maxVal = streamVolume.max.coerceAtLeast(streamVolume.min + 1).toFloat()
    val displayPercent = (((sliderPos - minVal) / (maxVal - minVal)).coerceIn(0f, 1f) * 100f).roundToInt()

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = accentColor,
            modifier = Modifier.size(20.dp),
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.width(40.dp),
        )
        Spacer(Modifier.width(4.dp))
        PillHorizontalSlider(
            value = sliderPos.coerceIn(minVal, maxVal),
            valueRange = minVal..maxVal,
            accentColor = accentColor,
            isMuted = displayPercent == 0,
            enableHaptics = enableHaptics,
            height = 30.dp,
            onValueChange = { value ->
                isDragging = true
                sliderPos = value
                val targetIndex = value.roundToInt()
                if (targetIndex != lastSentIndex) {
                    lastSentIndex = targetIndex
                    onSetVolume(targetIndex)
                }
            },
            onValueChangeFinished = {
                isDragging = false
                val targetIndex = sliderPos.roundToInt()
                lastSentIndex = targetIndex
                onSetVolume(targetIndex)
            },
            modifier = Modifier.weight(1f),
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = "$displayPercent%",
            style = MaterialTheme.typography.labelLarge.copy(
                fontFeatureSettings = "tnum",
                fontWeight = FontWeight.SemiBold,
            ),
            textAlign = TextAlign.End,
            modifier = Modifier.width(40.dp),
        )
    }
}

private fun streamLabelRes(stream: SystemAudioStream): Int = when (stream) {
    SystemAudioStream.MEDIA -> R.string.stream_media
    SystemAudioStream.VOICE_CALL -> R.string.stream_voice_call
    SystemAudioStream.RING -> R.string.stream_ring
    SystemAudioStream.ALARM -> R.string.stream_alarm
}

private fun streamIcon(stream: SystemAudioStream): ImageVector = when (stream) {
    SystemAudioStream.MEDIA -> Icons.Rounded.MusicNote
    SystemAudioStream.VOICE_CALL -> Icons.Rounded.Call
    SystemAudioStream.RING -> Icons.Rounded.Notifications
    SystemAudioStream.ALARM -> Icons.Rounded.Alarm
}
