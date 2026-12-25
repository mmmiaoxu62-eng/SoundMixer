package com.soundmixer.app.shizuku

import android.Manifest
import android.annotation.SuppressLint
import android.app.AppOpsManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.content.pm.ResolveInfo
import android.media.AudioManager
import android.media.AudioPlaybackConfiguration
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.os.IBinder
import android.os.Process
import android.provider.Settings
import android.util.Log
import com.soundmixer.app.ActivePlayerDto
import com.soundmixer.app.audio.AudioPlaybackReflect
import com.soundmixer.app.audio.DynamicsFallbackController
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import rikka.shizuku.Shizuku
import rikka.shizuku.ShizukuBinderWrapper
import rikka.shizuku.SystemServiceHelper
import java.lang.reflect.Method
import java.util.concurrent.ConcurrentHashMap

/**
 * Direct Shizuku Binder bridge using ShizukuBinderWrapper + SystemServiceHelper.
 *
 * Unlike Shizuku UserService (which forks a separate app_process and frequently hits OEM
 * LoadedApk/timeout issues on Android 14–16), this talks directly to system_server's
 * IAudioService and IAppOpsService over the already-running Shizuku binder in < 5ms.
 *
 * Combines Android's public AudioManager.AudioPlaybackCallback (0ms event trigger) with a
 * lightweight periodic heartbeat to keep active player states and saved volume rules in sync.
 */
@SuppressLint("PrivateApi")
class ShizukuBridge(private val context: Context) {

    private data class UidRule(
        val linearGain: Float,
        val muted: Boolean,
        val useDynamicsFallback: Boolean,
    ) {
        val effectiveGain: Float
            get() = if (muted) 0f else linearGain.coerceIn(0f, 1f)
    }

    private data class AppliedPlayerState(
        val gain: Float,
        val playerState: Int,
        val fallbackUsed: Boolean,
    )

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val audioManager = context.getSystemService(AudioManager::class.java)
    private val refreshMutex = Mutex()
    private val dynamicsFallback = DynamicsFallbackController()

    private val _status = MutableStateFlow<ShizukuStatus>(ShizukuStatus.NotRunning)
    val status: StateFlow<ShizukuStatus> = _status.asStateFlow()

    private val _activePlayers = MutableStateFlow<List<ActivePlayerDto>>(emptyList())
    val activePlayers: StateFlow<List<ActivePlayerDto>> = _activePlayers.asStateFlow()

    private val rulesByUid = ConcurrentHashMap<Int, UidRule>()
    private val lastAppliedByPiid = ConcurrentHashMap<Int, AppliedPlayerState>()

    @Volatile
    private var iAudioService: Any? = null

    @Volatile
    private var mGetActivePlaybackConfigurations: Method? = null

    @Volatile
    private var iAppOpsService: Any? = null

    @Volatile
    private var mAppOpsSetMode: Method? = null

    @Volatile
    private var mAppOpsCheckOperation: Method? = null

    @Volatile
    private var iPackageManager: Any? = null

    @Volatile
    private var listenersRegistered = false

    @Volatile
    private var playbackTriggerRegistered = false

    @Volatile
    private var activePollingRequested = false

    private var callbackThread: HandlerThread? = null
    private var connectJob: Job? = null
    private var heartbeatJob: Job? = null
    private var triggerRefreshJob: Job? = null

    private val playbackTriggerCallback = object : AudioManager.AudioPlaybackCallback() {
        override fun onPlaybackConfigChanged(configs: MutableList<AudioPlaybackConfiguration>) {
            if (_status.value.isReady) {
                scheduleTriggeredRefresh()
            }
        }
    }

    private val binderReceivedListener = Shizuku.OnBinderReceivedListener {
        refreshState()
    }

    private val binderDeadListener = Shizuku.OnBinderDeadListener {
        teardownConnection()
        _status.value = if (isShizukuInstalled()) {
            ShizukuStatus.NotRunning
        } else {
            ShizukuStatus.NotInstalled
        }
    }

    private val permissionResultListener =
        Shizuku.OnRequestPermissionResultListener { requestCode, grantResult ->
            if (requestCode == SHIZUKU_PERMISSION_REQUEST_CODE) {
                if (grantResult == PackageManager.PERMISSION_GRANTED) {
                    connectDirectBinders()
                } else {
                    _status.value = ShizukuStatus.PermissionRequired
                }
            }
        }

