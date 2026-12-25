package com.soundmixer.app.audio

import android.annotation.SuppressLint
import android.app.AppOpsManager
import android.media.AudioPlaybackConfiguration
import android.os.Build
import android.os.IBinder
import android.util.Log
import org.lsposed.hiddenapibypass.HiddenApiBypass
import java.lang.reflect.Method
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Reflection helper for hidden/@SystemApi methods on AudioPlaybackConfiguration, PlayerProxy,
 * IPlayer, IAudioService, and IAppOpsService across Android 10 (API 29) through Android 16+.
 */
@SuppressLint("PrivateApi", "DiscouragedPrivateApi")
object AudioPlaybackReflect {
    private const val TAG = "AudioPlaybackReflect"
    private val hiddenApiExempted = AtomicBoolean(false)

    // Standard AOSP constants read dynamically with verified fallbacks
    val PLAYER_TYPE_UNKNOWN: Int by lazy { readStaticInt("PLAYER_TYPE_UNKNOWN", -1) }
    val PLAYER_TYPE_JAM_AUDIOTRACK: Int by lazy { readStaticInt("PLAYER_TYPE_JAM_AUDIOTRACK", 1) }
    val PLAYER_TYPE_JAM_MEDIAPLAYER: Int by lazy { readStaticInt("PLAYER_TYPE_JAM_MEDIAPLAYER", 2) }
    val PLAYER_TYPE_JAM_SOUNDPOOL: Int by lazy { readStaticInt("PLAYER_TYPE_JAM_SOUNDPOOL", 3) }
    val PLAYER_TYPE_SLES_BUFFERQUEUE: Int by lazy {
        readStaticInt("PLAYER_TYPE_SLES_AUDIOPLAYER_BUFFERQUEUE", 11)
    }
    val PLAYER_TYPE_SLES_URI_FD: Int by lazy {
        readStaticInt("PLAYER_TYPE_SLES_AUDIOPLAYER_URI_FD", 12)
    }
    val PLAYER_TYPE_AAUDIO: Int by lazy { readStaticInt("PLAYER_TYPE_AAUDIO", 13) }
    val PLAYER_TYPE_HW_SOURCE: Int by lazy { readStaticInt("PLAYER_TYPE_HW_SOURCE", 14) }
    val PLAYER_TYPE_EXTERNAL_PROXY: Int by lazy { readStaticInt("PLAYER_TYPE_EXTERNAL_PROXY", 15) }

    val PLAYER_STATE_UNKNOWN: Int by lazy { readStaticInt("PLAYER_STATE_UNKNOWN", -1) }
    val PLAYER_STATE_RELEASED: Int by lazy { readStaticInt("PLAYER_STATE_RELEASED", 0) }
    val PLAYER_STATE_IDLE: Int by lazy { readStaticInt("PLAYER_STATE_IDLE", 1) }
    val PLAYER_STATE_STARTED: Int by lazy { readStaticInt("PLAYER_STATE_STARTED", 2) }
    val PLAYER_STATE_PAUSED: Int by lazy { readStaticInt("PLAYER_STATE_PAUSED", 3) }
    val PLAYER_STATE_STOPPED: Int by lazy { readStaticInt("PLAYER_STATE_STOPPED", 4) }

    val OP_TAKE_AUDIO_FOCUS: Int by lazy { resolveOpTakeAudioFocus() }

    private val mGetPiid: Method? by lazy { findMethod("getPlayerInterfaceId") }
    private val mGetClientUid: Method? by lazy { findMethod("getClientUid") }
    private val mGetClientPid: Method? by lazy { findMethod("getClientPid") }
    private val mGetPlayerType: Method? by lazy { findMethod("getPlayerType") }
    private val mGetPlayerState: Method? by lazy { findMethod("getPlayerState") }
    private val mGetSessionId: Method? by lazy { findMethod("getSessionId") }
    private val mGetPlayerProxy: Method? by lazy { findMethod("getPlayerProxy") }
    private val mGetIPlayer: Method? by lazy { findMethod("getIPlayer") }

    @Volatile
    private var mProxySetVolume: Method? = null

    @Volatile
    private var mIPlayerAsInterface: Method? = null

    @Volatile
    private var mIPlayerSetVolume: Method? = null

