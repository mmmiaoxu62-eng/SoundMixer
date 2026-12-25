package com.soundmixer.app.overlay

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.AccessibilityServiceInfo
import android.annotation.SuppressLint
import android.app.ActivityOptions
import android.app.KeyguardManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.res.Configuration
import android.graphics.PixelFormat
import android.media.AudioManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import android.provider.Settings
import android.util.Log
import android.view.ContextThemeWrapper
import android.view.Gravity
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.widget.FrameLayout
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.soundmixer.app.MainActivity
import com.soundmixer.app.R
import com.soundmixer.app.SoundMixerApp
import com.soundmixer.app.data.AppSliderStyleRef
import com.soundmixer.app.data.CustomSliderConfig
import com.soundmixer.app.data.CustomThumbStyle
import com.soundmixer.app.data.OverlayEdgeSide
import com.soundmixer.app.data.OverlaySliderStyle
import com.soundmixer.app.data.ResolvedAppSliderStyle
import com.soundmixer.app.ui.theme.SoundMixerTheme
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.lang.ref.WeakReference
import kotlin.math.roundToInt

/**
 * Optional AccessibilityService that pops up a Material 3 floating per-app volume mixer
 * when pressing hardware Volume Up / Volume Down keys.
 *
 * Dual-trigger architecture for maximum compatibility across stock Android & Chinese OEM ROMs:
 * 1) Primary: onKeyEvent() intercepts volume keys, adjusts volume quietly (hiding stock HUD),
 *    and shows our TYPE_ACCESSIBILITY_OVERLAY floating panel.
 * 2) Fallback: listens to VOLUME_CHANGED_ACTION so even if an OEM ROM or competing service
 *    prevents onKeyEvent() from receiving volume keys, hardware volume presses STILL show our panel.
 */
class VolumeKeyAccessibilityService : AccessibilityService() {

    private val mainHandler = Handler(Looper.getMainLooper())
    private var windowManager: WindowManager? = null
    private var audioManager: AudioManager? = null
    private var powerManager: PowerManager? = null
    private var keyguardManager: KeyguardManager? = null

    private var overlayContainer: FrameLayout? = null
    private var overlayLayoutParams: WindowManager.LayoutParams? = null
    private var overlayLifecycleOwner: OverlayLifecycleOwner? = null
    private var currentPillarCount: Int = 1
    private var isUserDragging = false
    private var volumeBroadcastRegistered = false
    private val overlayVisibleFlow = MutableStateFlow(false)

    @Volatile
    private var lastForegroundPackage: String? = null

    @Volatile
    private var lastKeyEventUptimeMs: Long = 0L

    @Volatile
    private var heldVolumeKeyCode: Int = 0

    @Volatile
    private var receivedNativeKeyRepeat: Boolean = false

    private var syntheticRepeatCount: Int = 0

    private val autoDismissRunnable = Runnable {
        if (!isUserDragging && heldVolumeKeyCode == 0) {
            hideOverlay()
        }
    }

    private val volumeKeyRepeatRunnable = object : Runnable {
        override fun run() {
            val code = heldVolumeKeyCode
            if (code == 0 || receivedNativeKeyRepeat) return
            if (syntheticRepeatCount >= MAX_SYNTHETIC_REPEAT_STEPS ||
                !app.mixerRepository.volumeKeyOverlayEnabled.value ||
                !shouldInterceptNow()
            ) {
                stopVolumeKeyRepeat()
                return
            }
            syntheticRepeatCount++
            performVolumeKeyStep(isRaise = code == KeyEvent.KEYCODE_VOLUME_UP)
            mainHandler.postDelayed(this, VOLUME_REPEAT_INTERVAL_MS)
        }
    }

    private val delayedLaunchDismissRunnable = Runnable {
        hideOverlay()
    }

    private val detachAfterExitRunnable = Runnable {
        detachOverlayImmediate()
    }

