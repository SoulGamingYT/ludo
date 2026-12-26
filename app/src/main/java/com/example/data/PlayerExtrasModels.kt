package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import androidx.annotation.DrawableRes
import com.example.R
import java.io.ByteArrayOutputStream
import java.util.Calendar
import java.util.TimeZone

/** Selectable luxury VIP avatar frames rendered around player avatars across the game. */
enum class AvatarFrame(
    val id: String,
    val label: String,
    val unlockHint: String,
    val isPrestige: Boolean = false,
) {
    NONE("none", "Minimal", "Available"),
    CLASSIC_GOLD("classic_gold", "Classic Gold", "Available"),
    ROYAL_EMERALD("royal_emerald", "Royal Emerald", "Available"),
    RUBY_ELITE("ruby_elite", "Ruby Elite", "Available"),
    SAPPHIRE_FROST("sapphire_frost", "Sapphire Frost", "Available"),
    IMPERIAL_CROWN("imperial_crown", "Imperial Crown", "Win 3 matches or claim 3 achievements", isPrestige = true),
    OBSIDIAN_DIAMOND("obsidian_diamond", "Obsidian Diamond", "7-day streak or 5,000 coins earned", isPrestige = true);

    fun isUnlocked(
        wins: Long,
        claimedAchievementsCount: Int,
        loginStreakDays: Long,
        totalCoinsEarned: Long,
    ): Boolean = when (this) {
        IMPERIAL_CROWN -> wins >= 3L || claimedAchievementsCount >= 3
        OBSIDIAN_DIAMOND -> loginStreakDays >= 7L || totalCoinsEarned >= 5_000L
        else -> true
    }

    companion object {
        fun fromId(raw: String?): AvatarFrame =
            entries.firstOrNull { it.id == raw?.trim()?.lowercase() } ?: CLASSIC_GOLD
    }
}

/** Built-in VIP portrait avatars plus initial, 3D emblem, and custom uploaded photo modes. */
enum class PresetAvatar(
    val id: String,
    val label: String,
    @param:DrawableRes val drawableRes: Int? = null,
) {
    INITIAL("initial", "Initial", null),
    CHARACTER("character", "Emblem", null),
    ROYAL_MONARCH("preset_royal", "Monarch", R.drawable.avatar_royal_monarch_1798300802109),
    EMERALD_STRATEGIST("preset_emerald", "Strategist", R.drawable.avatar_emerald_strategist_1798300804253),
    SAPPHIRE_CHAMPION("preset_sapphire", "Champion", R.drawable.avatar_sapphire_champion_1798300830504),
    CUSTOM("custom", "Photo", null);

    companion object {
        fun fromId(raw: String?): PresetAvatar =
            entries.firstOrNull { it.id == raw?.trim()?.lowercase() } ?: INITIAL
    }
}

/** One entry in the 7-day Monday-to-Sunday daily login reward schedule. */
data class DailyRewardDay(
    val dayIndex: Int, // 0 = Monday .. 6 = Sunday
    val shortName: String,
    val fullName: String,
    val rewardCoins: Long,
    val isJackpot: Boolean = false,
)

/** API-24-safe calendar helpers for the Monday -> Sunday daily login reward track. */
object WeeklyLoginCalendar {
    val DAYS: List<DailyRewardDay> = listOf(
        DailyRewardDay(0, "MON", "Monday", 150L),
        DailyRewardDay(1, "TUE", "Tuesday", 200L),
        DailyRewardDay(2, "WED", "Wednesday", 250L),
        DailyRewardDay(3, "THU", "Thursday", 350L),
        DailyRewardDay(4, "FRI", "Friday", 450L),
        DailyRewardDay(5, "SAT", "Saturday", 600L),
        DailyRewardDay(6, "SUN", "Sunday", 1_000L, isJackpot = true),
    )

    fun dayIndexMonToSun(
        nowMillis: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault(),
    ): Int {
        val cal = Calendar.getInstance(timeZone).apply { this.timeInMillis = nowMillis }
        val dow = cal.get(Calendar.DAY_OF_WEEK) // Sun=1, Mon=2, ..., Sat=7
        return (dow - Calendar.MONDAY + 7) % 7
    }

    /** Stable Monday date key (e.g. 20261221) so Mon..Sun always resets cleanly every Monday. */
    fun weekIdFor(
        nowMillis: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault(),
    ): Long {
        val cal = Calendar.getInstance(timeZone).apply { this.timeInMillis = nowMillis }
        val offset = (cal.get(Calendar.DAY_OF_WEEK) - Calendar.MONDAY + 7) % 7
        cal.add(Calendar.DAY_OF_MONTH, -offset)
        val year = cal.get(Calendar.YEAR).toLong()
        val month = (cal.get(Calendar.MONTH) + 1).toLong()
        val day = cal.get(Calendar.DAY_OF_MONTH).toLong()
        return year * 10_000L + month * 100L + day
    }

