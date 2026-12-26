package com.example.content

import com.example.data.BoardThemeSpec
import com.example.data.DiceThemeSpec
import com.example.data.RemoteAvatarFrameSpec
import com.example.update.UpdateEvaluator
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

/** Remote Config settings driving announcements, live events, and content manifest discovery. */
data class RemoteContentConfig(
    val contentVersion: Long = 1L,
    val contentManifestUrl: String = "",
    val announcementEnabled: Boolean = false,
    val announcementTitle: String = "",
    val announcementMessage: String = "",
    val eventEnabled: Boolean = false,
    val eventTitle: String = "",
    val eventDescription: String = "",
    val eventImageUrl: String = "",
    val maintenanceMode: Boolean = false,
) {
    companion object {
        const val KEY_CONTENT_VERSION = "content_version"
        const val KEY_CONTENT_MANIFEST_URL = "content_manifest_url"
        const val KEY_ANNOUNCEMENT_ENABLED = "announcement_enabled"
        const val KEY_ANNOUNCEMENT_TITLE = "announcement_title"
        const val KEY_ANNOUNCEMENT_MESSAGE = "announcement_message"
        const val KEY_EVENT_ENABLED = "event_enabled"
        const val KEY_EVENT_TITLE = "event_title"
        const val KEY_EVENT_DESCRIPTION = "event_description"
        const val KEY_EVENT_IMAGE_URL = "event_image_url"
        const val KEY_MAINTENANCE_MODE = "maintenance_mode"
    }
}

data class RemoteEventBanner(
    val id: String,
    val title: String,
    val description: String,
    val imageUrl: String,
    val ctaLabel: String = "",
)

data class RemoteAnnouncement(
    val id: String,
    val title: String,
    val message: String,
    val severity: String = "info",
)

data class RemoteGameplaySettings(
    val quickMatchEnabled: Boolean = true,
    val maxEntryFee: Long = 50_000L,
    val showStakeBadges: Boolean = true,
)

/** Parsed JSON content manifest hosted remotely (Firebase Storage or HTTPS CDN). */
data class RemoteContentManifest(
    val contentVersion: Long = 1L,
    val title: String = "New Content Update",
    val description: String = "",
    val boardThemes: List<BoardThemeSpec> = emptyList(),
    val diceThemes: List<DiceThemeSpec> = emptyList(),
    val avatarFrames: List<RemoteAvatarFrameSpec> = emptyList(),
    val eventBanners: List<RemoteEventBanner> = emptyList(),
    val announcements: List<RemoteAnnouncement> = emptyList(),
    val dailyRewardCoins: List<Long> = emptyList(),
    val gameplaySettings: RemoteGameplaySettings = RemoteGameplaySettings(),
)

/** One downloadable image/texture asset described in a manifest. */
data class DownloadableAsset(
    val cacheKey: String,
    val category: String,
    val url: String,
    val version: Int,
)

/** UI state for the non-blocking in-game content update notification. */
sealed interface ContentSyncState {
    data object Idle : ContentSyncState

    data object Checking : ContentSyncState

    data class UpdateAvailable(
        val remoteVersion: Long,
        val localVersion: Long,
        val title: String,
        val description: String,
        val assetCount: Int,
    ) : ContentSyncState

    data class Downloading(
        val remoteVersion: Long,
        val progress: Float,
        val completedFiles: Int,
        val totalFiles: Int,
        val currentLabel: String,
    ) : ContentSyncState

    data class Completed(
        val version: Long,
        val downloadedCount: Int,
    ) : ContentSyncState

    data class Error(
        val message: String,
    ) : ContentSyncState
}

/** Pure, unit-testable JSON manifest parser and strict URL / file-type validator. */
object RemoteContentValidator {
    private val SAFE_ID_REGEX = Regex("^[a-z0-9_]{2,32}$")
    private val ALLOWED_ASSET_EXTENSIONS = setOf("png", "jpg", "jpeg", "webp")
    private val FORBIDDEN_EXTENSIONS = setOf("dex", "jar", "so", "apk", "sh", "js", "exe", "bin", "zip")