    fun start() {
        AudioPlaybackReflect.ensureHiddenApiBypass()
        if (!listenersRegistered) {
            Shizuku.addBinderReceivedListenerSticky(binderReceivedListener)
            Shizuku.addBinderDeadListener(binderDeadListener)
            Shizuku.addRequestPermissionResultListener(permissionResultListener)
            listenersRegistered = true
        }
        refreshState()
    }

    fun refreshState(forceReconnect: Boolean = false) {
        if (!Shizuku.pingBinder()) {
            teardownConnection()
            _status.value = if (isShizukuInstalled()) {
                ShizukuStatus.NotRunning
            } else {
                ShizukuStatus.NotInstalled
            }
            return
        }

        val granted = runCatching {
            !Shizuku.isPreV11() && Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
        }.getOrDefault(false)

        if (!granted) {
            teardownConnection()
            _status.value = ShizukuStatus.PermissionRequired
            return
        }

        if (!forceReconnect && _status.value.isReady && iAudioService != null) {
            scope.launch { refreshActivePlayers() }
            return
        }

        connectDirectBinders()
    }

    fun requestPermission() {
        if (!Shizuku.pingBinder()) {
            refreshState()
            return
        }
        if (Shizuku.isPreV11()) {
            _status.value = ShizukuStatus.Error("Shizuku v11+ required")
            return
        }
        if (Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED) {
            connectDirectBinders()
        } else {
            Shizuku.requestPermission(SHIZUKU_PERMISSION_REQUEST_CODE)
        }
    }

    private fun connectDirectBinders() {
        _status.value = ShizukuStatus.Connecting
        connectJob?.cancel()
        connectJob = scope.launch {
            runCatching {
                AudioPlaybackReflect.ensureHiddenApiBypass()

                val rawAudioBinder = SystemServiceHelper.getSystemService(Context.AUDIO_SERVICE)
                    ?: error("Audio system service unavailable")
                val wrappedAudioBinder = ShizukuBinderWrapper(rawAudioBinder)
                val audioStubClass = Class.forName("android.media.IAudioService\$Stub")
                val asInterface = audioStubClass.getMethod("asInterface", IBinder::class.java)
                val audioSvc = asInterface.invoke(null, wrappedAudioBinder)
                    ?: error("Failed to obtain IAudioService proxy")
                val getActiveMethod = audioSvc.javaClass
                    .getMethod("getActivePlaybackConfigurations")
                    .apply { isAccessible = true }

                iAudioService = audioSvc
                mGetActivePlaybackConfigurations = getActiveMethod
                // Reset lazily initialized AppOps & Package proxies so they rebind cleanly if Shizuku restarted
                iAppOpsService = null
                mAppOpsSetMode = null
                mAppOpsCheckOperation = null
                iPackageManager = null

                // Verify the privileged binder call works immediately
                val initialConfigs = fetchPrivilegedConfigs()
                val shizukuUid = runCatching { Shizuku.getUid() }.getOrDefault(2000)

                startPlaybackObservation()
                processConfigs(initialConfigs, forceApplyAll = true)
                _status.value = ShizukuStatus.Connected(shizukuUid)
            }.onFailure { err ->
                Log.e(TAG, "Direct Shizuku binder initialization failed", err)
                teardownConnection()
                val detail = err.cause?.message ?: err.message ?: err.javaClass.simpleName
                _status.value = ShizukuStatus.Error(detail)
            }
        }
    }

    fun setActivePolling(enabled: Boolean) {
        activePollingRequested = enabled
        if (enabled && _status.value.isReady) {
            ensureHeartbeatRunning()
            scope.launch { refreshActivePlayers() }
        } else if (!enabled) {
            heartbeatJob?.cancel()
            heartbeatJob = null
        }
    }

    private fun startPlaybackObservation() {
        if (!playbackTriggerRegistered) {
            runCatching {
                val thread = HandlerThread("SoundMixerPlaybackTrigger").apply { start() }
                callbackThread = thread
                audioManager.registerAudioPlaybackCallback(
                    playbackTriggerCallback,
                    Handler(thread.looper),
                )
                playbackTriggerRegistered = true
            }.onFailure {
                Log.w(TAG, "Could not register local AudioPlaybackCallback: ${it.message}")
            }
        }

        if (activePollingRequested) {
            ensureHeartbeatRunning()
        }
    }

