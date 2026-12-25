package com.soundmixer.app.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.util.Log
import androidx.core.content.FileProvider
import com.soundmixer.app.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL

data class ReleaseUpdateInfo(
    val tagName: String,
    val versionName: String,
    val releaseTitle: String,
    val releaseNotes: String,
    val htmlUrl: String,
    val apkDownloadUrl: String?,
    val apkSizeBytes: Long,
)

sealed interface UpdateCheckResult {
    data class UpdateAvailable(val info: ReleaseUpdateInfo) : UpdateCheckResult
    data class UpToDate(val currentVersion: String) : UpdateCheckResult
    data class Error(val message: String) : UpdateCheckResult
}

enum class ApkInstallLaunchResult {
    LAUNCHED_INSTALLER,
    NEED_INSTALL_PERMISSION,
    FAILED,
}

/**
 * Lightweight zero-dependency in-app updater backed by GitHub Releases API.
 * Uses built-in HttpURLConnection + FileProvider (zero extra libraries, zero background service).
 */
object GitHubUpdateManager {

    private const val TAG = "GitHubUpdateManager"
    private const val CONNECT_TIMEOUT_MS = 10_000
    private const val READ_TIMEOUT_MS = 15_000
    private const val MAX_REDIRECTS = 6

    val repoHtmlUrl: String
        get() = "https://github.com/${BuildConfig.GITHUB_OWNER}/${BuildConfig.GITHUB_REPO}"

    val releasesHtmlUrl: String
        get() = "$repoHtmlUrl/releases"

    private val latestReleaseApiUrl: String
        get() = "https://api.github.com/repos/${BuildConfig.GITHUB_OWNER}/${BuildConfig.GITHUB_REPO}/releases/latest"

    suspend fun checkLatestRelease(
        currentVersionName: String = BuildConfig.VERSION_NAME,
    ): UpdateCheckResult = withContext(Dispatchers.IO) {
        runCatching {
            val conn = openConnectionFollowingRedirects(
                urlStr = latestReleaseApiUrl,
                accept = "application/vnd.github+json",
            )
            try {
                val code = conn.responseCode
                if (code == HttpURLConnection.HTTP_NOT_FOUND) {
                    return@runCatching UpdateCheckResult.UpToDate(VersionComparator.normalize(currentVersionName))
                }
                if (code == HttpURLConnection.HTTP_FORBIDDEN) {
                    return@runCatching UpdateCheckResult.Error("GitHub API rate limit reached (HTTP 403)")
                }
                if (code !in 200..299) {
                    return@runCatching UpdateCheckResult.Error("HTTP $code")
                }

                val body = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                val json = JSONObject(body)
                val tagName = json.optString("tag_name").trim()
                if (tagName.isEmpty()) {
                    return@runCatching UpdateCheckResult.UpToDate(VersionComparator.normalize(currentVersionName))
                }

                val versionName = VersionComparator.normalize(tagName)
                if (!VersionComparator.isNewer(versionName, currentVersionName)) {
                    return@runCatching UpdateCheckResult.UpToDate(VersionComparator.normalize(currentVersionName))
                }

                val releaseTitle = json.optString("name").ifBlank { tagName }
                val releaseNotes = json.optString("body").trim()
                val htmlUrl = json.optString("html_url").ifBlank { releasesHtmlUrl }

                var apkUrl: String? = null
                var apkSize = 0L
                val assets = json.optJSONArray("assets")
                if (assets != null) {
                    var fallbackUrl: String? = null
                    var fallbackSize = 0L
                    for (i in 0 until assets.length()) {
                        val asset = assets.optJSONObject(i) ?: continue
                        val name = asset.optString("name")
                        if (!name.endsWith(".apk", ignoreCase = true)) continue
                        val url = asset.optString("browser_download_url").takeIf { it.isNotBlank() } ?: continue
                        val size = asset.optLong("size", 0L)
                        if (name.contains("release", ignoreCase = true)) {
                            apkUrl = url
                            apkSize = size
                            break
                        } else if (fallbackUrl == null) {
                            fallbackUrl = url
                            fallbackSize = size
                        }
                    }
                    if (apkUrl == null) {
                        apkUrl = fallbackUrl
                        apkSize = fallbackSize
                    }
                }

                UpdateCheckResult.UpdateAvailable(
                    ReleaseUpdateInfo(
                        tagName = tagName,
                        versionName = versionName,
                        releaseTitle = releaseTitle,
                        releaseNotes = releaseNotes,
                        htmlUrl = htmlUrl,
                        apkDownloadUrl = apkUrl,
                        apkSizeBytes = apkSize,
                    ),
                )
            } finally {
                conn.disconnect()
            }
        }.getOrElse { err ->
            Log.w(TAG, "Update check failed: ${err.message}")
            UpdateCheckResult.Error(err.message ?: err.javaClass.simpleName)
        }
    }