    fun isSafeId(id: String): Boolean = SAFE_ID_REGEX.matches(id)

    /** Validates HTTPS URL, blocks private IPs, and allows only safe static image extensions. */
    fun validateImageAssetUrl(rawUrl: String): Result<String> {
        val uri = UpdateEvaluator.validateDownloadUrl(rawUrl).getOrElse { return Result.failure(it) }
        val path = uri.path?.lowercase(Locale.ROOT).orEmpty()
        val ext = path.substringAfterLast('.', missingDelimiterValue = "")
        if (ext in FORBIDDEN_EXTENSIONS) {
            return Result.failure(IllegalArgumentException("Blocked executable/archive file type: .$ext"))
        }
        // Allow Firebase Storage URLs or explicit safe image extensions
        val isFirebaseStorage = uri.host?.lowercase(Locale.ROOT)?.contains("firebasestorage") == true ||
            uri.host?.lowercase(Locale.ROOT)?.contains("storage.googleapis.com") == true
        if (ext.isNotEmpty() && ext !in ALLOWED_ASSET_EXTENSIONS) {
            return Result.failure(IllegalArgumentException("Unsupported image asset format: .$ext"))
        }
        if (ext.isEmpty() && !isFirebaseStorage) {
            return Result.failure(IllegalArgumentException("Asset URL must point to a .png, .jpg, or .webp image."))
        }
        return Result.success(rawUrl.trim())
    }

    /** Validates manifest JSON URL (HTTPS + non-private host; blocks executable extensions). */
    fun validateManifestUrl(rawUrl: String): Result<String> {
        val uri = UpdateEvaluator.validateDownloadUrl(rawUrl).getOrElse { return Result.failure(it) }
        val ext = uri.path?.lowercase(Locale.ROOT).orEmpty().substringAfterLast('.', missingDelimiterValue = "")
        if (ext in FORBIDDEN_EXTENSIONS) {
            return Result.failure(IllegalArgumentException("Manifest URL points to a blocked file type."))
        }
        return Result.success(rawUrl.trim())
    }

    /** Inspects leading file bytes to confirm an asset is truly PNG, JPEG, or WEBP. */
    fun isValidImageMagic(bytes: ByteArray): Boolean {
        if (bytes.size < 12) return false
        val isPng = bytes[0] == 0x89.toByte() && bytes[1] == 0x50.toByte() &&
            bytes[2] == 0x4E.toByte() && bytes[3] == 0x47.toByte()
        val isJpeg = bytes[0] == 0xFF.toByte() && bytes[1] == 0xD8.toByte() &&
            bytes[2] == 0xFF.toByte()
        val isWebp = bytes[0] == 0x52.toByte() && bytes[1] == 0x49.toByte() &&
            bytes[2] == 0x46.toByte() && bytes[3] == 0x46.toByte() &&
            bytes[8] == 0x57.toByte() && bytes[9] == 0x45.toByte() &&
            bytes[10] == 0x42.toByte() && bytes[11] == 0x50.toByte()
        return isPng || isJpeg || isWebp
    }

    fun collectDownloadableAssets(manifest: RemoteContentManifest): List<DownloadableAsset> {
        val list = mutableListOf<DownloadableAsset>()
        manifest.boardThemes.forEach { b ->
            if (b.remoteAssetUrl.isNotBlank() && validateImageAssetUrl(b.remoteAssetUrl).isSuccess) {
                list.add(DownloadableAsset("board_${b.id}", "board", b.remoteAssetUrl, b.version))
            }
        }
        manifest.diceThemes.forEach { d ->
            if (d.remoteAssetUrl.isNotBlank() && validateImageAssetUrl(d.remoteAssetUrl).isSuccess) {
                list.add(DownloadableAsset("dice_${d.id}", "dice", d.remoteAssetUrl, d.version))
            }
        }
        manifest.avatarFrames.forEach { f ->
            if (f.remoteAssetUrl.isNotBlank() && validateImageAssetUrl(f.remoteAssetUrl).isSuccess) {
                list.add(DownloadableAsset("frame_${f.id}", "frame", f.remoteAssetUrl, f.version))
            }
        }
        return list
    }