    /**
     * Fallback trigger when an OEM ROM or another accessibility service prevents onKeyEvent()
     * from receiving KEYCODE_VOLUME_UP/DOWN.
     */
    private val volumeFallbackReceiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context?, intent: Intent?) {
            if (intent?.action != ACTION_VOLUME_CHANGED) return
            if (!app.mixerRepository.volumeKeyOverlayEnabled.value) return
            if (!shouldInterceptNow()) return

            val newVal = intent.getIntExtra(EXTRA_VOLUME_STREAM_VALUE, -1)
            val prevVal = intent.getIntExtra(EXTRA_PREV_VOLUME_STREAM_VALUE, -1)
            if (newVal >= 0 && prevVal >= 0 && newVal == prevVal) return

            val now = SystemClock.uptimeMillis()
            // Ignore broadcasts caused by our own onKeyEvent or UI sliders
            if (now - lastKeyEventUptimeMs < INTERNAL_BROADCAST_GUARD_MS) return
            if (now - app.mixerRepository.systemVolumeController.lastInternalSetUptimeMs < INTERNAL_BROADCAST_GUARD_MS) {
                return
            }

            app.mixerRepository.systemVolumeController.refresh()
            app.mixerRepository.startEngine()
            mainHandler.post { showOrRefreshOverlay() }
        }
    }

    private val app: SoundMixerApp
        get() = application as SoundMixerApp

    override fun onCreate() {
        super.onCreate()
        initSystemServices()
    }

    private fun initSystemServices() {
        if (windowManager == null) windowManager = getSystemService(WindowManager::class.java)
        if (audioManager == null) audioManager = getSystemService(AudioManager::class.java)
        if (powerManager == null) powerManager = getSystemService(PowerManager::class.java)
        if (keyguardManager == null) keyguardManager = getSystemService(KeyguardManager::class.java)
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        initSystemServices()

        // Programmatically reinforce FLAG_REQUEST_FILTER_KEY_EVENTS for OEM ROMs that ignore XML-only flags
        runCatching {
            val info = serviceInfo ?: AccessibilityServiceInfo()
            info.flags = info.flags or
                AccessibilityServiceInfo.DEFAULT or
                AccessibilityServiceInfo.FLAG_REQUEST_FILTER_KEY_EVENTS
            serviceInfo = info
        }.onFailure {
            Log.w(TAG, "Failed to update serviceInfo flags: ${it.message}")
        }

        registerVolumeFallbackReceiver()
        activeInstance = WeakReference(this)
        _lastError.value = null
        _isRunning.value = true

        // Wake up Direct Shizuku Binder so remembered rules & active streams stay ready
        app.mixerRepository.startEngine()
    }

    private fun registerVolumeFallbackReceiver() {
        if (volumeBroadcastRegistered) return
        val filter = IntentFilter(ACTION_VOLUME_CHANGED)
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                registerReceiver(volumeFallbackReceiver, filter, Context.RECEIVER_EXPORTED)
            } else {
                @Suppress("UnspecifiedRegisterReceiverFlag")
                registerReceiver(volumeFallbackReceiver, filter)
            }
            volumeBroadcastRegistered = true
        }.onFailure {
            Log.w(TAG, "Failed to register fallback volume receiver: ${it.message}")
        }
    }

    private fun unregisterVolumeFallbackReceiver() {
        if (!volumeBroadcastRegistered) return
        runCatching { unregisterReceiver(volumeFallbackReceiver) }
        volumeBroadcastRegistered = false
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event?.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        val pkg = event.packageName?.toString() ?: return
        if (pkg.isBlank() ||
            pkg == packageName ||
            pkg == "com.android.systemui" ||
            pkg.contains("inputmethod", ignoreCase = true)
        ) {
            return
        }
        lastForegroundPackage = pkg
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        refreshOverlayPositionIfVisible()
    }

    override fun onInterrupt() {
        stopVolumeKeyRepeat()
        mainHandler.post { hideOverlay() }
    }

    override fun onKeyEvent(event: KeyEvent?): Boolean {
        if (event == null) return false
        val keyCode = event.keyCode
        if (keyCode != KeyEvent.KEYCODE_VOLUME_UP && keyCode != KeyEvent.KEYCODE_VOLUME_DOWN) {
            return false
        }

        if (!app.mixerRepository.volumeKeyOverlayEnabled.value) {
            stopVolumeKeyRepeat()
            return false
        }

        if (!shouldInterceptNow()) {
            stopVolumeKeyRepeat()
            return false
        }

        if (audioManager == null) return false

        if (event.action == KeyEvent.ACTION_DOWN) {
            val isRaise = keyCode == KeyEvent.KEYCODE_VOLUME_UP
            if (event.repeatCount == 0) {
                stopVolumeKeyRepeat()
                heldVolumeKeyCode = keyCode
                performVolumeKeyStep(isRaise)
                mainHandler.postDelayed(volumeKeyRepeatRunnable, VOLUME_REPEAT_INITIAL_DELAY_MS)
            } else {
                // Device/ROM delivers native key repeats — yield our synthetic timer so we never double-step
                receivedNativeKeyRepeat = true
                mainHandler.removeCallbacks(volumeKeyRepeatRunnable)
                performVolumeKeyStep(isRaise)
            }
            return true
        }

        if (event.action == KeyEvent.ACTION_UP) {
            lastKeyEventUptimeMs = SystemClock.uptimeMillis()
            if (heldVolumeKeyCode == keyCode || event.isCanceled) {
                stopVolumeKeyRepeat()
                scheduleAutoDismiss()
            }
            return true
        }

        return false
    }

    private fun performVolumeKeyStep(isRaise: Boolean) {
        val am = audioManager ?: return
        lastKeyEventUptimeMs = SystemClock.uptimeMillis()

        val handledByForegroundApp = tryAdjustForegroundApp(isRaise)
        if (!handledByForegroundApp) {
            val direction = if (isRaise) {
                AudioManager.ADJUST_RAISE
            } else {
                AudioManager.ADJUST_LOWER
            }
            runCatching {
                am.adjustSuggestedStreamVolume(
                    direction,
                    AudioManager.USE_DEFAULT_STREAM_TYPE,
                    0,
                )
            }
            app.mixerRepository.systemVolumeController.refresh()
        }
        app.mixerRepository.startEngine()

        mainHandler.post {
            showOrRefreshOverlay()
        }
    }

    private fun stopVolumeKeyRepeat() {
        heldVolumeKeyCode = 0
        receivedNativeKeyRepeat = false
        syntheticRepeatCount = 0
        mainHandler.removeCallbacks(volumeKeyRepeatRunnable)
    }

    private fun tryAdjustForegroundApp(isRaise: Boolean): Boolean {
        if (!app.mixerRepository.volumeKeyForegroundApp.value) return false
        if (!app.mixerRepository.shizukuStatus.value.isReady) return false
        val fgPkg = lastForegroundPackage ?: return false
        val activeUid = app.mixerRepository.findActiveUidForPackage(fgPkg) ?: return false
        val delta = if (isRaise) FOREGROUND_VOLUME_STEP_PERCENT else -FOREGROUND_VOLUME_STEP_PERCENT
        app.mixerRepository.stepAppVolume(fgPkg, activeUid, delta)
        return true
    }

    private fun shouldInterceptNow(): Boolean {
        initSystemServices()
        if (powerManager?.isInteractive == false) return false
        if (keyguardManager?.isKeyguardLocked == true) return false
        val mode = audioManager?.mode ?: AudioManager.MODE_NORMAL
        // Only yield on actual cellular calls or incoming ringing (not MODE_IN_COMMUNICATION,
        // which stays active for many Bluetooth/VoIP/game-mic scenarios)
        if (mode == AudioManager.MODE_IN_CALL || mode == AudioManager.MODE_RINGTONE) {
            return false
        }
        return true
    }

    @SuppressLint("ClickableViewAccessibility")
    internal fun showOrRefreshOverlay(startExpanded: Boolean = false) {
        initSystemServices()
        mainHandler.removeCallbacks(delayedLaunchDismissRunnable)
        mainHandler.removeCallbacks(detachAfterExitRunnable)
        scheduleAutoDismiss()
        if (overlayContainer != null) {
            if (!overlayVisibleFlow.value && startExpanded) {
                detachOverlayImmediate()
            } else {
                overlayVisibleFlow.value = true
                return
            }
        }

        val wm = windowManager ?: run {
            _lastError.value = "WindowManager unavailable"
            return
        }

        val showAppsInitially = startExpanded || app.mixerRepository.volumeKeyForegroundApp.value
        val initialAppsCount = if (showAppsInitially && app.mixerRepository.shizukuStatus.value.isReady) {
            app.mixerRepository.activePlayers.value.map { it.uid }.distinct().size
        } else {
            0
        }
        val initialExtraStreams = if (startExpanded) 3 else 0
        currentPillarCount = (1 + initialAppsCount + initialExtraStreams).coerceIn(1, MAX_VISIBLE_PILLARS)
        val overlayWidthPx = computeOverlayWidthPx(currentPillarCount)
        val overlayFlags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
            WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN

        val primaryType = WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY
        val added = tryAttachOverlay(wm, primaryType, overlayWidthPx, overlayFlags, startExpanded)
        if (!added && Settings.canDrawOverlays(this)) {
            Log.w(TAG, "Retrying overlay with TYPE_APPLICATION_OVERLAY fallback")
            tryAttachOverlay(
                wm,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                overlayWidthPx,
                overlayFlags,
                startExpanded,
            )
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun tryAttachOverlay(
        wm: WindowManager,
        windowType: Int,
        widthPx: Int,
        flags: Int,
        startExpanded: Boolean,
    ): Boolean {
        var owner: OverlayLifecycleOwner? = null
        var container: FrameLayout? = null
        return runCatching {
            val lifecycleOwner = OverlayLifecycleOwner().apply { onCreateAndResume() }
            owner = lifecycleOwner

            val themedContext = ContextThemeWrapper(this, R.style.Theme_SoundMixer)

            val root = object : FrameLayout(themedContext) {
                override fun dispatchTouchEvent(event: MotionEvent?): Boolean {
                    if (event?.action == MotionEvent.ACTION_OUTSIDE) {
                        hideOverlay()
                        return true
                    }
                    return super.dispatchTouchEvent(event)
                }
            }.apply {
                setBackgroundColor(android.graphics.Color.TRANSPARENT)
            }
            container = root

            root.setViewTreeLifecycleOwner(lifecycleOwner)
            root.setViewTreeSavedStateRegistryOwner(lifecycleOwner)
            root.setViewTreeViewModelStoreOwner(lifecycleOwner)

            val composeView = ComposeView(themedContext).apply {
                setBackgroundColor(android.graphics.Color.TRANSPARENT)
                setViewTreeLifecycleOwner(lifecycleOwner)
                setViewTreeSavedStateRegistryOwner(lifecycleOwner)
                setViewTreeViewModelStoreOwner(lifecycleOwner)
                setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindow)
                setContent {
                    val appearance by app.mixerRepository.overlayAppearance.collectAsState()
                    val darkTheme = resolveOverlayDarkTheme(appearance.themeMode)
                    SoundMixerTheme(darkTheme = darkTheme) {
                        FloatingMixerOverlayContent(
                            repository = app.mixerRepository,
                            overlayVisibleFlow = overlayVisibleFlow,
                            initialExpanded = startExpanded,
                            onPillarCountChanged = { pillarCount ->
                                updateOverlayWidthForPillars(pillarCount)
                            },
                            onUserInteraction = { scheduleAutoDismiss() },
                            onDraggingChanged = { dragging ->
                                isUserDragging = dragging
                                if (dragging) {
                                    mainHandler.removeCallbacks(autoDismissRunnable)
                                } else {
                                    scheduleAutoDismiss()
                                }
                            },
                            onOpenMainApp = { launchMainActivityReliably() },
                            onDismiss = { hideOverlay() },
                        )
                    }
                }
            }

            root.addView(
                composeView,
                FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.WRAP_CONTENT,
                ),
            )

            val params = WindowManager.LayoutParams(
                widthPx,
                WindowManager.LayoutParams.WRAP_CONTENT,
                windowType,
                flags,
                PixelFormat.TRANSLUCENT,
            ).apply {
                applyAppearancePosition(this)
            }

            wm.addView(root, params)
            overlayContainer = root
            overlayLayoutParams = params
            overlayLifecycleOwner = lifecycleOwner
            overlayVisibleFlow.value = true
            _lastError.value = null
            app.mixerRepository.setOverlayActive(true)
            true
        }.onFailure { err ->
            Log.e(TAG, "Failed to display overlay (type=$windowType)", err)
            _lastError.value = "${err.javaClass.simpleName}: ${err.message ?: "unknown"}"
            container?.let { runCatching { wm.removeViewImmediate(it) } }
            owner?.onDestroy()
        }.getOrDefault(false)
    }

    private fun applyAppearancePosition(params: WindowManager.LayoutParams) {
        val appearance = app.mixerRepository.overlayAppearance.value
        val horizontalGravity = if (appearance.side == OverlayEdgeSide.LEFT) {
            Gravity.START
        } else {
            Gravity.END
        }
        params.gravity = horizontalGravity or Gravity.CENTER_VERTICAL
        val screenHeight = resources.displayMetrics.heightPixels
        val offsetFraction = (appearance.clampedVerticalPercent - 50) / 100f
        params.y = (screenHeight * offsetFraction * 0.65f).roundToInt()
    }

    private fun refreshOverlayPositionIfVisible() {
        val container = overlayContainer ?: return
        val params = overlayLayoutParams ?: return
        val wm = windowManager ?: return
        applyAppearancePosition(params)
        runCatching { wm.updateViewLayout(container, params) }
    }

    private fun launchMainActivityReliably() {
        val intent = Intent(this, MainActivity::class.java).apply {
            addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP,
            )
        }
        val optionsBundle = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            ActivityOptions.makeBasic()
                .setPendingIntentBackgroundActivityStartMode(
                    ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED,
                )
                .toBundle()
        } else {
            null
        }

        val sent = runCatching {
            val pendingIntent = PendingIntent.getActivity(
                this,
                OPEN_MAIN_REQUEST_CODE,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            pendingIntent.send(this, 0, null, null, null, null, optionsBundle)
            true
        }.onFailure {
            Log.w(TAG, "PendingIntent launch failed, falling back to startActivity: ${it.message}")
        }.getOrDefault(false)

        if (!sent) {
            runCatching { startActivity(intent) }
        }
        // Delay dismissal briefly so Android sees our visible window token while approving BAL
        mainHandler.removeCallbacks(delayedLaunchDismissRunnable)
        mainHandler.postDelayed(delayedLaunchDismissRunnable, 180L)
    }

    private fun computeOverlayWidthPx(pillarCount: Int): Int {
        val clamped = pillarCount.coerceIn(1, MAX_VISIBLE_PILLARS)
        val repo = app.mixerRepository
        val skinsById = repo.customSkins.value.associateBy { it.id }
        var pillarWidth = PILLAR_WIDTH_DP
        fun considerConfig(cfg: CustomSliderConfig) {
            pillarWidth = maxOf(pillarWidth, cfg.clampedWidthDp + 10)
            if (cfg.effectiveThumbStyle != CustomThumbStyle.NONE) {
                pillarWidth = maxOf(pillarWidth, cfg.clampedThumbSizeDp + 12)
            }
        }
        if (repo.overlayAppearance.value.style == OverlaySliderStyle.CUSTOM) {
            considerConfig(repo.activeCustomSkin().config)
        }
        if (clamped > 1) {
            for (rule in repo.storedRules.value.values) {
                val parsed = AppSliderStyleRef.parse(rule.sliderStyleRef)
                if (parsed is ResolvedAppSliderStyle.CustomSkin) {
                    considerConfig((skinsById[parsed.skinId] ?: repo.activeCustomSkin()).config)
                }
            }
        }
        // Outer horizontal padding (18dp) + pillars + spacing (10dp each)
        val rawWidthDp = 18f + clamped * pillarWidth + (clamped - 1) * 10f
        val widthDp = if (clamped >= 2) rawWidthDp.coerceAtLeast(172f) else rawWidthDp
        return (widthDp * resources.displayMetrics.density).roundToInt()
    }

    private fun updateOverlayWidthForPillars(pillarCount: Int) {
        val clamped = pillarCount.coerceIn(1, MAX_VISIBLE_PILLARS)
        if (clamped == currentPillarCount) return
        currentPillarCount = clamped
        val container = overlayContainer ?: return
        val params = overlayLayoutParams ?: return
        val wm = windowManager ?: return
        params.width = computeOverlayWidthPx(clamped)
        runCatching { wm.updateViewLayout(container, params) }
    }

    private fun scheduleAutoDismiss() {
        mainHandler.removeCallbacks(autoDismissRunnable)
        if (!isUserDragging) {
            val delayMs = app.mixerRepository.overlayAppearance.value.clampedAutoDismissMs
            mainHandler.postDelayed(autoDismissRunnable, delayMs)
        }
    }

    private fun hideOverlay(immediate: Boolean = false) {
        mainHandler.removeCallbacks(autoDismissRunnable)
        mainHandler.removeCallbacks(delayedLaunchDismissRunnable)
        isUserDragging = false
        if (overlayContainer == null) return
        if (immediate) {
            mainHandler.removeCallbacks(detachAfterExitRunnable)
            detachOverlayImmediate()
            return
        }
        // Prevent repeated outside taps during exit from resetting the detach timer
        if (!overlayVisibleFlow.value) return
        overlayVisibleFlow.value = false
        mainHandler.removeCallbacks(detachAfterExitRunnable)
        mainHandler.postDelayed(detachAfterExitRunnable, EXIT_ANIM_DURATION_MS)
    }

    private fun detachOverlayImmediate() {
        overlayVisibleFlow.value = false
        val container = overlayContainer
        overlayContainer = null
        overlayLayoutParams = null
        if (container != null) {
            runCatching { windowManager?.removeViewImmediate(container) }
        }
        overlayLifecycleOwner?.onDestroy()
        overlayLifecycleOwner = null
        app.mixerRepository.setOverlayActive(false)
        // Release icon Drawables immediately when the overlay closes to keep background RAM minimal
        app.mixerRepository.trimBackgroundMemory(clearAppInfoCache = false)
    }

    override fun onUnbind(intent: Intent?): Boolean {
        stopVolumeKeyRepeat()
        unregisterVolumeFallbackReceiver()
        mainHandler.post { hideOverlay(immediate = true) }
        activeInstance = null
        _isRunning.value = false
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        stopVolumeKeyRepeat()
        unregisterVolumeFallbackReceiver()
        hideOverlay(immediate = true)
        activeInstance = null
        _isRunning.value = false
        super.onDestroy()
    }

    companion object {
        private const val TAG = "VolumeKeyOverlaySvc"
        private const val EXIT_ANIM_DURATION_MS = 210L
        private const val INTERNAL_BROADCAST_GUARD_MS = 450L
        private const val VOLUME_REPEAT_INITIAL_DELAY_MS = 360L
        private const val VOLUME_REPEAT_INTERVAL_MS = 90L
        private const val MAX_SYNTHETIC_REPEAT_STEPS = 45
        private const val FOREGROUND_VOLUME_STEP_PERCENT = 5
        private const val MAX_VISIBLE_PILLARS = 4
        private const val OPEN_MAIN_REQUEST_CODE = 10422
        private const val ACTION_VOLUME_CHANGED = "android.media.VOLUME_CHANGED_ACTION"
        private const val EXTRA_VOLUME_STREAM_VALUE = "android.media.EXTRA_VOLUME_STREAM_VALUE"
        private const val EXTRA_PREV_VOLUME_STREAM_VALUE = "android.media.EXTRA_PREV_VOLUME_STREAM_VALUE"

        @Volatile
        private var activeInstance: WeakReference<VolumeKeyAccessibilityService>? = null

        private val _isRunning = MutableStateFlow(false)
        val isRunning: StateFlow<Boolean> = _isRunning.asStateFlow()

        private val _lastError = MutableStateFlow<String?>(null)
        val lastError: StateFlow<String?> = _lastError.asStateFlow()

        /**
         * Lets the user preview/verify the floating mixer overlay in 1 tap from the Guide sheet.
         */
        fun triggerTestOverlay(): Boolean {
            val svc = activeInstance?.get() ?: return false
            svc.app.mixerRepository.systemVolumeController.refresh()
            svc.app.mixerRepository.startEngine()
            svc.mainHandler.post {
                svc.refreshOverlayPositionIfVisible()
                svc.showOrRefreshOverlay()
            }
            return true
        }

        fun updatePositionIfVisible() {
            val svc = activeInstance?.get() ?: return
            svc.mainHandler.post { svc.refreshOverlayPositionIfVisible() }
        }

        fun hideOverlayIfVisible() {
            val svc = activeInstance?.get() ?: return
            svc.mainHandler.post { svc.hideOverlay() }
        }

        /**
         * Collapses the Quick Settings shade on Android 12+ and immediately pops up the
         * vertical floating mixer over whatever app/game is currently open.
         */
        fun triggerOverlayFromQuickSettings(): Boolean {
            val svc = activeInstance?.get() ?: return false
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                runCatching {
                    svc.performGlobalAction(GLOBAL_ACTION_DISMISS_NOTIFICATION_SHADE)
                }
            }
            svc.app.mixerRepository.systemVolumeController.refresh()
            svc.app.mixerRepository.startEngine()
            svc.mainHandler.postDelayed({ svc.showOrRefreshOverlay(startExpanded = true) }, 180L)
            return true
        }

        fun isEnabledInSettings(context: Context): Boolean {
            val enabledServices = Settings.Secure.getString(
                context.contentResolver,
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
            ) ?: return false
            val expected = ComponentName(context, VolumeKeyAccessibilityService::class.java)
            val flatShort = expected.flattenToShortString()
            val flatFull = expected.flattenToString()
            return enabledServices.split(':').any { entry ->
                entry.equals(flatShort, ignoreCase = true) || entry.equals(flatFull, ignoreCase = true)
            }
        }

        fun openAccessibilitySettings(context: Context) {
            val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            runCatching { context.startActivity(intent) }
        }
    }
}