    /** UTC day ordinal representing the user's local calendar date (compatible with lastDailyClaimDay). */
    fun calendarEpochDay(
        nowMillis: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault(),
    ): Long {
        val local = Calendar.getInstance(timeZone).apply { this.timeInMillis = nowMillis }
        val utcMidnight = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            clear()
            set(
                local.get(Calendar.YEAR),
                local.get(Calendar.MONTH),
                local.get(Calendar.DAY_OF_MONTH),
            )
        }
        return utcMidnight.timeInMillis / 86_400_000L
    }

    fun effectiveClaimedDays(
        storedWeekId: Long,
        storedClaimedDays: List<Long>,
        currentWeekId: Long,
    ): Set<Int> {
        if (storedWeekId != currentWeekId) return emptySet()
        return storedClaimedDays.map { it.toInt() }.filter { it in 0..6 }.toSet()
    }

    fun daysWithOverrides(remoteOverride: List<Long> = emptyList()): List<DailyRewardDay> {
        if (remoteOverride.size != 7) return DAYS
        return DAYS.mapIndexed { idx, day ->
            val override = remoteOverride[idx].coerceIn(10L, 10_000L)
            day.copy(rewardCoins = override)
        }
    }

    fun rewardForDay(dayIndex: Int, remoteOverride: List<Long> = emptyList()): Long =
        daysWithOverrides(remoteOverride).getOrNull(dayIndex.coerceIn(0, 6))?.rewardCoins ?: 150L
}

enum class AchievementCategory(val label: String) {
    MATCHES("Matches"),
    COMBAT("Captures"),
    FORTUNE("Coins & Rank"),
    LOYALTY("Rewards & Style"),
}

data class AchievementDef(
    val id: String,
    val title: String,
    val description: String,
    val category: AchievementCategory,
    val target: Long,
    val rewardCoins: Long,
)

data class AchievementProgress(
    val def: AchievementDef,
    val current: Long,
    val isUnlocked: Boolean,
    val isClaimed: Boolean,
) {
    val canClaim: Boolean get() = isUnlocked && !isClaimed
    val fraction: Float get() = if (def.target <= 0L) 1f else (current.toFloat() / def.target.toFloat()).coerceIn(0f, 1f)
}

object AchievementCatalog {
    val ALL: List<AchievementDef> = listOf(
        AchievementDef(
            id = "first_win",
            title = "First Victory",
            description = "Win your first online match.",
            category = AchievementCategory.MATCHES,
            target = 1L,
            rewardCoins = 200L,
        ),
        AchievementDef(
            id = "rising_star",
            title = "Rising Star",
            description = "Win 5 online matches.",
            category = AchievementCategory.MATCHES,
            target = 5L,
            rewardCoins = 600L,
        ),
        AchievementDef(
            id = "grand_monarch",
            title = "Grand Monarch",
            description = "Win 15 online matches.",
            category = AchievementCategory.MATCHES,
            target = 15L,
            rewardCoins = 1_500L,
        ),
        AchievementDef(
            id = "seasoned_player",
            title = "Table Regular",
            description = "Complete 10 online matches.",
            category = AchievementCategory.MATCHES,
            target = 10L,
            rewardCoins = 400L,
        ),
        AchievementDef(
            id = "sharp_shooter",
            title = "Sharp Striker",
            description = "Capture 5 opponent pawns online.",
            category = AchievementCategory.COMBAT,
            target = 5L,
            rewardCoins = 300L,
        ),
        AchievementDef(
            id = "tactician",
            title = "Master Tactician",
            description = "Capture 25 opponent pawns online.",
            category = AchievementCategory.COMBAT,
            target = 25L,
            rewardCoins = 800L,
        ),
        AchievementDef(
            id = "elo_climber",
            title = "ELO Climber",
            description = "Reach 1,100 ELO rating.",
            category = AchievementCategory.FORTUNE,
            target = 1_100L,
            rewardCoins = 500L,
        ),
        AchievementDef(
            id = "royal_fortune",
            title = "Coin Baron",
            description = "Earn 5,000 lifetime Gold Coins.",
            category = AchievementCategory.FORTUNE,
            target = 5_000L,
            rewardCoins = 750L,
        ),
        AchievementDef(
            id = "high_roller",
            title = "Mansion High Roller",
            description = "Earn 25,000 lifetime Gold Coins.",
            category = AchievementCategory.FORTUNE,
            target = 25_000L,
            rewardCoins = 2_000L,
        ),
        AchievementDef(
            id = "daily_devotee",
            title = "3-Day Streak",
            description = "Claim daily login rewards 3 days in a row.",
            category = AchievementCategory.LOYALTY,
            target = 3L,
            rewardCoins = 300L,
        ),
        AchievementDef(
            id = "weekly_monarch",
            title = "Weekly Monarch",
            description = "Reach a 7-day daily login streak.",
            category = AchievementCategory.LOYALTY,
            target = 7L,
            rewardCoins = 1_200L,
        ),
        AchievementDef(
            id = "style_icon",
            title = "Royal Makeover",
            description = "Equip a VIP portrait, custom photo, or non-default frame.",
            category = AchievementCategory.LOYALTY,
            target = 1L,
            rewardCoins = 150L,
        ),
    )

