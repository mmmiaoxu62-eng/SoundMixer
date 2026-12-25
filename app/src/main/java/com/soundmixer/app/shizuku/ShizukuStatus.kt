package com.soundmixer.app.shizuku

sealed interface ShizukuStatus {
    data object NotInstalled : ShizukuStatus
    data object NotRunning : ShizukuStatus
    data object PermissionRequired : ShizukuStatus
    data object Connecting : ShizukuStatus
    data class Connected(val serviceUid: Int) : ShizukuStatus
    data class Error(val message: String) : ShizukuStatus

    val isReady: Boolean
        get() = this is Connected
}
