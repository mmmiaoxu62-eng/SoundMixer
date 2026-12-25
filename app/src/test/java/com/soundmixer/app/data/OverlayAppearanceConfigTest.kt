package com.soundmixer.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OverlayAppearanceConfigTest {

    @Test
    fun styleFromKeyParsesAllFourteenKnownStylesAndFallsBackToMixerConsole() {
        assertEquals(14, OverlaySliderStyle.entries.size)
        OverlaySliderStyle.entries.forEach { style ->
            assertEquals(style, OverlaySliderStyle.fromKey(style.storageKey))
        }
        assertEquals(OverlaySliderStyle.MIXER_CONSOLE, OverlaySliderStyle.fromKey("unknown"))
        assertEquals(OverlaySliderStyle.MIXER_CONSOLE, OverlaySliderStyle.fromKey(null))
    }

    @Test
    fun embedsBottomIconMatchesCapsuleStyles() {
        assertTrue(OverlaySliderStyle.HYPEROS.embedsBottomIcon)
        assertTrue(OverlaySliderStyle.FROSTED_PILL.embedsBottomIcon)
        assertTrue(OverlaySliderStyle.IOS_CONTROL.embedsBottomIcon)
        assertFalse(OverlaySliderStyle.CUSTOM.embedsBottomIcon)
        assertFalse(OverlaySliderStyle.MIXER_CONSOLE.embedsBottomIcon)
        assertFalse(OverlaySliderStyle.SIGNATURE.embedsBottomIcon)
        assertFalse(OverlaySliderStyle.LIQUID_WAVE.embedsBottomIcon)
        assertFalse(OverlaySliderStyle.PIXEL.embedsBottomIcon)
        assertFalse(OverlaySliderStyle.ONEUI.embedsBottomIcon)
        assertFalse(OverlaySliderStyle.ULTRA_SLIM.embedsBottomIcon)
        assertFalse(OverlaySliderStyle.DOT_MATRIX.embedsBottomIcon)
        assertFalse(OverlaySliderStyle.CRYSTAL_GLASS.embedsBottomIcon)
        assertFalse(OverlaySliderStyle.LED_EQUALIZER.embedsBottomIcon)
        assertFalse(OverlaySliderStyle.CYBER_NEON.embedsBottomIcon)
    }

    @Test
    fun themeModeAndAccentPresetParseAndFallbackCleanly() {
        OverlayThemeMode.entries.forEach { mode ->
            assertEquals(mode, OverlayThemeMode.fromKey(mode.storageKey))
        }
        assertEquals(OverlayThemeMode.SYSTEM, OverlayThemeMode.fromKey("invalid"))

        AppThemeMode.entries.forEach { mode ->
            assertEquals(mode, AppThemeMode.fromKey(mode.storageKey))
        }
        assertEquals(AppThemeMode.SYSTEM, AppThemeMode.fromKey("invalid"))

        OverlayAccentPreset.entries.forEach { preset ->
            assertEquals(preset, OverlayAccentPreset.fromKey(preset.storageKey))
        }
        assertEquals(OverlayAccentPreset.WALLPAPER, OverlayAccentPreset.fromKey(null))
    }

    @Test
    fun edgeSideFromKeyParsesLeftRightAndFallsBackToRight() {
        assertEquals(OverlayEdgeSide.LEFT, OverlayEdgeSide.fromKey("left"))
        assertEquals(OverlayEdgeSide.RIGHT, OverlayEdgeSide.fromKey("right"))
        assertEquals(OverlayEdgeSide.RIGHT, OverlayEdgeSide.fromKey("center"))
        assertEquals(OverlayEdgeSide.RIGHT, OverlayEdgeSide.fromKey(null))
    }

    @Test
    fun verticalPercentIsClampedWithinSafeScreenBounds() {
        assertEquals(10, OverlayAppearanceConfig(verticalPositionPercent = -50).clampedVerticalPercent)
        assertEquals(10, OverlayAppearanceConfig(verticalPositionPercent = 0).clampedVerticalPercent)
        assertEquals(50, OverlayAppearanceConfig(verticalPositionPercent = 50).clampedVerticalPercent)
        assertEquals(90, OverlayAppearanceConfig(verticalPositionPercent = 90).clampedVerticalPercent)
        assertEquals(90, OverlayAppearanceConfig(verticalPositionPercent = 150).clampedVerticalPercent)
    }

    @Test
    fun autoDismissDelayIsClampedWithinSafeBounds() {
        assertEquals(1_500L, OverlayAppearanceConfig(autoDismissDelayMs = 200L).clampedAutoDismissMs)
        assertEquals(4_500L, OverlayAppearanceConfig().clampedAutoDismissMs)
        assertEquals(12_000L, OverlayAppearanceConfig(autoDismissDelayMs = 60_000L).clampedAutoDismissMs)
    }
}