    fun findById(id: String): AchievementDef? = ALL.firstOrNull { it.id == id }

    fun evaluate(profile: UserProfile?): List<AchievementProgress> {
        val wins = profile?.wins ?: 0L
        val games = profile?.gamesPlayed ?: 0L
        val captures = profile?.captures ?: 0L
        val rating = profile?.rating ?: 1_000L
        val earned = profile?.totalCoinsEarned ?: 0L
        val streak = profile?.loginStreakDays ?: 0L
        val avatarId = profile?.avatarId.orEmpty()
        val avatarFrame = profile?.avatarFrame.orEmpty()
        val customSet = !profile?.customAvatarData.isNullOrBlank()
        val hasCustomized = customSet ||
            (avatarId.isNotBlank() && avatarId != PresetAvatar.INITIAL.id) ||
            (avatarFrame.isNotBlank() && avatarFrame != AvatarFrame.CLASSIC_GOLD.id && avatarFrame != AvatarFrame.NONE.id)
        val claimedSet = profile?.claimedAchievements.orEmpty().toSet()

        return ALL.map { def ->
            val current = when (def.id) {
                "first_win", "rising_star", "grand_monarch" -> wins
                "seasoned_player" -> games
                "sharp_shooter", "tactician" -> captures
                "elo_climber" -> rating
                "royal_fortune", "high_roller" -> earned
                "daily_devotee", "weekly_monarch" -> streak
                "style_icon" -> if (hasCustomized) 1L else 0L
                else -> 0L
            }.coerceAtLeast(0L)
            AchievementProgress(
                def = def,
                current = current.coerceAtMost(def.target),
                isUnlocked = current >= def.target,
                isClaimed = def.id in claimedSet,
            )
        }
    }
}

/** Zero-permission custom avatar encoder/decoder using Photo Picker Uri -> compact JPEG Base64 data URI. */
object AvatarImageEncoder {
    private const val MAX_DATA_URI_CHARS = 28_000
    private const val JPEG_PREFIX = "data:image/jpeg;base64,"
    private const val PNG_PREFIX = "data:image/png;base64,"

    fun encodeFromUri(context: Context, uri: Uri): Result<String> = runCatching {
        val resolver = context.contentResolver
        val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, boundsOpts)
        } ?: error("Unable to open selected image.")

        val srcW = boundsOpts.outWidth
        val srcH = boundsOpts.outHeight
        require(srcW > 0 && srcH > 0) { "Selected file is not a valid image." }

        var sample = 1
        while (srcW / sample > 640 && srcH / sample > 640) {
            sample *= 2
        }

        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sample }
        val raw = resolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, decodeOpts)
        } ?: error("Could not decode image.")

        val side = minOf(raw.width, raw.height)
        val x = (raw.width - side) / 2
        val y = (raw.height - side) / 2
        val cropped = Bitmap.createBitmap(raw, x, y, side, side)
        if (cropped !== raw) raw.recycle()

        val attempts = listOf(160 to 72, 160 to 56, 128 to 58, 112 to 48)
        var encoded: String? = null
        try {
            for ((targetSize, quality) in attempts) {
                val scaled = Bitmap.createScaledBitmap(cropped, targetSize, targetSize, true)
                try {
                    val out = ByteArrayOutputStream()
                    scaled.compress(Bitmap.CompressFormat.JPEG, quality, out)
                    val candidate = JPEG_PREFIX + Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
                    if (candidate.length <= MAX_DATA_URI_CHARS) {
                        encoded = candidate
                        break
                    }
                } finally {
                    if (scaled !== cropped) scaled.recycle()
                }
            }
        } finally {
            cropped.recycle()
        }

        encoded ?: error("Photo is too detailed to upload. Please pick a simpler photo.")
    }

    fun decodeDataUriBytes(dataUri: String?): ByteArray? {
        if (dataUri.isNullOrBlank() || dataUri.length > 32_000) return null
        val b64 = when {
            dataUri.startsWith(JPEG_PREFIX) -> dataUri.removePrefix(JPEG_PREFIX)
            dataUri.startsWith(PNG_PREFIX) -> dataUri.removePrefix(PNG_PREFIX)
            else -> return null
        }
        return try {
            Base64.decode(b64, Base64.DEFAULT)
        } catch (_: Exception) {
            null
        }
    }
}
