package com.soundmixer.app.data

import org.junit.Assert.assertEquals
import org.junit.Test

class CustomSliderConfigTest {

    @Test
    fun enumsParseAllKeysAndFallbackSafely() {
        CustomSliderShape.entries.forEach { s ->
            assertEquals(s, CustomSliderShape.fromKey(s.storageKey))
        }
        assertEquals(CustomSliderShape.ROUNDED, CustomSliderShape.fromKey("invalid"))

        CustomSliderIndicator.entries.forEach { ind ->
            assertEquals(ind, CustomSliderIndicator.fromKey(ind.storageKey))
        }
        assertEquals(CustomSliderIndicator.GLOW_BAR, CustomSliderIndicator.fromKey(null))

        CustomImageMode.entries.forEach { mode ->
            assertEquals(mode, CustomImageMode.fromKey(mode.storageKey))
        }
        assertEquals(CustomImageMode.FILL_REVEAL, CustomImageMode.fromKey("unknown"))
    }

    @Test
    fun clampedBoundsStayWithinSafeUiRange() {
        val low = CustomSliderConfig(
            widthDp = 5,
            cornerRadiusDp = -10,
            borderWidthDp = -2f,
            trackAlpha = 0f,
            photoAlpha = 0f,
            drawingAlpha = 0f,
        )
        assertEquals(24, low.clampedWidthDp)
        assertEquals(0, low.clampedCornerDp)
        assertEquals(0f, low.clampedBorderDp, 0.001f)
        assertEquals(0.15f, low.clampedTrackAlpha, 0.001f)
        assertEquals(0.25f, low.clampedPhotoAlpha, 0.001f)
        assertEquals(0.25f, low.clampedDrawingAlpha, 0.001f)

        val high = CustomSliderConfig(
            widthDp = 200,
            cornerRadiusDp = 99,
            borderWidthDp = 20f,
            trackAlpha = 2f,
            photoAlpha = 2f,
            drawingAlpha = 2f,
        )
        assertEquals(58, high.clampedWidthDp)
        assertEquals(29, high.clampedCornerDp)
        assertEquals(3.0f, high.clampedBorderDp, 0.001f)
        assertEquals(1.0f, high.clampedTrackAlpha, 0.001f)
        assertEquals(1.0f, high.clampedPhotoAlpha, 0.001f)
        assertEquals(1.0f, high.clampedDrawingAlpha, 0.001f)
    }
}
