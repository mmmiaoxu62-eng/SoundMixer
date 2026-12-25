package com.soundmixer.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp

private val PRESET_PERCENTS = listOf(25, 50, 100)

/**
 * Compact 25% / 50% / 100% quick-preset pills plus optional -5% / +5% fine-tuning buttons.
 */
@Composable
fun QuickVolumePresetRow(
    currentPercent: Int,
    enabled: Boolean,
    onSelectPercent: (Int) -> Unit,
    modifier: Modifier = Modifier,
    onStepDelta: ((Int) -> Unit)? = null,
    compact: Boolean = false,
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(if (compact) 5.dp else 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier.alpha(if (enabled) 1f else 0.45f),
    ) {
        if (onStepDelta != null) {
            PresetChip(
                text = "-5%",
                selected = false,
                enabled = enabled && currentPercent > 0,
                compact = compact,
                onClick = { onStepDelta(-5) },
            )
        }

        PRESET_PERCENTS.forEach { preset ->
            PresetChip(
                text = "$preset%",
                selected = currentPercent == preset,
                enabled = enabled,
                compact = compact,
                onClick = { onSelectPercent(preset) },
            )
        }

        if (onStepDelta != null) {
            PresetChip(
                text = "+5%",
                selected = false,
                enabled = enabled && currentPercent < 100,
                compact = compact,
                onClick = { onStepDelta(5) },
            )
        }
    }
}

@Composable
private fun PresetChip(
    text: String,
    selected: Boolean,
    enabled: Boolean,
    compact: Boolean,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(12.dp)
    Surface(
        shape = shape,
        color = if (selected) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainerLowest
        },
        contentColor = if (selected) {
            MaterialTheme.colorScheme.onPrimaryContainer
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
        border = if (selected) {
            null
        } else {
            BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f))
        },
        modifier = Modifier
            .clip(shape)
            .clickable(enabled = enabled, onClick = onClick),
    ) {
        Text(
            text = text,
            style = if (compact) {
                MaterialTheme.typography.labelSmall
            } else {
                MaterialTheme.typography.labelMedium
            },
            modifier = Modifier.padding(
                horizontal = if (compact) 8.dp else 10.dp,
                vertical = if (compact) 3.dp else 5.dp,
            ),
        )
    }
}
