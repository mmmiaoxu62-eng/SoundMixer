package com.soundmixer.app.audio

import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * Perceptual audio taper conversion between UI percentage (0..100),
 * linear amplitude scalar (0f..1f) for PlayerProxy.setVolume(),
 * and decibel attenuation (-96f..0f dB) for DynamicsProcessing.
 */
object VolumeCurve {
    private const val MIN_DB = -96f
    private const val GAIN_EPSILON = 0.0001f

    /**
     * Converts a 0..100 UI slider percent into a perceptual linear gain in [0f, 1f].
     * Uses a quadratic taper (x^2) so 50% maps to 0.25 (~ -12 dB), giving natural loudness steps.
     */
    fun percentToLinearGain(percent: Int): Float {
        val clamped = percent.coerceIn(0, 100)
        if (clamped == 0) return 0f
        if (clamped == 100) return 1f
        val normalized = clamped / 100f
        return normalized.pow(2f).coerceIn(0f, 1f)
    }

    /**
     * Inverse mapping from linear gain [0f, 1f] back to 0..100 UI percentage.
     */
    fun linearGainToPercent(gain: Float): Int {
        val clamped = gain.coerceIn(0f, 1f)
        if (clamped <= GAIN_EPSILON) return 0
        if (clamped >= 1f - GAIN_EPSILON) return 100
        return (sqrt(clamped) * 100f).roundToInt().coerceIn(0, 100)
    }

    /**
     * Converts linear amplitude gain [0f, 1f] to decibels in [-96f, 0f]
     * for DynamicsProcessing.setInputGainAllChannelsTo().
     */
    fun linearGainToDb(linearGain: Float): Float {
        val clamped = linearGain.coerceIn(0f, 1f)
        if (clamped <= GAIN_EPSILON) return MIN_DB
        if (clamped >= 1f - GAIN_EPSILON) return 0f
        return (20.0 * log10(clamped.toDouble())).toFloat().coerceIn(MIN_DB, 0f)
    }
}
