package com.soundmixer.app.data

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.graphics.drawable.Drawable
import android.os.Build
import android.util.LruCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.text.Collator
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

/**
 * Loads installed apps off the main thread and caches ApplicationInfo + app icons.
 *
 * On Chinese OEM ROMs (MIUI/HyperOS, ColorOS, OriginOS, etc.) where GET_INSTALLED_APPS is
 * denied by default, standard PackageManager.getInstalledApplications() silently returns an
 * empty/self-only list. When that happens, this loader seamlessly falls back to Shizuku's
 * IPackageManager binder and resolves icons directly from cached ApplicationInfo objects.
 */
class InstalledAppsLoader(
    private val context: Context,
    private val shizukuAppsProvider: (suspend () -> List<ApplicationInfo>)? = null,
    private val shizukuLauncherProvider: (suspend () -> Set<String>)? = null,
) {

    private val packageManager: PackageManager = context.packageManager
    // Keep icon cache lean (48 entries) and evict on background/trimMemory to minimize RAM
    private val iconCache = LruCache<String, Drawable>(48)
    private val appInfoCache = ConcurrentHashMap<String, ApplicationInfo>()
    // Only stores a single 4-byte ARGB Int per package (0 = neutral/monochrome fallback)
    private val dominantColorCache = ConcurrentHashMap<String, Int>()

    fun trimCaches(clearAppInfo: Boolean = false) {
        iconCache.evictAll()
        if (clearAppInfo) {
            appInfoCache.clear()
        }
    }

    suspend fun loadInstalledApps(preferShizuku: Boolean = false): List<InstalledAppInfo> = withContext(Dispatchers.IO) {
        var rawApps = queryLocalApplications()
        var launcherPackages = queryLocalLauncherPackages()

        val localUserVisible = rawApps.count { app ->
            app.packageName != context.packageName &&
                ((app.flags and ApplicationInfo.FLAG_SYSTEM) == 0 || app.packageName in launcherPackages)
        }

        // Always query Shizuku IPackageManager when ready (or when local PackageManager is restricted)
        // because some Chinese OEM ROMs return 10-40 headless system packages while hiding all user apps.
        if ((preferShizuku || localUserVisible < OEM_RESTRICTED_THRESHOLD) && shizukuAppsProvider != null) {
            val privilegedApps = shizukuAppsProvider.invoke()
            if (privilegedApps.size > rawApps.size) {
                rawApps = privilegedApps
            }
        }
        if ((preferShizuku || launcherPackages.size < OEM_RESTRICTED_THRESHOLD) && shizukuLauncherProvider != null) {
            val privilegedLaunchers = shizukuLauncherProvider.invoke()
            if (privilegedLaunchers.size > launcherPackages.size) {
                launcherPackages = privilegedLaunchers
            }
        }

        val collator = Collator.getInstance(Locale.getDefault())

        rawApps.asSequence()
            .filter { it.packageName != context.packageName }
            .distinctBy { it.packageName }
            .map { appInfo ->
                appInfoCache[appInfo.packageName] = appInfo
                val hasLauncher = appInfo.packageName in launcherPackages
                val isSystemFlag = (appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0
                val label = runCatching {
                    packageManager.getApplicationLabel(appInfo).toString()
                }.getOrDefault(appInfo.packageName)

                InstalledAppInfo(
                    packageName = appInfo.packageName,
                    uid = appInfo.uid,
                    label = label.ifBlank { appInfo.packageName },
                    // Keep user-facing preinstalled apps (e.g., Chrome, Music, YouTube) out of hidden system noise
                    isSystemComponent = isSystemFlag && !hasLauncher,
                    hasLauncherActivity = hasLauncher,
                )
            }
            .sortedWith { a, b -> collator.compare(a.label, b.label) }
            .toList()
    }

    private fun queryLocalApplications(): List<ApplicationInfo> {
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                packageManager.getInstalledApplications(
                    PackageManager.ApplicationInfoFlags.of(0L),
                )
            } else {
                @Suppress("DEPRECATION")
                packageManager.getInstalledApplications(0)
            }
        }.getOrDefault(emptyList())
    }

    private fun queryLocalLauncherPackages(): Set<String> {
        val launcherIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        return runCatching {
            val resolved = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                packageManager.queryIntentActivities(
                    launcherIntent,
                    PackageManager.ResolveInfoFlags.of(0L),
                )
            } else {
                @Suppress("DEPRECATION")
                packageManager.queryIntentActivities(launcherIntent, 0)
            }
            resolved.mapNotNull { it.activityInfo?.packageName }.toSet()
        }.getOrDefault(emptySet())
    }

    fun resolvePrimaryPackageForUid(
        uid: Int,
        installedByUid: Map<Int, List<InstalledAppInfo>>,
        pid: Int = -1,
    ): InstalledAppInfo {
        val candidates = installedByUid[uid]
        if (!candidates.isNullOrEmpty()) {
            // When multiple packages share a UID, disambiguate via /proc/<pid>/cmdline if readable
            if (candidates.size > 1 && pid > 0) {
                val procName = readProcessName(pid)
                if (!procName.isNullOrBlank()) {
                    val basePkg = procName.substringBefore(':')
                    candidates.firstOrNull { it.packageName == basePkg }?.let { return it }
                }
            }
            return candidates.firstOrNull { it.hasLauncherActivity } ?: candidates.first()
        }

        val packages = runCatching { packageManager.getPackagesForUid(uid) }.getOrNull()
        val pkg = packages?.firstOrNull()
        if (pkg != null) {
            val label = runCatching {
                val appInfo = appInfoCache[pkg] ?: packageManager.getApplicationInfo(pkg, 0)
                packageManager.getApplicationLabel(appInfo).toString()
            }.getOrDefault(pkg)
            return InstalledAppInfo(
                packageName = pkg,
                uid = uid,
                label = label.ifBlank { pkg },
                isSystemComponent = false,
                hasLauncherActivity = false,
            )
        }

        val syntheticPkg = "uid.$uid"
        return InstalledAppInfo(
            packageName = syntheticPkg,
            uid = uid,
            label = "UID $uid",
            isSystemComponent = true,
            hasLauncherActivity = false,
        )
    }

    suspend fun loadIcon(packageName: String): Drawable? {
        iconCache.get(packageName)?.let { return it }
        return withContext(Dispatchers.IO) {
            val cachedInfo = appInfoCache[packageName]
            val drawable = if (cachedInfo != null) {
                runCatching { packageManager.getApplicationIcon(cachedInfo) }.getOrNull()
            } else {
                null
            } ?: runCatching {
                packageManager.getApplicationIcon(packageName)
            }.getOrNull()

            drawable?.also { iconCache.put(packageName, it) }
        }
    }

    suspend fun loadAccentColor(packageName: String): Int? {
        dominantColorCache[packageName]?.let { cached ->
            return if (cached == 0) null else cached
        }
        val drawable = loadIcon(packageName) ?: return null
        return withContext(Dispatchers.Default) {
            val extracted = AppColorExtractor.extractDominantAccent(drawable)
            dominantColorCache[packageName] = extracted ?: 0
            extracted
        }
    }

    private fun readProcessName(pid: Int): String? {
        return runCatching {
            val bytes = File("/proc/$pid/cmdline").readBytes()
            val end = bytes.indexOf(0.toByte()).let { if (it >= 0) it else bytes.size }
            String(bytes, 0, end).trim()
        }.getOrNull()
    }

    companion object {
        private const val OEM_RESTRICTED_THRESHOLD = 5
    }
}