    suspend fun downloadApk(
        context: Context,
        info: ReleaseUpdateInfo,
        onProgress: (downloadedBytes: Long, totalBytes: Long) -> Unit,
    ): File = withContext(Dispatchers.IO) {
        val downloadUrl = info.apkDownloadUrl ?: error("No APK asset attached to ${info.tagName}")
        val updatesDir = File(context.cacheDir, "updates").apply { mkdirs() }
        // Remove previous cached update APKs before downloading
        updatesDir.listFiles()?.forEach { runCatching { it.delete() } }

        val safeVersion = info.versionName.replace(Regex("[^0-9A-Za-z._-]"), "_")
        val targetFile = File(updatesDir, "SoundMixer-$safeVersion.apk")
        val tempFile = File(updatesDir, "SoundMixer-$safeVersion.apk.part")

        val conn = openConnectionFollowingRedirects(
            urlStr = downloadUrl,
            accept = "application/octet-stream",
        )
        try {
            val code = conn.responseCode
            if (code !in 200..299) {
                error("Download failed (HTTP $code)")
            }
            val totalBytes = conn.contentLengthLong.takeIf { it > 0L } ?: info.apkSizeBytes
            var downloaded = 0L
            onProgress(0L, totalBytes)

            conn.inputStream.use { input ->
                FileOutputStream(tempFile).use { output ->
                    val buffer = ByteArray(16 * 1024)
                    var lastEmit = 0L
                    while (true) {
                        currentCoroutineContext().ensureActive()
                        val read = input.read(buffer)
                        if (read < 0) break
                        output.write(buffer, 0, read)
                        downloaded += read
                        val now = System.currentTimeMillis()
                        if (now - lastEmit >= 80L || (totalBytes > 0L && downloaded >= totalBytes)) {
                            lastEmit = now
                            onProgress(downloaded, totalBytes)
                        }
                    }
                    output.flush()
                }
            }
            if (targetFile.exists()) targetFile.delete()
            if (!tempFile.renameTo(targetFile)) {
                tempFile.copyTo(targetFile, overwrite = true)
                tempFile.delete()
            }
            onProgress(downloaded, if (totalBytes > 0L) totalBytes else downloaded)
            targetFile
        } catch (t: Throwable) {
            runCatching { tempFile.delete() }
            throw t
        } finally {
            conn.disconnect()
        }
    }

    fun installApk(context: Context, apkFile: File): ApkInstallLaunchResult {
        if (!apkFile.exists()) return ApkInstallLaunchResult.FAILED
        val canInstall = runCatching { context.packageManager.canRequestPackageInstalls() }
            .getOrDefault(true)
        if (!canInstall) {
            val permIntent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}"),
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            runCatching { context.startActivity(permIntent) }
            return ApkInstallLaunchResult.NEED_INSTALL_PERMISSION
        }

        return runCatching {
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                apkFile,
            )
            val installIntent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(installIntent)
            ApkInstallLaunchResult.LAUNCHED_INSTALLER
        }.onFailure { err ->
            Log.e(TAG, "Failed to launch APK installer", err)
        }.getOrDefault(ApkInstallLaunchResult.FAILED)
    }

    fun openBrowserUrl(context: Context, url: String) {
        if (!isSafeHttpsUrl(url)) return
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(intent) }
    }

    internal fun isSafeHttpsUrl(raw: String?): Boolean {
        if (raw.isNullOrBlank()) return false
        return runCatching {
            val parsed = URL(raw.trim())
            parsed.protocol.equals("https", ignoreCase = true) && !parsed.host.isNullOrBlank()
        }.getOrDefault(false)
    }

    fun cleanupOldUpdateApks(context: Context) {
        runCatching {
            val updatesDir = File(context.cacheDir, "updates")
            if (updatesDir.exists()) {
                updatesDir.listFiles()?.forEach { it.delete() }
            }
        }
    }

    private fun openConnectionFollowingRedirects(
        urlStr: String,
        accept: String,
    ): HttpURLConnection {
        var currentUrl = urlStr
        repeat(MAX_REDIRECTS) {
            require(isSafeHttpsUrl(currentUrl)) { "Only HTTPS URLs are permitted for updates" }
            val conn = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = false
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                requestMethod = "GET"
                setRequestProperty("Accept", accept)
                setRequestProperty("User-Agent", "SoundMixer-Android/${BuildConfig.VERSION_NAME}")
            }
            val code = conn.responseCode
            if (code == HttpURLConnection.HTTP_MOVED_PERM ||
                code == HttpURLConnection.HTTP_MOVED_TEMP ||
                code == HttpURLConnection.HTTP_SEE_OTHER ||
                code == 307 || code == 308
            ) {
                val location = conn.getHeaderField("Location")
                conn.disconnect()
                if (location.isNullOrBlank()) {
                    error("Empty redirect location (HTTP $code)")
                }
                currentUrl = URL(URL(currentUrl), location).toString()
            } else {
                return conn
            }
        }
        error("Too many redirects")
    }
}
