package com.soundmixer.app.data

data class InstalledAppInfo(
    val packageName: String,
    val uid: Int,
    val label: String,
    val isSystemComponent: Boolean,
    val hasLauncherActivity: Boolean,
)
