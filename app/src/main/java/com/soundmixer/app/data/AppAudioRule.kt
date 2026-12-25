package com.soundmixer.app.data

import com.soundmixer.app.audio.VolumeCurve

/**
 * Persisted audio & optional per-app slider style configuration for a single Android package.
 */
data class AppAudioRule(
    val packageName: String,
    val volumePercent: Int = 100,
    val isMuted: Boolean = false,
    val ignoreAudioFocus: Boolean = false,
    val useDynamicsFallback: Boolean = false,
    /** Optional per-app overlay slider style ref (null = follow global default). */
    val sliderStyleRef: String? = null,
) {
    val normalizedVolumePercent: Int
        get() = volumePercent.coerceIn(0, 100)

    val isDefault: Boolean
        get() = normalizedVolumePercent == 100 &&
            !isMuted &&
            !ignoreAudioFocus &&
            !useDynamicsFallback &&
            sliderStyleRef.isNullOrBlank()

    val hasVolumeModification: Boolean
        get() = normalizedVolumePercent != 100 || isMuted || useDynamicsFallback

    val effectiveLinearGain: Float
        get() = if (isMuted) 0f else VolumeCurve.percentToLinearGain(normalizedVolumePercent)
}
