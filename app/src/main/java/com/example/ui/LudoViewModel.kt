package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AchievementCatalog
import com.example.data.AdminConfig
import com.example.data.AvatarFrame
import com.example.data.BoardThemeSpec
import com.example.data.CoinRewardSummary
import com.example.data.DiceThemeSpec
import com.example.data.EconomyConfig
import com.example.data.LeaderboardEntry
import com.example.data.LudoMatch
import com.example.data.LudoRepository
import com.example.data.PresetAvatar
import com.example.data.ThemeCatalog
import com.example.data.UiState
import com.example.data.UserProfile
import com.example.data.WeeklyLoginCalendar
import com.example.data.unwrapFirestoreError
import com.example.game3d.CharacterLook
import com.example.game3d.GameRules
import com.example.game3d.LudoBoardGeometry
import com.example.game3d.LudoGameEngine
import com.example.game3d.LudoGameState
import com.example.game3d.SeatType
import com.example.game3d.TurnPhase
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlin.random.Random

sealed interface AppScreen {
    data object Lobby : AppScreen
    data class WaitingRoom(val matchId: String) : AppScreen
    data class Game(val matchId: String?, val isOnline: Boolean) : AppScreen
}

class LudoViewModel(
    private val repository: LudoRepository,
    val currentUserId: String,
    initialDisplayName: String,
    val currentUserEmail: String = "",
) : ViewModel() {

    val isAdmin: Boolean = AdminConfig.isAdminEmail(currentUserEmail)

    private val _screen = MutableStateFlow<AppScreen>(AppScreen.Lobby)
    val screen: StateFlow<AppScreen> = _screen.asStateFlow()

    private val _gameState = MutableStateFlow(LudoGameState())
    val gameState: StateFlow<LudoGameState> = _gameState.asStateFlow()

    private val _activeMatch = MutableStateFlow<LudoMatch?>(null)
    val activeMatch: StateFlow<LudoMatch?> = _activeMatch.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _bannerMessage = MutableStateFlow<String?>(null)
    val bannerMessage: StateFlow<String?> = _bannerMessage.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    private val _isDiceAnimating = MutableStateFlow(false)
    val isDiceAnimating: StateFlow<Boolean> = _isDiceAnimating.asStateFlow()

    private val _isPawnAnimating = MutableStateFlow(false)
    val isPawnAnimating: StateFlow<Boolean> = _isPawnAnimating.asStateFlow()

    private val _preferredPlayerCount = MutableStateFlow(4)
    val preferredPlayerCount: StateFlow<Int> = _preferredPlayerCount.asStateFlow()

    private val _selectedRules = MutableStateFlow(GameRules.classicPreset())
    val selectedRules: StateFlow<GameRules> = _selectedRules.asStateFlow()

    private val _selectedRollIndex = MutableStateFlow(0)
    val selectedRollIndex: StateFlow<Int> = _selectedRollIndex.asStateFlow()

    private val _isMuted = MutableStateFlow(false)
    val isMuted: StateFlow<Boolean> = _isMuted.asStateFlow()

    private val _cameraResetTick = MutableStateFlow(0)
    val cameraResetTick: StateFlow<Int> = _cameraResetTick.asStateFlow()

    private var matchListenerJob: Job? = null
    private var botJob: Job? = null
    private var bannerJob: Job? = null
    private var statsRecordedForMatch = false
    private var sessionCaptures = 0
    private var lastLocalModeConfig: Pair<Int, Int> = 1 to 4 // (humans, total)
    private val seatSixDryStreaks = IntArray(4)
    private var pendingRollBanner: String? = null
    private val _coinRewardTick = MutableStateFlow(0)
    val coinRewardTick: StateFlow<Int> = _coinRewardTick.asStateFlow()

    private val defaultDisplayName = initialDisplayName.trim().ifBlank { "Player" }.take(24)

    private val _displayName = MutableStateFlow(defaultDisplayName)
    val displayName: StateFlow<String> = _displayName.asStateFlow()

    private val _playerTitle = MutableStateFlow("Royal Strategist")
    val playerTitle: StateFlow<String> = _playerTitle.asStateFlow()

    private val _playerBio = MutableStateFlow("")
    val playerBio: StateFlow<String> = _playerBio.asStateFlow()

    private val _characterLook = MutableStateFlow(CharacterLook.defaultForSeat(0))
    val characterLook: StateFlow<CharacterLook> = _characterLook.asStateFlow()

    private val _avatarId = MutableStateFlow(PresetAvatar.INITIAL.id)
    val avatarId: StateFlow<String> = _avatarId.asStateFlow()

    private val _avatarFrame = MutableStateFlow(AvatarFrame.CLASSIC_GOLD.id)
    val avatarFrame: StateFlow<String> = _avatarFrame.asStateFlow()

    private val _customAvatarData = MutableStateFlow("")
    val customAvatarData: StateFlow<String> = _customAvatarData.asStateFlow()

    private val _selectedEntryFee = MutableStateFlow(0L)
    val selectedEntryFee: StateFlow<Long> = _selectedEntryFee.asStateFlow()

    private val _lastRewardSummary = MutableStateFlow<CoinRewardSummary?>(null)
    val lastRewardSummary: StateFlow<CoinRewardSummary?> = _lastRewardSummary.asStateFlow()

    private val _walletStatusMessage = MutableStateFlow<String?>(null)
    val walletStatusMessage: StateFlow<String?> = _walletStatusMessage.asStateFlow()

    private val _isClaimingDaily = MutableStateFlow(false)
    val isClaimingDaily: StateFlow<Boolean> = _isClaimingDaily.asStateFlow()

    private val _dailyRewardStatus = MutableStateFlow<String?>(null)
    val dailyRewardStatus: StateFlow<String?> = _dailyRewardStatus.asStateFlow()

    private val _claimingAchievementId = MutableStateFlow<String?>(null)
    val claimingAchievementId: StateFlow<String?> = _claimingAchievementId.asStateFlow()

    private val _achievementStatus = MutableStateFlow<String?>(null)
    val achievementStatus: StateFlow<String?> = _achievementStatus.asStateFlow()

    private val _equippedBoardTheme = MutableStateFlow(ThemeCatalog.DEFAULT_BOARD_ID)
    val equippedBoardTheme: StateFlow<String> = _equippedBoardTheme.asStateFlow()

    private val _equippedDiceTheme = MutableStateFlow(ThemeCatalog.DEFAULT_DICE_ID)
    val equippedDiceTheme: StateFlow<String> = _equippedDiceTheme.asStateFlow()

    private val _ownedBoardThemes = MutableStateFlow(setOf(ThemeCatalog.DEFAULT_BOARD_ID))
    val ownedBoardThemes: StateFlow<Set<String>> = _ownedBoardThemes.asStateFlow()

    private val _ownedDiceThemes = MutableStateFlow(setOf(ThemeCatalog.DEFAULT_DICE_ID))
    val ownedDiceThemes: StateFlow<Set<String>> = _ownedDiceThemes.asStateFlow()

    private val _purchasingThemeId = MutableStateFlow<String?>(null)
    val purchasingThemeId: StateFlow<String?> = _purchasingThemeId.asStateFlow()

    private val _themeStatusMessage = MutableStateFlow<String?>(null)
    val themeStatusMessage: StateFlow<String?> = _themeStatusMessage.asStateFlow()

    val economyConfig: StateFlow<EconomyConfig> = repository.observeEconomyConfig()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), EconomyConfig())

    val adminUsers: StateFlow<UiState<List<UserProfile>>> = if (isAdmin) {
        repository.observeAllUsers()
            .map<List<UserProfile>, UiState<List<UserProfile>>> { UiState.Success(it) }
            .catch { error ->
                val fe = unwrapFirestoreError(error)
                if (fe == null && error is CancellationException) throw error
                emit(UiState.Error(fe?.message ?: error.message ?: "Unable to load players"))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)
    } else {
        MutableStateFlow(UiState.Success(emptyList()))
    }

    val adminMatches: StateFlow<UiState<List<LudoMatch>>> = if (isAdmin) {
        repository.observeAllMatchesAdmin()
            .map<List<LudoMatch>, UiState<List<LudoMatch>>> { UiState.Success(it) }
            .catch { error ->
                val fe = unwrapFirestoreError(error)
                if (fe == null && error is CancellationException) throw error
                emit(UiState.Error(fe?.message ?: error.message ?: "Unable to load tables"))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)
    } else {
        MutableStateFlow(UiState.Success(emptyList()))
    }

    val userProfile: StateFlow<UiState<UserProfile?>> = repository.observeUserProfile(currentUserId)
        .map<UserProfile?, UiState<UserProfile?>> { UiState.Success(it) }
        .catch { error ->
            val fe = unwrapFirestoreError(error)
            if (fe == null && error is CancellationException) throw error
            Log.w(TAG, "Profile observer error", fe ?: error)
            emit(UiState.Error(fe?.message ?: error.message ?: "Unable to load profile"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val openLobbies: StateFlow<UiState<List<LudoMatch>>> = repository.observeOpenLobbies()
        .map<List<LudoMatch>, UiState<List<LudoMatch>>> { UiState.Success(it) }
        .catch { error ->
            val fe = unwrapFirestoreError(error)
            if (fe == null && error is CancellationException) throw error
            Log.w(TAG, "Lobby observer error", fe ?: error)
            emit(UiState.Error(fe?.message ?: error.message ?: "Unable to load open tables"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val leaderboard: StateFlow<UiState<List<LeaderboardEntry>>> = repository.observeLeaderboard()
        .map<List<LeaderboardEntry>, UiState<List<LeaderboardEntry>>> { UiState.Success(it) }
        .catch { error ->
            val fe = unwrapFirestoreError(error)
            if (fe == null && error is CancellationException) throw error
            Log.w(TAG, "Leaderboard observer error", fe ?: error)
            emit(UiState.Error(fe?.message ?: error.message ?: "Unable to load leaderboard"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    init {
        viewModelScope.launch {
            repository.ensureUserProfile(
                uid = currentUserId,
                rawName = defaultDisplayName,
                email = currentUserEmail,
                startingCoins = economyConfig.value.startingCoins,
            )
        }
        viewModelScope.launch {
            userProfile.collect { state ->
                val profile = (state as? UiState.Success)?.data ?: return@collect
                if (profile.displayName.isNotBlank()) _displayName.value = profile.displayName
                if (profile.title.isNotBlank()) _playerTitle.value = profile.title
                _playerBio.value = profile.bio
                if (profile.characterLook.isNotBlank()) {
                    _characterLook.value = CharacterLook.decode(profile.characterLook, fallbackSeat = 0)
                }
                _avatarId.value = PresetAvatar.fromId(profile.avatarId).id
                _avatarFrame.value = AvatarFrame.fromId(profile.avatarFrame).id
                _customAvatarData.value = profile.customAvatarData
                _equippedBoardTheme.value = profile.equippedBoardTheme.ifBlank { ThemeCatalog.DEFAULT_BOARD_ID }
                _equippedDiceTheme.value = profile.equippedDiceTheme.ifBlank { ThemeCatalog.DEFAULT_DICE_ID }
                _ownedBoardThemes.value = (profile.ownedBoardThemes + ThemeCatalog.DEFAULT_BOARD_ID).toSet()
                _ownedDiceThemes.value = (profile.ownedDiceThemes + ThemeCatalog.DEFAULT_DICE_ID).toSet()
            }
        }
    }

    fun canClaimDailyBonus(): Boolean {
        val profile = (userProfile.value as? UiState.Success)?.data ?: return false
        val todayEpochDay = WeeklyLoginCalendar.calendarEpochDay()
        return todayEpochDay > profile.lastDailyClaimDay
    }

    fun claimDailyBonus(remoteDailyRewards: List<Long> = emptyList()) {
        if (_isClaimingDaily.value) return
        _isClaimingDaily.value = true
        _walletStatusMessage.value = null
        _dailyRewardStatus.value = null
        viewModelScope.launch {
            val result = repository.claimDailyLoginReward(currentUserId, remoteDailyRewards)
            _isClaimingDaily.value = false
            result.onSuccess { (reward, _) ->
                val dayName = WeeklyLoginCalendar.DAYS[WeeklyLoginCalendar.dayIndexMonToSun()].fullName
                val msg = "+${formatCoins(reward)} Gold Coins claimed for $dayName!"
                _walletStatusMessage.value = msg
                _dailyRewardStatus.value = msg
                _coinRewardTick.value += 1
            }.onFailure { err ->
                val msg = err.message ?: "Today's reward is already claimed."
                _walletStatusMessage.value = msg
                _dailyRewardStatus.value = msg
            }
        }
    }

    fun buyOrEquipBoardTheme(theme: BoardThemeSpec) {
        if (_purchasingThemeId.value != null) return
        val key = "board_${theme.id}"
        _purchasingThemeId.value = key
        _themeStatusMessage.value = null
        val alreadyOwned = theme.isFree || theme.id in _ownedBoardThemes.value
        viewModelScope.launch {
            val result = repository.purchaseAndEquipBoardTheme(currentUserId, theme)
            _purchasingThemeId.value = null
            result.onSuccess {
                _ownedBoardThemes.value = _ownedBoardThemes.value + theme.id
                _equippedBoardTheme.value = theme.id
                _themeStatusMessage.value = if (alreadyOwned) {
                    "${theme.name} board equipped!"
                } else {
                    "${theme.name} unlocked and equipped!"
                }
                if (!alreadyOwned) _coinRewardTick.value += 1
            }.onFailure { err ->
                _themeStatusMessage.value = err.message ?: "Could not equip ${theme.name}."
            }
        }
    }

    fun buyOrEquipDiceTheme(theme: DiceThemeSpec) {
        if (_purchasingThemeId.value != null) return
        val key = "dice_${theme.id}"
        _purchasingThemeId.value = key
        _themeStatusMessage.value = null
        val alreadyOwned = theme.isFree || theme.id in _ownedDiceThemes.value
        viewModelScope.launch {
            val result = repository.purchaseAndEquipDiceTheme(currentUserId, theme)
            _purchasingThemeId.value = null
            result.onSuccess {
                _ownedDiceThemes.value = _ownedDiceThemes.value + theme.id
                _equippedDiceTheme.value = theme.id
                _themeStatusMessage.value = if (alreadyOwned) {
                    "${theme.name} dice equipped!"
                } else {
                    "${theme.name} unlocked and equipped!"
                }
                if (!alreadyOwned) _coinRewardTick.value += 1
            }.onFailure { err ->
                _themeStatusMessage.value = err.message ?: "Could not equip ${theme.name}."
            }
        }
    }

    fun clearThemeStatus() {
        _themeStatusMessage.value = null
    }

    fun claimAchievement(achievementId: String) {
        if (_claimingAchievementId.value != null) return
        val def = AchievementCatalog.findById(achievementId) ?: return
        _claimingAchievementId.value = achievementId
        _achievementStatus.value = null
        viewModelScope.launch {
            val result = repository.claimAchievement(currentUserId, achievementId)
            _claimingAchievementId.value = null
            result.onSuccess {
                _achievementStatus.value = "${def.title}: +${formatCoins(def.rewardCoins)} Gold Coins claimed!"
                _coinRewardTick.value += 1
            }.onFailure { err ->
                _achievementStatus.value = err.message ?: "Could not claim reward."
            }
        }
    }

    fun clearWalletStatus() {
        _walletStatusMessage.value = null
    }

    fun clearDailyRewardStatus() {
        _dailyRewardStatus.value = null
    }

    fun clearAchievementStatus() {
        _achievementStatus.value = null
    }

    fun adminUpdateUser(targetUid: String, coins: Long, rating: Long, title: String, onDone: (Result<Unit>) -> Unit) {
        if (!isAdmin) return
        viewModelScope.launch {
            onDone(repository.adminUpdateUser(targetUid, coins, rating, title))
        }
    }

    fun adminDeleteMatch(matchId: String, onDone: (Result<Unit>) -> Unit) {
        if (!isAdmin) return
        viewModelScope.launch {
            onDone(repository.adminDeleteMatch(matchId))
        }
    }

    fun adminSaveEconomy(config: EconomyConfig, onDone: (Result<Unit>) -> Unit) {
        if (!isAdmin) return
        viewModelScope.launch {
            onDone(repository.updateEconomyConfig(config))
        }
    }

    fun updateProfile(
        newDisplayName: String,
        newTitle: String,
        newBio: String,
        newLook: CharacterLook,
        newAvatarId: String = _avatarId.value,
        newAvatarFrame: String = _avatarFrame.value,
        newCustomAvatarData: String = _customAvatarData.value,
        onComplete: (Result<Unit>) -> Unit,
    ) {
        val cleanName = newDisplayName.trim().replace(Regex("\\s+"), " ").ifBlank { defaultDisplayName }.take(24)
        val cleanTitle = newTitle.trim().replace(Regex("\\s+"), " ").take(32)
        val cleanBio = newBio.trim().take(80)
        val safeLook = newLook.normalized()
        val safeAvatarId = PresetAvatar.fromId(newAvatarId).id
        val safeFrame = AvatarFrame.fromId(newAvatarFrame).id
        val safeCustomData = if (newCustomAvatarData.length <= 32_000) newCustomAvatarData else ""

        viewModelScope.launch {
            val result = repository.updateUserProfile(
                uid = currentUserId,
                rawDisplayName = cleanName,
                rawTitle = cleanTitle,
                rawBio = cleanBio,
                characterLook = safeLook,
                avatarId = safeAvatarId,
                avatarFrame = safeFrame,
                customAvatarData = safeCustomData,
            )
            result.onSuccess {
                _displayName.value = cleanName
                _playerTitle.value = cleanTitle.ifBlank { "Royal Strategist" }
                _playerBio.value = cleanBio
                _characterLook.value = safeLook
                _avatarId.value = safeAvatarId
                _avatarFrame.value = safeFrame
                _customAvatarData.value = safeCustomData
            }
            onComplete(result)
        }
    }

    fun setPreferredPlayerCount(count: Int) {
        _preferredPlayerCount.value = count.coerceIn(2, 4)
    }

    fun setSelectedEntryFee(fee: Long) {
        if (fee in LudoMatch.ENTRY_FEE_OPTIONS) {
            _selectedEntryFee.value = fee
        }
    }

    fun setRules(rules: GameRules) {
        _selectedRules.value = rules
    }

    fun selectRollIndex(index: Int) {
        val pending = _gameState.value.pendingRolls
        if (pending.isEmpty()) return
        _selectedRollIndex.value = index.coerceIn(0, pending.lastIndex)
    }

    private fun syncSelectedRollIndex(state: LudoGameState) {
        if (state.pendingRolls.isEmpty()) {
            _selectedRollIndex.value = 0
            return
        }
        val cur = _selectedRollIndex.value.coerceIn(0, state.pendingRolls.lastIndex)
        val curValue = state.pendingRolls[cur]
        if (LudoGameEngine.legalMovesForValue(state, state.currentTurn, curValue).isNotEmpty()) {
            _selectedRollIndex.value = cur
        } else {
            val firstUsable = LudoGameEngine.usableRollIndices(state, state.currentTurn).firstOrNull()
            _selectedRollIndex.value = firstUsable ?: cur
        }
    }

    fun toggleMute() {
        _isMuted.value = !_isMuted.value
    }

    fun requestCameraReset() {
        _cameraResetTick.value += 1
    }

    fun dismissError() {
        _errorMessage.value = null
    }

    /** Returns the seat index belonging to this device in an online match, or -1 if spectator/local. */
    fun localOnlineSeat(): Int {
        val m = _activeMatch.value ?: return -1
        return m.seatIndexFor(currentUserId)
    }

    fun canCurrentUserAct(): Boolean {
        val scr = _screen.value
        if (scr !is AppScreen.Game) return false
        if (_isDiceAnimating.value || _isPawnAnimating.value) return false
        val state = _gameState.value
        if (state.turnPhase == TurnPhase.FINISHED) return false
        return if (scr.isOnline) {
            val mySeat = localOnlineSeat()
            mySeat >= 0 && state.currentTurn == mySeat
        } else {
            state.seatTypes[state.currentTurn] == SeatType.HUMAN
        }
    }

    fun canRollNow(): Boolean {
        if (!canCurrentUserAct()) return false
        val state = _gameState.value
        return state.hasBonusRoll || (state.pendingRolls.isEmpty() && state.turnPhase == TurnPhase.ROLL)
    }

    fun currentLegalMoves(): Set<Int> {
        val scr = _screen.value
        if (scr !is AppScreen.Game) return emptySet()
        if (_isDiceAnimating.value || _isPawnAnimating.value) return emptySet()
        if (!canCurrentUserAct()) return emptySet()
        val state = _gameState.value
        val dice = if (state.pendingRolls.isNotEmpty()) {
            val idx = _selectedRollIndex.value.coerceIn(0, state.pendingRolls.lastIndex)
            state.pendingRolls[idx]
        } else if (state.turnPhase == TurnPhase.MOVE) {
            state.lastDiceValue
        } else {
            return emptySet()
        }
        return LudoGameEngine.legalMovesForValue(state, state.currentTurn, dice).toSet()
    }

    // --- Local Matches ---

    fun startLocalMatch(humanPlayers: Int, totalPlayers: Int, rules: GameRules = _selectedRules.value) {
        cancelOnlineMatchListener()
        botJob?.cancel()
        statsRecordedForMatch = false
        sessionCaptures = 0
        seatSixDryStreaks.fill(0)
        pendingRollBanner = null
        lastLocalModeConfig = humanPlayers to totalPlayers
        _selectedRules.value = rules
        _activeMatch.value = null
        val seatTypes = LudoGameEngine.buildLocalSeatTypes(humanPlayers, totalPlayers)
        val currentName = _displayName.value
        val currentLook = _characterLook.value
        _lastRewardSummary.value = null
        val seatNames = List(4) { seat ->
            when (seatTypes[seat]) {
                SeatType.HUMAN -> if (humanPlayers == 1) currentName else if (seat == 0) currentName else "Player ${seat + 1}"
                SeatType.BOT -> listOf("Ruby CPU", "Emerald CPU", "Amber CPU", "Sapphire CPU")[seat]
                SeatType.EMPTY -> "Closed"
            }
        }
        val seatLooks = List(4) { seat ->
            if (seat == 0) currentLook else CharacterLook.defaultBotLook(seat)
        }
        _gameState.value = LudoGameState(
            seatTypes = seatTypes,
            seatNames = seatNames,
            seatLooks = seatLooks,
            rules = rules,
            seatKills = IntArray(4),
            pendingRolls = emptyList(),
            hasBonusRoll = true,
            currentTurn = 0,
            turnPhase = TurnPhase.ROLL,
        )
        _selectedRollIndex.value = 0
        _isDiceAnimating.value = false
        _isPawnAnimating.value = false
        _screen.value = AppScreen.Game(matchId = null, isOnline = false)
        requestCameraReset()
        showBanner("${rules.mode.label} Mode · Tap Roll Die!")
        maybeScheduleBotTurn()
    }

    // --- Online Firebase Matchmaking ---

    fun startQuickMatch() {
        if (_isBusy.value) return
        val fee = _selectedEntryFee.value
        val profile = (userProfile.value as? UiState.Success)?.data
        if (fee > 0L && profile != null && profile.coins < fee) {
            _errorMessage.value = "Need ${formatCoins(fee)} Gold Coins for this stake (you have ${formatCoins(profile.coins)})."
            return
        }
        _isBusy.value = true
        _errorMessage.value = null
        viewModelScope.launch {
            val result = repository.findAndJoinQuickMatch(
                displayName = _displayName.value,
                preferredMaxPlayers = _preferredPlayerCount.value,
                characterLook = _characterLook.value,
                preferredRules = _selectedRules.value,
                preferredEntryFee = fee,
            )
            _isBusy.value = false
            result.onSuccess { match -> enterOnlineMatch(match) }
                .onFailure { err -> _errorMessage.value = err.message ?: "Quick match failed. Please try again." }
        }
    }

    fun createPrivateRoom(rules: GameRules = _selectedRules.value, entryFee: Long = 0L) {
        if (_isBusy.value) return
        _isBusy.value = true
        _errorMessage.value = null
        _selectedRules.value = rules
        viewModelScope.launch {
            val result = repository.createMatch(
                displayName = _displayName.value,
                maxPlayers = _preferredPlayerCount.value,
                publicMatch = false,
                hostLook = _characterLook.value,
                rules = rules,
                entryFee = 0L,
            )
            _isBusy.value = false
            result.onSuccess { match -> enterOnlineMatch(match) }
                .onFailure { err -> _errorMessage.value = err.message ?: "Could not create room." }
        }
    }

    fun joinRoomByCode(code: String) {
        if (_isBusy.value) return
        _isBusy.value = true
        _errorMessage.value = null
        viewModelScope.launch {
            val result = repository.joinMatchByCode(
                rawCode = code,
                displayName = _displayName.value,
                characterLook = _characterLook.value,
            )
            _isBusy.value = false
            result.onSuccess { match -> enterOnlineMatch(match) }
                .onFailure { err -> _errorMessage.value = err.message ?: "Could not join room." }
        }
    }

    fun startWaitingMatchNow() {
        val match = _activeMatch.value ?: return
        if (_isBusy.value) return
        _isBusy.value = true
        viewModelScope.launch {
            val result = repository.startMatchNow(match.id)
            _isBusy.value = false
            result.onFailure { err -> _errorMessage.value = err.message ?: "Could not start match." }
        }
    }

    private fun enterOnlineMatch(match: LudoMatch) {
        cancelOnlineMatchListener()
        botJob?.cancel()
        statsRecordedForMatch = false
        sessionCaptures = 0
        seatSixDryStreaks.fill(0)
        pendingRollBanner = null
        _lastRewardSummary.value = null
        _activeMatch.value = match
        val initial = match.toGameState()
        _gameState.value = initial
        syncSelectedRollIndex(initial)
        _isDiceAnimating.value = false
        _isPawnAnimating.value = false
        _screen.value = if (match.status == LudoMatch.STATUS_WAITING) {
            AppScreen.WaitingRoom(match.id)
        } else {
            AppScreen.Game(match.id, isOnline = true)
        }
        if (match.status != LudoMatch.STATUS_WAITING) requestCameraReset()

        matchListenerJob = viewModelScope.launch {
            repository.observeMatch(match.id)
                .catch { error ->
                    val fe = unwrapFirestoreError(error)
                    if (fe == null && error is CancellationException) throw error
                    _errorMessage.value = fe?.message ?: "Connection lost."
                }
                .collect { live ->
                    if (live == null) {
                        if (_screen.value is AppScreen.WaitingRoom) {
                            showBanner("Host closed the room.")
                            leaveCurrentScreen()
                        }
                        return@collect
                    }
                    val prevMatch = _activeMatch.value
                    _activeMatch.value = live
                    val incoming = live.toGameState()
                    val prevState = _gameState.value
                    val rollChanged = incoming.rollSeq != prevState.rollSeq
                    val moveChanged = incoming.moveSeq != prevState.moveSeq
                    _gameState.value = incoming
                    syncSelectedRollIndex(incoming)

                    if (rollChanged && incoming.lastDiceValue in 1..6) {
                        _isDiceAnimating.value = true
                    }
                    if (moveChanged && incoming.lastMovedPawn >= 0) {
                        _isPawnAnimating.value = true
                    }

                    if (live.status == LudoMatch.STATUS_PLAYING && _screen.value is AppScreen.WaitingRoom) {
                        _screen.value = AppScreen.Game(live.id, isOnline = true)
                        requestCameraReset()
                        showBanner("Match started! Good luck.")
                    } else if (live.status == LudoMatch.STATUS_FINISHED && !statsRecordedForMatch) {
                        val won = incoming.winnerSeat == live.seatIndexFor(currentUserId)
                        statsRecordedForMatch = true
                        val reward = computeCoinReward(
                            won = won,
                            captures = sessionCaptures,
                            match = live,
                        )
                        _lastRewardSummary.value = reward
                        if (reward.totalCoins > 0L) _coinRewardTick.value += 1
                        viewModelScope.launch {
                            repository.recordMatchResult(currentUserId, won, sessionCaptures, reward.totalCoins)
                        }
                    }

                    if (prevMatch?.status != live.status || rollChanged || moveChanged) {
                        maybeScheduleBotTurn()
                    }
                }
        }
    }

    // --- Core Gameplay Actions ---

    fun rollDice(forceFromBot: Boolean = false) {
        val scr = _screen.value
        if (scr !is AppScreen.Game) return
        val state = _gameState.value
        if (state.turnPhase == TurnPhase.FINISHED || _isDiceAnimating.value || _isPawnAnimating.value) return
        if (!forceFromBot && !canRollNow()) return

        val seat = state.currentTurn
        val allInYard = (0 until 4).all { state.pawnStep(seat, it) == LudoBoardGeometry.STEP_YARD }
        val value = LudoGameEngine.rollSmartDiceValue(
            dryStreakForSeat = seatSixDryStreaks[seat],
            allPawnsInYard = allInYard,
        )
        seatSixDryStreaks[seat] = if (value == 6) 0 else seatSixDryStreaks[seat] + 1
        val seed = Random.nextLong(1L, Long.MAX_VALUE)
        val next = LudoGameEngine.applyRoll(state, value, seed)
        _isDiceAnimating.value = true
        pendingRollBanner = next.eventMessage.takeIf { it.isNotBlank() }
        _gameState.value = next
        syncSelectedRollIndex(next)

        if (scr.isOnline && scr.matchId != null) {
            viewModelScope.launch {
                repository.syncGameState(scr.matchId, next).onFailure {
                    _errorMessage.value = "Sync failed — please retry."
                }
            }
        }
    }

    fun movePawn(
        pawnIndex: Int,
        rollIndex: Int = _selectedRollIndex.value,
        forceFromBot: Boolean = false,
    ) {
        val scr = _screen.value
        if (scr !is AppScreen.Game) return
        val state = _gameState.value
        if (state.turnPhase == TurnPhase.FINISHED || _isDiceAnimating.value || _isPawnAnimating.value) return
        if (!forceFromBot && !canCurrentUserAct()) return

        val outcome = LudoGameEngine.applyMove(state, pawnIndex, rollIndex) ?: return
        if (outcome.capturedGlobalPawn >= 0 && (!scr.isOnline || state.currentTurn == localOnlineSeat())) {
            sessionCaptures += 1
        }
        _isPawnAnimating.value = true
        _gameState.value = outcome.nextState
        syncSelectedRollIndex(outcome.nextState)
        if (outcome.nextState.eventMessage.isNotBlank()) showBanner(outcome.nextState.eventMessage)

        if (scr.isOnline && scr.matchId != null) {
            viewModelScope.launch {
                repository.syncGameState(scr.matchId, outcome.nextState).onFailure {
                    _errorMessage.value = "Could not sync move."
                }
            }
        } else if (outcome.wonMatch && !statsRecordedForMatch) {
            val won = outcome.nextState.winnerSeat == 0
            statsRecordedForMatch = true
            val reward = computeCoinReward(
                won = won,
                captures = sessionCaptures,
                match = null,
            )
            _lastRewardSummary.value = reward
            // Local / CPU / Pass & Play matches never award coins.
        }
    }

    private fun computeCoinReward(
        won: Boolean,
        captures: Int,
        match: LudoMatch?,
    ): CoinRewardSummary {
        val safeCaptures = captures.coerceAtLeast(0)
        val isEligiblePaidMatch = match != null &&
            match.publicMatch &&
            match.entryFee > 0L &&
            match.memberUids.size >= 2
        if (!isEligiblePaidMatch) {
            val label = when {
                match == null -> "Local / CPU Match · No Coins"
                !match.publicMatch -> "Private Room · No Coins"
                else -> "Free Match · No Coins"
            }
            return CoinRewardSummary(
                won = won,
                totalCoins = 0L,
                prizePot = 0L,
                baseReward = 0L,
                captureBonus = 0L,
                capturesCount = safeCaptures,
                sourceLabel = label,
            )
        }
        val econ = economyConfig.value
        val base = if (won) econ.winRewardCoins else econ.participationRewardCoins
        val capBonus = safeCaptures * econ.captureRewardCoins
        val pot = if (won) match.entryFee * match.memberUids.size.coerceAtLeast(1) else 0L
        val total = (base + capBonus + pot).coerceIn(0L, 210_000L)
        return CoinRewardSummary(
            won = won,
            totalCoins = total,
            prizePot = pot,
            baseReward = base,
            captureBonus = capBonus,
            capturesCount = safeCaptures,
            sourceLabel = "Staked Match Reward",
        )
    }

    fun moveSingleLegalPawnIfAvailable() {
        val legal = currentLegalMoves()
        if (legal.size == 1) movePawn(legal.first(), _selectedRollIndex.value)
    }

    fun onDiceAnimationFinished() {
        _isDiceAnimating.value = false
        pendingRollBanner?.let { msg ->
            pendingRollBanner = null
            showBanner(msg)
        }
        val state = _gameState.value
        syncSelectedRollIndex(state)
        // Auto-move only when player CANNOT roll again and there is exactly 1 banked roll with 1 legal move
        if (!state.hasBonusRoll && state.pendingRolls.size <= 1 && state.turnPhase == TurnPhase.MOVE && canCurrentUserAct()) {
            val legal = currentLegalMoves()
            if (legal.size == 1) {
                viewModelScope.launch {
                    delay(260L)
                    val live = _gameState.value
                    if (live.rollSeq == state.rollSeq && !live.hasBonusRoll && live.turnPhase == TurnPhase.MOVE && canCurrentUserAct()) {
                        movePawn(legal.first(), _selectedRollIndex.value)
                    }
                }
            }
        }
        maybeScheduleBotTurn()
    }

    fun onMoveAnimationFinished() {
        _isPawnAnimating.value = false
        maybeScheduleBotTurn()
    }

    private fun maybeScheduleBotTurn() {
        botJob?.cancel()
        val scr = _screen.value
        if (scr !is AppScreen.Game) return
        if (_isDiceAnimating.value || _isPawnAnimating.value) return
        val state = _gameState.value
        if (state.turnPhase == TurnPhase.FINISHED) return
        if (state.seatTypes[state.currentTurn] != SeatType.BOT) return

        // In online multiplayer, only the host drives CPU seats so moves never collide
        if (scr.isOnline) {
            val match = _activeMatch.value ?: return
            if (match.hostUid != currentUserId) return
        }

        botJob = viewModelScope.launch {
            delay(500L)
            val live = _gameState.value
            if (_isDiceAnimating.value || _isPawnAnimating.value) return@launch
            if (live.seatTypes[live.currentTurn] != SeatType.BOT) return@launch
            when {
                live.hasBonusRoll && live.pendingRolls.size < LudoGameEngine.MAX_BANKED_ROLLS -> {
                    rollDice(forceFromBot = true)
                }
                live.pendingRolls.isNotEmpty() || live.turnPhase == TurnPhase.MOVE -> {
                    val action = LudoGameEngine.chooseBotAction(live)
                    if (action != null) {
                        movePawn(action.second, rollIndex = action.first, forceFromBot = true)
                    }
                }
                else -> rollDice(forceFromBot = true)
            }
        }
    }

    fun playAgain() {
        val scr = _screen.value
        if (scr is AppScreen.Game && !scr.isOnline) {
            startLocalMatch(lastLocalModeConfig.first, lastLocalModeConfig.second, _selectedRules.value)
        } else {
            leaveCurrentScreen()
            startQuickMatch()
        }
    }

    fun leaveCurrentScreen() {
        val matchId = _activeMatch.value?.id
        cancelOnlineMatchListener()
        botJob?.cancel()
        _isDiceAnimating.value = false
        _isPawnAnimating.value = false
        pendingRollBanner = null
        _activeMatch.value = null
        _screen.value = AppScreen.Lobby
        if (matchId != null) {
            viewModelScope.launch {
                repository.leaveMatch(matchId)
            }
        }
    }

    private fun cancelOnlineMatchListener() {
        matchListenerJob?.cancel()
        matchListenerJob = null
    }

    private fun showBanner(message: String) {
        _bannerMessage.value = message
        bannerJob?.cancel()
        bannerJob = viewModelScope.launch {
            delay(2400L)
            _bannerMessage.value = null
        }
    }

    override fun onCleared() {
        super.onCleared()
        cancelOnlineMatchListener()
        botJob?.cancel()
    }

    companion object {
        private const val TAG = "LudoVM"
    }
}
