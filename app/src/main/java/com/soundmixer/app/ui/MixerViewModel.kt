package com.soundmixer.app.ui

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.drawable.Drawable
import android.net.Uri
import android.os.PowerManager
import android.os.SystemClock
import android.provider.Settings
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.soundmixer.app.ActivePlayerDto
import com.soundmixer.app.BuildConfig
import com.soundmixer.app.audio.AudioPlaybackReflect
import com.soundmixer.app.audio.SystemAudioStream
import com.soundmixer.app.data.AppAudioRule
import com.soundmixer.app.data.AppThemeMode
import com.soundmixer.app.data.CustomSliderConfig
import com.soundmixer.app.data.CustomSliderSkin
import com.soundmixer.app.data.DrawingStroke
import com.soundmixer.app.data.InstalledAppInfo
import com.soundmixer.app.data.MixerRepository
import com.soundmixer.app.data.OverlayAccentPreset
import com.soundmixer.app.data.OverlayAppearanceConfig
import com.soundmixer.app.data.OverlayEdgeSide
import com.soundmixer.app.data.OverlaySliderStyle
import com.soundmixer.app.data.OverlayThemeMode
import com.soundmixer.app.data.SceneIconKey
import com.soundmixer.app.data.VolumeScene
import com.soundmixer.app.overlay.VolumeKeyAccessibilityService
import com.soundmixer.app.update.ApkInstallLaunchResult
import com.soundmixer.app.update.GitHubUpdateManager
import com.soundmixer.app.update.UpdateCheckResult
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File

