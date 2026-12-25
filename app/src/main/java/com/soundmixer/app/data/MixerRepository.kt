package com.soundmixer.app.data

import android.content.ComponentName
import android.content.Context
import android.graphics.Bitmap
import android.graphics.drawable.Drawable
import android.net.Uri
import com.soundmixer.app.ActivePlayerDto
import com.soundmixer.app.audio.SystemAudioStream
import com.soundmixer.app.audio.SystemStreamVolume
import com.soundmixer.app.audio.SystemVolumeController
import com.soundmixer.app.audio.VolumeCurve
import com.soundmixer.app.shizuku.ShizukuBridge
import com.soundmixer.app.shizuku.ShizukuStatus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap

data class ResetResult(
    val revertedFocusCount: Int,
    val pendingFocusCount: Int,
)

/**
 * Central domain coordinator combining Shizuku privileged audio control, system stream volume,
 * installed package resolution, and DataStore persistence.
 *
 * UI-agnostic so future v2 overlays / quick settings tiles / background services can share it directly.
 */
class MixerRepository(
    val shizukuBridge: ShizukuBridge,
    val systemVolumeController: SystemVolumeController,
    private val preferencesStore: MixerPreferencesStore,
    private val installedAppsLoader: InstalledAppsLoader,
    private val customSliderAssets: CustomSliderAssets,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private val _installedApps = MutableStateFlow<List<InstalledAppInfo>>(emptyList())
    val installedApps: StateFlow<List<InstalledAppInfo>> = _installedApps.asStateFlow()

    private val _isLoadingApps = MutableStateFlow(true)
    val isLoadingApps: StateFlow<Boolean> = _isLoadingApps.asStateFlow()

    @Volatile
    private var loadedAppsWithShizuku = false

    /**
     * Transient volume overrides while the user is actively dragging a slider so IPC updates
     * immediately at 60fps without thrashing DataStore disk writes on every pixel moved.
     */
    private val _liveVolumeOverrides = MutableStateFlow<Map<String, Int>>(emptyMap())
    private val pendingPreviewJobs = ConcurrentHashMap<String, Job>()
    private val pendingStepCommitJobs = ConcurrentHashMap<String, Job>()
    private val lastSentPreviewPercent = ConcurrentHashMap<String, Int>()

    val shizukuStatus: StateFlow<ShizukuStatus> = shizukuBridge.status
    val activePlayers: StateFlow<List<ActivePlayerDto>> = shizukuBridge.activePlayers
    val systemStreams: StateFlow<List<SystemStreamVolume>> = systemVolumeController.streams
    val ringerMode: StateFlow<Int> = systemVolumeController.ringerMode

    val storedRules: StateFlow<Map<String, AppAudioRule>> = preferencesStore.rulesFlow.stateIn(
        scope = scope,
        started = SharingStarted.Eagerly,
        initialValue = emptyMap(),
    )

    val focusModifiedPackages: StateFlow<Set<String>> = preferencesStore.focusModifiedPackagesFlow.stateIn(
        scope = scope,
        started = SharingStarted.Eagerly,
        initialValue = emptySet(),
    )

    val volumeKeyOverlayEnabled: StateFlow<Boolean> = preferencesStore.volumeKeyOverlayEnabledFlow.stateIn(
        scope = scope,
        started = SharingStarted.Eagerly,
        initialValue = true,
    )

    val volumeKeyForegroundApp: StateFlow<Boolean> = preferencesStore.volumeKeyForegroundAppFlow.stateIn(
        scope = scope,
        started = SharingStarted.Eagerly,
        initialValue = false,
    )

    val overlayAppearance: StateFlow<OverlayAppearanceConfig> = preferencesStore.overlayAppearanceFlow.stateIn(
        scope = scope,
        started = SharingStarted.Eagerly,
        initialValue = OverlayAppearanceConfig(),
    )

    val customScenes: StateFlow<List<VolumeScene>> = preferencesStore.customScenesFlow.stateIn(
        scope = scope,
        started = SharingStarted.Eagerly,
        initialValue = emptyList(),
    )

    val customSkins: StateFlow<List<CustomSliderSkin>> = preferencesStore.customSkinsFlow.stateIn(
        scope = scope,
        started = SharingStarted.Eagerly,
        initialValue = listOf(CustomSliderSkin(id = CustomSliderSkin.DEFAULT_SKIN_ID, name = "My Slider")),
    )

    val activeCustomSkinId: StateFlow<String> = preferencesStore.activeCustomSkinIdFlow.stateIn(
        scope = scope,
        started = SharingStarted.Eagerly,
        initialValue = CustomSliderSkin.DEFAULT_SKIN_ID,
    )

    fun activeCustomSkin(): CustomSliderSkin {
        val skins = customSkins.value
        val activeId = activeCustomSkinId.value
        return skins.firstOrNull { it.id == activeId }
            ?: skins.firstOrNull()
            ?: CustomSliderSkin(id = CustomSliderSkin.DEFAULT_SKIN_ID, name = "My Slider")
    }

    suspend fun selectCustomSkin(skinId: String) {
        if (customSkins.value.any { it.id == skinId }) {
            preferencesStore.setActiveCustomSkinId(skinId)
        }
    }

    suspend fun createCustomSkin(name: String, copyFromActive: Boolean): CustomSliderSkin {
        val current = activeCustomSkin()
        val newId = "skin_${System.currentTimeMillis()}"
        val trimmedName = name.trim().ifBlank { "DIY ${customSkins.value.size + 1}" }
        val baseConfig = if (copyFromActive) current.config else CustomSliderConfig()
        if (copyFromActive) {
            customSliderAssets.duplicateSkinAssets(current.id, newId)
        }
        val created = CustomSliderSkin(id = newId, name = trimmedName, config = baseConfig)
        preferencesStore.setCustomSkins(customSkins.value + created)
        preferencesStore.setActiveCustomSkinId(newId)
        return created
    }

    suspend fun deleteCustomSkin(skinId: String) {
        val skins = customSkins.value
        if (skins.size <= 1) return
        val remaining = skins.filterNot { it.id == skinId }
        if (remaining.isEmpty()) return
        customSliderAssets.deleteSkinAssets(skinId)
        preferencesStore.setCustomSkins(remaining)
        if (activeCustomSkinId.value == skinId) {
            preferencesStore.setActiveCustomSkinId(remaining.first().id)
        }
    }

    suspend fun renameCustomSkin(skinId: String, newName: String) {
        val trimmed = newName.trim().take(16)
        if (trimmed.isEmpty()) return
        val updated = customSkins.value.map { skin ->
            if (skin.id == skinId) skin.copy(name = trimmed) else skin
        }
        preferencesStore.setCustomSkins(updated)
    }

    suspend fun importCustomSkinFromRecipe(rawCode: String): CustomSliderSkin? {
        val (name, config) = CustomSliderCodec.decodeRecipe(rawCode) ?: return null
        val newId = "skin_${System.currentTimeMillis()}"
        val created = CustomSliderSkin(id = newId, name = name, config = config)
        preferencesStore.setCustomSkins(customSkins.value + created)
        preferencesStore.setActiveCustomSkinId(newId)
        return created
    }

    suspend fun setCustomSliderConfig(config: CustomSliderConfig) {
        val active = activeCustomSkin()
        val updatedList = customSkins.value.map { skin ->
            if (skin.id == active.id) skin.copy(config = config) else skin
        }
        preferencesStore.setCustomSkins(updatedList)
    }

    suspend fun importCustomSliderPhoto(uri: Uri): Boolean {
        val active = activeCustomSkin()
        val version = customSliderAssets.importPhotoFromUri(active.id, uri) ?: return false
        val updated = active.config.copy(
            photoEnabled = true,
            photoVersion = version,
        )
        setCustomSliderConfig(updated)
        return true
    }

    suspend fun clearCustomSliderPhoto() {
        val active = activeCustomSkin()
        customSliderAssets.clearPhoto(active.id)
        val updated = active.config.copy(
            photoEnabled = false,
            photoVersion = 0L,
        )
        setCustomSliderConfig(updated)
    }

    suspend fun saveCustomSliderDrawing(
        strokes: List<DrawingStroke>,
        keepExistingBase: Boolean,
    ): Boolean {
        val active = activeCustomSkin()
        val version = customSliderAssets.saveDrawingStrokes(active.id, strokes, keepExistingBase) ?: return false
        val updated = active.config.copy(
            drawingEnabled = true,
            drawingVersion = version,
        )
        setCustomSliderConfig(updated)
        return true
    }

    suspend fun clearCustomSliderDrawing() {
        val active = activeCustomSkin()
        customSliderAssets.clearDrawing(active.id)
        val updated = active.config.copy(
            drawingEnabled = false,
            drawingVersion = 0L,
        )
        setCustomSliderConfig(updated)
    }

    suspend fun importCustomThumbPhoto(uri: Uri): Boolean {
        val active = activeCustomSkin()
        val version = customSliderAssets.importThumbPhotoFromUri(active.id, uri) ?: return false
        val updated = active.config.copy(
            thumbStyle = CustomThumbStyle.PHOTO,
            thumbPhotoVersion = version,
        )
        setCustomSliderConfig(updated)
        return true
    }

    suspend fun clearCustomThumbPhoto() {
        val active = activeCustomSkin()
        customSliderAssets.clearThumbPhoto(active.id)
        val updated = active.config.copy(thumbPhotoVersion = 0L)
        setCustomSliderConfig(updated)
    }

    suspend fun saveCustomThumbDrawing(
        strokes: List<DrawingStroke>,
        keepExistingBase: Boolean,
    ): Boolean {
        val active = activeCustomSkin()
        val version = customSliderAssets.saveThumbDrawingStrokes(active.id, strokes, keepExistingBase) ?: return false
        val updated = active.config.copy(
            thumbStyle = CustomThumbStyle.DRAWING,
            thumbDrawingVersion = version,
        )
        setCustomSliderConfig(updated)
        return true
    }

    suspend fun clearCustomThumbDrawing() {
        val active = activeCustomSkin()
        customSliderAssets.clearThumbDrawing(active.id)
        val updated = active.config.copy(thumbDrawingVersion = 0L)
        setCustomSliderConfig(updated)
    }

    suspend fun resetCustomSliderConfig() {
        val active = activeCustomSkin()
        customSliderAssets.clearPhoto(active.id)
        customSliderAssets.clearDrawing(active.id)
        customSliderAssets.clearThumbPhoto(active.id)
        customSliderAssets.clearThumbDrawing(active.id)
        setCustomSliderConfig(CustomSliderConfig())
    }

    suspend fun loadCustomPhotoBitmap(skinId: String, version: Long): Bitmap? =
        customSliderAssets.loadPhotoBitmap(skinId, version)

    suspend fun loadCustomDrawingBitmap(skinId: String, version: Long): Bitmap? =
        customSliderAssets.loadDrawingBitmap(skinId, version)

    suspend fun loadCustomThumbPhotoBitmap(skinId: String, version: Long): Bitmap? =
        customSliderAssets.loadThumbPhotoBitmap(skinId, version)

    suspend fun loadCustomThumbDrawingBitmap(skinId: String, version: Long): Bitmap? =
        customSliderAssets.loadThumbDrawingBitmap(skinId, version)

    suspend fun setAppSliderStyleRef(packageName: String, styleRef: String?) {
        preferencesStore.upsertRule(packageName) { current ->
            current.copy(sliderStyleRef = styleRef?.takeIf { it.isNotBlank() })
        }
    }

    val autoCheckUpdates: StateFlow<Boolean> = preferencesStore.autoCheckUpdatesFlow.stateIn(
        scope = scope,
        started = SharingStarted.Eagerly,
        initialValue = true,
    )

    suspend fun getLastUpdateCheckMs(): Long = preferencesStore.lastUpdateCheckMsFlow.first()

    suspend fun getIgnoredUpdateVersion(): String = preferencesStore.ignoredUpdateVersionFlow.first()

    suspend fun setAutoCheckUpdates(enabled: Boolean) {
        preferencesStore.setAutoCheckUpdates(enabled)
    }

    suspend fun recordUpdateCheckedNow() {
        preferencesStore.setLastUpdateCheckMs(System.currentTimeMillis())
    }

    suspend fun setIgnoredUpdateVersion(versionName: String) {
        preferencesStore.setIgnoredUpdateVersion(versionName)
    }

    suspend fun setVolumeKeyOverlayEnabled(enabled: Boolean) {
        preferencesStore.setVolumeKeyOverlayEnabled(enabled)
    }

    suspend fun setVolumeKeyForegroundApp(enabled: Boolean) {
        preferencesStore.setVolumeKeyForegroundApp(enabled)
    }

    suspend fun setOverlayStyle(style: OverlaySliderStyle) {
        preferencesStore.setOverlayStyle(style)
    }

    suspend fun setOverlaySide(side: OverlayEdgeSide) {
        preferencesStore.setOverlaySide(side)
    }

    suspend fun setOverlayVerticalPercent(percent: Int) {
        preferencesStore.setOverlayVerticalPercent(percent)
    }

    suspend fun setExcludeFromRecents(exclude: Boolean) {
        preferencesStore.setExcludeFromRecents(exclude)
    }

    suspend fun setOverlayThemeMode(mode: OverlayThemeMode) {
        preferencesStore.setOverlayThemeMode(mode)
    }

    suspend fun setAppThemeMode(mode: AppThemeMode) {
        preferencesStore.setAppThemeMode(mode)
    }

    suspend fun setOverlayAccentPreset(preset: OverlayAccentPreset) {
        preferencesStore.setOverlayAccentPreset(preset)
    }

    suspend fun setUseAppIconAccent(enabled: Boolean) {
        preferencesStore.setUseAppIconAccent(enabled)
    }

    suspend fun setEnableHaptics(enabled: Boolean) {
        preferencesStore.setEnableHaptics(enabled)
    }

    suspend fun setOverlayAutoDismissMs(delayMs: Long) {
        preferencesStore.setOverlayAutoDismissMs(delayMs)
    }

    /**
     * Captures the current customized & active app rules (and optionally system Media volume)
     * as a reusable one-tap scene preset.
     */
    suspend fun saveCurrentAsScene(
        name: String,
        iconKey: SceneIconKey,
        includeMediaVolume: Boolean,
    ): VolumeScene {
        val installedByUid = _installedApps.value.groupBy { it.uid }
        val activePkgNames = activePlayers.value
            .groupBy { it.uid }
            .map { (uid, uidPlayers) ->
                val pid = uidPlayers.first().pid
                installedAppsLoader.resolvePrimaryPackageForUid(uid, installedByUid, pid).packageName
            }
            .toSet()

        val currentRules = effectiveRules.value
        val snapshotRules = LinkedHashMap<String, AppAudioRule>()
        // Include every active audio app (even if at 100%) plus all customized rules
        for (pkg in activePkgNames) {
            snapshotRules[pkg] = currentRules[pkg] ?: AppAudioRule(packageName = pkg)
        }
        for ((pkg, rule) in currentRules) {
            if (!rule.isDefault) {
                snapshotRules[pkg] = rule
            }
        }

        val mediaPct = if (includeMediaVolume) {
            systemStreams.value.firstOrNull { it.stream == SystemAudioStream.MEDIA }?.percent
        } else {
            null
        }

        val scene = VolumeScene(
            id = "scene_${System.currentTimeMillis()}",
            name = name.trim(),
            iconKey = iconKey,
            mediaVolumePercent = mediaPct,
            appRules = snapshotRules,
            isBuiltIn = false,
        )
        preferencesStore.upsertCustomScene(scene)
        return scene
    }

    suspend fun deleteCustomScene(sceneId: String) {
        preferencesStore.deleteCustomScene(sceneId)
    }

    /**
     * Applies a built-in or custom scene preset in one tap: adjusts Media volume, Ringer mode,
     * active app volumes/mute, and per-app saved rules + audio focus flags.
     */
    suspend fun applyScene(scene: VolumeScene) {
        scene.ringerMode?.let { systemVolumeController.setRingerMode(it) }
        scene.mediaVolumePercent?.let {
            systemVolumeController.setStreamVolumePercent(SystemAudioStream.MEDIA, it)
        }

        val installedByUid = _installedApps.value.groupBy { it.uid }
        val uidByPkg = _installedApps.value.associate { it.packageName to it.uid }
        val activeUidToPkg = activePlayers.value
            .groupBy { it.uid }
            .mapValues { (uid, uidPlayers) ->
                installedAppsLoader.resolvePrimaryPackageForUid(
                    uid = uid,
                    installedByUid = installedByUid,
                    pid = uidPlayers.first().pid,
                ).packageName
            }

        if (scene.muteAllActive) {
            for ((uid, pkg) in activeUidToPkg) {
                val updated = preferencesStore.upsertRule(pkg) { current ->
                    current.copy(isMuted = true)
                }
                pushRuleToShizuku(uid, updated)
            }
        }

        scene.activeAppVolumePercent?.let { targetPct ->
            for ((uid, pkg) in activeUidToPkg) {
                val updated = preferencesStore.upsertRule(pkg) { current ->
                    current.copy(volumePercent = targetPct.coerceIn(0, 100), isMuted = false)
                }
                pushRuleToShizuku(uid, updated)
            }
        }

        for ((pkg, savedRule) in scene.appRules) {
            val uid = uidByPkg[pkg]
                ?: activeUidToPkg.entries.firstOrNull { it.value == pkg }?.key
                ?: pkg.removePrefix("uid.").toIntOrNull()
            if (shizukuStatus.value.isReady) {
                val existingFocus = storedRules.value[pkg]?.ignoreAudioFocus ?: false
                if (savedRule.ignoreAudioFocus != existingFocus) {
                    shizukuBridge.setIgnoreAudioFocus(pkg, savedRule.ignoreAudioFocus, uid)
                }
            }
            val updated = preferencesStore.upsertRule(pkg) { current ->
                savedRule.copy(sliderStyleRef = current.sliderStyleRef)
            }
            if (uid != null) {
                pushRuleToShizuku(uid, updated)
            }
        }
    }

    suspend fun loadAppAccentColor(packageName: String): Int? =
        installedAppsLoader.loadAccentColor(packageName)

    fun cycleRingerMode() {
        systemVolumeController.cycleRingerMode()
    }

    fun hasWriteSecureSettings(): Boolean = shizukuBridge.hasWriteSecureSettingsPermission()

    suspend fun isVolumeKeyOverlayEnabledPersisted(): Boolean =
        preferencesStore.volumeKeyOverlayEnabledFlow.first()

    suspend fun enableAccessibilityViaShizuku(
        serviceComponent: ComponentName,
        restartIfAlreadyListed: Boolean,
    ): Boolean = shizukuBridge.enableAccessibilityServiceViaShizuku(
        serviceComponent = serviceComponent,
        restartIfAlreadyListed = restartIfAlreadyListed,
    )

    fun trimBackgroundMemory(clearAppInfoCache: Boolean) {
        installedAppsLoader.trimCaches(clearAppInfo = clearAppInfoCache)
        customSliderAssets.evictMemoryCache()
        if (clearAppInfoCache) {
            shizukuBridge.trimIdleProxies()
        }
    }

    /**
     * Effective rules = stored DataStore rules overlaid with any live in-flight slider drags.
     */
    val effectiveRules: StateFlow<Map<String, AppAudioRule>> = combine(
        storedRules,
        _liveVolumeOverrides,
    ) { saved, live ->
        if (live.isEmpty()) return@combine saved
        val merged = saved.toMutableMap()
        for ((pkg, percent) in live) {
            val base = merged[pkg] ?: AppAudioRule(packageName = pkg)
            merged[pkg] = base.copy(volumePercent = percent.coerceIn(0, 100), isMuted = false)
        }
        merged
    }.stateIn(
        scope = scope,
        started = SharingStarted.Eagerly,
        initialValue = emptyMap(),
    )

    init {
        refreshInstalledApps()
        observeShizukuConnectAndSyncRules()
    }

    @Volatile
    private var mainUiActive = false

    @Volatile
    private var overlayActive = false

    fun setMainUiActive(active: Boolean) {
        mainUiActive = active
        shizukuBridge.setActivePolling(mainUiActive || overlayActive)
    }

    fun setOverlayActive(active: Boolean) {
        overlayActive = active
        shizukuBridge.setActivePolling(mainUiActive || overlayActive)
    }

    fun startEngine() {
        shizukuBridge.start()
        systemVolumeController.startObserving()
        scope.launch {
            if (shizukuStatus.value.isReady) {
                shizukuBridge.refreshActivePlayers()
            }
        }
    }

    fun stopObservingSystemVolume(keepAliveForOverlay: Boolean = false) {
        if (!keepAliveForOverlay) {
            systemVolumeController.stopObserving()
        }
    }

    fun requestShizukuPermission() {
        shizukuBridge.requestPermission()
    }

    fun openShizuku(context: Context) {
        shizukuBridge.openShizukuOrDownload(context)
    }

    fun refreshAll(forceReconnect: Boolean = true) {
        shizukuBridge.refreshState(forceReconnect = forceReconnect)
        systemVolumeController.refresh()
        scope.launch {
            shizukuBridge.refreshActivePlayers()
            refreshInstalledAppsInternal(preferShizuku = shizukuStatus.value.isReady)
            syncAllStoredRulesToShizuku()
        }
    }

    fun refreshInstalledApps() {
        scope.launch {
            refreshInstalledAppsInternal(preferShizuku = shizukuStatus.value.isReady)
            if (shizukuStatus.value.isReady) {
                syncAllStoredRulesToShizuku()
            }
        }
    }

    private suspend fun refreshInstalledAppsInternal(preferShizuku: Boolean) {
        _isLoadingApps.value = true
        val apps = installedAppsLoader.loadInstalledApps(preferShizuku = preferShizuku)
        _installedApps.value = apps
        if (preferShizuku && apps.isNotEmpty()) {
            loadedAppsWithShizuku = true
        }
        _isLoadingApps.value = false
    }

    fun setSystemStreamVolume(stream: SystemAudioStream, index: Int) {
        systemVolumeController.setVolumeIndex(stream, index)
    }

    /**
     * Called continuously while dragging a slider: applies gain immediately via Shizuku without
     * committing every intermediate step to DataStore. Cancels any superseded in-flight preview
     * for the same package so IPC calls never arrive out of order.
     */
    fun previewAppVolume(packageName: String, uid: Int, percent: Int) {
        val clamped = percent.coerceIn(0, 100)
        _liveVolumeOverrides.update { it + (packageName to clamped) }
        if (lastSentPreviewPercent.put(packageName, clamped) == clamped) {
            return
        }
        val existing = storedRules.value[packageName]
        val linearGain = VolumeCurve.percentToLinearGain(clamped)
        pendingPreviewJobs.remove(packageName)?.cancel()
        pendingPreviewJobs[packageName] = scope.launch {
            shizukuBridge.setUidRule(
                uid = uid,
                linearGain = linearGain,
                muted = false,
                useDynamicsFallback = existing?.useDynamicsFallback ?: false,
            )
        }
    }

    /**
     * Adjusts an app's volume by a relative delta (e.g., +5% / -5%) for fine-tuning or
     * long-press foreground-app hardware volume-key mode.
     * Advances live override synchronously so rapid 90ms key repeats never drop steps,
     * sends Shizuku gain immediately, and debounces DataStore disk persistence.
     */
    fun stepAppVolume(packageName: String, uid: Int, deltaPercent: Int) {
        val livePercent = _liveVolumeOverrides.value[packageName]
        val basePercent = if (livePercent != null) {
            livePercent
        } else {
            val stored = storedRules.value[packageName]
            if (stored?.isMuted == true) 0 else (stored?.normalizedVolumePercent ?: 100)
        }
        val nextPercent = (basePercent + deltaPercent).coerceIn(0, 100)
        previewAppVolume(packageName, uid, nextPercent)
        pendingStepCommitJobs.remove(packageName)?.cancel()
        pendingStepCommitJobs[packageName] = scope.launch {
            delay(STEP_COMMIT_DEBOUNCE_MS)
            pendingStepCommitJobs.remove(packageName)
            commitAppVolume(packageName, uid, nextPercent)
        }
    }

    /**
     * Resolves an active audio player's UID for the given foreground package name, if currently active.
     */
    fun findActiveUidForPackage(packageName: String): Int? {
        val activeUids = activePlayers.value.map { it.uid }.toSet()
        if (activeUids.isEmpty()) return null

        val matchFromInstalled = _installedApps.value
            .firstOrNull { it.packageName == packageName && it.uid in activeUids }
        if (matchFromInstalled != null) return matchFromInstalled.uid

        val installedByUid = _installedApps.value.groupBy { it.uid }
        for (player in activePlayers.value) {
            val resolved = installedAppsLoader.resolvePrimaryPackageForUid(
                uid = player.uid,
                installedByUid = installedByUid,
                pid = player.pid,
            )
            if (resolved.packageName == packageName) return player.uid
        }
        return null
    }

    /**
     * Called on slider release (or direct button update): cancels any stale preview IPC,
     * persists the rule to DataStore, and syncs the final gain to Shizuku.
     */
    suspend fun commitAppVolume(packageName: String, uid: Int, percent: Int) {
        cancelPreviewFor(packageName)
        val clamped = percent.coerceIn(0, 100)
        val updated = preferencesStore.upsertRule(packageName) { current ->
            current.copy(volumePercent = clamped, isMuted = false)
        }
        _liveVolumeOverrides.update { it - packageName }
        pushRuleToShizuku(uid, updated)
    }

    suspend fun toggleMute(packageName: String, uid: Int) {
        cancelPreviewFor(packageName)
        _liveVolumeOverrides.update { it - packageName }
        val updated = preferencesStore.upsertRule(packageName) { current ->
            val nextMuted = !current.isMuted
            // If unmuting an app saved at 0%, bump to 50% so audio actually becomes audible
            val nextPercent = if (!nextMuted && current.normalizedVolumePercent == 0) {
                UNMUTE_FALLBACK_PERCENT
            } else {
                current.normalizedVolumePercent
            }
            current.copy(volumePercent = nextPercent, isMuted = nextMuted)
        }
        pushRuleToShizuku(uid, updated)
    }

    suspend fun toggleDynamicsFallback(packageName: String, uid: Int) {
        val updated = preferencesStore.upsertRule(packageName) { current ->
            current.copy(useDynamicsFallback = !current.useDynamicsFallback)
        }
        pushRuleToShizuku(uid, updated)
    }

    suspend fun setIgnoreAudioFocus(packageName: String, ignore: Boolean): Boolean {
        val knownUid = _installedApps.value.firstOrNull { it.packageName == packageName }?.uid
        val success = shizukuBridge.setIgnoreAudioFocus(packageName, ignore, knownUid)
        if (!success) return false
        preferencesStore.upsertRule(packageName) { current ->
            current.copy(ignoreAudioFocus = ignore)
        }
        return true
    }

    suspend fun resetSingleApp(packageName: String, uid: Int) {
        cancelPreviewFor(packageName)
        _liveVolumeOverrides.update { it - packageName }
        val current = storedRules.value[packageName]
        var keepFocusAudit = false
        if (current?.ignoreAudioFocus == true || packageName in focusModifiedPackages.value) {
            val reverted = shizukuBridge.setIgnoreAudioFocus(packageName, false, uid)
            if (!reverted) {
                keepFocusAudit = true
            }
        }
        preferencesStore.removeRule(packageName, keepFocusAudit = keepFocusAudit)
        shizukuBridge.removeUidRule(uid)
    }

    suspend fun resetAll(): ResetResult {
        pendingPreviewJobs.values.forEach { it.cancel() }
        pendingPreviewJobs.clear()
        pendingStepCommitJobs.values.forEach { it.cancel() }
        pendingStepCommitJobs.clear()
        lastSentPreviewPercent.clear()
        _liveVolumeOverrides.value = emptyMap()

        val savedRules = preferencesStore.rulesFlow.first()
        val modifiedFocusPkgs = buildSet {
            addAll(preferencesStore.focusModifiedPackagesFlow.first())
            savedRules.values.filter { it.ignoreAudioFocus }.forEach { add(it.packageName) }
        }

        val uidByPkg = _installedApps.value.associate { it.packageName to it.uid }
        val pendingFocus = LinkedHashSet<String>()
        var revertedCount = 0
        for (pkg in modifiedFocusPkgs) {
            if (shizukuBridge.setIgnoreAudioFocus(pkg, false, uidByPkg[pkg])) {
                revertedCount++
            } else {
                pendingFocus.add(pkg)
            }
        }
        shizukuBridge.clearAllRulesAndRestoreVolumes()
        preferencesStore.clearAll(remainingPendingFocusPackages = pendingFocus)
        return ResetResult(
            revertedFocusCount = revertedCount,
            pendingFocusCount = pendingFocus.size,
        )
    }

    private fun cancelPreviewFor(packageName: String) {
        pendingPreviewJobs.remove(packageName)?.cancel()
        pendingStepCommitJobs.remove(packageName)?.cancel()
        lastSentPreviewPercent.remove(packageName)
    }

    fun resolveAppForUid(
        uid: Int,
        installedByUid: Map<Int, List<InstalledAppInfo>>,
        pid: Int = -1,
    ): InstalledAppInfo =
        installedAppsLoader.resolvePrimaryPackageForUid(uid, installedByUid, pid)

    suspend fun loadAppIcon(packageName: String): Drawable? =
        installedAppsLoader.loadIcon(packageName)

    private fun observeShizukuConnectAndSyncRules() {
        scope.launch {
            shizukuStatus
                .map { it.isReady }
                .distinctUntilChanged()
                .collect { ready ->
                    if (ready) {
                        if (!loadedAppsWithShizuku) {
                            refreshInstalledAppsInternal(preferShizuku = true)
                        }
                        syncAllStoredRulesToShizuku()
                    }
                }
        }
    }

    private suspend fun syncAllStoredRulesToShizuku() {
        if (!shizukuStatus.value.isReady) return
        val rules = preferencesStore.rulesFlow.first()
        if (rules.isEmpty()) return

        val uidByPackage = _installedApps.value.associate { it.packageName to it.uid }
        for ((pkg, rule) in rules) {
            if (!rule.hasVolumeModification) continue
            val uid = uidByPackage[pkg]
                ?: pkg.removePrefix("uid.").toIntOrNull()
                ?: continue
            shizukuBridge.setUidRule(
                uid = uid,
                linearGain = VolumeCurve.percentToLinearGain(rule.normalizedVolumePercent),
                muted = rule.isMuted,
                useDynamicsFallback = rule.useDynamicsFallback,
            )
        }
    }

    private suspend fun pushRuleToShizuku(uid: Int, rule: AppAudioRule) {
        if (rule.hasVolumeModification) {
            shizukuBridge.setUidRule(
                uid = uid,
                linearGain = VolumeCurve.percentToLinearGain(rule.normalizedVolumePercent),
                muted = rule.isMuted,
                useDynamicsFallback = rule.useDynamicsFallback,
            )
        } else {
            shizukuBridge.removeUidRule(uid)
        }
    }

    companion object {
        private const val UNMUTE_FALLBACK_PERCENT = 50
        private const val STEP_COMMIT_DEBOUNCE_MS = 220L
    }
}
