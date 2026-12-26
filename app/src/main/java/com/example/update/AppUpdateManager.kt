package com.example.update

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.util.Log
import androidx.core.content.FileProvider
import androidx.core.content.pm.PackageInfoCompat
import com.example.BuildConfig
import com.example.R
import com.example.data.isFirebaseConfigured
import com.google.firebase.Firebase
import com.google.firebase.remoteconfig.FirebaseRemoteConfig
import com.google.firebase.remoteconfig.remoteConfig
import com.google.firebase.remoteconfig.remoteConfigSettings
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.io.BufferedInputStream
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection

/**
 * Manages Firebase Remote Config update detection, maintenance gating,
 * secure HTTPS APK downloading, and official Android FileProvider installation.
 * Always reuses the existing default FirebaseApp instance (never creates duplicates).
 */
class AppUpdateManager(
    context: Context,
) {
    private val appContext = context.applicationContext
    private val updatesDir: File = File(appContext.cacheDir, "updates")
    private val targetApkFile: File = File(updatesDir, "ludo_premium_update.apk")
    private val tempApkFile: File = File(updatesDir, "ludo_premium_update.apk.tmp")

    val installedVersion: InstalledAppVersion = readInstalledAppVersion(appContext)

    private val _gateState = MutableStateFlow<UpdateGateState>(UpdateGateState.Idle)
    val gateState: StateFlow<UpdateGateState> = _gateState.asStateFlow()

    private val _downloadState = MutableStateFlow<ApkDownloadState>(ApkDownloadState.Idle)
    val downloadState: StateFlow<ApkDownloadState> = _downloadState.asStateFlow()

    private val _isChecking = MutableStateFlow(false)
    val isChecking: StateFlow<Boolean> = _isChecking.asStateFlow()

    private var dismissedOptionalVersionCode: Long? = null
    private var lastConfig: RemoteUpdateConfig = RemoteUpdateConfig()
    private var remoteConfigInitialized = false

    private fun getRemoteConfig(): FirebaseRemoteConfig? {
        if (!isFirebaseConfigured(appContext)) return null
        return try {
            val rc = Firebase.remoteConfig
            if (!remoteConfigInitialized) {
                val minInterval = if (BuildConfig.DEBUG) 0L else 3600L
                val settings = remoteConfigSettings {
                    minimumFetchIntervalInSeconds = minInterval
                    fetchTimeoutInSeconds = 15L
                }
                rc.setConfigSettingsAsync(settings)
                rc.setDefaultsAsync(R.xml.remote_config_defaults)
                remoteConfigInitialized = true
            }
            rc
        } catch (e: Exception) {
            Log.w(TAG, "Remote Config unavailable: ${e.message}")
            null
        }
    }

    /** Fetches and activates Remote Config (using cached/default values gracefully on failure). */
    suspend fun checkForUpdates() {
        if (_isChecking.value) return
        _isChecking.value = true
        try {
            val rc = getRemoteConfig() ?: run {
                _gateState.value = UpdateGateState.Idle
                return
            }

            try {
                rc.fetchAndActivate().await()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Remote Config fetch failed; using cached/default values: ${e.message}")
            }

            val config = readConfig(rc)
            lastConfig = config
            val decision = UpdateEvaluator.evaluate(
                installed = installedVersion,
                config = config,
                dismissedOptionalVersionCode = dismissedOptionalVersionCode,
            )
            _gateState.value = decision

            // Clean up any stale APK once the installed app is up to date.
            if (decision is UpdateGateState.Idle) {
                withContext(Dispatchers.IO) { clearCachedApks() }
                _downloadState.value = ApkDownloadState.Idle
            }
        } finally {
            _isChecking.value = false
        }
    }

    private fun readConfig(rc: FirebaseRemoteConfig): RemoteUpdateConfig = RemoteUpdateConfig(
        latestVersionCode = rc.getLong(RemoteUpdateConfig.KEY_LATEST_VERSION_CODE),
        latestVersionName = rc.getString(RemoteUpdateConfig.KEY_LATEST_VERSION_NAME),
        minimumVersionCode = rc.getLong(RemoteUpdateConfig.KEY_MINIMUM_VERSION_CODE),
        updateTitle = rc.getString(RemoteUpdateConfig.KEY_UPDATE_TITLE),
        updateMessage = rc.getString(RemoteUpdateConfig.KEY_UPDATE_MESSAGE),
        downloadUrl = rc.getString(RemoteUpdateConfig.KEY_DOWNLOAD_URL),
        forceUpdate = rc.getBoolean(RemoteUpdateConfig.KEY_FORCE_UPDATE),
        maintenanceMode = rc.getBoolean(RemoteUpdateConfig.KEY_MAINTENANCE_MODE),
        maintenanceMessage = rc.getString(RemoteUpdateConfig.KEY_MAINTENANCE_MESSAGE),
    )

    /** Dismisses an optional update popup for the remainder of the current app session only. */
    fun dismissOptionalUpdate() {
        val current = _gateState.value
        if (current is UpdateGateState.UpdateAvailable && !current.isMandatory) {
            dismissedOptionalVersionCode = maxOf(
                current.config.latestVersionCode,
                current.config.minimumVersionCode,
            )
            _gateState.value = UpdateGateState.Idle
            _downloadState.value = ApkDownloadState.Idle
        }
    }

    fun canRequestPackageInstalls(): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            appContext.packageManager.canRequestPackageInstalls()
        } else {
            true
        }

    fun createUnknownSourcesSettingsIntent(): Intent? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${appContext.packageName}"),
            )
        } else {
            null
        }

    /** Downloads the APK securely over HTTPS with redirect validation, progress updates, and archive verification. */
    suspend fun downloadUpdateApk(rawUrl: String): Result<File> = withContext(Dispatchers.IO) {
        val initialUri = UpdateEvaluator.validateDownloadUrl(rawUrl).getOrElse { err ->
            val msg = err.message ?: "Invalid update download URL."
            _downloadState.value = ApkDownloadState.Error(msg)
            return@withContext Result.failure(err)
        }

        _downloadState.value = ApkDownloadState.Downloading(progress = null, downloadedBytes = 0L, totalBytes = -1L)

        var connection: HttpURLConnection? = null
        try {
            if (!updatesDir.exists() && !updatesDir.mkdirs()) {
                throw IllegalStateException("Unable to create internal update cache directory.")
            }
            verifyPathInsideUpdatesDir(tempApkFile)
            verifyPathInsideUpdatesDir(targetApkFile)
            if (tempApkFile.exists()) tempApkFile.delete()

            var currentUri = initialUri
            var redirects = 0
            while (true) {
                val url = currentUri.toURL()
                val conn = (url.openConnection() as? HttpURLConnection)
                    ?: throw IllegalStateException("Unsupported connection protocol.")
                conn.instanceFollowRedirects = false
                conn.connectTimeout = 20_000
                conn.readTimeout = 30_000
                conn.requestMethod = "GET"
                conn.setRequestProperty("Accept", "application/vnd.android.package-archive, application/octet-stream, */*")
                conn.connect()

                val code = conn.responseCode
                if (code in listOf(301, 302, 303, 307, 308)) {
                    if (++redirects > MAX_REDIRECTS) {
                        conn.disconnect()
                        throw IllegalStateException("Too many redirects while downloading update.")
                    }
                    val location = conn.getHeaderField("Location").orEmpty()
                    conn.disconnect()
                    val resolved = currentUri.resolve(location).toString()
                    currentUri = UpdateEvaluator.validateDownloadUrl(resolved).getOrElse { err ->
                        throw IllegalStateException(err.message ?: "Blocked unsafe redirect.")
                    }
                    continue
                }
                if (code !in 200..299) {
                    conn.disconnect()
                    throw IllegalStateException("Download failed (HTTP $code). Please try again.")
                }
                connection = conn
                break
            }

            val totalBytes = connection.contentLengthLong
            if (totalBytes > MAX_APK_BYTES) {
                throw IllegalStateException("Update file exceeds maximum allowed size.")
            }

            var downloaded = 0L
            var lastEmittedMs = 0L
            BufferedInputStream(connection.inputStream, 16 * 1024).use { input ->
                FileOutputStream(tempApkFile).use { output ->
                    val buffer = ByteArray(16 * 1024)
                    while (true) {
                        val read = input.read(buffer)
                        if (read == -1) break
                        downloaded += read
                        if (downloaded > MAX_APK_BYTES) {
                            throw IllegalStateException("Update file exceeds maximum allowed size.")
                        }
                        output.write(buffer, 0, read)
                        val now = System.currentTimeMillis()
                        if (now - lastEmittedMs >= 80L || (totalBytes > 0L && downloaded >= totalBytes)) {
                            lastEmittedMs = now
                            val pct = if (totalBytes > 0L) (downloaded.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f) else null
                            _downloadState.value = ApkDownloadState.Downloading(
                                progress = pct,
                                downloadedBytes = downloaded,
                                totalBytes = totalBytes,
                            )
                        }
                    }
                    output.fd.sync()
                }
            }

            if (downloaded < 1024L || !isValidZipMagic(tempApkFile)) {
                tempApkFile.delete()
                throw IllegalStateException("Downloaded file is not a valid Android APK.")
            }

            verifyDownloadedApkMatchesApp(tempApkFile)

            if (targetApkFile.exists()) targetApkFile.delete()
            if (!tempApkFile.renameTo(targetApkFile)) {
                tempApkFile.copyTo(targetApkFile, overwrite = true)
                tempApkFile.delete()
            }

            val needsPerm = !canRequestPackageInstalls()
            _downloadState.value = ApkDownloadState.ReadyToInstall(
                apkPath = targetApkFile.absolutePath,
                needsUnknownSourcesPermission = needsPerm,
            )
            Result.success(targetApkFile)
        } catch (e: CancellationException) {
            tempApkFile.delete()
            _downloadState.value = ApkDownloadState.Idle
            throw e
        } catch (e: Exception) {
            tempApkFile.delete()
            val msg = e.message?.takeIf { it.isNotBlank() } ?: "Could not download the update."
            Log.w(TAG, "APK download error: $msg", e)
            _downloadState.value = ApkDownloadState.Error(msg)
            Result.failure(e)
        } finally {
            connection?.disconnect()
        }
    }

    /** Creates an official Android package-installer Intent backed by a scoped FileProvider content URI. */
    fun createInstallApkIntent(apkPath: String): Result<Intent> {
        return try {
            val file = File(apkPath)
            verifyPathInsideUpdatesDir(file)
            if (!file.exists() || file.length() == 0L) {
                return Result.failure(IllegalStateException("Downloaded update file is missing. Please re-download."))
            }
            val authority = "${appContext.packageName}.fileprovider"
            val contentUri = FileProvider.getUriForFile(appContext, authority, file)
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(contentUri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            Result.success(intent)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun refreshPermissionStateAfterSettings() {
        val current = _downloadState.value
        if (current is ApkDownloadState.ReadyToInstall) {
            _downloadState.value = current.copy(needsUnknownSourcesPermission = !canRequestPackageInstalls())
        }
    }

    fun markInstallReturned(apkPath: String) {
        // Still running old version means install was cancelled or failed.
        val currentInstalled = readInstalledAppVersion(appContext)
        if (currentInstalled.versionCode <= installedVersion.versionCode) {
            _downloadState.value = ApkDownloadState.Cancelled(apkPath)
        }
    }

    fun setDownloadError(message: String) {
        _downloadState.value = ApkDownloadState.Error(message)
    }

    private fun verifyPathInsideUpdatesDir(file: File) {
        val baseCanonical = updatesDir.canonicalPath + File.separator
        val targetCanonical = file.canonicalPath
        require(targetCanonical.startsWith(baseCanonical)) {
            "Refusing to access file outside the update cache directory."
        }
    }

    private fun isValidZipMagic(file: File): Boolean {
        val header = ByteArray(4)
        return file.inputStream().use { it.read(header) == 4 } &&
            header[0] == 0x50.toByte() && // 'P'
            header[1] == 0x4B.toByte() && // 'K'
            header[2] == 0x03.toByte() &&
            header[3] == 0x04.toByte()
    }

    private fun verifyDownloadedApkMatchesApp(file: File) {
        val archiveInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            appContext.packageManager.getPackageArchiveInfo(
                file.absolutePath,
                PackageManager.PackageInfoFlags.of(0L),
            )
        } else {
            @Suppress("DEPRECATION")
            appContext.packageManager.getPackageArchiveInfo(file.absolutePath, 0)
        } ?: throw IllegalStateException("Could not verify downloaded APK package.")

        if (archiveInfo.packageName != appContext.packageName) {
            file.delete()
            throw IllegalStateException("Downloaded APK does not match Ludo Premium's package name.")
        }
        val archiveVersionCode = PackageInfoCompat.getLongVersionCode(archiveInfo)
        if (archiveVersionCode <= installedVersion.versionCode) {
            file.delete()
            throw IllegalStateException("Downloaded APK (Build $archiveVersionCode) is not newer than the installed app.")
        }
    }

    private fun clearCachedApks() {
        try {
            if (tempApkFile.exists()) tempApkFile.delete()
            if (targetApkFile.exists()) targetApkFile.delete()
        } catch (_: Exception) {
            // Non-fatal cleanup.
        }
    }

    private fun readInstalledAppVersion(context: Context): InstalledAppVersion = try {
        val pm = context.packageManager
        val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.getPackageInfo(context.packageName, PackageManager.PackageInfoFlags.of(0L))
        } else {
            @Suppress("DEPRECATION")
            pm.getPackageInfo(context.packageName, 0)
        }
        InstalledAppVersion(
            versionCode = PackageInfoCompat.getLongVersionCode(info),
            versionName = info.versionName.orEmpty().ifBlank { BuildConfig.VERSION_NAME },
        )
    } catch (_: Exception) {
        InstalledAppVersion(
            versionCode = BuildConfig.VERSION_CODE.toLong(),
            versionName = BuildConfig.VERSION_NAME,
        )
    }

    companion object {
        private const val TAG = "AppUpdateManager"
        private const val MAX_REDIRECTS = 5
        private const val MAX_APK_BYTES = 250L * 1024L * 1024L
    }
}
