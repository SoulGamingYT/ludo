package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.LudoMatch
import com.example.data.LudoRepository
import com.example.data.UiState
import com.example.data.UserProfile
import com.example.data.unwrapFirestoreError
import com.example.game3d.CharacterLook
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
) : ViewModel() {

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

    private val defaultDisplayName = initialDisplayName.trim().ifBlank { "Player" }.take(24)

    private val _displayName = MutableStateFlow(defaultDisplayName)
    val displayName: StateFlow<String> = _displayName.asStateFlow()

    private val _playerTitle = MutableStateFlow("Royal Strategist")
    val playerTitle: StateFlow<String> = _playerTitle.asStateFlow()

    private val _playerBio = MutableStateFlow("")
    val playerBio: StateFlow<String> = _playerBio.asStateFlow()

    private val _characterLook = MutableStateFlow(CharacterLook.defaultForSeat(0))
    val characterLook: StateFlow<CharacterLook> = _characterLook.asStateFlow()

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

    init {
        viewModelScope.launch {
            repository.ensureUserProfile(currentUserId, defaultDisplayName)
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
            }
        }
    }

    fun updateProfile(
        newDisplayName: String,
        newTitle: String,
        newBio: String,
        newLook: CharacterLook,
        onComplete: (Result<Unit>) -> Unit,
    ) {
        val cleanName = newDisplayName.trim().replace(Regex("\\s+"), " ").ifBlank { defaultDisplayName }.take(24)
        val cleanTitle = newTitle.trim().replace(Regex("\\s+"), " ").take(32)
        val cleanBio = newBio.trim().take(80)
        val safeLook = newLook.normalized()

        viewModelScope.launch {
            val result = repository.updateUserProfile(
                uid = currentUserId,
                rawDisplayName = cleanName,
                rawTitle = cleanTitle,
                rawBio = cleanBio,
                characterLook = safeLook,
            )
            result.onSuccess {
                _displayName.value = cleanName
                _playerTitle.value = cleanTitle.ifBlank { "Royal Strategist" }
                _playerBio.value = cleanBio
                _characterLook.value = safeLook
            }
            onComplete(result)
        }
    }

    fun setPreferredPlayerCount(count: Int) {
        _preferredPlayerCount.value = if (count == 2) 2 else 4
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

    fun currentLegalMoves(): Set<Int> {
        val scr = _screen.value
        if (scr !is AppScreen.Game) return emptySet()
        if (_isDiceAnimating.value || _isPawnAnimating.value) return emptySet()
        if (!canCurrentUserAct()) return emptySet()
        return LudoGameEngine.legalMoves(_gameState.value).toSet()
    }

    // --- Local Matches ---

    fun startLocalMatch(humanPlayers: Int, totalPlayers: Int) {
        cancelOnlineMatchListener()
        botJob?.cancel()
        statsRecordedForMatch = false
        sessionCaptures = 0
        lastLocalModeConfig = humanPlayers to totalPlayers
        _activeMatch.value = null
        val seatTypes = LudoGameEngine.buildLocalSeatTypes(humanPlayers, totalPlayers)
        val currentName = _displayName.value
        val currentLook = _characterLook.value
        val seatNames = List(4) { seat ->
            when (seatTypes[seat]) {
                SeatType.HUMAN -> if (humanPlayers == 1) currentName else if (seat == 0) currentName else "Player ${seat + 1}"
                SeatType.BOT -> listOf("Ruby AI", "Emerald AI", "Amber AI", "Sapphire AI")[seat]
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
            currentTurn = 0,
            turnPhase = TurnPhase.ROLL,
        )
        _isDiceAnimating.value = false
        _isPawnAnimating.value = false
        _screen.value = AppScreen.Game(matchId = null, isOnline = false)
        requestCameraReset()
        showBanner("Tap Roll Die or tap the 3D die!")
        maybeScheduleBotTurn()
    }

    // --- Online Firebase Matchmaking ---

    fun startQuickMatch() {
        if (_isBusy.value) return
        _isBusy.value = true
        _errorMessage.value = null
        viewModelScope.launch {
            val result = repository.findAndJoinQuickMatch(
                displayName = _displayName.value,
                preferredMaxPlayers = _preferredPlayerCount.value,
                characterLook = _characterLook.value,
            )
            _isBusy.value = false
            result.onSuccess { match ->
                enterOnlineMatch(match)
            }.onFailure { err ->
                _errorMessage.value = err.message ?: "Quick match failed. Please try again."
            }
        }
    }

    fun createPrivateRoom() {
        if (_isBusy.value) return
        _isBusy.value = true
        _errorMessage.value = null
        viewModelScope.launch {
            val result = repository.createMatch(
                displayName = _displayName.value,
                maxPlayers = _preferredPlayerCount.value,
                publicMatch = false,
                hostLook = _characterLook.value,
            )
            _isBusy.value = false
            result.onSuccess { match ->
                enterOnlineMatch(match)
            }.onFailure { err ->
                _errorMessage.value = err.message ?: "Could not create room."
            }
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
            result.onSuccess { match ->
                enterOnlineMatch(match)
            }.onFailure { err ->
                _errorMessage.value = err.message ?: "Could not join room."
            }
        }
    }

    fun startWaitingMatchNow() {
        val match = _activeMatch.value ?: return
        if (_isBusy.value) return
        _isBusy.value = true
        viewModelScope.launch {
            val result = repository.startMatchNow(match.id)
            _isBusy.value = false
            result.onFailure { err ->
                _errorMessage.value = err.message ?: "Could not start match."
            }
        }
    }

    private fun enterOnlineMatch(match: LudoMatch) {
        cancelOnlineMatchListener()
        botJob?.cancel()
        statsRecordedForMatch = false
        sessionCaptures = 0
        _activeMatch.value = match
        _gameState.value = match.toGameState()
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
                        viewModelScope.launch {
                            repository.recordMatchResult(currentUserId, won, sessionCaptures)
                        }
                    }

                    // If we didn't trigger this roll/move locally, still schedule host bot turns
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
        if (state.turnPhase != TurnPhase.ROLL || _isDiceAnimating.value || _isPawnAnimating.value) return
        if (!forceFromBot && !canCurrentUserAct()) return

        val value = Random.nextInt(1, 7)
        val seed = Random.nextLong(1L, Long.MAX_VALUE)
        val next = LudoGameEngine.applyRoll(state, value, seed)
        _isDiceAnimating.value = true
        _gameState.value = next
        if (next.eventMessage.isNotBlank()) showBanner(next.eventMessage)

        if (scr.isOnline && scr.matchId != null) {
            viewModelScope.launch {
                repository.syncGameState(scr.matchId, next).onFailure {
                    _errorMessage.value = "Sync failed — please retry."
                }
            }
        }
    }

    fun movePawn(pawnIndex: Int, forceFromBot: Boolean = false) {
        val scr = _screen.value
        if (scr !is AppScreen.Game) return
        val state = _gameState.value
        if (state.turnPhase != TurnPhase.MOVE || _isDiceAnimating.value || _isPawnAnimating.value) return
        if (!forceFromBot && !canCurrentUserAct()) return

        val outcome = LudoGameEngine.applyMove(state, pawnIndex) ?: return
        if (outcome.capturedGlobalPawn >= 0 && (!scr.isOnline || state.currentTurn == localOnlineSeat())) {
            sessionCaptures += 1
        }
        _isPawnAnimating.value = true
        _gameState.value = outcome.nextState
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
            viewModelScope.launch {
                repository.recordMatchResult(currentUserId, won, sessionCaptures)
            }
        }
    }

    fun moveSingleLegalPawnIfAvailable() {
        val legal = currentLegalMoves()
        if (legal.size == 1) movePawn(legal.first())
    }

    fun onDiceAnimationFinished() {
        _isDiceAnimating.value = false
        val state = _gameState.value
        if (state.turnPhase == TurnPhase.MOVE && canCurrentUserAct()) {
            val legal = LudoGameEngine.legalMoves(state)
            if (legal.size == 1) {
                viewModelScope.launch {
                    delay(260L)
                    if (_gameState.value.rollSeq == state.rollSeq && _gameState.value.turnPhase == TurnPhase.MOVE && canCurrentUserAct()) {
                        movePawn(legal.first())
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

        // In online multiplayer, only the host drives AI bot seats so moves never collide
        if (scr.isOnline) {
            val match = _activeMatch.value ?: return
            if (match.hostUid != currentUserId) return
        }

        botJob = viewModelScope.launch {
            delay(520L)
            val live = _gameState.value
            if (_isDiceAnimating.value || _isPawnAnimating.value) return@launch
            if (live.seatTypes[live.currentTurn] != SeatType.BOT) return@launch
            when (live.turnPhase) {
                TurnPhase.ROLL -> rollDice(forceFromBot = true)
                TurnPhase.MOVE -> {
                    val choice = LudoGameEngine.chooseBotMove(live)
                    if (choice >= 0) movePawn(choice, forceFromBot = true)
                }
                TurnPhase.FINISHED -> Unit
            }
        }
    }

    fun playAgain() {
        val scr = _screen.value
        if (scr is AppScreen.Game && !scr.isOnline) {
            startLocalMatch(lastLocalModeConfig.first, lastLocalModeConfig.second)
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
