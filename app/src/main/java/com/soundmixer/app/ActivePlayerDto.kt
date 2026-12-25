package com.soundmixer.app

/**
 * Snapshot of a single active AudioPlaybackConfiguration resolved via Shizuku.
 */
data class ActivePlayerDto(
    val piid: Int,
    val uid: Int,
    val pid: Int,
    val sessionId: Int,
    val playerType: Int,
    val playerState: Int,
    val hasPlayerProxy: Boolean,
    val isNativeLimited: Boolean,
    val isDynamicsFallbackActive: Boolean,
    val usage: Int,
    val contentType: Int,
)