    private fun ensureHeartbeatRunning() {
        if (heartbeatJob?.isActive == true) return
        heartbeatJob = scope.launch {
            while (isActive && activePollingRequested) {
                delay(HEARTBEAT_INTERVAL_MS)
                if (_status.value.isReady && Shizuku.pingBinder()) {
                    refreshActivePlayers()
                }
            }
        }
    }

    private fun scheduleTriggeredRefresh() {
        triggerRefreshJob?.cancel()
        triggerRefreshJob = scope.launch {
            delay(CALLBACK_DEBOUNCE_MS)
            refreshActivePlayers()
        }
    }

    private fun teardownConnection() {
        connectJob?.cancel()
        connectJob = null
        heartbeatJob?.cancel()
        heartbeatJob = null
        triggerRefreshJob?.cancel()
        triggerRefreshJob = null
        if (playbackTriggerRegistered) {
            runCatching { audioManager.unregisterAudioPlaybackCallback(playbackTriggerCallback) }
            playbackTriggerRegistered = false
        }
        callbackThread?.quitSafely()
        callbackThread = null
        iAudioService = null
        mGetActivePlaybackConfigurations = null
        iAppOpsService = null
        mAppOpsSetMode = null
        mAppOpsCheckOperation = null
        iPackageManager = null
        lastAppliedByPiid.clear()
        dynamicsFallback.releaseAll()
        _activePlayers.value = emptyList()
    }

