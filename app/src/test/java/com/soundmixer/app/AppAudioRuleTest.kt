package com.soundmixer.app

import com.soundmixer.app.data.AppAudioRule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppAudioRuleTest {

    @Test
    fun defaultRule_isDetectedAsDefault() {
        val rule = AppAudioRule(packageName = "com.example.music")
        assertTrue(rule.isDefault)
        assertFalse(rule.hasVolumeModification)
        assertEquals(1f, rule.effectiveLinearGain, 1e-6f)
    }

    @Test
    fun mutedRule_returnsZeroEffectiveGainRegardlessOfPercent() {
        val rule = AppAudioRule(
            packageName = "com.example.music",
            volumePercent = 80,
            isMuted = true,
        )
        assertFalse(rule.isDefault)
        assertTrue(rule.hasVolumeModification)
        assertEquals(0f, rule.effectiveLinearGain, 1e-6f)
    }

    @Test
    fun focusOnlyRule_isNotDefaultAndDoesNotModifyVolume() {
        val rule = AppAudioRule(
            packageName = "com.example.game",
            volumePercent = 100,
            isMuted = false,
            ignoreAudioFocus = true,
        )
        assertFalse(rule.isDefault)
        assertFalse(rule.hasVolumeModification)
        assertEquals(1f, rule.effectiveLinearGain, 1e-6f)
    }

    @Test
    fun outOfRangePercent_isNormalizedSafely() {
        val low = AppAudioRule(packageName = "a", volumePercent = -50)
        val high = AppAudioRule(packageName = "b", volumePercent = 250)
        assertEquals(0, low.normalizedVolumePercent)
        assertEquals(100, high.normalizedVolumePercent)
        assertTrue(high.isDefault)
    }

    @Test
    fun perAppSliderStyleOnlyRule_isNotDefaultAndDoesNotModifyVolume() {
        val rule = AppAudioRule(
            packageName = "com.example.bilibili",
            sliderStyleRef = "skin:pink_paw",
        )
        assertFalse(rule.isDefault)
        assertFalse(rule.hasVolumeModification)
        assertEquals(1f, rule.effectiveLinearGain, 1e-6f)
    }
}
