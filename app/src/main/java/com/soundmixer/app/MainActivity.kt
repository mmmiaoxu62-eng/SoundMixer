package com.soundmixer.app

import android.app.ActivityManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.lifecycle.lifecycleScope
import com.soundmixer.app.overlay.VolumeKeyAccessibilityService
import com.soundmixer.app.ui.MixerViewModel
import com.soundmixer.app.ui.screens.MixerMainScreen
import com.soundmixer.app.ui.theme.SoundMixerTheme
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private val app: SoundMixerApp
        get() = application as SoundMixerApp

    private val viewModel: MixerViewModel by viewModels {
        MixerViewModel.Factory(app.mixerRepository)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        lifecycleScope.launch {
            app.mixerRepository.overlayAppearance
                .map { it.excludeFromRecents }
                .distinctUntilChanged()
                .collect { exclude -> applyExcludeFromRecents(exclude) }
        }

        setContent {
            SoundMixerTheme {
                MixerMainScreen(viewModel = viewModel)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        app.mixerRepository.startEngine()
        app.mixerRepository.setMainUiActive(true)
        viewModel.onRefreshAccessibilityStatus(this)
        applyExcludeFromRecents(app.mixerRepository.overlayAppearance.value.excludeFromRecents)
    }

    override fun onPause() {
        super.onPause()
        app.mixerRepository.setMainUiActive(false)
        app.mixerRepository.stopObservingSystemVolume(
            keepAliveForOverlay = VolumeKeyAccessibilityService.isRunning.value,
        )
    }

    override fun onStop() {
        super.onStop()
        // Immediately drop cached app icons when leaving the main UI to keep background RAM tiny
        app.mixerRepository.trimBackgroundMemory(clearAppInfoCache = false)
    }

    private fun applyExcludeFromRecents(exclude: Boolean) {
        runCatching {
            val am = getSystemService(ActivityManager::class.java)
            am?.appTasks?.forEach { task ->
                task.setExcludeFromRecents(exclude)
            }
        }
    }
}
