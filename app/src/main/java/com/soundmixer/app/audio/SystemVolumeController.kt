package com.soundmixer.app.audio

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioManager
import android.os.Build
import android.os.SystemClock
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class SystemAudioStream(val streamType: Int) {
    MEDIA(AudioManager.STREAM_MUSIC),
    VOICE_CALL(AudioManager.STREAM_VOICE_CALL),
    RING(AudioManager.STREAM_RING),
    ALARM(AudioManager.STREAM_ALARM),
}

data class SystemStreamVolume(
    val stream: SystemAudioStream,
    val current: Int,
    val min: Int,
    val max: Int,
    val isMuted: Boolean,
) {
    val fraction: Float
        get() {
            val range = (max - min).coerceAtLeast(1)
            return ((current - min).toFloat() / range.toFloat()).coerceIn(0f, 1f)
        }

    val percent: Int
        get() = (fraction * 100f).toInt().coerceIn(0, 100)
}

/**
 * Observes and adjusts standard Android global audio streams (Media, Call, Ring, Alarm).
 */
class SystemVolumeController(private val context: Context) {
    private val audioManager = context.getSystemService(AudioManager::class.java)
    private val _streams = MutableStateFlow(readAllStreams())
    val streams: StateFlow<List<SystemStreamVolume>> = _streams.asStateFlow()

    private val _ringerMode = MutableStateFlow(readRingerMode())
    val ringerMode: StateFlow<Int> = _ringerMode.asStateFlow()

    private var registered = false

    @Volatile
    var lastInternalSetUptimeMs: Long = 0L
        private set

    private val volumeReceiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context?, intent: Intent?) {
            refresh()
        }
    }

    fun startObserving() {
        if (registered) return
        val filter = IntentFilter().apply {
            addAction("android.media.VOLUME_CHANGED_ACTION")
            addAction("android.media.STREAM_MUTE_CHANGED_ACTION")
            addAction(AudioManager.RINGER_MODE_CHANGED_ACTION)
        }
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.registerReceiver(volumeReceiver, filter, Context.RECEIVER_EXPORTED)
            } else {
                @Suppress("UnspecifiedRegisterReceiverFlag")
                context.registerReceiver(volumeReceiver, filter)
            }
            registered = true
        }.onFailure {
            Log.w(TAG, "Failed to register volume receiver: ${it.message}")
        }
        refresh()
    }

    fun stopObserving() {
        if (!registered) return
        runCatching { context.unregisterReceiver(volumeReceiver) }
        registered = false
    }

    fun refresh() {
        _streams.value = readAllStreams()
        _ringerMode.value = readRingerMode()
    }

    fun cycleRingerMode() {
        val current = readRingerMode()
        val next = when (current) {
            AudioManager.RINGER_MODE_NORMAL -> AudioManager.RINGER_MODE_VIBRATE
            AudioManager.RINGER_MODE_VIBRATE -> AudioManager.RINGER_MODE_SILENT
            else -> AudioManager.RINGER_MODE_NORMAL
        }
        lastInternalSetUptimeMs = SystemClock.uptimeMillis()
        val applied = runCatching {
            audioManager.ringerMode = next
            true
        }.getOrDefault(false)

        // If entering RINGER_MODE_SILENT is restricted by Do Not Disturb policy, fall back to NORMAL
        if (!applied && next == AudioManager.RINGER_MODE_SILENT) {
            runCatching {
                audioManager.ringerMode = AudioManager.RINGER_MODE_NORMAL
            }
        }
        refresh()
    }

    fun setRingerMode(targetMode: Int) {
        lastInternalSetUptimeMs = SystemClock.uptimeMillis()
        runCatching {
            audioManager.ringerMode = targetMode
        }.onFailure {
            Log.w(TAG, "setRingerMode blocked for mode=$targetMode: ${it.message}")
        }
        refresh()
    }

    fun setStreamVolumePercent(stream: SystemAudioStream, percent: Int) {
        val min = audioManager.getStreamMinVolume(stream.streamType)
        val max = audioManager.getStreamMaxVolume(stream.streamType)
        val range = (max - min).coerceAtLeast(1)
        val target = min + kotlin.math.round((percent.coerceIn(0, 100) / 100f) * range).toInt()
        setVolumeIndex(stream, target)
    }

    private fun readRingerMode(): Int =
        runCatching { audioManager.ringerMode }.getOrDefault(AudioManager.RINGER_MODE_NORMAL)

    fun setVolumeIndex(stream: SystemAudioStream, index: Int) {
        val min = audioManager.getStreamMinVolume(stream.streamType)
        val max = audioManager.getStreamMaxVolume(stream.streamType)
        val clamped = index.coerceIn(min, max)
        lastInternalSetUptimeMs = SystemClock.uptimeMillis()
        runCatching {
            audioManager.setStreamVolume(stream.streamType, clamped, 0)
        }.onFailure {
            Log.w(TAG, "setStreamVolume blocked for ${stream.name}: ${it.message}")
        }
        refresh()
    }

    private fun readAllStreams(): List<SystemStreamVolume> {
        return SystemAudioStream.entries.map { stream ->
            val current = audioManager.getStreamVolume(stream.streamType)
            val min = audioManager.getStreamMinVolume(stream.streamType)
            val max = audioManager.getStreamMaxVolume(stream.streamType)
            val muted = runCatching { audioManager.isStreamMute(stream.streamType) }.getOrDefault(false)
            SystemStreamVolume(
                stream = stream,
                current = current,
                min = min,
                max = max,
                isMuted = muted || (current <= min && min == 0),
            )
        }
    }

    companion object {
        private const val TAG = "SystemVolumeController"
    }
}