    fun parseManifest(rawJson: String): Result<RemoteContentManifest> = runCatching {
        val root = JSONObject(rawJson)
        val version = root.optLong("content_version", 1L).coerceAtLeast(1L)
        val title = root.optString("title", "New Content Update").trim().take(48).ifBlank { "New Content Update" }
        val desc = root.optString("description", "").trim().take(180)

        val boards = mutableListOf<BoardThemeSpec>()
        root.optJSONArray("board_themes")?.let { arr ->
            for (i in 0 until minOf(arr.length(), 40)) {
                val obj = arr.optJSONObject(i) ?: continue
                val id = obj.optString("id").trim().lowercase(Locale.ROOT)
                if (!isSafeId(id)) continue
                val assetUrl = obj.optString("asset_url").trim()
                val safeUrl = if (assetUrl.isNotBlank() && validateImageAssetUrl(assetUrl).isSuccess) assetUrl else ""
                boards.add(
                    BoardThemeSpec(
                        id = id,
                        name = obj.optString("name", id).trim().take(28),
                        description = obj.optString("description", "").trim().take(100),
                        priceCoins = obj.optLong("price_coins", 0L).coerceIn(0L, 500_000L),
                        parchmentHex = obj.optString("parchment_hex", "#F6EFE0"),
                        parchmentAltHex = obj.optString("parchment_alt_hex", "#ECE2CE"),
                        tileLightHex = obj.optString("tile_light_hex", "#FCF7EC"),
                        tileDarkHex = obj.optString("tile_dark_hex", "#F2E9D6"),
                        borderInkHex = obj.optString("border_ink_hex", "#58422E"),
                        trimGoldHex = obj.optString("trim_gold_hex", "#E6B84C"),
                        yardInnerHex = obj.optString("yard_inner_hex", "#FAF5EA"),
                        tableFeltHex = obj.optString("table_felt_hex", "#1C4A38"),
                        carpetHex = obj.optString("carpet_hex", "#144736"),
                        wallHex = obj.optString("wall_hex", "#3D1C21"),
                        remoteAssetUrl = safeUrl,
                        version = obj.optInt("version", 1).coerceAtLeast(1),
                        isRemote = true,
                    ),
                )
            }
        }

        val dice = mutableListOf<DiceThemeSpec>()
        root.optJSONArray("dice_themes")?.let { arr ->
            for (i in 0 until minOf(arr.length(), 40)) {
                val obj = arr.optJSONObject(i) ?: continue
                val id = obj.optString("id").trim().lowercase(Locale.ROOT)
                if (!isSafeId(id)) continue
                val assetUrl = obj.optString("asset_url").trim()
                val safeUrl = if (assetUrl.isNotBlank() && validateImageAssetUrl(assetUrl).isSuccess) assetUrl else ""
                dice.add(
                    DiceThemeSpec(
                        id = id,
                        name = obj.optString("name", id).trim().take(28),
                        description = obj.optString("description", "").trim().take(100),
                        priceCoins = obj.optLong("price_coins", 0L).coerceIn(0L, 500_000L),
                        faceLightHex = obj.optString("face_light_hex", "#FFFCF4"),
                        faceDarkHex = obj.optString("face_dark_hex", "#E4D9C6"),
                        veinHex = obj.optString("vein_hex", "#968266"),
                        edgeHex = obj.optString("edge_hex", "#BEA880"),
                        pipPrimaryHex = obj.optString("pip_primary_hex", "#201C24"),
                        pipPrimaryLightHex = obj.optString("pip_primary_light_hex", "#484252"),
                        pipAccentHex = obj.optString("pip_accent_hex", "#C62A36"),
                        pipAccentLightHex = obj.optString("pip_accent_light_hex", "#E84A56"),
                        pipRimHex = obj.optString("pip_rim_hex", "#E6B84C"),
                        remoteAssetUrl = safeUrl,
                        version = obj.optInt("version", 1).coerceAtLeast(1),
                        isRemote = true,
                    ),
                )
            }
        }

        val frames = mutableListOf<RemoteAvatarFrameSpec>()
        root.optJSONArray("avatar_frames")?.let { arr ->
            for (i in 0 until minOf(arr.length(), 30)) {
                val obj = arr.optJSONObject(i) ?: continue
                val id = obj.optString("id").trim().lowercase(Locale.ROOT)
                if (!isSafeId(id)) continue
                val assetUrl = obj.optString("asset_url").trim()
                val safeUrl = if (assetUrl.isNotBlank() && validateImageAssetUrl(assetUrl).isSuccess) assetUrl else ""
                frames.add(
                    RemoteAvatarFrameSpec(
                        id = id,
                        name = obj.optString("name", id).trim().take(28),
                        description = obj.optString("description", "").trim().take(100),
                        priceCoins = obj.optLong("price_coins", 0L).coerceIn(0L, 500_000L),
                        primaryHex = obj.optString("primary_hex", "#E6B84C"),
                        secondaryHex = obj.optString("secondary_hex", "#6EF5B5"),
                        remoteAssetUrl = safeUrl,
                        version = obj.optInt("version", 1).coerceAtLeast(1),
                    ),
                )
            }
        }

        val events = mutableListOf<RemoteEventBanner>()
        root.optJSONArray("event_banners")?.let { arr ->
            for (i in 0 until minOf(arr.length(), 10)) {
                val obj = arr.optJSONObject(i) ?: continue
                val id = obj.optString("id", "evt_$i").trim().take(32)
                val evTitle = obj.optString("title", "").trim().take(48)
                if (evTitle.isEmpty()) continue
                val rawImg = obj.optString("image_url", "").trim()
                val safeImg = if (rawImg.isNotBlank() && validateImageAssetUrl(rawImg).isSuccess) rawImg else ""
                events.add(
                    RemoteEventBanner(
                        id = id,
                        title = evTitle,
                        description = obj.optString("description", "").trim().take(140),
                        imageUrl = safeImg,
                        ctaLabel = obj.optString("cta_label", "").trim().take(24),
                    ),
                )
            }
        }

        val announcements = mutableListOf<RemoteAnnouncement>()
        root.optJSONArray("announcements")?.let { arr ->
            for (i in 0 until minOf(arr.length(), 10)) {
                val obj = arr.optJSONObject(i) ?: continue
                val aTitle = obj.optString("title", "").trim().take(48)
                val aMsg = obj.optString("message", "").trim().take(200)
                if (aTitle.isEmpty() && aMsg.isEmpty()) continue
                announcements.add(
                    RemoteAnnouncement(
                        id = obj.optString("id", "ann_$i").trim().take(32),
                        title = aTitle,
                        message = aMsg,
                        severity = obj.optString("severity", "info").trim().lowercase(Locale.ROOT),
                    ),
                )
            }
        }

        val dailyRewards = mutableListOf<Long>()
        val drArr: JSONArray? = root.optJSONArray("daily_rewards")
        if (drArr != null && drArr.length() == 7) {
            for (i in 0 until 7) {
                dailyRewards.add(drArr.optLong(i, 150L).coerceIn(10L, 10_000L))
            }
        }

        val gsObj = root.optJSONObject("gameplay_settings")
        val gameplay = RemoteGameplaySettings(
            quickMatchEnabled = gsObj?.optBoolean("quick_match_enabled", true) ?: true,
            maxEntryFee = gsObj?.optLong("max_entry_fee", 50_000L)?.coerceIn(0L, 50_000L) ?: 50_000L,
            showStakeBadges = gsObj?.optBoolean("show_stake_badges", true) ?: true,
        )

        RemoteContentManifest(
            contentVersion = version,
            title = title,
            description = desc,
            boardThemes = boards,
            diceThemes = dice,
            avatarFrames = frames,
            eventBanners = events,
            announcements = announcements,
            dailyRewardCoins = dailyRewards,
            gameplaySettings = gameplay,
        )
    }
}