class MixerViewModel(
    private val repository: MixerRepository,
) : ViewModel() {

    private data class UiControlState(
        val selectedTab: MixerTab = MixerTab.MIXER,
        val isSystemVolumeExpanded: Boolean = false,
        val searchQuery: String = "",
        val onlyCustomized: Boolean = false,
        val showSystemApps: Boolean = false,
        val showResetConfirmDialog: Boolean = false,
        val showGuideSheet: Boolean = false,
        val showCustomStudio: Boolean = false,
        val isAccessibilityEnabledInSettings: Boolean = false,
        val isAutoEnablingAccessibility: Boolean = false,
        val hasWriteSecureSettings: Boolean = false,
        val isIgnoringBatteryOptimizations: Boolean = true,
    )

    private val controls = MutableStateFlow(UiControlState())
    private val updateState = MutableStateFlow(UpdateUiState())
    private val _events = MutableSharedFlow<MixerUiEvent>(extraBufferCapacity = 8)
    val events: SharedFlow<MixerUiEvent> = _events.asSharedFlow()

    private var downloadJob: Job? = null
    private var autoRestoreJob: Job? = null
    private var lastAutoRestoreAttemptMs: Long = 0L

    init {
        maybeAutoCheckUpdates()
    }

    private val coreDataFlow = combine(
        repository.shizukuStatus,
        repository.systemStreams,
        repository.activePlayers,
        repository.installedApps,
        repository.effectiveRules,
    ) { status, streams, players, apps, rules ->
        CoreSnapshot(status, streams, players, apps, rules)
    }

    private data class CoreSnapshot(
        val shizukuStatus: com.soundmixer.app.shizuku.ShizukuStatus,
        val systemStreams: List<com.soundmixer.app.audio.SystemStreamVolume>,
        val activePlayers: List<ActivePlayerDto>,
        val installedApps: List<InstalledAppInfo>,
        val effectiveRules: Map<String, AppAudioRule>,
    )

    private data class OverlayStatusSnapshot(
        val focusModified: Set<String>,
        val loadingApps: Boolean,
        val volumeKeyOverlayEnabled: Boolean,
        val volumeKeyForegroundApp: Boolean,
        val overlayAppearance: OverlayAppearanceConfig,
        val accessibilityRunning: Boolean,
        val overlayLastError: String?,
    )

    private data class ExtraSnapshot(
        val customScenes: List<VolumeScene>,
        val customSkins: List<CustomSliderSkin>,
        val activeCustomSkinId: String,
        val autoCheckUpdates: Boolean,
        val updateUiState: UpdateUiState,
    )

    private val overlayPrefFlow = combine(
        repository.volumeKeyOverlayEnabled,
        repository.volumeKeyForegroundApp,
        repository.overlayAppearance,
    ) { overlayEnabled, fgOnly, appearance ->
        Triple(overlayEnabled, fgOnly, appearance)
    }

    private val auxiliaryFlow = combine(
        repository.focusModifiedPackages,
        repository.isLoadingApps,
        overlayPrefFlow,
        VolumeKeyAccessibilityService.isRunning,
        VolumeKeyAccessibilityService.lastError,
    ) { focusModified, loadingApps, (overlayEnabled, fgOnly, appearance), a11yRunning, lastErr ->
        OverlayStatusSnapshot(
            focusModified = focusModified,
            loadingApps = loadingApps,
            volumeKeyOverlayEnabled = overlayEnabled,
            volumeKeyForegroundApp = fgOnly,
            overlayAppearance = appearance,
            accessibilityRunning = a11yRunning,
            overlayLastError = lastErr,
        )
    }

    private val extraFlow = combine(
        repository.customScenes,
        repository.customSkins,
        repository.activeCustomSkinId,
        repository.autoCheckUpdates,
        updateState,
    ) { scenes, skins, activeSkinId, autoCheck, upd ->
        ExtraSnapshot(scenes, skins, activeSkinId, autoCheck, upd)
    }

    val uiState: StateFlow<MixerUiState> = combine(
        coreDataFlow,
        auxiliaryFlow,
        controls,
        extraFlow,
    ) { core, aux, ctrl, extra ->
        val focusModified = aux.focusModified
        val loadingApps = aux.loadingApps
        val installedByUid = core.installedApps.groupBy { it.uid }
        val activeUidSet = core.activePlayers.map { it.uid }.toSet()

        val activeAppItems = buildActiveAppItems(
            players = core.activePlayers,
            installedByUid = installedByUid,
            rules = core.effectiveRules,
        )

        val query = ctrl.searchQuery.trim()
        val libraryItems = core.installedApps
            .asSequence()
            .map { app ->
                val rule = core.effectiveRules[app.packageName]
                LibraryAppItem(
                    uid = app.uid,
                    packageName = app.packageName,
                    label = app.label,
                    isSystemComponent = app.isSystemComponent,
                    volumePercent = rule?.normalizedVolumePercent ?: 100,
                    isMuted = rule?.isMuted ?: false,
                    ignoreAudioFocus = rule?.ignoreAudioFocus ?: false,
                    useDynamicsFallback = rule?.useDynamicsFallback ?: false,
                    isCustomized = rule != null && !rule.isDefault,
                    isCurrentlyActive = app.uid in activeUidSet,
                    sliderStyleRef = rule?.sliderStyleRef,
                )
            }
            .filter { item ->
                val matchesSystem = ctrl.showSystemApps || !item.isSystemComponent || item.isCustomized
                val matchesCustomized = !ctrl.onlyCustomized || item.isCustomized
                val matchesQuery = query.isEmpty() ||
                    item.label.contains(query, ignoreCase = true) ||
                    item.packageName.contains(query, ignoreCase = true)
                matchesSystem && matchesCustomized && matchesQuery
            }
            .toList()

        val customizedCount = core.effectiveRules.values.count { !it.isDefault }
        val focusCount = (focusModified + core.effectiveRules.values.filter { it.ignoreAudioFocus }.map { it.packageName }).size

        MixerUiState(
            selectedTab = ctrl.selectedTab,
            shizukuStatus = core.shizukuStatus,
            systemStreams = core.systemStreams,
            isSystemVolumeExpanded = ctrl.isSystemVolumeExpanded,
            activeApps = activeAppItems,
            libraryApps = libraryItems,
            isLoadingApps = loadingApps,
            searchQuery = ctrl.searchQuery,
            onlyCustomized = ctrl.onlyCustomized,
            showSystemApps = ctrl.showSystemApps,
            customizedCount = customizedCount,
            focusModifiedCount = focusCount,
            showResetConfirmDialog = ctrl.showResetConfirmDialog,
            showGuideSheet = ctrl.showGuideSheet,
            showCustomStudio = ctrl.showCustomStudio,
            isAccessibilityRunning = aux.accessibilityRunning,
            isAccessibilityEnabledInSettings = aux.accessibilityRunning || ctrl.isAccessibilityEnabledInSettings,
            isAutoEnablingAccessibility = ctrl.isAutoEnablingAccessibility,
            hasWriteSecureSettings = ctrl.hasWriteSecureSettings,
            isIgnoringBatteryOptimizations = ctrl.isIgnoringBatteryOptimizations,
            isVolumeKeyOverlayEnabled = aux.volumeKeyOverlayEnabled,
            isVolumeKeyForegroundApp = aux.volumeKeyForegroundApp,
            overlayAppearance = aux.overlayAppearance,
            customSkins = extra.customSkins,
            activeCustomSkinId = extra.activeCustomSkinId,
            overlayLastError = aux.overlayLastError,
            customScenes = extra.customScenes,
            autoCheckUpdates = extra.autoCheckUpdates,
            updateUiState = extra.updateUiState,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = MixerUiState(),
    )

    private fun buildActiveAppItems(
        players: List<ActivePlayerDto>,
        installedByUid: Map<Int, List<InstalledAppInfo>>,
        rules: Map<String, AppAudioRule>,
    ): List<ActiveAppMixerItem> {
        if (players.isEmpty()) return emptyList()

        return players
            .groupBy { it.uid }
            .map { (uid, uidPlayers) ->
                val primaryPid = uidPlayers.firstOrNull {
                    it.playerState == AudioPlaybackReflect.PLAYER_STATE_STARTED
                }?.pid ?: uidPlayers.first().pid
                val appInfo = repository.resolveAppForUid(uid, installedByUid, primaryPid)
                val rule = rules[appInfo.packageName]
                val isPlaying = uidPlayers.any { it.playerState == AudioPlaybackReflect.PLAYER_STATE_STARTED }
                val isPaused = !isPlaying && uidPlayers.any { it.playerState == AudioPlaybackReflect.PLAYER_STATE_PAUSED }
                val limitedPlayer = uidPlayers.firstOrNull { it.isNativeLimited }
                val primaryEngineType = limitedPlayer?.playerType ?: uidPlayers.first().playerType
                val fallbackActive = uidPlayers.any { it.isDynamicsFallbackActive }

                ActiveAppMixerItem(
                    uid = uid,
                    packageName = appInfo.packageName,
                    label = appInfo.label,
                    sessionCount = uidPlayers.size,
                    isPlaying = isPlaying,
                    isPaused = isPaused,
                    isNativeLimited = limitedPlayer != null,
                    primaryEngineType = primaryEngineType,
                    isDynamicsFallbackActive = fallbackActive,
                    volumePercent = rule?.normalizedVolumePercent ?: 100,
                    isMuted = rule?.isMuted ?: false,
                    ignoreAudioFocus = rule?.ignoreAudioFocus ?: false,
                    useDynamicsFallback = rule?.useDynamicsFallback ?: false,
                    isCustomized = rule != null && !rule.isDefault,
                    sliderStyleRef = rule?.sliderStyleRef,
                )
            }
            .sortedWith(
                compareByDescending<ActiveAppMixerItem> { it.isPlaying }
                    .thenByDescending { it.isPaused }
                    .thenBy(String.CASE_INSENSITIVE_ORDER) { it.label },
            )
    }

    private fun maybeAutoCheckUpdates() {
        viewModelScope.launch {
            delay(1_200L)
            if (!repository.autoCheckUpdates.first()) return@launch
            val lastCheck = repository.getLastUpdateCheckMs()
            val now = System.currentTimeMillis()
            if (now - lastCheck < AUTO_CHECK_INTERVAL_MS) return@launch

            val result = GitHubUpdateManager.checkLatestRelease(BuildConfig.VERSION_NAME)
            repository.recordUpdateCheckedNow()
            if (result is UpdateCheckResult.UpdateAvailable) {
                val ignored = repository.getIgnoredUpdateVersion()
                if (result.info.versionName != ignored) {
                    updateState.update {
                        it.copy(
                            availableRelease = result.info,
                            errorMessage = null,
                            showDialog = true,
                        )
                    }
                } else {
                    updateState.update { it.copy(availableRelease = result.info) }
                }
            }
        }
    }

    fun onToggleAutoCheckUpdates(enabled: Boolean) {
        viewModelScope.launch {
            repository.setAutoCheckUpdates(enabled)
        }
    }

    fun onCheckUpdatesManual() {
        if (updateState.value.isChecking || updateState.value.isDownloading) return
        viewModelScope.launch {
            updateState.update { it.copy(isChecking = true, errorMessage = null) }
            val result = GitHubUpdateManager.checkLatestRelease(BuildConfig.VERSION_NAME)
            repository.recordUpdateCheckedNow()
            when (result) {
                is UpdateCheckResult.UpdateAvailable -> {
                    updateState.update {
                        it.copy(
                            isChecking = false,
                            availableRelease = result.info,
                            downloadedApkPath = null,
                            needInstallPermission = false,
                            errorMessage = null,
                            showDialog = true,
                        )
                    }
                }
                is UpdateCheckResult.UpToDate -> {
                    updateState.update {
                        it.copy(isChecking = false, availableRelease = null, errorMessage = null)
                    }
                    _events.tryEmit(MixerUiEvent.UpdateUpToDate(result.currentVersion))
                }
                is UpdateCheckResult.Error -> {
                    updateState.update { it.copy(isChecking = false, errorMessage = result.message) }
                    _events.tryEmit(MixerUiEvent.UpdateError(result.message))
                }
            }
        }
    }

    fun onOpenAvailableUpdateDialog() {
        if (updateState.value.availableRelease != null) {
            updateState.update { it.copy(showDialog = true) }
        }
    }

    fun onDismissUpdateDialog() {
        if (updateState.value.isDownloading) return
        updateState.update { it.copy(showDialog = false, errorMessage = null) }
    }

    fun onIgnoreAvailableUpdate() {
        val version = updateState.value.availableRelease?.versionName ?: return
        viewModelScope.launch {
            repository.setIgnoredUpdateVersion(version)
            updateState.update { it.copy(showDialog = false) }
        }
    }

    fun onStartUpdateDownload(context: Context) {
        val release = updateState.value.availableRelease ?: return
        if (updateState.value.isDownloading) return

        // If already downloaded, launch installer right away
        val existingPath = updateState.value.downloadedApkPath
        if (existingPath != null && File(existingPath).exists()) {
            onInstallDownloadedApk(context)
            return
        }

        val appContext = context.applicationContext
        downloadJob?.cancel()
        downloadJob = viewModelScope.launch {
            updateState.update {
                it.copy(
                    isDownloading = true,
                    downloadedBytes = 0L,
                    totalBytes = release.apkSizeBytes,
                    needInstallPermission = false,
                    errorMessage = null,
                )
            }
            try {
                val apkFile = GitHubUpdateManager.downloadApk(
                    context = appContext,
                    info = release,
                    onProgress = { downloaded, total ->
                        updateState.update {
                            it.copy(downloadedBytes = downloaded, totalBytes = total)
                        }
                    },
                )
                updateState.update {
                    it.copy(
                        isDownloading = false,
                        downloadedApkPath = apkFile.absolutePath,
                    )
                }
                launchApkInstall(appContext, apkFile)
            } catch (_: CancellationException) {
                updateState.update { it.copy(isDownloading = false, downloadedBytes = 0L) }
            } catch (err: Throwable) {
                updateState.update {
                    it.copy(
                        isDownloading = false,
                        errorMessage = err.message ?: err.javaClass.simpleName,
                    )
                }
            }
        }
    }

    fun onCancelUpdateDownload() {
        downloadJob?.cancel()
        downloadJob = null
        updateState.update { it.copy(isDownloading = false, downloadedBytes = 0L) }
    }

    fun onInstallDownloadedApk(context: Context) {
        val path = updateState.value.downloadedApkPath ?: return
        val file = File(path)
        if (!file.exists()) {
            updateState.update { it.copy(downloadedApkPath = null) }
            return
        }
        launchApkInstall(context.applicationContext, file)
    }

    private fun launchApkInstall(context: Context, apkFile: File) {
        when (GitHubUpdateManager.installApk(context, apkFile)) {
            ApkInstallLaunchResult.LAUNCHED_INSTALLER -> {
                updateState.update { it.copy(needInstallPermission = false, errorMessage = null) }
            }
            ApkInstallLaunchResult.NEED_INSTALL_PERMISSION -> {
                updateState.update { it.copy(needInstallPermission = true, errorMessage = null) }
            }
            ApkInstallLaunchResult.FAILED -> {
                updateState.update { it.copy(errorMessage = "Installer launch failed") }
            }
        }
    }

    fun onOpenBrowserUrl(context: Context, url: String) {
        GitHubUpdateManager.openBrowserUrl(context, url)
    }

    // --- Scenes ---

    fun onApplyScene(scene: VolumeScene) {
        viewModelScope.launch {
            repository.applyScene(scene)
            _events.tryEmit(MixerUiEvent.SceneApplied(scene.name))
        }
    }

    fun onSaveCurrentAsScene(
        name: String,
        iconKey: SceneIconKey,
        includeMediaVolume: Boolean,
    ) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        viewModelScope.launch {
            val saved = repository.saveCurrentAsScene(
                name = trimmed,
                iconKey = iconKey,
                includeMediaVolume = includeMediaVolume,
            )
            _events.tryEmit(MixerUiEvent.SceneSaved(saved.name))
        }
    }

    fun onDeleteCustomScene(scene: VolumeScene) {
        if (scene.isBuiltIn) return
        viewModelScope.launch {
            repository.deleteCustomScene(scene.id)
            _events.tryEmit(MixerUiEvent.SceneDeleted(scene.name))
        }
    }

    // --- Navigation & existing controls ---

    fun onSelectTab(tab: MixerTab) {
        controls.update { it.copy(selectedTab = tab) }
    }

    fun onToggleSystemVolumeExpanded() {
        controls.update { it.copy(isSystemVolumeExpanded = !it.isSystemVolumeExpanded) }
    }

    fun onSearchQueryChanged(query: String) {
        controls.update { it.copy(searchQuery = query) }
    }

    fun onToggleOnlyCustomized() {
        controls.update { it.copy(onlyCustomized = !it.onlyCustomized) }
    }

    fun onToggleShowSystemApps() {
        controls.update { it.copy(showSystemApps = !it.showSystemApps) }
    }

    fun onShowResetDialog() {
        controls.update { it.copy(showResetConfirmDialog = true) }
    }

    fun onDismissResetDialog() {
        controls.update { it.copy(showResetConfirmDialog = false) }
    }

    fun onShowGuideSheet() {
        controls.update { it.copy(showGuideSheet = true) }
    }

    fun onDismissGuideSheet() {
        controls.update { it.copy(showGuideSheet = false) }
    }

    fun onRefreshAccessibilityStatus(context: Context) {
        val enabled = VolumeKeyAccessibilityService.isEnabledInSettings(context)
        val hasSecure = repository.hasWriteSecureSettings()
        val pm = context.getSystemService(PowerManager::class.java)
        val ignoringBattery = runCatching {
            pm?.isIgnoringBatteryOptimizations(context.packageName) ?: true
        }.getOrDefault(true)
        controls.update {
            it.copy(
                isAccessibilityEnabledInSettings = enabled,
                hasWriteSecureSettings = hasSecure,
                isIgnoringBatteryOptimizations = ignoringBattery,
            )
        }
    }

    fun onOpenBatteryOptimizationSettings(context: Context) {
        val appDetails = Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.parse("package:${context.packageName}"),
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        val opened = runCatching {
            context.startActivity(appDetails)
            true
        }.getOrDefault(false)
        if (!opened) {
            runCatching {
                context.startActivity(
                    Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                )
            }
        }
    }

    /**
     * Called when MainActivity enters foreground. Refreshes accessibility state and, if the user
     * wants the floating mixer sidebar ON (volumeKeyOverlayEnabled == true) but the OEM ROM killed
     * or stalled the AccessibilityService in background, automatically revives it seamlessly.
     */
    fun onAppForegrounded(context: Context) {
        onRefreshAccessibilityStatus(context)
        maybeAutoRestoreAccessibility(context.applicationContext)
    }

    private fun maybeAutoRestoreAccessibility(appContext: Context) {
        if (VolumeKeyAccessibilityService.isRunning.value) return
        if (autoRestoreJob?.isActive == true) return
        val now = SystemClock.elapsedRealtime()
        if (lastAutoRestoreAttemptMs > 0L && now - lastAutoRestoreAttemptMs < AUTO_RESTORE_COOLDOWN_MS) {
            return
        }

        autoRestoreJob = viewModelScope.launch {
            val wanted = repository.isVolumeKeyOverlayEnabledPersisted()
            if (!wanted) return@launch

            // Give Android a brief window to bind the service naturally on process start
            delay(250L)
            if (VolumeKeyAccessibilityService.isRunning.value) return@launch

            val canAutoNow = repository.hasWriteSecureSettings() || repository.shizukuStatus.value.isReady
            if (!canAutoNow) {
                withTimeoutOrNull(2_500L) {
                    repository.shizukuStatus.first { it.isReady }
                }
            }

            if (VolumeKeyAccessibilityService.isRunning.value) return@launch
            if (!repository.isVolumeKeyOverlayEnabledPersisted()) return@launch
            if (!repository.hasWriteSecureSettings() && !repository.shizukuStatus.value.isReady) {
                return@launch
            }

            lastAutoRestoreAttemptMs = SystemClock.elapsedRealtime()
            controls.update { it.copy(isAutoEnablingAccessibility = true) }
            try {
                val component = ComponentName(appContext, VolumeKeyAccessibilityService::class.java)
                val alreadyListed = VolumeKeyAccessibilityService.isEnabledInSettings(appContext)
                val ok = repository.enableAccessibilityViaShizuku(
                    serviceComponent = component,
                    restartIfAlreadyListed = alreadyListed,
                )
                if (ok) {
                    waitForAccessibilityServiceBind()
                    onRefreshAccessibilityStatus(appContext)
                    if (VolumeKeyAccessibilityService.isRunning.value) {
                        _events.tryEmit(MixerUiEvent.AccessibilityAutoRestored)
                    }
                } else {
                    onRefreshAccessibilityStatus(appContext)
                }
            } finally {
                controls.update { it.copy(isAutoEnablingAccessibility = false) }
            }
        }
    }

    /**
     * Unified master switch (used on the Home tab):
     * - Turning OFF immediately yields volume keys back to Android and remembers the user's choice.
     * - Turning ON remembers ON, and if the AccessibilityService is stopped/killed, auto-revives
     *   it via WRITE_SECURE_SETTINGS / Shizuku (or opens Accessibility Settings as fallback).
     */
    fun onToggleSidebarMasterSwitch(context: Context, enabled: Boolean) {
        if (!enabled) {
            autoRestoreJob?.cancel()
            autoRestoreJob = null
            controls.update { it.copy(isAutoEnablingAccessibility = false) }
            VolumeKeyAccessibilityService.hideOverlayIfVisible()
            viewModelScope.launch {
                repository.setVolumeKeyOverlayEnabled(false)
            }
            return
        }

        if (VolumeKeyAccessibilityService.isRunning.value) {
            viewModelScope.launch {
                repository.setVolumeKeyOverlayEnabled(true)
            }
            return
        }

        enableAccessibilityNow(context, openSettingsOnFailure = true)
    }

    fun onToggleVolumeKeyOverlay(enabled: Boolean) {
        if (!enabled) {
            VolumeKeyAccessibilityService.hideOverlayIfVisible()
        }
        viewModelScope.launch {
            repository.setVolumeKeyOverlayEnabled(enabled)
        }
    }

    fun onToggleVolumeKeyForegroundApp(enabled: Boolean) {
        viewModelScope.launch {
            repository.setVolumeKeyForegroundApp(enabled)
        }
    }

    fun onSelectOverlayStyle(style: OverlaySliderStyle) {
        viewModelScope.launch {
            repository.setOverlayStyle(style)
        }
    }

    fun onSelectOverlaySide(side: OverlayEdgeSide) {
        viewModelScope.launch {
            repository.setOverlaySide(side)
            VolumeKeyAccessibilityService.updatePositionIfVisible()
        }
    }

    fun onChangeOverlayVerticalPercent(percent: Int) {
        viewModelScope.launch {
            repository.setOverlayVerticalPercent(percent)
            VolumeKeyAccessibilityService.updatePositionIfVisible()
        }
    }

    fun onToggleExcludeFromRecents(exclude: Boolean) {
        viewModelScope.launch {
            repository.setExcludeFromRecents(exclude)
        }
    }

    fun onSelectOverlayThemeMode(mode: OverlayThemeMode) {
        viewModelScope.launch {
            repository.setOverlayThemeMode(mode)
        }
    }

    fun onSelectAppThemeMode(mode: AppThemeMode) {
        viewModelScope.launch {
            repository.setAppThemeMode(mode)
        }
    }

    fun onSelectOverlayAccentPreset(preset: OverlayAccentPreset) {
        viewModelScope.launch {
            repository.setOverlayAccentPreset(preset)
        }
    }

    fun onToggleUseAppIconAccent(enabled: Boolean) {
        viewModelScope.launch {
            repository.setUseAppIconAccent(enabled)
        }
    }

    fun onToggleEnableHaptics(enabled: Boolean) {
        viewModelScope.launch {
            repository.setEnableHaptics(enabled)
        }
    }

    fun onSelectOverlayAutoDismissMs(delayMs: Long) {
        viewModelScope.launch {
            repository.setOverlayAutoDismissMs(delayMs)
        }
    }

    // --- Custom Slider Studio & Per-App Styles ---

    fun onSetAppSliderStyleRef(packageName: String, styleRef: String?) {
        viewModelScope.launch {
            repository.setAppSliderStyleRef(packageName, styleRef)
        }
    }

    fun onOpenCustomStudio() {
        controls.update { it.copy(showCustomStudio = true) }
    }

    fun onDismissCustomStudio() {
        controls.update { it.copy(showCustomStudio = false) }
    }

    fun onSelectCustomSkin(skinId: String) {
        viewModelScope.launch {
            repository.selectCustomSkin(skinId)
        }
    }

    fun onCreateCustomSkin(name: String, copyFromActive: Boolean) {
        viewModelScope.launch {
            repository.createCustomSkin(name, copyFromActive)
        }
    }

    fun onDeleteCustomSkin(skinId: String) {
        viewModelScope.launch {
            repository.deleteCustomSkin(skinId)
        }
    }

    fun onRenameCustomSkin(skinId: String, newName: String) {
        viewModelScope.launch {
            repository.renameCustomSkin(skinId, newName)
        }
    }

    fun onImportCustomSkinRecipe(rawCode: String) {
        viewModelScope.launch {
            val imported = repository.importCustomSkinFromRecipe(rawCode)
            if (imported != null) {
                _events.tryEmit(MixerUiEvent.RecipeImported(imported.name))
            } else {
                _events.tryEmit(MixerUiEvent.RecipeImportInvalid)
            }
        }
    }

    fun onRecipeCopied() {
        _events.tryEmit(MixerUiEvent.RecipeCopied)
    }

    fun onUpdateCustomSliderConfig(config: CustomSliderConfig) {
        viewModelScope.launch {
            repository.setCustomSliderConfig(config)
        }
    }

    fun onImportCustomPhoto(uri: Uri) {
        viewModelScope.launch {
            val ok = repository.importCustomSliderPhoto(uri)
            if (ok) {
                _events.tryEmit(MixerUiEvent.CustomPhotoImported)
            } else {
                _events.tryEmit(MixerUiEvent.CustomPhotoImportFailed)
            }
        }
    }

    fun onClearCustomPhoto() {
        viewModelScope.launch {
            repository.clearCustomSliderPhoto()
        }
    }

    fun onSaveCustomDrawing(strokes: List<DrawingStroke>, keepExistingBase: Boolean) {
        viewModelScope.launch {
            val ok = repository.saveCustomSliderDrawing(strokes, keepExistingBase)
            if (ok) {
                _events.tryEmit(MixerUiEvent.CustomDrawingSaved)
            }
        }
    }

    fun onClearCustomDrawing() {
        viewModelScope.launch {
            repository.clearCustomSliderDrawing()
        }
    }

    fun onImportCustomThumbPhoto(uri: Uri) {
        viewModelScope.launch {
            val ok = repository.importCustomThumbPhoto(uri)
            if (ok) {
                _events.tryEmit(MixerUiEvent.CustomPhotoImported)
            } else {
                _events.tryEmit(MixerUiEvent.CustomPhotoImportFailed)
            }
        }
    }

    fun onClearCustomThumbPhoto() {
        viewModelScope.launch {
            repository.clearCustomThumbPhoto()
        }
    }

    fun onSaveCustomThumbDrawing(strokes: List<DrawingStroke>, keepExistingBase: Boolean) {
        viewModelScope.launch {
            val ok = repository.saveCustomThumbDrawing(strokes, keepExistingBase)
            if (ok) {
                _events.tryEmit(MixerUiEvent.CustomDrawingSaved)
            }
        }
    }

    fun onClearCustomThumbDrawing() {
        viewModelScope.launch {
            repository.clearCustomThumbDrawing()
        }
    }

    fun onResetCustomSliderConfig() {
        viewModelScope.launch {
            repository.resetCustomSliderConfig()
        }
    }

    suspend fun loadCustomPhotoBitmap(skinId: String, version: Long): Bitmap? =
        repository.loadCustomPhotoBitmap(skinId, version)

    suspend fun loadCustomDrawingBitmap(skinId: String, version: Long): Bitmap? =
        repository.loadCustomDrawingBitmap(skinId, version)

    suspend fun loadCustomThumbPhotoBitmap(skinId: String, version: Long): Bitmap? =
        repository.loadCustomThumbPhotoBitmap(skinId, version)

    suspend fun loadCustomThumbDrawingBitmap(skinId: String, version: Long): Bitmap? =
        repository.loadCustomThumbDrawingBitmap(skinId, version)

    fun onAutoEnableAccessibility(context: Context) {
        enableAccessibilityNow(context, openSettingsOnFailure = true)
    }

    private fun enableAccessibilityNow(
        context: Context,
        openSettingsOnFailure: Boolean,
    ) {
        autoRestoreJob?.cancel()
        autoRestoreJob = null
        val appContext = context.applicationContext
        lastAutoRestoreAttemptMs = SystemClock.elapsedRealtime()
        autoRestoreJob = viewModelScope.launch {
            repository.setVolumeKeyOverlayEnabled(true)
            controls.update { it.copy(isAutoEnablingAccessibility = true) }
            try {
                val component = ComponentName(appContext, VolumeKeyAccessibilityService::class.java)
                val alreadyListed = VolumeKeyAccessibilityService.isEnabledInSettings(appContext)
                val ok = repository.enableAccessibilityViaShizuku(
                    serviceComponent = component,
                    restartIfAlreadyListed = alreadyListed,
                )
                if (ok) {
                    waitForAccessibilityServiceBind()
                    onRefreshAccessibilityStatus(appContext)
                    _events.tryEmit(MixerUiEvent.AccessibilityAutoEnabled)
                } else {
                    onRefreshAccessibilityStatus(appContext)
                    if (openSettingsOnFailure) {
                        _events.tryEmit(MixerUiEvent.AccessibilityAutoEnableFallback)
                        VolumeKeyAccessibilityService.openAccessibilitySettings(context)
                    }
                }
            } finally {
                controls.update { it.copy(isAutoEnablingAccessibility = false) }
            }
        }
    }

    private suspend fun waitForAccessibilityServiceBind() {
        repeat(10) {
            if (VolumeKeyAccessibilityService.isRunning.value) return
            delay(90L)
        }
    }

    fun onOpenAccessibilitySettings(context: Context) {
        VolumeKeyAccessibilityService.openAccessibilitySettings(context)
    }

    fun onTestFloatingOverlay() {
        VolumeKeyAccessibilityService.triggerTestOverlay()
    }

    fun onConfirmResetAll() {
        controls.update { it.copy(showResetConfirmDialog = false) }
        viewModelScope.launch {
            val result = repository.resetAll()
            if (result.pendingFocusCount > 0) {
                _events.tryEmit(MixerUiEvent.ResetPartialPendingFocus(result.pendingFocusCount))
            } else {
                _events.tryEmit(MixerUiEvent.ResetCompleted)
            }
        }
    }

    fun onRequestShizukuPermission() {
        repository.requestShizukuPermission()
    }

    fun onOpenShizuku(context: Context) {
        repository.openShizuku(context)
    }

    fun onRefresh() {
        repository.refreshAll()
    }

    fun onSetSystemStreamVolume(stream: SystemAudioStream, index: Int) {
        repository.setSystemStreamVolume(stream, index)
    }

    fun onPreviewAppVolume(packageName: String, uid: Int, percent: Int) {
        repository.previewAppVolume(packageName, uid, percent)
    }

    fun onCommitAppVolume(packageName: String, uid: Int, percent: Int) {
        viewModelScope.launch {
            repository.commitAppVolume(packageName, uid, percent)
        }
    }

    fun onToggleMute(packageName: String, uid: Int) {
        viewModelScope.launch {
            repository.toggleMute(packageName, uid)
        }
    }

    fun onToggleDynamicsFallback(packageName: String, uid: Int) {
        viewModelScope.launch {
            repository.toggleDynamicsFallback(packageName, uid)
        }
    }

    fun onSetIgnoreAudioFocus(packageName: String, label: String, ignore: Boolean) {
        viewModelScope.launch {
            val ok = repository.setIgnoreAudioFocus(packageName, ignore)
            if (ok) {
                _events.tryEmit(MixerUiEvent.FocusUpdated(label, ignore))
            } else {
                _events.tryEmit(MixerUiEvent.FocusFailed(label))
            }
        }
    }

    fun onResetSingleApp(packageName: String, uid: Int) {
        viewModelScope.launch {
            repository.resetSingleApp(packageName, uid)
        }
    }

    suspend fun loadAppIcon(packageName: String): Drawable? =
        repository.loadAppIcon(packageName)

    suspend fun loadAppAccentColor(packageName: String): Int? =
        repository.loadAppAccentColor(packageName)

    class Factory(private val repository: MixerRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return MixerViewModel(repository) as T
        }
    }

    companion object {
        private const val AUTO_CHECK_INTERVAL_MS = 12L * 60L * 60L * 1_000L
        private const val AUTO_RESTORE_COOLDOWN_MS = 8_000L
    }
}