    fun ensureHiddenApiBypass() {
        if (hiddenApiExempted.compareAndSet(false, true)) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                runCatching {
                    HiddenApiBypass.addHiddenApiExemptions("")
                }.onFailure {
                    Log.w(TAG, "HiddenApiBypass failed: ${it.message}")
                }
            }
        }
    }

    private fun findMethod(name: String): Method? {
        ensureHiddenApiBypass()
        val clazz = AudioPlaybackConfiguration::class.java
        return runCatching {
            clazz.getMethod(name).apply { isAccessible = true }
        }.recoverCatching {
            clazz.getDeclaredMethod(name).apply { isAccessible = true }
        }.onFailure {
            Log.w(TAG, "Method AudioPlaybackConfiguration.$name unavailable: ${it.message}")
        }.getOrNull()
    }

    private fun readStaticInt(fieldName: String, fallback: Int): Int {
        ensureHiddenApiBypass()
        val clazz = AudioPlaybackConfiguration::class.java
        return runCatching {
            val field = runCatching { clazz.getField(fieldName) }
                .getOrElse { clazz.getDeclaredField(fieldName) }
            field.isAccessible = true
            field.getInt(null)
        }.getOrDefault(fallback)
    }

    private fun resolveOpTakeAudioFocus(): Int {
        ensureHiddenApiBypass()
        val clazz = AppOpsManager::class.java
        runCatching {
            val field = clazz.getDeclaredField("OP_TAKE_AUDIO_FOCUS").apply { isAccessible = true }
            return field.getInt(null)
        }
        runCatching {
            val method = clazz.getDeclaredMethod("strOpToOp", String::class.java)
                .apply { isAccessible = true }
            val op = method.invoke(null, "android:take_audio_focus") as? Int
            if (op != null && op >= 0) return op
        }
        // Standard AOSP constant value for OP_TAKE_AUDIO_FOCUS since API 19
        return 32
    }

    fun getPlayerInterfaceId(config: AudioPlaybackConfiguration): Int =
        runCatching { (mGetPiid?.invoke(config) as? Int) ?: -1 }.getOrDefault(-1)

    fun getClientUid(config: AudioPlaybackConfiguration): Int =
        runCatching { (mGetClientUid?.invoke(config) as? Int) ?: -1 }.getOrDefault(-1)

    fun getClientPid(config: AudioPlaybackConfiguration): Int =
        runCatching { (mGetClientPid?.invoke(config) as? Int) ?: -1 }.getOrDefault(-1)

    fun getPlayerType(config: AudioPlaybackConfiguration): Int =
        runCatching { (mGetPlayerType?.invoke(config) as? Int) ?: PLAYER_TYPE_UNKNOWN }
            .getOrDefault(PLAYER_TYPE_UNKNOWN)

    fun getPlayerState(config: AudioPlaybackConfiguration): Int =
        runCatching { (mGetPlayerState?.invoke(config) as? Int) ?: PLAYER_STATE_UNKNOWN }
            .getOrDefault(PLAYER_STATE_UNKNOWN)

    fun getSessionId(config: AudioPlaybackConfiguration): Int =
        runCatching { (mGetSessionId?.invoke(config) as? Int) ?: 0 }.getOrDefault(0)

    fun getPlayerProxy(config: AudioPlaybackConfiguration): Any? =
        runCatching { mGetPlayerProxy?.invoke(config) }.getOrNull()

    fun getIPlayer(config: AudioPlaybackConfiguration): Any? =
        runCatching { mGetIPlayer?.invoke(config) }.getOrNull()

    /**
     * Scales an individual player's volume scalar in [0f, 1f].
     * First tries PlayerProxy.setVolume() directly; if rejected or unavailable,
     * optionally retries via the wrapped IPlayer Binder (ShizukuBinderWrapper).
     */
    fun setProxyVolume(
        config: AudioPlaybackConfiguration,
        linearGain: Float,
        wrapBinder: ((IBinder) -> IBinder)? = null,
    ): Boolean {
        val clamped = linearGain.coerceIn(0f, 1f)
        val proxy = getPlayerProxy(config)
        if (proxy != null) {
            val directOk = runCatching {
                val method = mProxySetVolume ?: proxy.javaClass
                    .getMethod("setVolume", Float::class.javaPrimitiveType)
                    .apply { isAccessible = true }
                    .also { mProxySetVolume = it }
                method.invoke(proxy, clamped)
                true
            }.onFailure {
                Log.w(TAG, "Direct PlayerProxy.setVolume failed for piid=${getPlayerInterfaceId(config)}: ${it.message}")
            }.getOrDefault(false)
            if (directOk) return true
        }

        if (wrapBinder == null) return false
        val rawIPlayer = getIPlayer(config) ?: return false
        return runCatching {
            val asBinder = rawIPlayer.javaClass.getMethod("asBinder").invoke(rawIPlayer) as? IBinder
                ?: return@runCatching false
            val wrapped = wrapBinder(asBinder)
            val stubAsInterface = mIPlayerAsInterface ?: Class.forName("android.media.IPlayer\$Stub")
                .getMethod("asInterface", IBinder::class.java)
                .apply { isAccessible = true }
                .also { mIPlayerAsInterface = it }
            val proxiedIPlayer = stubAsInterface.invoke(null, wrapped) ?: return@runCatching false
            val setVol = mIPlayerSetVolume ?: proxiedIPlayer.javaClass
                .getMethod("setVolume", Float::class.javaPrimitiveType)
                .apply { isAccessible = true }
                .also { mIPlayerSetVolume = it }
            setVol.invoke(proxiedIPlayer, clamped)
            true
        }.onFailure {
            Log.w(TAG, "Wrapped IPlayer.setVolume failed for piid=${getPlayerInterfaceId(config)}: ${it.message}")
        }.getOrDefault(false)
    }

    /**
     * Native low-latency / direct-HAL audio engines (OpenSL ES, AAudio, HW_SOURCE) often ignore
     * framework PlayerProxy.setVolume() calls or expose no functional IPlayer binder.
     */
    fun isNativeLimitedType(playerType: Int): Boolean {
        return playerType == PLAYER_TYPE_SLES_BUFFERQUEUE ||
            playerType == PLAYER_TYPE_SLES_URI_FD ||
            playerType == PLAYER_TYPE_AAUDIO ||
            playerType == PLAYER_TYPE_HW_SOURCE
    }

    /**
     * Only display started or paused players in Tab 1 so persistent IDLE SoundPools
     * (like SystemUI / keyboard touch-click sounds) do not clutter the active mixer.
     */
    fun isDisplayableState(playerState: Int): Boolean {
        return playerState == PLAYER_STATE_STARTED ||
            playerState == PLAYER_STATE_PAUSED
    }

    /**
     * Include IDLE players when pushing saved volume rules so volume is already scaled
     * before the very first frame of audio starts playing.
     */
    fun isControllableState(playerState: Int): Boolean {
        return playerState == PLAYER_STATE_STARTED ||
            playerState == PLAYER_STATE_PAUSED ||
            playerState == PLAYER_STATE_IDLE
    }
}
