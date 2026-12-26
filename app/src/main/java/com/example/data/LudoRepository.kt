package com.example.data

import com.example.game3d.CharacterLook
import com.example.game3d.GameRules
import com.example.game3d.LudoBoardGeometry
import com.example.game3d.LudoGameState
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlin.random.Random

/** Real-time Firestore repository for player profiles, matchmaking lobbies, and synchronized Ludo matches. */
class LudoRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
) {
    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

    private fun sanitizeDisplayName(raw: String?): String {
        val trimmed = raw?.trim().orEmpty().replace(Regex("\\s+"), " ")
        return trimmed.ifBlank { "Player" }.take(24)
    }

    private fun generateRoomCode(): String {
        val chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        return buildString {
            repeat(6) { append(chars[Random.nextInt(chars.length)]) }
        }
    }

    private fun seatOrderFor(maxPlayers: Int): List<Int> = when (maxPlayers) {
        2 -> listOf(0, 2)
        3 -> listOf(0, 1, 2)
        else -> listOf(0, 1, 2, 3)
    }

    // --- Public Leaderboard (email-free projection at /leaderboard/{uid}) ---

    fun observeLeaderboard(): Flow<List<LeaderboardEntry>> = flow {
        val uid = requireUserId()
        val path = "leaderboard"
        emitAll(
            db.collection("leaderboard")
                .limit(100)
                .snapshots()
                .map { snap ->
                    snap.toObjects(LeaderboardEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.coins }
                }
                .catch { error ->
                    val fe = unwrapFirestoreError(error)
                    if (fe == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fe ?: error, OperationType.LIST, path)
                    }
                    throw error
                },
        )
    }

    private suspend fun syncLeaderboardEntry(uid: String) {
        try {
            val snap = db.collection("users").document(uid).get().await()
            if (!snap.exists()) return
            val displayName = sanitizeDisplayName(snap.getString("displayName"))
            val title = snap.getString("title")?.trim().orEmpty().take(32)
            val characterLook = snap.getString("characterLook")?.takeIf { it.isNotBlank() }?.take(64)
                ?: CharacterLook.DEFAULT_ENCODED
            val avatarId = snap.getString("avatarId")?.takeIf { it.isNotBlank() }?.take(32) ?: "initial"
            val avatarFrame = snap.getString("avatarFrame")?.takeIf { it.isNotBlank() }?.take(32) ?: "classic_gold"
            val customAvatarData = snap.getString("customAvatarData").orEmpty().take(32_000)
            val coins = (snap.getLong("coins") ?: 1000L).coerceIn(0L, 100_000_000L)
            val wins = (snap.getLong("wins") ?: 0L).coerceAtLeast(0L)
            val gamesPlayed = (snap.getLong("gamesPlayed") ?: 0L).coerceAtLeast(0L)
            val captures = (snap.getLong("captures") ?: 0L).coerceAtLeast(0L)
            val rating = (snap.getLong("rating") ?: 1000L).coerceIn(0L, 10_000L)

            db.collection("leaderboard").document(uid).set(
                mapOf(
                    "userId" to uid,
                    "displayName" to displayName,
                    "title" to title,
                    "characterLook" to characterLook,
                    "avatarId" to avatarId,
                    "avatarFrame" to avatarFrame,
                    "customAvatarData" to customAvatarData,
                    "coins" to coins,
                    "wins" to wins,
                    "gamesPlayed" to gamesPlayed,
                    "captures" to captures,
                    "rating" to rating,
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            ).await()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // Non-fatal: keep profile/coin mutations successful even if leaderboard projection lags.
        }
    }

    // --- Global Economy Config ---

    fun observeEconomyConfig(): Flow<EconomyConfig> = flow {
        val path = "config/economy"
        emitAll(
            db.collection("config").document("economy")
                .snapshots()
                .map { snap ->
                    snap.toObject(EconomyConfig::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        ?: EconomyConfig()
                }
                .catch { error ->
                    val fe = unwrapFirestoreError(error)
                    if (fe == null && error is CancellationException) throw error
                    emit(EconomyConfig())
                },
        )
    }

    suspend fun updateEconomyConfig(config: EconomyConfig): Result<Unit> {
        val path = "config/economy"
        return try {
            requireUserId()
            db.collection("config").document("economy").set(
                mapOf(
                    "startingCoins" to config.startingCoins.coerceIn(0L, 5000L),
                    "dailyBonusCoins" to config.dailyBonusCoins.coerceIn(0L, 50000L),
                    "winRewardCoins" to config.winRewardCoins.coerceIn(0L, 50000L),
                    "captureRewardCoins" to config.captureRewardCoins.coerceIn(0L, 10000L),
                    "participationRewardCoins" to config.participationRewardCoins.coerceIn(0L, 10000L),
                    "maintenanceBanner" to config.maintenanceBanner.trim().take(120),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- Admin Moderation (enforced by firestore.rules for asjidmalik51@gmail.com) ---

    fun observeAllUsers(): Flow<List<UserProfile>> = flow {
        val uid = requireUserId()
        val path = "users"
        emitAll(
            db.collection("users")
                .limit(100)
                .snapshots()
                .map { snap ->
                    snap.toObjects(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.coins }
                }
                .catch { error ->
                    val fe = unwrapFirestoreError(error)
                    if (fe == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fe ?: error, OperationType.LIST, path)
                    }
                    throw error
                },
        )
    }

    fun observeAllMatchesAdmin(): Flow<List<LudoMatch>> = flow {
        val uid = requireUserId()
        val path = "matches"
        emitAll(
            db.collection("matches")
                .limit(60)
                .snapshots()
                .map { snap ->
                    snap.toObjects(LudoMatch::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt?.seconds ?: 0L }
                }
                .catch { error ->
                    val fe = unwrapFirestoreError(error)
                    if (fe == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fe ?: error, OperationType.LIST, path)
                    }
                    throw error
                },
        )
    }

    suspend fun adminUpdateUser(
        targetUid: String,
        newCoins: Long,
        newRating: Long,
        newTitle: String,
    ): Result<Unit> {
        val path = "users/$targetUid"
        return try {
            requireUserId()
            val safeCoins = newCoins.coerceIn(0L, 100_000_000L)
            val safeRating = newRating.coerceIn(0L, 10_000L)
            val cleanTitle = newTitle.trim().replace(Regex("\\s+"), " ").take(32)
            db.runTransaction { tx ->
                val ref = db.collection("users").document(targetUid)
                val snap = tx.get(ref)
                val oldCoins = snap.getLong("coins") ?: 0L
                val oldTotal = snap.getLong("totalCoinsEarned") ?: 0L
                val deltaEarned = (safeCoins - oldCoins).coerceAtLeast(0L)
                tx.update(
                    ref,
                    mapOf(
                        "coins" to safeCoins,
                        "totalCoinsEarned" to (oldTotal + deltaEarned).coerceAtMost(1_000_000_000L),
                        "rating" to safeRating,
                        "title" to cleanTitle,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                )
            }.await()
            syncLeaderboardEntry(targetUid)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun adminDeleteMatch(matchId: String): Result<Unit> {
        val path = "matches/$matchId"
        return try {
            requireUserId()
            db.collection("matches").document(matchId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- User Profile & Gold Coins ---

    fun observeUserProfile(uid: String): Flow<UserProfile?> = flow {
        require(uid.isNotBlank()) { "UID must not be blank" }
        val path = "users/$uid"
        emitAll(
            db.collection("users").document(uid)
                .snapshots()
                .map { snap ->
                    snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val fe = unwrapFirestoreError(error)
                    if (fe == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fe ?: error, OperationType.GET, path)
                    }
                    throw error
                },
        )
    }

    suspend fun ensureUserProfile(
        uid: String,
        rawName: String?,
        email: String? = null,
        startingCoins: Long = 1000L,
    ): Result<Unit> {
        val path = "users/$uid"
        return try {
            val activeUid = requireUserId()
            check(activeUid == uid) { "Active user changed; refusing cross-user write." }
            val ref = db.collection("users").document(uid)
            val snap = ref.get().await()
            val cleanEmail = email?.trim().orEmpty().take(128)
            if (!snap.exists()) {
                val payload = mapOf(
                    "userId" to uid,
                    "displayName" to sanitizeDisplayName(rawName),
                    "email" to cleanEmail,
                    "title" to "Royal Strategist",
                    "bio" to "",
                    "characterLook" to CharacterLook.DEFAULT_ENCODED,
                    "avatarId" to PresetAvatar.INITIAL.id,
                    "avatarFrame" to AvatarFrame.CLASSIC_GOLD.id,
                    "customAvatarData" to "",
                    "equippedBoardTheme" to ThemeCatalog.DEFAULT_BOARD_ID,
                    "equippedDiceTheme" to ThemeCatalog.DEFAULT_DICE_ID,
                    "ownedBoardThemes" to listOf(ThemeCatalog.DEFAULT_BOARD_ID),
                    "ownedDiceThemes" to listOf(ThemeCatalog.DEFAULT_DICE_ID),
                    "coins" to startingCoins.coerceIn(0L, 5000L),
                    "totalCoinsEarned" to 0L,
                    "lastDailyClaimDay" to 0L,
                    "weeklyRewardWeekId" to 0L,
                    "weeklyClaimedDays" to emptyList<Long>(),
                    "loginStreakDays" to 0L,
                    "claimedAchievements" to emptyList<String>(),
                    "wins" to 0L,
                    "gamesPlayed" to 0L,
                    "captures" to 0L,
                    "rating" to 1000L,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                ref.set(payload).await()
            } else {
                // Backfill email or new optional profile fields on legacy profiles silently
                val updates = mutableMapOf<String, Any>()
                if (cleanEmail.isNotBlank() && snap.getString("email").isNullOrBlank()) {
                    updates["email"] = cleanEmail
                }
                if (!snap.contains("coins")) {
                    updates["coins"] = startingCoins.coerceIn(0L, 5000L)
                }
                if (!snap.contains("totalCoinsEarned")) updates["totalCoinsEarned"] = 0L
                if (!snap.contains("lastDailyClaimDay")) updates["lastDailyClaimDay"] = 0L
                if (!snap.contains("avatarId")) updates["avatarId"] = PresetAvatar.INITIAL.id
                if (!snap.contains("avatarFrame")) updates["avatarFrame"] = AvatarFrame.CLASSIC_GOLD.id
                if (!snap.contains("customAvatarData")) updates["customAvatarData"] = ""
                if (!snap.contains("equippedBoardTheme")) updates["equippedBoardTheme"] = ThemeCatalog.DEFAULT_BOARD_ID
                if (!snap.contains("equippedDiceTheme")) updates["equippedDiceTheme"] = ThemeCatalog.DEFAULT_DICE_ID
                if (!snap.contains("ownedBoardThemes")) updates["ownedBoardThemes"] = listOf(ThemeCatalog.DEFAULT_BOARD_ID)
                if (!snap.contains("ownedDiceThemes")) updates["ownedDiceThemes"] = listOf(ThemeCatalog.DEFAULT_DICE_ID)
                if (!snap.contains("weeklyRewardWeekId")) updates["weeklyRewardWeekId"] = 0L
                if (!snap.contains("weeklyClaimedDays")) updates["weeklyClaimedDays"] = emptyList<Long>()
                if (!snap.contains("loginStreakDays")) updates["loginStreakDays"] = 0L
                if (!snap.contains("claimedAchievements")) updates["claimedAchievements"] = emptyList<String>()
                if (updates.isNotEmpty()) {
                    updates["updatedAt"] = FieldValue.serverTimestamp()
                    ref.update(updates).await()
                }
            }
            syncLeaderboardEntry(uid)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    /** Unified Monday-to-Sunday daily login reward claim transaction (prevents double claiming across UI surfaces). */
    suspend fun claimDailyLoginReward(
        uid: String,
        remoteDailyRewards: List<Long> = emptyList(),
    ): Result<Pair<Long, Long>> {
        val path = "users/$uid"
        val now = System.currentTimeMillis()
        val todayEpochDay = WeeklyLoginCalendar.calendarEpochDay(now)
        val currentWeekId = WeeklyLoginCalendar.weekIdFor(now)
        val dayIndex = WeeklyLoginCalendar.dayIndexMonToSun(now)
        val rewardCoins = WeeklyLoginCalendar.rewardForDay(dayIndex, remoteDailyRewards)
        return try {
            val activeUid = requireUserId()
            check(activeUid == uid) { "Active user changed." }
            val ref = db.collection("users").document(uid)
            val resultPair = db.runTransaction { tx ->
                val snap = tx.get(ref)
                val lastDay = snap.getLong("lastDailyClaimDay") ?: 0L
                if (todayEpochDay <= lastDay) {
                    throw IllegalStateException("Today's reward is already claimed. Come back tomorrow!")
                }
                val curCoins = snap.getLong("coins") ?: 1000L
                val curEarned = snap.getLong("totalCoinsEarned") ?: 0L
                val storedWeekId = snap.getLong("weeklyRewardWeekId") ?: 0L
                @Suppress("UNCHECKED_CAST")
                val existingDays = (snap.get("weeklyClaimedDays") as? List<*>)
                    ?.mapNotNull { (it as? Number)?.toLong() }
                    ?.filter { it in 0L..6L }
                    .orEmpty()
                val updatedDays = if (storedWeekId == currentWeekId) {
                    (existingDays + dayIndex.toLong()).distinct().sorted()
                } else {
                    listOf(dayIndex.toLong())
                }
                val prevStreak = snap.getLong("loginStreakDays") ?: 0L
                val nextStreak = if (lastDay > 0L && todayEpochDay == lastDay + 1L) {
                    (prevStreak + 1L).coerceAtMost(10_000L)
                } else {
                    1L
                }
                val nextCoins = (curCoins + rewardCoins).coerceAtMost(100_000_000L)
                tx.update(
                    ref,
                    mapOf(
                        "coins" to nextCoins,
                        "totalCoinsEarned" to curEarned + rewardCoins,
                        "lastDailyClaimDay" to todayEpochDay,
                        "weeklyRewardWeekId" to currentWeekId,
                        "weeklyClaimedDays" to updatedDays,
                        "loginStreakDays" to nextStreak,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                )
                rewardCoins to nextCoins
            }.await()
            syncLeaderboardEntry(uid)
            Result.success(resultPair)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    /** Verifies unlock criteria inside a transaction and awards a one-time Gold Coin reward for the achievement. */
    suspend fun claimAchievement(uid: String, achievementId: String): Result<Long> {
        val def = AchievementCatalog.findById(achievementId)
            ?: return Result.failure(IllegalArgumentException("Unknown achievement."))
        val path = "users/$uid"
        return try {
            val activeUid = requireUserId()
            check(activeUid == uid) { "Active user changed." }
            val ref = db.collection("users").document(uid)
            val newBalance = db.runTransaction { tx ->
                val snap = tx.get(ref)
                val profile = snap.toObject(UserProfile::class.java)
                    ?: throw IllegalStateException("Profile not found.")
                if (achievementId in profile.claimedAchievements) {
                    throw IllegalStateException("Reward already claimed.")
                }
                val progress = AchievementCatalog.evaluate(profile).firstOrNull { it.def.id == achievementId }
                    ?: throw IllegalStateException("Achievement unavailable.")
                if (!progress.isUnlocked) {
                    throw IllegalStateException("Complete this achievement first to claim its reward.")
                }
                val curCoins = snap.getLong("coins") ?: 1000L
                val curEarned = snap.getLong("totalCoinsEarned") ?: 0L
                val nextCoins = (curCoins + def.rewardCoins).coerceAtMost(100_000_000L)
                val updatedClaims = (profile.claimedAchievements + achievementId).distinct().take(50)
                tx.update(
                    ref,
                    mapOf(
                        "coins" to nextCoins,
                        "totalCoinsEarned" to curEarned + def.rewardCoins,
                        "claimedAchievements" to updatedClaims,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                )
                nextCoins
            }.await()
            syncLeaderboardEntry(uid)
            Result.success(newBalance)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    /** Atomically purchases (if locked) and equips a Board theme using Gold Coins. */
    suspend fun purchaseAndEquipBoardTheme(uid: String, theme: BoardThemeSpec): Result<Long> =
        transactThemePurchase(
            uid = uid,
            themeId = theme.id,
            priceCoins = theme.priceCoins.coerceAtLeast(0L),
            defaultId = ThemeCatalog.DEFAULT_BOARD_ID,
            ownedField = "ownedBoardThemes",
            equippedField = "equippedBoardTheme",
            themeLabel = theme.name,
        )

    /** Atomically purchases (if locked) and equips a Dice theme using Gold Coins. */
    suspend fun purchaseAndEquipDiceTheme(uid: String, theme: DiceThemeSpec): Result<Long> =
        transactThemePurchase(
            uid = uid,
            themeId = theme.id,
            priceCoins = theme.priceCoins.coerceAtLeast(0L),
            defaultId = ThemeCatalog.DEFAULT_DICE_ID,
            ownedField = "ownedDiceThemes",
            equippedField = "equippedDiceTheme",
            themeLabel = theme.name,
        )

    private suspend fun transactThemePurchase(
        uid: String,
        themeId: String,
        priceCoins: Long,
        defaultId: String,
        ownedField: String,
        equippedField: String,
        themeLabel: String,
    ): Result<Long> {
        val path = "users/$uid"
        return try {
            val activeUid = requireUserId()
            check(activeUid == uid) { "Active user changed." }
            val ref = db.collection("users").document(uid)
            val newBalance = db.runTransaction { tx ->
                val snap = tx.get(ref)
                val curCoins = snap.getLong("coins") ?: 1000L
                val existingOwned = (snap.get(ownedField) as? List<*>)
                    ?.mapNotNull { it as? String }
                    .orEmpty()
                    .toMutableSet()
                existingOwned.add(defaultId)

                val alreadyOwned = priceCoins <= 0L || themeId in existingOwned
                val nextCoins = if (alreadyOwned) {
                    curCoins
                } else {
                    if (curCoins < priceCoins) {
                        throw IllegalStateException("Need ${priceCoins} Gold Coins for $themeLabel (you have $curCoins).")
                    }
                    curCoins - priceCoins
                }
                existingOwned.add(themeId)
                tx.update(
                    ref,
                    mapOf(
                        "coins" to nextCoins,
                        ownedField to existingOwned.toList().take(60),
                        equippedField to themeId.take(32),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                )
                nextCoins
            }.await()
            syncLeaderboardEntry(uid)
            Result.success(newBalance)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun adjustCoins(uid: String, delta: Long, countAsEarned: Boolean = false): Result<Long> {
        if (delta == 0L) return Result.success(0L)
        val path = "users/$uid"
        return try {
            val activeUid = requireUserId()
            check(activeUid == uid) { "Active user changed." }
            val ref = db.collection("users").document(uid)
            val updated = db.runTransaction { tx ->
                val snap = tx.get(ref)
                val cur = snap.getLong("coins") ?: 1000L
                val next = cur + delta
                if (next < 0L) throw IllegalStateException("Insufficient Gold Coins (need ${-delta}, have $cur).")
                val safeNext = next.coerceAtMost(100_000_000L)
                val map = mutableMapOf<String, Any>(
                    "coins" to safeNext,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                if (countAsEarned && delta > 0L) {
                    val curEarned = snap.getLong("totalCoinsEarned") ?: 0L
                    map["totalCoinsEarned"] = curEarned + delta
                }
                tx.update(ref, map)
                safeNext
            }.await()
            syncLeaderboardEntry(uid)
            Result.success(updated)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateUserProfile(
        uid: String,
        rawDisplayName: String,
        rawTitle: String,
        rawBio: String,
        characterLook: CharacterLook,
        avatarId: String = PresetAvatar.INITIAL.id,
        avatarFrame: String = AvatarFrame.CLASSIC_GOLD.id,
        customAvatarData: String = "",
    ): Result<Unit> {
        val path = "users/$uid"
        return try {
            val activeUid = requireUserId()
            check(activeUid == uid) { "Active user changed; refusing cross-user write." }
            val cleanName = sanitizeDisplayName(rawDisplayName)
            val cleanTitle = rawTitle.trim().replace(Regex("\\s+"), " ").take(32)
            val cleanBio = rawBio.trim().take(80)
            val encodedLook = characterLook.normalized().encode().take(64)
            val safeAvatarId = PresetAvatar.fromId(avatarId).id
            val safeFrame = AvatarFrame.fromId(avatarFrame).id
            val safeCustomData = if (customAvatarData.length <= 32_000 &&
                (customAvatarData.isEmpty() || customAvatarData.startsWith("data:image/"))
            ) {
                customAvatarData
            } else {
                ""
            }
            db.collection("users").document(uid).update(
                mapOf(
                    "displayName" to cleanName,
                    "title" to cleanTitle,
                    "bio" to cleanBio,
                    "characterLook" to encodedLook,
                    "avatarId" to safeAvatarId,
                    "avatarFrame" to safeFrame,
                    "customAvatarData" to safeCustomData,
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            ).await()
            syncLeaderboardEntry(uid)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun recordMatchResult(
        uid: String,
        won: Boolean,
        capturesEarned: Int,
        coinsAwarded: Long = 0L,
    ): Result<Unit> {
        val path = "users/$uid"
        return try {
            val activeUid = requireUserId()
            check(activeUid == uid) { "Active user changed; refusing cross-user write." }
            val deltaRating = if (won) 28L else -8L
            val safeCoinsAward = coinsAwarded.coerceIn(0L, 210_000L)
            db.runTransaction { tx ->
                val ref = db.collection("users").document(uid)
                val snap = tx.get(ref)
                val curRating = (snap.getLong("rating") ?: 1000L)
                val newRating = (curRating + deltaRating).coerceIn(0L, 10000L)
                val curCoins = snap.getLong("coins") ?: 1000L
                val curEarned = snap.getLong("totalCoinsEarned") ?: 0L
                tx.update(
                    ref,
                    mapOf(
                        "wins" to FieldValue.increment(if (won) 1L else 0L),
                        "gamesPlayed" to FieldValue.increment(1L),
                        "captures" to FieldValue.increment(capturesEarned.coerceAtLeast(0).toLong()),
                        "rating" to newRating,
                        "coins" to (curCoins + safeCoinsAward).coerceAtMost(100_000_000L),
                        "totalCoinsEarned" to curEarned + safeCoinsAward,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                )
            }.await()
            syncLeaderboardEntry(uid)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- Real-Time Matchmaking Lobbies ---

    /** Exact client query aligned with firestore.rules: status == 'waiting' && publicMatch == true. */
    fun observeOpenLobbies(): Flow<List<LudoMatch>> = flow {
        val uid = requireUserId()
        val path = "matches"
        emitAll(
            db.collection("matches")
                .whereEqualTo("status", LudoMatch.STATUS_WAITING)
                .whereEqualTo("publicMatch", true)
                .limit(20)
                .snapshots()
                .map { snap ->
                    snap.toObjects(LudoMatch::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    val fe = unwrapFirestoreError(error)
                    if (fe == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fe ?: error, OperationType.LIST, path)
                    }
                    throw error
                },
        )
    }

    /** Exact client query aligned with firestore.rules: array-contains memberUids == uid. */
    fun observeMyMatches(uid: String): Flow<List<LudoMatch>> = flow {
        require(uid.isNotBlank()) { "UID must not be blank" }
        val path = "matches"
        emitAll(
            db.collection("matches")
                .whereArrayContains("memberUids", uid)
                .limit(15)
                .snapshots()
                .map { snap ->
                    snap.toObjects(LudoMatch::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt?.seconds ?: 0L }
                }
                .catch { error ->
                    val fe = unwrapFirestoreError(error)
                    if (fe == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fe ?: error, OperationType.LIST, path)
                    }
                    throw error
                },
        )
    }

    fun observeMatch(matchId: String): Flow<LudoMatch?> = flow {
        require(matchId.isNotBlank()) { "matchId must not be blank" }
        val uid = requireUserId()
        val path = "matches/$matchId"
        emitAll(
            db.collection("matches").document(matchId)
                .snapshots()
                .map { snap ->
                    snap.toObject(LudoMatch::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val fe = unwrapFirestoreError(error)
                    if (fe == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fe ?: error, OperationType.GET, path)
                    }
                    throw error
                },
        )
    }

    suspend fun createMatch(
        displayName: String,
        maxPlayers: Int,
        publicMatch: Boolean,
        hostLook: CharacterLook = CharacterLook.defaultForSeat(0),
        rules: GameRules = GameRules.classicPreset(),
        entryFee: Long = 0L,
    ): Result<LudoMatch> {
        var docPath = "matches"
        return try {
            val uid = requireUserId()
            val safeMax = maxPlayers.coerceIn(2, 4)
            val safeFee = if (publicMatch) entryFee.coerceIn(0L, 50_000L) else 0L
            if (safeFee > 0L) {
                val debit = adjustCoins(uid, -safeFee, countAsEarned = false)
                if (debit.isFailure) return Result.failure(debit.exceptionOrNull() ?: IllegalStateException("Not enough coins."))
            }
            val cleanName = sanitizeDisplayName(displayName)
            val code = generateRoomCode()
            val ref = db.collection("matches").document(code)
            docPath = ref.path

            val seatUids = listOf(uid, "", "", "")
            val seatNames = when (safeMax) {
                2 -> listOf(cleanName, "Closed", "Open", "Closed")
                3 -> listOf(cleanName, "Open", "Open", "Closed")
                else -> listOf(cleanName, "Open", "Open", "Open")
            }
            val seatTypes = listOf(
                LudoMatch.SEAT_HUMAN,
                LudoMatch.SEAT_EMPTY,
                LudoMatch.SEAT_EMPTY,
                LudoMatch.SEAT_EMPTY,
            )
            val seatLooks = listOf(
                hostLook.normalized().encode().take(64),
                CharacterLook.defaultBotLook(1).encode(),
                CharacterLook.defaultBotLook(2).encode(),
                CharacterLook.defaultBotLook(3).encode(),
            )

            val payload = mapOf(
                "roomCode" to code,
                "hostUid" to uid,
                "status" to LudoMatch.STATUS_WAITING,
                "publicMatch" to publicMatch,
                "maxPlayers" to safeMax.toLong(),
                "entryFee" to safeFee,
                "memberUids" to listOf(uid),
                "seatUids" to seatUids,
                "seatNames" to seatNames,
                "seatTypes" to seatTypes,
                "seatLooks" to seatLooks,
                "currentTurn" to 0L,
                "turnPhase" to "ROLL",
                "lastDiceValue" to 0L,
                "lastDiceSeed" to 1L,
                "consecutiveSixes" to 0L,
                "rollSeq" to 0L,
                "moveSeq" to 0L,
                "lastMovedPawn" to -1L,
                "lastCapturedPawn" to -1L,
                "pawns" to List(16) { LudoBoardGeometry.STEP_YARD.toLong() },
                "rules" to rules.encode(),
                "pendingRolls" to emptyList<Long>(),
                "hasBonusRoll" to true,
                "seatKills" to listOf(0L, 0L, 0L, 0L),
                "winnerSeat" to -1L,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            try {
                ref.set(payload).await()
            } catch (e: Exception) {
                if (safeFee > 0L) adjustCoins(uid, safeFee, countAsEarned = false)
                throw e
            }
            val created = LudoMatch(
                id = code,
                roomCode = code,
                hostUid = uid,
                status = LudoMatch.STATUS_WAITING,
                publicMatch = publicMatch,
                maxPlayers = safeMax.toLong(),
                entryFee = safeFee,
                memberUids = listOf(uid),
                seatUids = seatUids,
                seatNames = seatNames,
                seatTypes = seatTypes,
                seatLooks = seatLooks,
                rules = rules.encode(),
                pendingRolls = emptyList(),
                hasBonusRoll = true,
                seatKills = listOf(0L, 0L, 0L, 0L),
            )
            Result.success(created)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    /** Finds an open public match matching player count, mode, and entry stake, or hosts a new one. */
    suspend fun findAndJoinQuickMatch(
        displayName: String,
        preferredMaxPlayers: Int,
        characterLook: CharacterLook = CharacterLook.defaultForSeat(0),
        preferredRules: GameRules = GameRules.classicPreset(),
        preferredEntryFee: Long = 0L,
    ): Result<LudoMatch> {
        return try {
            val uid = requireUserId()
            val safeMax = preferredMaxPlayers.coerceIn(2, 4)
            val safeFee = preferredEntryFee.coerceIn(0L, 50_000L)
            val snap = db.collection("matches")
                .whereEqualTo("status", LudoMatch.STATUS_WAITING)
                .whereEqualTo("publicMatch", true)
                .limit(25)
                .get()
                .await()

            val candidates = snap.toObjects(LudoMatch::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                .filter {
                    it.maxPlayers.toInt() == safeMax &&
                        it.entryFee == safeFee &&
                        it.memberUids.size < it.maxPlayers.toInt() &&
                        GameRules.decode(it.rules).mode == preferredRules.mode
                }

            // Rejoin own open waiting room if already hosting one
            val ownRoom = candidates.firstOrNull { uid in it.memberUids }
            if (ownRoom != null) return Result.success(ownRoom)

            for (room in candidates) {
                val joined = joinMatchByCode(room.id, displayName, characterLook)
                if (joined.isSuccess) return joined
            }

            createMatch(
                displayName = displayName,
                maxPlayers = safeMax,
                publicMatch = true,
                hostLook = characterLook,
                rules = preferredRules,
                entryFee = safeFee,
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, "matches")
            Result.failure(e)
        }
    }

    suspend fun joinMatchByCode(
        rawCode: String,
        displayName: String,
        characterLook: CharacterLook = CharacterLook.defaultForSeat(1),
    ): Result<LudoMatch> {
        val code = rawCode.trim().uppercase().filter { it.isLetterOrDigit() }
        if (code.length !in 4..12) {
            return Result.failure(IllegalArgumentException("Enter a valid 6-character room code."))
        }
        val path = "matches/$code"
        return try {
            val uid = requireUserId()
            val cleanName = sanitizeDisplayName(displayName)
            val encodedLook = characterLook.normalized().encode().take(64)
            val ref = db.collection("matches").document(code)
            val preSnap = ref.get().await()
            if (!preSnap.exists()) return Result.failure(IllegalStateException("Room $code was not found."))
            val preMatch = preSnap.toObject(LudoMatch::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?: return Result.failure(IllegalStateException("Unable to read room $code."))
            val alreadyMember = uid in preMatch.memberUids
            if (!alreadyMember && preMatch.entryFee > 0L) {
                val userCoins = db.collection("users").document(uid).get().await().getLong("coins") ?: 0L
                if (userCoins < preMatch.entryFee) {
                    return Result.failure(
                        IllegalStateException("Need ${preMatch.entryFee} Gold Coins to join this table (you have $userCoins)."),
                    )
                }
            }
            val updated = db.runTransaction { tx ->
                val snap = tx.get(ref)
                if (!snap.exists()) throw IllegalStateException("Room $code was not found.")
                val match = snap.toObject(LudoMatch::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    ?: throw IllegalStateException("Unable to read room $code.")
                if (uid in match.memberUids) return@runTransaction match
                if (match.status != LudoMatch.STATUS_WAITING) {
                    throw IllegalStateException("Room $code has already started.")
                }
                val maxP = match.maxPlayers.toInt()
                if (match.memberUids.size >= maxP) {
                    throw IllegalStateException("Room $code is already full.")
                }
                val seats = seatOrderFor(maxP)
                val targetSeat = seats.firstOrNull { match.seatUids.getOrNull(it).isNullOrEmpty() }
                    ?: throw IllegalStateException("No open seat available.")

                val newMembers = match.memberUids + uid
                val newSeatUids = match.seatUids.toMutableList().also { it[targetSeat] = uid }
                val newSeatNames = match.seatNames.toMutableList().also { it[targetSeat] = cleanName }
                val newSeatTypes = match.seatTypes.toMutableList().also { it[targetSeat] = LudoMatch.SEAT_HUMAN }
                val existingLooks = List(4) { i ->
                    match.seatLooks.getOrNull(i)?.takeIf { it.isNotBlank() }
                        ?: CharacterLook.defaultBotLook(i).encode()
                }.toMutableList()
                existingLooks[targetSeat] = encodedLook
                val newStatus = if (newMembers.size >= maxP) LudoMatch.STATUS_PLAYING else LudoMatch.STATUS_WAITING

                tx.update(
                    ref,
                    mapOf(
                        "memberUids" to newMembers,
                        "seatUids" to newSeatUids,
                        "seatNames" to newSeatNames,
                        "seatTypes" to newSeatTypes,
                        "seatLooks" to existingLooks,
                        "status" to newStatus,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                )
                match.copy(
                    memberUids = newMembers,
                    seatUids = newSeatUids,
                    seatNames = newSeatNames,
                    seatTypes = newSeatTypes,
                    seatLooks = existingLooks,
                    status = newStatus,
                )
            }.await()
            if (updated.entryFee > 0L && !alreadyMember) {
                val debit = adjustCoins(uid, -updated.entryFee, countAsEarned = false)
                if (debit.isFailure) {
                    leaveMatch(updated.id)
                    return Result.failure(debit.exceptionOrNull() ?: IllegalStateException("Insufficient Gold Coins."))
                }
            }
            Result.success(updated)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    /** Host fills any remaining seats with CPU players and immediately starts the match. */
    suspend fun startMatchNow(matchId: String): Result<Unit> {
        val path = "matches/$matchId"
        return try {
            val uid = requireUserId()
            val ref = db.collection("matches").document(matchId)
            val cpuDefaults = listOf("Ruby CPU", "Emerald CPU", "Amber CPU", "Sapphire CPU")
            db.runTransaction { tx ->
                val snap = tx.get(ref)
                val match = snap.toObject(LudoMatch::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    ?: throw IllegalStateException("Room not found.")
                check(match.hostUid == uid) { "Only the host can start the match." }
                check(match.status == LudoMatch.STATUS_WAITING) { "Match already started." }
                check(match.entryFee == 0L) {
                    "Staked tables require real players — wait for all seats to fill."
                }
                val activeSeats = seatOrderFor(match.maxPlayers.toInt())
                val newNames = match.seatNames.toMutableList()
                val newTypes = match.seatTypes.toMutableList()
                for (seat in 0 until 4) {
                    if (seat in activeSeats) {
                        if (newTypes[seat] == LudoMatch.SEAT_EMPTY) {
                            newTypes[seat] = LudoMatch.SEAT_BOT
                            newNames[seat] = cpuDefaults[seat]
                        }
                    } else {
                        newTypes[seat] = LudoMatch.SEAT_EMPTY
                        newNames[seat] = "Closed"
                    }
                }
                tx.update(
                    ref,
                    mapOf(
                        "seatNames" to newNames,
                        "seatTypes" to newTypes,
                        "status" to LudoMatch.STATUS_PLAYING,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                )
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    /** Synchronizes a roll or pawn move to all connected players in real time. */
    suspend fun syncGameState(matchId: String, next: LudoGameState): Result<Unit> {
        val path = "matches/$matchId"
        return try {
            requireUserId()
            val ref = db.collection("matches").document(matchId)
            val status = if (next.winnerSeat >= 0) LudoMatch.STATUS_FINISHED else LudoMatch.STATUS_PLAYING
            ref.update(
                mapOf(
                    "currentTurn" to next.currentTurn.toLong(),
                    "turnPhase" to next.turnPhase.name,
                    "lastDiceValue" to next.lastDiceValue.toLong(),
                    "lastDiceSeed" to next.lastDiceSeed,
                    "consecutiveSixes" to next.consecutiveSixes.toLong(),
                    "rollSeq" to next.rollSeq.toLong(),
                    "moveSeq" to next.moveSeq.toLong(),
                    "lastMovedPawn" to next.lastMovedPawn.toLong(),
                    "lastCapturedPawn" to next.lastCapturedPawn.toLong(),
                    "pawns" to next.pawns.map { it.toLong() },
                    "pendingRolls" to next.pendingRolls.map { it.toLong() },
                    "hasBonusRoll" to next.hasBonusRoll,
                    "seatKills" to next.seatKills.map { it.toLong() },
                    "winnerSeat" to next.winnerSeat.toLong(),
                    "status" to status,
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    /** Host deletes waiting rooms (with fee refund); guests vacate; mid-game exits hand seat to CPU. */
    suspend fun leaveMatch(matchId: String): Result<Unit> {
        val path = "matches/$matchId"
        return try {
            val uid = requireUserId()
            val ref = db.collection("matches").document(matchId)
            val snap = ref.get().await()
            if (!snap.exists()) return Result.success(Unit)
            val match = snap.toObject(LudoMatch::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?: return Result.success(Unit)

            when {
                match.status == LudoMatch.STATUS_WAITING && match.hostUid == uid -> {
                    ref.delete().await()
                    if (match.entryFee > 0L) adjustCoins(uid, match.entryFee, countAsEarned = false)
                }
                match.status == LudoMatch.STATUS_WAITING && uid in match.memberUids -> {
                    val seat = match.seatIndexFor(uid)
                    val newMembers = match.memberUids.filterNot { it == uid }
                    val newSeatUids = match.seatUids.toMutableList().also { if (seat >= 0) it[seat] = "" }
                    val newSeatNames = match.seatNames.toMutableList().also { if (seat >= 0) it[seat] = "Open" }
                    val newSeatTypes = match.seatTypes.toMutableList().also { if (seat >= 0) it[seat] = LudoMatch.SEAT_EMPTY }
                    ref.update(
                        mapOf(
                            "memberUids" to newMembers,
                            "seatUids" to newSeatUids,
                            "seatNames" to newSeatNames,
                            "seatTypes" to newSeatTypes,
                            "updatedAt" to FieldValue.serverTimestamp(),
                        ),
                    ).await()
                    if (match.entryFee > 0L) adjustCoins(uid, match.entryFee, countAsEarned = false)
                }
                match.status == LudoMatch.STATUS_PLAYING && uid in match.memberUids -> {
                    val seat = match.seatIndexFor(uid)
                    if (seat >= 0) {
                        val cpuNames = listOf("Ruby CPU", "Emerald CPU", "Amber CPU", "Sapphire CPU")
                        val newSeatNames = match.seatNames.toMutableList().also { it[seat] = cpuNames[seat] }
                        val newSeatTypes = match.seatTypes.toMutableList().also { it[seat] = LudoMatch.SEAT_BOT }
                        ref.update(
                            mapOf(
                                "seatNames" to newSeatNames,
                                "seatTypes" to newSeatTypes,
                                "updatedAt" to FieldValue.serverTimestamp(),
                            ),
                        ).await()
                    }
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }
}
