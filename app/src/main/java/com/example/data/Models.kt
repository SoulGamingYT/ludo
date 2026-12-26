package com.example.data

import androidx.annotation.Keep
import com.example.game3d.CharacterLook
import com.example.game3d.GameRules
import com.example.game3d.LudoBoardGeometry
import com.example.game3d.LudoGameState
import com.example.game3d.SeatType
import com.example.game3d.TurnPhase
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

object AdminConfig {
    const val ADMIN_EMAIL = "asjidmalik51@gmail.com"

    fun isAdminEmail(email: String?): Boolean =
        email?.trim()?.equals(ADMIN_EMAIL, ignoreCase = true) == true
}

@Keep
@IgnoreExtraProperties
data class EconomyConfig(
    val startingCoins: Long = 1000L,
    val dailyBonusCoins: Long = 250L,
    val winRewardCoins: Long = 150L,
    val captureRewardCoins: Long = 15L,
    val participationRewardCoins: Long = 25L,
    val maintenanceBanner: String = "",
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

data class CoinRewardSummary(
    val won: Boolean,
    val totalCoins: Long,
    val prizePot: Long,
    val baseReward: Long,
    val captureBonus: Long,
    val capturesCount: Int = 0,
    val sourceLabel: String = "Online Match Reward",
)

@Keep
@IgnoreExtraProperties
data class LeaderboardEntry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "Player",
    val title: String = "Royal Strategist",
    val characterLook: String = CharacterLook.DEFAULT_ENCODED,
    val avatarId: String = "initial",
    val avatarFrame: String = "classic_gold",
    val customAvatarData: String = "",
    val coins: Long = 1000L,
    val wins: Long = 0L,
    val gamesPlayed: Long = 0L,
    val captures: Long = 0L,
    val rating: Long = 1000L,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "Player",
    val email: String = "",
    val title: String = "Royal Strategist",
    val bio: String = "",
    val characterLook: String = CharacterLook.DEFAULT_ENCODED,
    val avatarId: String = "initial",
    val avatarFrame: String = "classic_gold",
    val customAvatarData: String = "",
    val equippedBoardTheme: String = ThemeCatalog.DEFAULT_BOARD_ID,
    val equippedDiceTheme: String = ThemeCatalog.DEFAULT_DICE_ID,
    val ownedBoardThemes: List<String> = listOf(ThemeCatalog.DEFAULT_BOARD_ID),
    val ownedDiceThemes: List<String> = listOf(ThemeCatalog.DEFAULT_DICE_ID),
    val coins: Long = 1000L,
    val totalCoinsEarned: Long = 0L,
    val lastDailyClaimDay: Long = 0L,
    val weeklyRewardWeekId: Long = 0L,
    val weeklyClaimedDays: List<Long> = emptyList(),
    val loginStreakDays: Long = 0L,
    val claimedAchievements: List<String> = emptyList(),
    val wins: Long = 0L,
    val gamesPlayed: Long = 0L,
    val captures: Long = 0L,
    val rating: Long = 1000L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class LudoMatch(
    @DocumentId val id: String = "",
    val roomCode: String = "",
    val hostUid: String = "",
    val status: String = STATUS_WAITING,
    val publicMatch: Boolean = true,
    val maxPlayers: Long = 4L,
    val entryFee: Long = 0L,
    val memberUids: List<String> = emptyList(),
    val seatUids: List<String> = List(4) { "" },
    val seatNames: List<String> = List(4) { "Open" },
    val seatTypes: List<String> = List(4) { SEAT_EMPTY },
    val seatLooks: List<String> = List(4) { seat -> CharacterLook.defaultBotLook(seat).encode() },
    val currentTurn: Long = 0L,
    val turnPhase: String = "ROLL",
    val lastDiceValue: Long = 0L,
    val lastDiceSeed: Long = 1L,
    val consecutiveSixes: Long = 0L,
    val rollSeq: Long = 0L,
    val moveSeq: Long = 0L,
    val lastMovedPawn: Long = -1L,
    val lastCapturedPawn: Long = -1L,
    val pawns: List<Long> = List(16) { LudoBoardGeometry.STEP_YARD.toLong() },
    val rules: String = GameRules.DEFAULT_ENCODED,
    val pendingRolls: List<Long> = emptyList(),
    val hasBonusRoll: Boolean = true,
    val seatKills: List<Long> = listOf(0L, 0L, 0L, 0L),
    val winnerSeat: Long = -1L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    fun seatIndexFor(uid: String): Int = seatUids.indexOf(uid)

    fun toGameState(): LudoGameState {
        val safePawns = IntArray(16) { i ->
            pawns.getOrNull(i)?.toInt() ?: LudoBoardGeometry.STEP_YARD
        }
        val safeTypes = List(4) { i ->
            when (seatTypes.getOrNull(i)) {
                SEAT_HUMAN -> SeatType.HUMAN
                SEAT_BOT -> SeatType.BOT
                else -> SeatType.EMPTY
            }
        }
        val safeNames = List(4) { i -> seatNames.getOrNull(i).orEmpty().ifBlank { "Seat ${i + 1}" } }
        val safeLooks = List(4) { i ->
            val raw = seatLooks.getOrNull(i)
            if (safeTypes[i] == SeatType.BOT && raw.isNullOrBlank()) {
                CharacterLook.defaultBotLook(i)
            } else {
                CharacterLook.decode(raw, fallbackSeat = i)
            }
        }
        val phase = enumValues<TurnPhase>().firstOrNull { it.name == turnPhase } ?: TurnPhase.ROLL
        val safeRules = GameRules.decode(rules)
        val safeKills = IntArray(4) { i -> (seatKills.getOrNull(i) ?: 0L).toInt().coerceAtLeast(0) }
        val safePending = pendingRolls.map { it.toInt() }.filter { it in 1..6 }.take(6)
        return LudoGameState(
            pawns = safePawns,
            seatTypes = safeTypes,
            seatNames = safeNames,
            seatLooks = safeLooks,
            rules = safeRules,
            seatKills = safeKills,
            pendingRolls = safePending,
            hasBonusRoll = hasBonusRoll,
            currentTurn = currentTurn.toInt().coerceIn(0, 3),
            turnPhase = phase,
            lastDiceValue = lastDiceValue.toInt().coerceIn(0, 6),
            lastDiceSeed = lastDiceSeed,
            consecutiveSixes = consecutiveSixes.toInt().coerceIn(0, 3),
            rollSeq = rollSeq.toInt().coerceAtLeast(0),
            moveSeq = moveSeq.toInt().coerceAtLeast(0),
            lastMovedPawn = lastMovedPawn.toInt().coerceIn(-1, 15),
            lastCapturedPawn = lastCapturedPawn.toInt().coerceIn(-1, 15),
            winnerSeat = winnerSeat.toInt().coerceIn(-1, 3),
        )
    }

    companion object {
        const val STATUS_WAITING = "waiting"
        const val STATUS_PLAYING = "playing"
        const val STATUS_FINISHED = "finished"

        const val SEAT_HUMAN = "human"
        const val SEAT_BOT = "bot"
        const val SEAT_EMPTY = "empty"

        val ENTRY_FEE_OPTIONS = listOf(0L, 500L, 5_000L, 10_000L, 25_000L, 50_000L)
    }
}

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}
