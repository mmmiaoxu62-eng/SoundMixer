package com.soundmixer.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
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

        CustomThumbStyle.entries.forEach { thumb ->
            assertEquals(thumb, CustomThumbStyle.fromKey(thumb.storageKey))
        }
        assertEquals(CustomThumbStyle.NONE, CustomThumbStyle.fromKey("missing"))

        CustomFillSurface.entries.forEach { surface ->
            assertEquals(surface, CustomFillSurface.fromKey(surface.storageKey))
        }
        assertEquals(CustomFillSurface.FLAT, CustomFillSurface.fromKey("missing"))
    }

    @Test
    fun clampedBoundsStayWithinSafeUiRange() {
        val low = CustomSliderConfig(
            widthDp = 5,
            cornerRadiusDp = -10,
            borderWidthDp = -2f,
            trackAlpha = 0f,
            photoAlpha = 0f,
            photoScale = 0.2f,
            photoOffsetX = -5f,
            photoOffsetY = -5f,
            photoVignette = -1f,
            drawingAlpha = 0f,
            thumbSizeDp = 2,
        )
        assertEquals(24, low.clampedWidthDp)
        assertEquals(0, low.clampedCornerDp)
        assertEquals(0f, low.clampedBorderDp, 0.001f)
        assertEquals(0.15f, low.clampedTrackAlpha, 0.001f)
        assertEquals(0.25f, low.clampedPhotoAlpha, 0.001f)
        assertEquals(1.0f, low.clampedPhotoScale, 0.001f)
        assertEquals(-1f, low.clampedPhotoOffsetX, 0.001f)
        assertEquals(-1f, low.clampedPhotoOffsetY, 0.001f)
        assertEquals(0f, low.clampedPhotoVignette, 0.001f)
        assertEquals(0.25f, low.clampedDrawingAlpha, 0.001f)
        assertEquals(16, low.clampedThumbSizeDp)

        val high = CustomSliderConfig(
            widthDp = 200,
            cornerRadiusDp = 99,
            borderWidthDp = 20f,
            trackAlpha = 2f,
            photoAlpha = 2f,
            photoScale = 10f,
            photoOffsetX = 4f,
            photoOffsetY = 4f,
            photoVignette = 2f,
            drawingAlpha = 2f,
            thumbSizeDp = 120,
        )
        assertEquals(58, high.clampedWidthDp)
        assertEquals(29, high.clampedCornerDp)
        assertEquals(3.0f, high.clampedBorderDp, 0.001f)
        assertEquals(1.0f, high.clampedTrackAlpha, 0.001f)
        assertEquals(1.0f, high.clampedPhotoAlpha, 0.001f)
        assertEquals(3.0f, high.clampedPhotoScale, 0.001f)
        assertEquals(1f, high.clampedPhotoOffsetX, 0.001f)
        assertEquals(1f, high.clampedPhotoOffsetY, 0.001f)
        assertEquals(0.65f, high.clampedPhotoVignette, 0.001f)
        assertEquals(1.0f, high.clampedDrawingAlpha, 0.001f)
        assertEquals(38, high.clampedThumbSizeDp)
    }

    @Test
    fun legacyKnobIndicatorMapsToEffectiveKnobThumb() {
        val legacy = CustomSliderConfig(
            indicator = CustomSliderIndicator.KNOB,
            thumbStyle = CustomThumbStyle.NONE,
        )
        assertEquals(CustomThumbStyle.KNOB, legacy.effectiveThumbStyle)

        val explicit = legacy.copy(thumbStyle = CustomThumbStyle.PAW)
        assertEquals(CustomThumbStyle.PAW, explicit.effectiveThumbStyle)
    }

    @Test
    fun appSliderStyleRefEncodesAndParsesCleanly() {
        assertEquals(ResolvedAppSliderStyle.FollowGlobal, AppSliderStyleRef.parse(null))
        assertEquals(ResolvedAppSliderStyle.FollowGlobal, AppSliderStyleRef.parse(""))
        assertEquals(ResolvedAppSliderStyle.FollowGlobal, AppSliderStyleRef.parse("invalid:foo"))

        val builtInRef = AppSliderStyleRef.forBuiltIn(OverlaySliderStyle.CYBER_NEON)
        assertEquals(
            ResolvedAppSliderStyle.BuiltIn(OverlaySliderStyle.CYBER_NEON),
            AppSliderStyleRef.parse(builtInRef),
        )

        val skinRef = AppSliderStyleRef.forSkin("skin_12345")
        assertEquals(
            ResolvedAppSliderStyle.CustomSkin("skin_12345"),
            AppSliderStyleRef.parse(skinRef),
        )
    }

    @Test
    fun templatesProduceValidPreconfiguredSkins() {
        val templates = listOf(
            CustomSliderTemplates.crystalPaw(),
            CustomSliderTemplates.cyberLaser(),
            CustomSliderTemplates.blackGoldFader(),
            CustomSliderTemplates.ledCrystal(),
        )
        templates.forEach { tpl ->
            assertTrue(tpl.effectiveThumbStyle != CustomThumbStyle.NONE)
            assertEquals(tpl.widthDp, tpl.clampedWidthDp)
            assertEquals(tpl.thumbSizeDp, tpl.clampedThumbSizeDp)
        }
    }

    @Test
    fun recipeCodecHandlesInvalidInputSafely() {
        assertEquals(null, CustomSliderCodec.decodeRecipe(null))
        assertEquals(null, CustomSliderCodec.decodeRecipe(""))
        assertEquals(null, CustomSliderCodec.decodeRecipe("SM1:notvalid"))
        assertEquals(null, CustomSliderCodec.decodeRecipe("SM2:!!!not-base64!!!"))
    }
}
