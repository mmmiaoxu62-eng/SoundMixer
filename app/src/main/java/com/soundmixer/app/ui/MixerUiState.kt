package com.soundmixer.app.ui

import com.soundmixer.app.audio.SystemStreamVolume
import com.soundmixer.app.data.CustomSliderSkin
import com.soundmixer.app.data.OverlayAppearanceConfig
import com.soundmixer.app.data.VolumeScene
import com.soundmixer.app.shizuku.ShizukuStatus
import com.soundmixer.app.update.ReleaseUpdateInfo

enum class MixerTab {
    MIXER,
    LIBRARY,
    SETTINGS,
}

data class ActiveAppMixerItem(
    val uid: Int,
    val packageName: String,
    val label: String,
    val sessionCount: Int,
    val isPlaying: Boolean,
    val isPaused: Boolean,
    val isNativeLimited: Boolean,
    val primaryEngineType: Int,
    val isDynamicsFallbackActive: Boolean,
    val volumePercent: Int,
    val isMuted: Boolean,
    val ignoreAudioFocus: Boolean,
    val useDynamicsFallback: Boolean,
    val isCustomized: Boolean,
    val sliderStyleRef: String? = null,
)

data class LibraryAppItem(
    val uid: Int,
    val packageName: String,
    val label: String,
    val isSystemComponent: Boolean,
    val volumePercent: Int,
    val isMuted: Boolean,
    val ignoreAudioFocus: Boolean,
    val useDynamicsFallback: Boolean,
    val isCustomized: Boolean,
    val isCurrentlyActive: Boolean,
    val sliderStyleRef: String? = null,
)

data class UpdateUiState(
    val isChecking: Boolean = false,
    val availableRelease: ReleaseUpdateInfo? = null,
    val isDownloading: Boolean = false,
    val downloadedBytes: Long = 0L,
    val totalBytes: Long = 0L,
    val downloadedApkPath: String? = null,
    val needInstallPermission: Boolean = false,
    val errorMessage: String? = null,
    val showDialog: Boolean = false,
)

data class MixerUiState(
    val selectedTab: MixerTab = MixerTab.MIXER,
    val shizukuStatus: ShizukuStatus = ShizukuStatus.NotRunning,
    val systemStreams: List<SystemStreamVolume> = emptyList(),
    val isSystemVolumeExpanded: Boolean = false,
    val activeApps: List<ActiveAppMixerItem> = emptyList(),
    val libraryApps: List<LibraryAppItem> = emptyList(),
    val isLoadingApps: Boolean = true,
    val searchQuery: String = "",
    val onlyCustomized: Boolean = false,
    val showSystemApps: Boolean = false,
    val customizedCount: Int = 0,
    val focusModifiedCount: Int = 0,
    val showResetConfirmDialog: Boolean = false,
    val showGuideSheet: Boolean = false,
    val showCustomStudio: Boolean = false,
    val isAccessibilityRunning: Boolean = false,
    val isAccessibilityEnabledInSettings: Boolean = false,
    val isAutoEnablingAccessibility: Boolean = false,
    val hasWriteSecureSettings: Boolean = false,
    val isIgnoringBatteryOptimizations: Boolean = true,
    val isVolumeKeyOverlayEnabled: Boolean = true,
    val isVolumeKeyForegroundApp: Boolean = false,
    val overlayAppearance: OverlayAppearanceConfig = OverlayAppearanceConfig(),
    val customSkins: List<CustomSliderSkin> = listOf(
        CustomSliderSkin(id = CustomSliderSkin.DEFAULT_SKIN_ID, name = "My Slider"),
    ),
    val activeCustomSkinId: String = CustomSliderSkin.DEFAULT_SKIN_ID,
    val overlayLastError: String? = null,
    val customScenes: List<VolumeScene> = emptyList(),
    val autoCheckUpdates: Boolean = true,
    val updateUiState: UpdateUiState = UpdateUiState(),
) {
    val activeCustomSkin: CustomSliderSkin
        get() = customSkins.firstOrNull { it.id == activeCustomSkinId }
            ?: customSkins.firstOrNull()
            ?: CustomSliderSkin(id = CustomSliderSkin.DEFAULT_SKIN_ID, name = "My Slider")

    val isSidebarActive: Boolean
        get() = isAccessibilityRunning && isVolumeKeyOverlayEnabled

    val canAutoEnableAccessibility: Boolean
        get() = shizukuStatus.isReady || hasWriteSecureSettings
}

sealed interface MixerUiEvent {
    data object ResetCompleted : MixerUiEvent
    data class ResetPartialPendingFocus(val pendingCount: Int) : MixerUiEvent
    data class FocusUpdated(val appLabel: String, val enabled: Boolean) : MixerUiEvent
    data class FocusFailed(val appLabel: String) : MixerUiEvent
    data object AccessibilityAutoEnabled : MixerUiEvent
    data object AccessibilityAutoRestored : MixerUiEvent
    data object AccessibilityAutoEnableFallback : MixerUiEvent
    data class SceneApplied(val sceneName: String) : MixerUiEvent
    data class SceneSaved(val sceneName: String) : MixerUiEvent
    data class SceneDeleted(val sceneName: String) : MixerUiEvent
    data class UpdateUpToDate(val currentVersion: String) : MixerUiEvent
    data class UpdateError(val detail: String) : MixerUiEvent
    data object CustomPhotoImported : MixerUiEvent
    data object CustomPhotoImportFailed : MixerUiEvent
    data object CustomDrawingSaved : MixerUiEvent
    data object RecipeCopied : MixerUiEvent
    data class RecipeImported(val skinName: String) : MixerUiEvent
    data object RecipeImportInvalid : MixerUiEvent
}