    fun isShizukuInstalled(): Boolean {
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.getPackageInfo(
                    SHIZUKU_PACKAGE,
                    PackageManager.PackageInfoFlags.of(0L),
                )
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.getPackageInfo(SHIZUKU_PACKAGE, 0)
            }
            true
        }.getOrDefault(false)
    }

    fun openShizukuOrDownload(activityContext: Context) {
        val launchIntent = activityContext.packageManager.getLaunchIntentForPackage(SHIZUKU_PACKAGE)
        if (launchIntent != null) {
            launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            runCatching { activityContext.startActivity(launchIntent) }
            return
        }
        val webIntent = Intent(Intent.ACTION_VIEW, Uri.parse("https://shizuku.rikka.app/download/"))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { activityContext.startActivity(webIntent) }
    }

    suspend fun refreshActivePlayers() = withContext(Dispatchers.IO) {
        if (iAudioService == null) return@withContext
        refreshMutex.withLock {
            runCatching {
                val configs = fetchPrivilegedConfigs()
                processConfigs(configs, forceApplyAll = false)
            }.onFailure { err ->
                handleIpcFailure(err)
            }
        }
    }

    suspend fun setUidRule(
        uid: Int,
        linearGain: Float,
        muted: Boolean,
        useDynamicsFallback: Boolean,
    ): Boolean = withContext(Dispatchers.IO) {
        val rule = UidRule(
            linearGain = linearGain.coerceIn(0f, 1f),
            muted = muted,
            useDynamicsFallback = useDynamicsFallback,
        )
        rulesByUid[uid] = rule
        if (iAudioService == null) return@withContext false

        refreshMutex.withLock {
            runCatching {
                val configs = fetchPrivilegedConfigs()
                applyForUid(configs, uid, rule.effectiveGain, rule.useDynamicsFallback)
                _activePlayers.value = buildDtos(configs)
                true
            }.onFailure { err ->
                handleIpcFailure(err)
            }.getOrDefault(false)
        }
    }

    suspend fun removeUidRule(uid: Int): Boolean = withContext(Dispatchers.IO) {
        rulesByUid.remove(uid)
        if (iAudioService == null) return@withContext false

        refreshMutex.withLock {
            runCatching {
                val configs = fetchPrivilegedConfigs()
                applyForUid(configs, uid, 1f, useDynamicsFallback = false)
                _activePlayers.value = buildDtos(configs)
                true
            }.onFailure { err ->
                handleIpcFailure(err)
            }.getOrDefault(false)
        }
    }

    suspend fun clearAllRulesAndRestoreVolumes(): Boolean = withContext(Dispatchers.IO) {
        rulesByUid.clear()
        lastAppliedByPiid.clear()
        dynamicsFallback.releaseAll()
        if (iAudioService == null) return@withContext false

        refreshMutex.withLock {
            runCatching {
                val configs = fetchPrivilegedConfigs()
                for (cfg in configs) {
                    val state = AudioPlaybackReflect.getPlayerState(cfg)
                    if (!AudioPlaybackReflect.isControllableState(state)) continue
                    AudioPlaybackReflect.setProxyVolume(cfg, 1f) { ShizukuBinderWrapper(it) }
                }
                _activePlayers.value = buildDtos(configs)
                true
            }.onFailure { err ->
                handleIpcFailure(err)
            }.getOrDefault(false)
        }
    }

    suspend fun setIgnoreAudioFocus(
        packageName: String,
        ignore: Boolean,
        knownUid: Int? = null,
    ): Boolean =
        withContext(Dispatchers.IO) {
            if (!Shizuku.pingBinder() || !_status.value.isReady) return@withContext false
            val uid = knownUid?.takeIf { it > 0 }
                ?: resolvePackageUid(packageName)
                ?: return@withContext false
            val opCode = AudioPlaybackReflect.OP_TAKE_AUDIO_FOCUS
            val targetMode = if (ignore) AppOpsManager.MODE_IGNORED else AppOpsManager.MODE_DEFAULT

            val primaryOk = invokeAppOpsSetMode(opCode, uid, packageName, targetMode)
            if (primaryOk) return@withContext true

            // On some OEM ROMs, MODE_ALLOWED (0) succeeds where MODE_DEFAULT (3) is rejected
            if (!ignore) {
                return@withContext invokeAppOpsSetMode(opCode, uid, packageName, AppOpsManager.MODE_ALLOWED)
            }
            false
        }

    suspend fun isIgnoringAudioFocus(packageName: String): Boolean =
        withContext(Dispatchers.IO) {
            if (!Shizuku.pingBinder() || !_status.value.isReady) return@withContext false
            val uid = resolvePackageUid(packageName) ?: return@withContext false
            val opCode = AudioPlaybackReflect.OP_TAKE_AUDIO_FOCUS
            runCatching {
                ensureAppOpsService()
                val svc = iAppOpsService ?: return@runCatching false
                val checkMethod = mAppOpsCheckOperation ?: svc.javaClass
                    .getMethod(
                        "checkOperation",
                        Int::class.javaPrimitiveType,
                        Int::class.javaPrimitiveType,
                        String::class.java,
                    )
                    .apply { isAccessible = true }
                    .also { mAppOpsCheckOperation = it }
                val mode = checkMethod.invoke(svc, opCode, uid, packageName) as? Int
                mode == AppOpsManager.MODE_IGNORED
            }.getOrDefault(false)
        }

    private fun invokeAppOpsSetMode(opCode: Int, uid: Int, packageName: String, mode: Int): Boolean {
        return runCatching {
            ensureAppOpsService()
            val svc = iAppOpsService ?: return@runCatching false
            val setModeMethod = mAppOpsSetMode ?: svc.javaClass
                .getMethod(
                    "setMode",
                    Int::class.javaPrimitiveType,
                    Int::class.javaPrimitiveType,
                    String::class.java,
                    Int::class.javaPrimitiveType,
                )
                .apply { isAccessible = true }
                .also { mAppOpsSetMode = it }
            setModeMethod.invoke(svc, opCode, uid, packageName, mode)
            true
        }.onFailure { err ->
            Log.w(TAG, "IAppOpsService.setMode failed for $packageName (mode=$mode): ${err.cause?.message ?: err.message}")
        }.getOrDefault(false)
    }

    private fun ensureAppOpsService() {
        if (iAppOpsService != null) return
        val rawBinder = SystemServiceHelper.getSystemService(Context.APP_OPS_SERVICE) ?: return
        val wrapped = ShizukuBinderWrapper(rawBinder)
        val stubClass = Class.forName("com.android.internal.app.IAppOpsService\$Stub")
        val asInterface = stubClass.getMethod("asInterface", IBinder::class.java)
        iAppOpsService = asInterface.invoke(null, wrapped)
    }

    private fun ensurePackageManagerService(): Any? {
        iPackageManager?.let { return it }
        if (!Shizuku.pingBinder() || !_status.value.isReady) return null
        return runCatching {
            val rawBinder = SystemServiceHelper.getSystemService("package") ?: return@runCatching null
            val wrapped = ShizukuBinderWrapper(rawBinder)
            val stubClass = Class.forName("android.content.pm.IPackageManager\$Stub")
            val asInterface = stubClass.getMethod("asInterface", IBinder::class.java)
            asInterface.invoke(null, wrapped)?.also { iPackageManager = it }
        }.onFailure {
            Log.w(TAG, "Failed to obtain IPackageManager via Shizuku: ${it.message}")
        }.getOrNull()
    }

    /**
     * Fetches installed applications via Shizuku IPackageManager (bypassing Chinese OEM
     * GET_INSTALLED_APPS restrictions when regular PackageManager returns an empty list).
     */
    @Suppress("UNCHECKED_CAST")
    suspend fun getInstalledApplicationsViaShizuku(): List<ApplicationInfo> =
        withContext(Dispatchers.IO) {
            val pm = ensurePackageManagerService() ?: return@withContext emptyList()
            val userId = Process.myUid() / PER_USER_RANGE
            runCatching {
                val slice = runCatching {
                    // Android 13+ (API 33+): getInstalledApplications(long flags, int userId)
                    val m = pm.javaClass.getMethod(
                        "getInstalledApplications",
                        Long::class.javaPrimitiveType,
                        Int::class.javaPrimitiveType,
                    )
                    m.invoke(pm, 0L, userId)
                }.recoverCatching {
                    // Android 10-12 (API 29-32): getInstalledApplications(int flags, int userId)
                    val m = pm.javaClass.getMethod(
                        "getInstalledApplications",
                        Int::class.javaPrimitiveType,
                        Int::class.javaPrimitiveType,
                    )
                    m.invoke(pm, 0, userId)
                }.getOrNull() ?: return@runCatching emptyList()

                val getList = slice.javaClass.getMethod("getList")
                (getList.invoke(slice) as? List<ApplicationInfo>).orEmpty()
            }.onFailure {
                Log.w(TAG, "IPackageManager.getInstalledApplications via Shizuku failed: ${it.cause?.message ?: it.message}")
            }.getOrDefault(emptyList())
        }

    /**
     * Fetches launcher activity package names via Shizuku IPackageManager so user-facing apps
     * are accurately classified even when OEM privacy guards restrict PackageManager queries.
     */
    @Suppress("UNCHECKED_CAST")
    suspend fun getLauncherPackagesViaShizuku(): Set<String> = withContext(Dispatchers.IO) {
        val pm = ensurePackageManagerService() ?: return@withContext emptySet()
        val userId = Process.myUid() / PER_USER_RANGE
        val launcherIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        runCatching {
            val slice = runCatching {
                val m = pm.javaClass.getMethod(
                    "queryIntentActivities",
                    Intent::class.java,
                    String::class.java,
                    Long::class.javaPrimitiveType,
                    Int::class.javaPrimitiveType,
                )
                m.invoke(pm, launcherIntent, null, 0L, userId)
            }.recoverCatching {
                val m = pm.javaClass.getMethod(
                    "queryIntentActivities",
                    Intent::class.java,
                    String::class.java,
                    Int::class.javaPrimitiveType,
                    Int::class.javaPrimitiveType,
                )
                m.invoke(pm, launcherIntent, null, 0, userId)
            }.getOrNull() ?: return@runCatching emptySet()

            val getList = slice.javaClass.getMethod("getList")
            val resolved = (getList.invoke(slice) as? List<ResolveInfo>).orEmpty()
            resolved.mapNotNull { it.activityInfo?.packageName }.toSet()
        }.onFailure {
            Log.w(TAG, "IPackageManager.queryIntentActivities via Shizuku failed: ${it.cause?.message ?: it.message}")
        }.getOrDefault(emptySet())
    }

    fun trimIdleProxies() {
        iPackageManager = null
        iAppOpsService = null
        mAppOpsSetMode = null
        mAppOpsCheckOperation = null
    }

    fun hasWriteSecureSettingsPermission(): Boolean =
        context.checkSelfPermission(Manifest.permission.WRITE_SECURE_SETTINGS) ==
            PackageManager.PERMISSION_GRANTED

    /**
     * Grants WRITE_SECURE_SETTINGS to SoundMixer itself via Shizuku across Android 10–16
     * (supporting all 4 AOSP IPermissionManager / IPackageManager grantRuntimePermission signatures).
     */
    suspend fun grantWriteSecureSettings(): Boolean = withContext(Dispatchers.IO) {
        if (hasWriteSecureSettingsPermission()) {
            return@withContext true
        }
        if (!Shizuku.pingBinder() || !_status.value.isReady) return@withContext false

        val pkg = context.packageName
        val perm = Manifest.permission.WRITE_SECURE_SETTINGS
        val userId = Process.myUid() / PER_USER_RANGE

        // 1) Try IPermissionManager ("permissionmgr") on Android 11–16
        runCatching {
            val rawPermBinder = SystemServiceHelper.getSystemService("permissionmgr")
            if (rawPermBinder != null) {
                val wrapped = ShizukuBinderWrapper(rawPermBinder)
                val stubClass = Class.forName("android.permission.IPermissionManager\$Stub")
                val pmSvc = stubClass.getMethod("asInterface", IBinder::class.java).invoke(null, wrapped)
                if (pmSvc != null) {
                    val invoked = invokeGrantPermissionVariants(pmSvc, pkg, perm, userId)
                    if (invoked && context.checkSelfPermission(perm) == PackageManager.PERMISSION_GRANTED) {
                        return@withContext true
                    }
                }
            }
        }.onFailure {
            Log.w(TAG, "IPermissionManager grant failed: ${it.cause?.message ?: it.message}")
        }

        // 2) Fallback: IPackageManager ("package") on Android 10 (API 29)
        runCatching {
            val pkgSvc = ensurePackageManagerService()
            if (pkgSvc != null) {
                invokeGrantPermissionVariants(pkgSvc, pkg, perm, userId)
            }
        }.onFailure {
            Log.w(TAG, "IPackageManager grant failed: ${it.cause?.message ?: it.message}")
        }

        context.checkSelfPermission(perm) == PackageManager.PERMISSION_GRANTED
    }

    private fun invokeGrantPermissionVariants(
        service: Any,
        packageName: String,
        permission: String,
        userId: Int,
    ): Boolean {
        val clazz = service.javaClass
        // Android 15–16: (String packageName, String permissionName, String persistentDeviceId, int userId)
        runCatching {
            val m = clazz.getMethod(
                "grantRuntimePermission",
                String::class.java,
                String::class.java,
                String::class.java,
                Int::class.javaPrimitiveType,
            )
            m.invoke(service, packageName, permission, "default:0", userId)
            return true
        }
        // Android 14: (String packageName, String permissionName, int deviceId, int userId)
        runCatching {
            val m = clazz.getMethod(
                "grantRuntimePermission",
                String::class.java,
                String::class.java,
                Int::class.javaPrimitiveType,
                Int::class.javaPrimitiveType,
            )
            m.invoke(service, packageName, permission, 0, userId)
            return true
        }
        // Android 10–13: (String packageName, String permissionName, int userId)
        runCatching {
            val m = clazz.getMethod(
                "grantRuntimePermission",
                String::class.java,
                String::class.java,
                Int::class.javaPrimitiveType,
            )
            m.invoke(service, packageName, permission, userId)
            return true
        }
        return false
    }

    /**
     * Enables (or cleanly restarts if stalled) SoundMixer's Accessibility Service via Shizuku,
     * preserving every other Accessibility Service the user already enabled.
     */
    suspend fun enableAccessibilityServiceViaShizuku(
        serviceComponent: ComponentName,
        restartIfAlreadyListed: Boolean = false,
    ): Boolean = withContext(Dispatchers.IO) {
        if (!grantWriteSecureSettings()) return@withContext false

        val resolver = context.contentResolver
        val flatFull = serviceComponent.flattenToString()
        val flatShort = serviceComponent.flattenToShortString()

        return@withContext runCatching {
            val currentRaw = Settings.Secure.getString(
                resolver,
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
            ).orEmpty()

            val existing = currentRaw.split(':')
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .toMutableList()

            val alreadyPresent = existing.any {
                it.equals(flatFull, ignoreCase = true) || it.equals(flatShort, ignoreCase = true)
            }

            if (alreadyPresent && restartIfAlreadyListed) {
                val withoutSelf = existing.filterNot {
                    it.equals(flatFull, ignoreCase = true) || it.equals(flatShort, ignoreCase = true)
                }
                Settings.Secure.putString(
                    resolver,
                    Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
                    withoutSelf.joinToString(":"),
                )
                delay(220L)
            }

            val finalEntries = existing.filterNot {
                it.equals(flatFull, ignoreCase = true) || it.equals(flatShort, ignoreCase = true)
            }.toMutableList().apply {
                add(flatFull)
            }

            Settings.Secure.putString(
                resolver,
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
                finalEntries.joinToString(":"),
            )
            Settings.Secure.putInt(resolver, Settings.Secure.ACCESSIBILITY_ENABLED, 1)
            true
        }.onFailure {
            Log.w(TAG, "Failed writing ENABLED_ACCESSIBILITY_SERVICES: ${it.message}")
        }.getOrDefault(false)
    }

    private fun resolvePackageUid(packageName: String): Int? {
        val localUid = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.getPackageUid(
                    packageName,
                    PackageManager.PackageInfoFlags.of(0L),
                )
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.getPackageUid(packageName, 0)
            }
        }.getOrNull()
        if (localUid != null && localUid > 0) return localUid

        // Fallback via Shizuku IPackageManager when Chinese OEM ROM blocks package queries
        val pm = ensurePackageManagerService() ?: return null
        val userId = Process.myUid() / PER_USER_RANGE
        return runCatching {
            val uid = runCatching {
                val m = pm.javaClass.getMethod(
                    "getPackageUid",
                    String::class.java,
                    Long::class.javaPrimitiveType,
                    Int::class.javaPrimitiveType,
                )
                m.invoke(pm, packageName, 0L, userId) as? Int
            }.recoverCatching {
                val m = pm.javaClass.getMethod(
                    "getPackageUid",
                    String::class.java,
                    Int::class.javaPrimitiveType,
                    Int::class.javaPrimitiveType,
                )
                m.invoke(pm, packageName, 0, userId) as? Int
            }.getOrNull()
            uid?.takeIf { it > 0 }
        }.getOrNull()
    }

    @Suppress("UNCHECKED_CAST")
    private fun fetchPrivilegedConfigs(): List<AudioPlaybackConfiguration> {
        val svc = iAudioService ?: error("IAudioService not initialized")
        val method = mGetActivePlaybackConfigurations ?: error("getActivePlaybackConfigurations missing")
        return (method.invoke(svc) as? List<AudioPlaybackConfiguration>).orEmpty()
    }

    private fun processConfigs(
        configs: List<AudioPlaybackConfiguration>,
        forceApplyAll: Boolean,
    ) {
        val livePiids = HashSet<Int>(configs.size)
        val sessionsToAttenuate = LinkedHashMap<Int, Float>()
        val activeSessions = HashSet<Int>()

        for (cfg in configs) {
            val state = AudioPlaybackReflect.getPlayerState(cfg)
            if (!AudioPlaybackReflect.isControllableState(state)) continue

            val piid = AudioPlaybackReflect.getPlayerInterfaceId(cfg)
            if (piid >= 0) livePiids.add(piid)

            val sessionId = AudioPlaybackReflect.getSessionId(cfg)
            if (sessionId > 0) activeSessions.add(sessionId)

            val uid = AudioPlaybackReflect.getClientUid(cfg)
            val rule = rulesByUid[uid] ?: continue

            val desiredGain = rule.effectiveGain
            val prev = if (piid >= 0) lastAppliedByPiid[piid] else null
            val needsApply = forceApplyAll ||
                prev == null ||
                prev.gain != desiredGain ||
                prev.fallbackUsed != rule.useDynamicsFallback ||
                (state == AudioPlaybackReflect.PLAYER_STATE_STARTED &&
                    prev.playerState != AudioPlaybackReflect.PLAYER_STATE_STARTED)

            val playerType = AudioPlaybackReflect.getPlayerType(cfg)
            val proxyApplied = if (needsApply) {
                AudioPlaybackReflect.setProxyVolume(cfg, desiredGain) { ShizukuBinderWrapper(it) }
            } else {
                AudioPlaybackReflect.getPlayerProxy(cfg) != null
            }

            if (rule.useDynamicsFallback &&
                sessionId > 0 &&
                (!proxyApplied || AudioPlaybackReflect.isNativeLimitedType(playerType))
            ) {
                sessionsToAttenuate[sessionId] = desiredGain
            }

            if (piid >= 0) {
                lastAppliedByPiid[piid] = AppliedPlayerState(
                    gain = desiredGain,
                    playerState = state,
                    fallbackUsed = rule.useDynamicsFallback,
                )
            }
        }

        // Prune stale piids & DynamicsProcessing sessions
        val stalePiids = lastAppliedByPiid.keys.filter { it !in livePiids }
        stalePiids.forEach { lastAppliedByPiid.remove(it) }
        dynamicsFallback.pruneInactiveSessions(activeSessions)

        for ((sid, gain) in sessionsToAttenuate) {
            dynamicsFallback.applyGain(sid, gain)
        }
        for (sid in activeSessions) {
            if (sid !in sessionsToAttenuate && dynamicsFallback.isSessionActive(sid)) {
                dynamicsFallback.releaseSession(sid)
            }
        }

        _activePlayers.value = buildDtos(configs)
    }

    private fun applyForUid(
        configs: List<AudioPlaybackConfiguration>,
        uid: Int,
        effectiveGain: Float,
        useDynamicsFallback: Boolean,
    ) {
        val clampedGain = effectiveGain.coerceIn(0f, 1f)
        val uidSessions = HashSet<Int>()
        val fallbackSessions = HashSet<Int>()

        for (cfg in configs) {
            if (AudioPlaybackReflect.getClientUid(cfg) != uid) continue
            val state = AudioPlaybackReflect.getPlayerState(cfg)
            if (!AudioPlaybackReflect.isControllableState(state)) continue

            val piid = AudioPlaybackReflect.getPlayerInterfaceId(cfg)
            val sessionId = AudioPlaybackReflect.getSessionId(cfg)
            val playerType = AudioPlaybackReflect.getPlayerType(cfg)
            if (sessionId > 0) uidSessions.add(sessionId)

            val proxyApplied = AudioPlaybackReflect.setProxyVolume(cfg, clampedGain) {
                ShizukuBinderWrapper(it)
            }
            if (useDynamicsFallback &&
                sessionId > 0 &&
                (!proxyApplied || AudioPlaybackReflect.isNativeLimitedType(playerType))
            ) {
                fallbackSessions.add(sessionId)
            }
            if (piid >= 0) {
                lastAppliedByPiid[piid] = AppliedPlayerState(
                    gain = clampedGain,
                    playerState = state,
                    fallbackUsed = useDynamicsFallback,
                )
            }
        }

        for (sid in fallbackSessions) {
            dynamicsFallback.applyGain(sid, clampedGain)
        }
        for (sid in uidSessions) {
            if (sid !in fallbackSessions) {
                dynamicsFallback.releaseSession(sid)
            }
        }
    }

    private fun buildDtos(configs: List<AudioPlaybackConfiguration>): List<ActivePlayerDto> {
        val result = ArrayList<ActivePlayerDto>(configs.size)
        for (cfg in configs) {
            val uid = AudioPlaybackReflect.getClientUid(cfg)
            if (uid <= 0) continue

            val state = AudioPlaybackReflect.getPlayerState(cfg)
            if (!AudioPlaybackReflect.isDisplayableState(state)) continue

            val playerType = AudioPlaybackReflect.getPlayerType(cfg)
            if (uid == Process.SYSTEM_UID &&
                playerType == AudioPlaybackReflect.PLAYER_TYPE_JAM_SOUNDPOOL &&
                state != AudioPlaybackReflect.PLAYER_STATE_STARTED
            ) {
                continue
            }

            val piid = AudioPlaybackReflect.getPlayerInterfaceId(cfg)
            val pid = AudioPlaybackReflect.getClientPid(cfg)
            val sessionId = AudioPlaybackReflect.getSessionId(cfg)
            val hasProxy = AudioPlaybackReflect.getPlayerProxy(cfg) != null ||
                AudioPlaybackReflect.getIPlayer(cfg) != null
            val nativeLimited = AudioPlaybackReflect.isNativeLimitedType(playerType) || !hasProxy
            val fallbackActive = dynamicsFallback.isSessionActive(sessionId)
            val attrs = cfg.audioAttributes

            result.add(
                ActivePlayerDto(
                    piid = piid,
                    uid = uid,
                    pid = pid,
                    sessionId = sessionId,
                    playerType = playerType,
                    playerState = state,
                    hasPlayerProxy = hasProxy,
                    isNativeLimited = nativeLimited,
                    isDynamicsFallbackActive = fallbackActive,
                    usage = attrs.usage,
                    contentType = attrs.contentType,
                ),
            )
        }
        return result
    }

    private fun handleIpcFailure(err: Throwable) {
        Log.w(TAG, "Shizuku IPC failed: ${err.cause?.message ?: err.message}")
        if (!Shizuku.pingBinder()) {
            teardownConnection()
            _status.value = if (isShizukuInstalled()) {
                ShizukuStatus.NotRunning
            } else {
                ShizukuStatus.NotInstalled
            }
        }
    }

    companion object {
        private const val TAG = "ShizukuBridge"
        private const val SHIZUKU_PACKAGE = "moe.shizuku.privileged.api"
        private const val SHIZUKU_PERMISSION_REQUEST_CODE = 10421
        private const val HEARTBEAT_INTERVAL_MS = 1_500L
        private const val CALLBACK_DEBOUNCE_MS = 120L
        private const val PER_USER_RANGE = 100_000
    }
}
