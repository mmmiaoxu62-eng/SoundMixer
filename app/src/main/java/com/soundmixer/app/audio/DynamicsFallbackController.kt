package com.soundmixer.app.audio

import android.media.audiofx.DynamicsProcessing
import android.util.Log
import java.util.concurrent.ConcurrentHashMap

/**
 * Experimental fallback volume attenuator using Android's DynamicsProcessing input gain stage
 * attached to a specific audio session ID.
 *
 * Used only when explicitly opted-in for native/unproxied streams (e.g., OpenSL ES / non-exclusive AAudio).
 * Automatically releases AudioEffect instances when gain returns to 100% or the session disappears.
 */
class DynamicsFallbackController {
    private val effectsBySession = ConcurrentHashMap<Int, DynamicsProcessing>()

    @Synchronized
    fun applyGain(sessionId: Int, linearGain: Float): Boolean {
        if (sessionId <= 0) return false

        val clampedGain = linearGain.coerceIn(0f, 1f)
        if (clampedGain >= 0.999f) {
            releaseSession(sessionId)
            return false
        }

        val gainDb = VolumeCurve.linearGainToDb(clampedGain)
        return runCatching {
            val effect = effectsBySession.getOrPut(sessionId) {
                createDynamicsProcessing(sessionId)
            }
            if (!effect.enabled) {
                effect.enabled = true
            }
            effect.setInputGainAllChannelsTo(gainDb)
            true
        }.onFailure { err ->
            Log.w(TAG, "DynamicsProcessing failed for sessionId=$sessionId: ${err.message}")
            releaseSession(sessionId)
        }.getOrDefault(false)
    }

    fun isSessionActive(sessionId: Int): Boolean =
        sessionId > 0 && effectsBySession.containsKey(sessionId)

    @Synchronized
    fun releaseSession(sessionId: Int) {
        val effect = effectsBySession.remove(sessionId) ?: return
        runCatching {
            effect.enabled = false
            effect.release()
        }.onFailure {
            Log.w(TAG, "Failed to release DynamicsProcessing for sessionId=$sessionId: ${it.message}")
        }
    }

    @Synchronized
    fun pruneInactiveSessions(activeSessionIds: Set<Int>) {
        val staleIds = effectsBySession.keys.filter { it !in activeSessionIds }
        staleIds.forEach { releaseSession(it) }
    }

    @Synchronized
    fun releaseAll() {
        val keys = effectsBySession.keys.toList()
        keys.forEach { releaseSession(it) }
    }

    private fun createDynamicsProcessing(sessionId: Int): DynamicsProcessing {
        val config = DynamicsProcessing.Config.Builder(
            DynamicsProcessing.VARIANT_FAVOR_FREQUENCY_RESOLUTION,
            /* channelCount = */ 2,
            /* preEqInUse = */ false,
            /* preEqBandCount = */ 0,
            /* mbcInUse = */ false,
            /* mbcBandCount = */ 0,
            /* postEqInUse = */ false,
            /* postEqBandCount = */ 0,
            /* limiterInUse = */ false,
        ).build()
        return DynamicsProcessing(/* priority = */ 0, sessionId, config).apply {
            enabled = true
        }
    }

    companion object {
        private const val TAG = "DynamicsFallback"
    }
}
