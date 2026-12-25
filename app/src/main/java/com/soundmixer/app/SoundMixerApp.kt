package com.soundmixer.app

import android.app.Application
import android.content.ComponentCallbacks2
import com.soundmixer.app.audio.AudioPlaybackReflect
import com.soundmixer.app.audio.SystemVolumeController
import com.soundmixer.app.data.CustomSliderAssets
import com.soundmixer.app.data.InstalledAppsLoader
import com.soundmixer.app.data.MixerPreferencesStore
import com.soundmixer.app.data.MixerRepository
import com.soundmixer.app.shizuku.ShizukuBridge
import com.soundmixer.app.update.GitHubUpdateManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class SoundMixerApp : Application() {

    lateinit var shizukuBridge: ShizukuBridge
        private set
    lateinit var systemVolumeController: SystemVolumeController
        private set
    lateinit var mixerRepository: MixerRepository
        private set

    override fun onCreate() {
        super.onCreate()
        AudioPlaybackReflect.ensureHiddenApiBypass()

        shizukuBridge = ShizukuBridge(this)
        systemVolumeController = SystemVolumeController(this)
        val preferencesStore = MixerPreferencesStore(this)
        val customSliderAssets = CustomSliderAssets(this)
        val installedAppsLoader = InstalledAppsLoader(
            context = this,
            shizukuAppsProvider = shizukuBridge::getInstalledApplicationsViaShizuku,
            shizukuLauncherProvider = shizukuBridge::getLauncherPackagesViaShizuku,
        )

        mixerRepository = MixerRepository(
            shizukuBridge = shizukuBridge,
            systemVolumeController = systemVolumeController,
            preferencesStore = preferencesStore,
            installedAppsLoader = installedAppsLoader,
            customSliderAssets = customSliderAssets,
        )

        // Clean any previously downloaded update APK from cache off the main thread
        CoroutineScope(Dispatchers.IO).launch {
            GitHubUpdateManager.cleanupOldUpdateApks(this@SoundMixerApp)
        }
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (::mixerRepository.isInitialized) {
            val aggressive = level >= ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN
            mixerRepository.trimBackgroundMemory(clearAppInfoCache = aggressive)
        }
    }

    override fun onLowMemory() {
        super.onLowMemory()
        if (::mixerRepository.isInitialized) {
            mixerRepository.trimBackgroundMemory(clearAppInfoCache = true)
        }
    }
}
