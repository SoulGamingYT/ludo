package com.example.update

import java.net.URI
import java.util.Locale

/** Remotely configurable update & maintenance settings loaded from Firebase Remote Config. */
data class RemoteUpdateConfig(
    val latestVersionCode: Long = DEFAULT_VERSION_CODE,
    val latestVersionName: String = DEFAULT_VERSION_NAME,
    val minimumVersionCode: Long = DEFAULT_VERSION_CODE,
    val updateTitle: String = DEFAULT_UPDATE_TITLE,
    val updateMessage: String = DEFAULT_UPDATE_MESSAGE,
    val downloadUrl: String = "",
    val forceUpdate: Boolean = false,
    val maintenanceMode: Boolean = false,
    val maintenanceMessage: String = DEFAULT_MAINTENANCE_MESSAGE,
) {
    companion object {
        const val KEY_LATEST_VERSION_CODE = "latest_version_code"
        const val KEY_LATEST_VERSION_NAME = "latest_version_name"
        const val KEY_MINIMUM_VERSION_CODE = "minimum_version_code"
        const val KEY_UPDATE_TITLE = "update_title"
        const val KEY_UPDATE_MESSAGE = "update_message"
        const val KEY_DOWNLOAD_URL = "download_url"
        const val KEY_FORCE_UPDATE = "force_update"
        const val KEY_MAINTENANCE_MODE = "maintenance_mode"
        const val KEY_MAINTENANCE_MESSAGE = "maintenance_message"

        const val DEFAULT_VERSION_CODE = 12L
        const val DEFAULT_VERSION_NAME = "1.2.0"
        const val DEFAULT_UPDATE_TITLE = "New Update Available!"
        const val DEFAULT_UPDATE_MESSAGE = "A new version of Ludo is available."
        const val DEFAULT_MAINTENANCE_MESSAGE = "We're currently improving the game."
    }
}

/** Installed native Android package metadata read from PackageManager. */
data class InstalledAppVersion(
    val versionCode: Long,
    val versionName: String,
)

/** Top-level UI gate decision derived from installed version + Remote Config. */
sealed interface UpdateGateState {
    data object Idle : UpdateGateState

    data class Maintenance(
        val message: String,
    ) : UpdateGateState

    data class UpdateAvailable(
        val config: RemoteUpdateConfig,
        val installedVersionCode: Long,
        val installedVersionName: String,
        val availableVersionLabel: String,
        val isMandatory: Boolean,
    ) : UpdateGateState
}

/** Real-time APK download and installer handoff state shown inside the update popup. */
sealed interface ApkDownloadState {
    data object Idle : ApkDownloadState

    data class Downloading(
        val progress: Float?,
        val downloadedBytes: Long,
        val totalBytes: Long,
    ) : ApkDownloadState

    data class ReadyToInstall(
        val apkPath: String,
        val needsUnknownSourcesPermission: Boolean,
    ) : ApkDownloadState

    data class Cancelled(
        val apkPath: String,
    ) : ApkDownloadState

    data class Error(
        val message: String,
    ) : ApkDownloadState
}

/** Pure, unit-testable evaluator for version comparison, force update rules, and HTTPS URL checks. */
object UpdateEvaluator {
    private val SEMVER_REGEX = Regex("^\\d+\\.\\d+(?:\\.\\d+)?(?:[-+][0-9A-Za-z.-]+)?$")

    fun evaluate(
        installed: InstalledAppVersion,
        config: RemoteUpdateConfig,
        dismissedOptionalVersionCode: Long?,
    ): UpdateGateState {
        if (config.maintenanceMode) {
            return UpdateGateState.Maintenance(
                message = config.maintenanceMessage.trim().ifBlank {
                    RemoteUpdateConfig.DEFAULT_MAINTENANCE_MESSAGE
                },
            )
        }

        val hasNewerVersion = config.latestVersionCode > installed.versionCode
        val belowMinimum = config.minimumVersionCode > installed.versionCode
        if (!hasNewerVersion && !belowMinimum) {
            return UpdateGateState.Idle
        }

        val isMandatory = config.forceUpdate || belowMinimum
        val targetCode = maxOf(config.latestVersionCode, config.minimumVersionCode)
        if (!isMandatory && dismissedOptionalVersionCode == targetCode) {
            return UpdateGateState.Idle
        }

        return UpdateGateState.UpdateAvailable(
            config = config.copy(
                updateTitle = config.updateTitle.trim().ifBlank {
                    RemoteUpdateConfig.DEFAULT_UPDATE_TITLE
                },
                updateMessage = config.updateMessage.trim().ifBlank {
                    RemoteUpdateConfig.DEFAULT_UPDATE_MESSAGE
                },
                downloadUrl = config.downloadUrl.trim(),
            ),
            installedVersionCode = installed.versionCode,
            installedVersionName = installed.versionName.ifBlank { "1.0.0" },
            availableVersionLabel = formatAvailableVersionLabel(config.latestVersionName, targetCode),
            isMandatory = isMandatory,
        )
    }

    fun formatAvailableVersionLabel(rawVersionName: String, versionCode: Long): String {
        val clean = rawVersionName.trim().removePrefix("v").removePrefix("V")
        return if (clean.isNotBlank() && SEMVER_REGEX.matches(clean)) {
            "v$clean (Build $versionCode)"
        } else {
            "Build $versionCode"
        }
    }

    /** Validates that a remote APK URL uses HTTPS and targets a public host (no local/private IPs). */
    fun validateDownloadUrl(rawUrl: String): Result<URI> {
        val trimmed = rawUrl.trim()
        if (trimmed.isEmpty()) {
            return Result.failure(IllegalArgumentException("Update download link is empty."))
        }
        val uri = try {
            URI(trimmed)
        } catch (_: Exception) {
            return Result.failure(IllegalArgumentException("Update download link is not a valid URL."))
        }
        val scheme = uri.scheme?.lowercase(Locale.ROOT)
        if (scheme != "https") {
            return Result.failure(IllegalArgumentException("Update download link must use HTTPS."))
        }
        val host = uri.host?.lowercase(Locale.ROOT)?.removePrefix("[")?.removeSuffix("]")
        if (host.isNullOrBlank()) {
            return Result.failure(IllegalArgumentException("Update download link is missing a valid host."))
        }
        if (isDisallowedHost(host)) {
            return Result.failure(IllegalArgumentException("Update download link points to a restricted address."))
        }
        return Result.success(uri)
    }

    private fun isDisallowedHost(host: String): Boolean {
        if (host == "localhost" || host.endsWith(".localhost") || host.endsWith(".local")) return true
        if (host == "::1" || host == "0:0:0:0:0:0:0:1" || host == "::") return true
        if (host.startsWith("fe80:") || host.startsWith("fc") || host.startsWith("fd")) return true

        val parts = host.split('.')
        if (parts.size == 4 && parts.all { it.toIntOrNull() in 0..255 }) {
            val o0 = parts[0].toInt()
            val o1 = parts[1].toInt()
            if (o0 == 0 || o0 == 10 || o0 == 127) return true
            if (o0 == 169 && o1 == 254) return true
            if (o0 == 192 && o1 == 168) return true
            if (o0 == 172 && o1 in 16..31) return true
        }
        return false
    }

    fun formatBytes(bytes: Long): String {
        if (bytes <= 0L) return "0 MB"
        val mb = bytes / (1024.0 * 1024.0)
        return String.format(Locale.US, "%.1f MB", mb)
    }
}
