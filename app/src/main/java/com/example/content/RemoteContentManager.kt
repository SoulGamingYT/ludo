package com.example.content

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Log
import com.example.data.isFirebaseConfigured
import com.example.update.UpdateEvaluator
import com.google.firebase.Firebase
import com.google.firebase.remoteconfig.FirebaseRemoteConfig
import com.google.firebase.remoteconfig.remoteConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection

/**
 * Remote In-Game Content Update Manager backed by the existing Firebase Remote Config instance
 * and a remotely hosted JSON content manifest. Downloads and atomically caches ONLY validated
 * static image assets (.png/.jpg/.webp) and JSON configurations into app-internal filesDir —
 * zero broad storage permissions and zero executable/code downloads.
 */
class RemoteContentManager(
    context: Context,
) {
    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val contentDir = File(appContext.filesDir, CONTENT_DIR_NAME)
    private val manifestFile = File(contentDir, MANIFEST_FILE_NAME)
    private val manifestTempFile = File(contentDir, "$MANIFEST_FILE_NAME.tmp")
    private val assetIndexFile = File(contentDir, ASSET_INDEX_FILE_NAME)
    private val assetIndexTempFile = File(contentDir, "$ASSET_INDEX_FILE_NAME.tmp")

    private val _remoteConfig = MutableStateFlow(RemoteContentConfig())
    val remoteConfig: StateFlow<RemoteContentConfig> = _remoteConfig.asStateFlow()

    private val _activeManifest = MutableStateFlow(RemoteContentManifest())
    val activeManifest: StateFlow<RemoteContentManifest> = _activeManifest.asStateFlow()

    private val _syncState = MutableStateFlow<ContentSyncState>(ContentSyncState.Idle)
    val syncState: StateFlow<ContentSyncState> = _syncState.asStateFlow()

    /** Increments whenever new cached assets are activated so the 3D renderer refreshes textures live. */
    private val _assetRevision = MutableStateFlow(0)
    val assetRevision: StateFlow<Int> = _assetRevision.asStateFlow()

    private var pendingManifest: RemoteContentManifest? = null
    private var pendingManifestJson: String? = null
    private var pendingManifestUrl: String? = null
    private var pendingAssets: List<DownloadableAsset> = emptyList()
    private var assetIndex: MutableMap<String, String> = mutableMapOf()
    private var isChecking = false
    private var isDownloading = false

    init {
        loadCachedStateSync()
    }

    private fun loadCachedStateSync() {
        try {
            if (!contentDir.exists()) return
            if (assetIndexFile.exists()) {
                val obj = JSONObject(assetIndexFile.readText(Charsets.UTF_8))
                val map = mutableMapOf<String, String>()
                val keys = obj.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    map[k] = obj.optString(k, "")
                }
                assetIndex = map
            }
            if (manifestFile.exists()) {
                val raw = manifestFile.readText(Charsets.UTF_8)
                RemoteContentValidator.parseManifest(raw).onSuccess { parsed ->
                    _activeManifest.value = parsed
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Could not load cached remote content: ${e.message}")
        }
    }

    private fun getExistingRemoteConfig(): FirebaseRemoteConfig? {
        if (!isFirebaseConfigured(appContext)) return null
        return try {
            Firebase.remoteConfig
        } catch (e: Exception) {
            Log.w(TAG, "Firebase Remote Config unavailable: ${e.message}")
            null
        }
    }

    /**
     * Reads remote content flags from the existing Firebase Remote Config instance and checks
     * whether a newer JSON manifest or changed static assets are available.
     */
    suspend fun checkForRemoteContent(fetchRemoteConfigFirst: Boolean = false) {
        if (isChecking || isDownloading) return
        isChecking = true
        try {
            val rc = getExistingRemoteConfig() ?: return
            if (fetchRemoteConfigFirst) {
                try {
                    rc.fetchAndActivate().await()
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.w(TAG, "Remote Config fetch skipped (offline/error): ${e.message}")
                }
            }

            val cfg = readContentConfig(rc)
            _remoteConfig.value = cfg

            if (cfg.maintenanceMode) return
            val rawManifestUrl = cfg.contentManifestUrl.trim()
            if (rawManifestUrl.isBlank()) return

            val safeManifestUrl = RemoteContentValidator.validateManifestUrl(rawManifestUrl).getOrElse { err ->
                Log.w(TAG, "Blocked unsafe manifest URL: ${err.message}")
                return
            }

            val localVersion = prefs.getLong(KEY_LOCAL_CONTENT_VERSION, 0L)
            val lastManifestUrl = prefs.getString(KEY_LAST_MANIFEST_URL, "").orEmpty()
            val shouldCheckManifest = cfg.contentVersion > localVersion ||
                !manifestFile.exists() ||
                safeManifestUrl != lastManifestUrl

            if (!shouldCheckManifest) return

            _syncState.value = ContentSyncState.Checking
            val fetchResult = withContext(Dispatchers.IO) { fetchManifestJson(safeManifestUrl) }
            val rawJson = fetchResult.getOrElse { err ->
                Log.w(TAG, "Manifest fetch failed (keeping cached content): ${err.message}")
                _syncState.value = ContentSyncState.Idle
                return
            }

            val parsed = RemoteContentValidator.parseManifest(rawJson).getOrElse { err ->
                Log.w(TAG, "Invalid manifest JSON: ${err.message}")
                _syncState.value = ContentSyncState.Error("Content update manifest could not be verified.")
                return
            }

            val effectiveVersion = maxOf(cfg.contentVersion, parsed.contentVersion)
            val allAssets = RemoteContentValidator.collectDownloadableAssets(parsed)
            val changedAssets = allAssets.filter { asset ->
                val signature = signatureFor(asset)
                val cachedFile = assetFileFor(asset.cacheKey)
                assetIndex[asset.cacheKey] != signature || !cachedFile.exists()
            }

            // If manifest contains only JSON config changes (no new/changed image files), activate silently right away
            if (changedAssets.isEmpty()) {
                val saved = withContext(Dispatchers.IO) {
                    saveManifestAtomically(rawJson, effectiveVersion, safeManifestUrl)
                }
                if (saved) {
                    _activeManifest.value = parsed
                    _assetRevision.value += 1
                    _syncState.value = if (effectiveVersion > localVersion) {
                        ContentSyncState.Completed(effectiveVersion, downloadedCount = 0)
                    } else {
                        ContentSyncState.Idle
                    }
                } else {
                    _syncState.value = ContentSyncState.Idle
                }
                return
            }

            pendingManifest = parsed
            pendingManifestJson = rawJson
            pendingManifestUrl = safeManifestUrl
            pendingAssets = changedAssets
            _syncState.value = ContentSyncState.UpdateAvailable(
                remoteVersion = effectiveVersion,
                localVersion = localVersion,
                title = parsed.title.ifBlank { "New Content Available" },
                description = parsed.description.ifBlank {
                    "${changedAssets.size} new theme & event asset${if (changedAssets.size == 1) "" else "s"} ready to download."
                },
                assetCount = changedAssets.size,
            )
        } finally {
            isChecking = false
        }
    }

    /**
     * Downloads only new/changed validated image assets in the background. Players can keep playing
     * while this runs. Never deletes an existing cached file until its replacement validates cleanly.
     */
    suspend fun downloadPendingContent() {
        if (isDownloading) return
        val manifest = pendingManifest ?: return
        val manifestJson = pendingManifestJson ?: return
        val manifestUrl = pendingManifestUrl ?: return
        val queue = pendingAssets.toList()
        val targetVersion = maxOf(_remoteConfig.value.contentVersion, manifest.contentVersion)

        isDownloading = true
        try {
            if (queue.isEmpty()) {
                val saved = withContext(Dispatchers.IO) {
                    saveManifestAtomically(manifestJson, targetVersion, manifestUrl)
                }
                if (saved) {
                    _activeManifest.value = manifest
                    _assetRevision.value += 1
                    clearPending()
                    _syncState.value = ContentSyncState.Completed(targetVersion, 0)
                }
                return
            }

            var completed = 0
            val total = queue.size
            val newlyIndexed = mutableMapOf<String, String>()
            var anyFailure: String? = null

            for ((idx, asset) in queue.withIndex()) {
                val label = humanLabelFor(asset)
                _syncState.value = ContentSyncState.Downloading(
                    remoteVersion = targetVersion,
                    progress = idx.toFloat() / total.toFloat(),
                    completedFiles = completed,
                    totalFiles = total,
                    currentLabel = label,
                )

                val dlResult = withContext(Dispatchers.IO) {
                    downloadAssetAtomically(asset) { fileFrac ->
                        val overall = ((idx + fileFrac) / total.toFloat()).coerceIn(0f, 1f)
                        _syncState.value = ContentSyncState.Downloading(
                            remoteVersion = targetVersion,
                            progress = overall,
                            completedFiles = completed,
                            totalFiles = total,
                            currentLabel = label,
                        )
                    }
                }

                if (dlResult.isSuccess) {
                    completed += 1
                    newlyIndexed[asset.cacheKey] = signatureFor(asset)
                } else {
                    anyFailure = dlResult.exceptionOrNull()?.message ?: "Could not download $label."
                    Log.w(TAG, "Asset download failed for ${asset.cacheKey}: $anyFailure")
                }
            }

            if (newlyIndexed.isNotEmpty()) {
                withContext(Dispatchers.IO) {
                    assetIndex.putAll(newlyIndexed)
                    saveAssetIndexAtomically()
                }
            }

            if (anyFailure == null) {
                val saved = withContext(Dispatchers.IO) {
                    saveManifestAtomically(manifestJson, targetVersion, manifestUrl)
                }
                if (saved) {
                    _activeManifest.value = manifest
                    _assetRevision.value += 1
                    clearPending()
                    _syncState.value = ContentSyncState.Completed(targetVersion, completed)
                } else {
                    _syncState.value = ContentSyncState.Error("Failed to save content update index.")
                }
            } else {
                // Keep existing content intact; leave remaining failed assets queued for retry
                pendingAssets = queue.filterNot { it.cacheKey in newlyIndexed }
                _syncState.value = ContentSyncState.Error(anyFailure)
            }
        } catch (e: CancellationException) {
            throw e
        } finally {
            isDownloading = false
        }
    }

    fun dismissNotification() {
        if (!isDownloading) {
            _syncState.value = ContentSyncState.Idle
        }
    }

    /** Returns a freshly decoded Bitmap for a cached remote board theme texture, or null if absent. */
    fun loadCachedBoardBitmap(themeId: String): Bitmap? = loadCachedBitmap("board_${themeId.trim().lowercase()}")

    /** Returns a freshly decoded Bitmap for a cached remote dice atlas texture, or null if absent. */
    fun loadCachedDiceBitmap(themeId: String): Bitmap? = loadCachedBitmap("dice_${themeId.trim().lowercase()}")

    private fun loadCachedBitmap(cacheKey: String): Bitmap? {
        return try {
            val file = assetFileFor(cacheKey)
            if (!file.exists() || !file.isFile) return null
            val opts = BitmapFactory.Options().apply {
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            BitmapFactory.decodeFile(file.absolutePath, opts)
        } catch (e: Exception) {
            Log.w(TAG, "Failed to decode cached texture $cacheKey: ${e.message}")
            null
        }
    }

    private fun readContentConfig(rc: FirebaseRemoteConfig): RemoteContentConfig = RemoteContentConfig(
        contentVersion = rc.getLong(RemoteContentConfig.KEY_CONTENT_VERSION).coerceAtLeast(1L),
        contentManifestUrl = rc.getString(RemoteContentConfig.KEY_CONTENT_MANIFEST_URL).trim(),
        announcementEnabled = rc.getBoolean(RemoteContentConfig.KEY_ANNOUNCEMENT_ENABLED),
        announcementTitle = rc.getString(RemoteContentConfig.KEY_ANNOUNCEMENT_TITLE).trim(),
        announcementMessage = rc.getString(RemoteContentConfig.KEY_ANNOUNCEMENT_MESSAGE).trim(),
        eventEnabled = rc.getBoolean(RemoteContentConfig.KEY_EVENT_ENABLED),
        eventTitle = rc.getString(RemoteContentConfig.KEY_EVENT_TITLE).trim(),
        eventDescription = rc.getString(RemoteContentConfig.KEY_EVENT_DESCRIPTION).trim(),
        eventImageUrl = rc.getString(RemoteContentConfig.KEY_EVENT_IMAGE_URL).trim().let { raw ->
            if (raw.isNotBlank() && RemoteContentValidator.validateImageAssetUrl(raw).isSuccess) raw else ""
        },
        maintenanceMode = rc.getBoolean(RemoteContentConfig.KEY_MAINTENANCE_MODE),
    )

    private fun fetchManifestJson(initialUrl: String): Result<String> = runCatching {
        val conn = openValidatedHttpsConnection(initialUrl, isManifest = true)
        try {
            val totalBytes = conn.contentLengthLong
            if (totalBytes > MAX_MANIFEST_BYTES) {
                throw IllegalStateException("Manifest exceeds 1 MB safety limit.")
            }
            BufferedInputStream(conn.inputStream, 8 * 1024).use { input ->
                val out = ByteArrayOutputStream()
                val buf = ByteArray(8 * 1024)
                var readTotal = 0L
                while (true) {
                    val n = input.read(buf)
                    if (n == -1) break
                    readTotal += n
                    if (readTotal > MAX_MANIFEST_BYTES) {
                        throw IllegalStateException("Manifest exceeds 1 MB safety limit.")
                    }
                    out.write(buf, 0, n)
                }
                out.toString(Charsets.UTF_8.name())
            }
        } finally {
            conn.disconnect()
        }
    }

    private fun downloadAssetAtomically(
        asset: DownloadableAsset,
        onProgress: (Float) -> Unit,
    ): Result<File> = runCatching {
        RemoteContentValidator.validateImageAssetUrl(asset.url).getOrThrow()
        if (!contentDir.exists() && !contentDir.mkdirs()) {
            throw IllegalStateException("Could not prepare internal content cache.")
        }
        val targetFile = assetFileFor(asset.cacheKey)
        val tempFile = File(contentDir, "${asset.cacheKey}.tmp")
        verifyInsideContentDir(targetFile)
        verifyInsideContentDir(tempFile)
        if (tempFile.exists()) tempFile.delete()

        val conn = openValidatedHttpsConnection(asset.url, isManifest = false)
        try {
            val totalBytes = conn.contentLengthLong
            if (totalBytes > MAX_ASSET_BYTES) {
                throw IllegalStateException("Asset exceeds 8 MB limit.")
            }
            val headerBytes = ByteArray(12)
            var headerFilled = 0
            var downloaded = 0L
            var lastEmit = 0L
            BufferedInputStream(conn.inputStream, 16 * 1024).use { input ->
                FileOutputStream(tempFile).use { output ->
                    val buf = ByteArray(16 * 1024)
                    while (true) {
                        val n = input.read(buf)
                        if (n == -1) break
                        if (headerFilled < headerBytes.size) {
                            val toCopy = minOf(n, headerBytes.size - headerFilled)
                            System.arraycopy(buf, 0, headerBytes, headerFilled, toCopy)
                            headerFilled += toCopy
                        }
                        downloaded += n
                        if (downloaded > MAX_ASSET_BYTES) {
                            throw IllegalStateException("Asset exceeds 8 MB limit.")
                        }
                        output.write(buf, 0, n)
                        val now = System.currentTimeMillis()
                        if (now - lastEmit >= 90L || (totalBytes > 0L && downloaded >= totalBytes)) {
                            lastEmit = now
                            if (totalBytes > 0L) {
                                onProgress((downloaded.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f))
                            }
                        }
                    }
                    output.fd.sync()
                }
            }

            if (headerFilled < 12 || !RemoteContentValidator.isValidImageMagic(headerBytes)) {
                tempFile.delete()
                throw IllegalStateException("Downloaded asset is not a valid PNG, JPEG, or WebP image.")
            }

            // Confirm it actually decodes cleanly as an image before replacing any existing file
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(tempFile.absolutePath, bounds)
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
                tempFile.delete()
                throw IllegalStateException("Downloaded image could not be decoded.")
            }

            // Atomic replacement: old asset stays untouched until this line runs
            if (!tempFile.renameTo(targetFile)) {
                tempFile.copyTo(targetFile, overwrite = true)
                tempFile.delete()
            }
            targetFile
        } finally {
            conn.disconnect()
            if (tempFile.exists()) tempFile.delete()
        }
    }

    private fun openValidatedHttpsConnection(initialUrl: String, isManifest: Boolean): HttpURLConnection {
        var currentUri = UpdateEvaluator.validateDownloadUrl(initialUrl).getOrThrow()
        var redirects = 0
        while (true) {
            val conn = (currentUri.toURL().openConnection() as? HttpURLConnection)
                ?: throw IllegalStateException("Unsupported URL protocol.")
            conn.instanceFollowRedirects = false
            conn.connectTimeout = 15_000
            conn.readTimeout = 25_000
            conn.requestMethod = "GET"
            conn.setRequestProperty(
                "Accept",
                if (isManifest) "application/json, text/plain" else "image/png, image/jpeg, image/webp",
            )
            conn.connect()

            val code = conn.responseCode
            if (code in listOf(301, 302, 303, 307, 308)) {
                if (++redirects > MAX_REDIRECTS) {
                    conn.disconnect()
                    throw IllegalStateException("Too many redirects while fetching remote content.")
                }
                val location = conn.getHeaderField("Location").orEmpty()
                conn.disconnect()
                val resolved = currentUri.resolve(location).toString()
                currentUri = if (isManifest) {
                    UpdateEvaluator.validateDownloadUrl(resolved).getOrThrow()
                } else {
                    RemoteContentValidator.validateImageAssetUrl(resolved).getOrThrow()
                    UpdateEvaluator.validateDownloadUrl(resolved).getOrThrow()
                }
                continue
            }
            if (code !in 200..299) {
                conn.disconnect()
                throw IllegalStateException("HTTP $code while fetching remote content.")
            }
            return conn
        }
    }

    private fun saveManifestAtomically(rawJson: String, version: Long, manifestUrl: String): Boolean = try {
        if (!contentDir.exists()) contentDir.mkdirs()
        verifyInsideContentDir(manifestTempFile)
        verifyInsideContentDir(manifestFile)
        manifestTempFile.writeText(rawJson, Charsets.UTF_8)
        if (!manifestTempFile.renameTo(manifestFile)) {
            manifestTempFile.copyTo(manifestFile, overwrite = true)
            manifestTempFile.delete()
        }
        prefs.edit()
            .putLong(KEY_LOCAL_CONTENT_VERSION, version)
            .putString(KEY_LAST_MANIFEST_URL, manifestUrl)
            .apply()
        true
    } catch (e: Exception) {
        Log.w(TAG, "Failed to persist manifest: ${e.message}")
        if (manifestTempFile.exists()) manifestTempFile.delete()
        false
    }

    private fun saveAssetIndexAtomically() {
        try {
            if (!contentDir.exists()) contentDir.mkdirs()
            val obj = JSONObject()
            assetIndex.forEach { (k, v) -> obj.put(k, v) }
            verifyInsideContentDir(assetIndexTempFile)
            verifyInsideContentDir(assetIndexFile)
            assetIndexTempFile.writeText(obj.toString(), Charsets.UTF_8)
            if (!assetIndexTempFile.renameTo(assetIndexFile)) {
                assetIndexTempFile.copyTo(assetIndexFile, overwrite = true)
                assetIndexTempFile.delete()
            }
        } catch (e: Exception) {
            Log.w(TAG, "Failed to persist asset index: ${e.message}")
            if (assetIndexTempFile.exists()) assetIndexTempFile.delete()
        }
    }

    private fun assetFileFor(cacheKey: String): File {
        val safeKey = cacheKey.filter { it.isLetterOrDigit() || it == '_' }
        return File(contentDir, "$safeKey.img")
    }

    private fun verifyInsideContentDir(file: File) {
        val base = contentDir.canonicalPath + File.separator
        require(file.canonicalPath.startsWith(base)) {
            "Refusing to write outside app-internal remote content cache."
        }
    }

    private fun signatureFor(asset: DownloadableAsset): String = "v${asset.version}|${asset.url}"

    private fun humanLabelFor(asset: DownloadableAsset): String = when (asset.category) {
        "board" -> "Board theme texture"
        "dice" -> "Dice skin texture"
        "frame" -> "Avatar frame art"
        else -> "Content asset"
    }

    private fun clearPending() {
        pendingManifest = null
        pendingManifestJson = null
        pendingManifestUrl = null
        pendingAssets = emptyList()
    }

    companion object {
        private const val TAG = "RemoteContentMgr"
        private const val PREFS_NAME = "ludo_remote_content_prefs"
        private const val KEY_LOCAL_CONTENT_VERSION = "local_content_version"
        private const val KEY_LAST_MANIFEST_URL = "last_manifest_url"
        private const val CONTENT_DIR_NAME = "remote_content"
        private const val MANIFEST_FILE_NAME = "manifest.json"
        private const val ASSET_INDEX_FILE_NAME = "asset_index.json"
        private const val MAX_REDIRECTS = 5
        private const val MAX_MANIFEST_BYTES = 1L * 1024L * 1024L
        private const val MAX_ASSET_BYTES = 8L * 1024L * 1024L
    }
}
