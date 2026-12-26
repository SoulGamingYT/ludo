package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.credentials.CredentialManager
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.content.ContentSyncState
import com.example.content.RemoteContentConfig
import com.example.content.RemoteContentManager
import com.example.content.RemoteContentManifest
import com.example.data.CoinRewardSummary
import com.example.data.LudoRepository
import com.example.data.ThemeCatalog
import com.example.data.UiState
import com.example.data.attemptAutoSignIn
import com.example.data.isFirebaseConfigured
import com.example.data.signOutGoogle
import com.example.game3d.LudoBoardGeometry
import com.example.game3d.LudoGLSurfaceView
import com.example.game3d.LudoGameEngine
import com.example.game3d.LudoGameState
import com.example.game3d.LudoRenderer
import com.example.game3d.SeatType
import com.example.game3d.SoundAndHaptics
import com.example.game3d.TurnPhase
import com.example.ui.AppScreen
import com.example.ui.AuthScreen
import com.example.ui.GameHudOverlay
import com.example.ui.LobbyScreen
import com.example.ui.LudoViewModel
import com.example.ui.MaintenanceScreen
import com.example.ui.UpdatePromptDialog
import com.example.ui.WaitingRoomScreen
import com.example.ui.theme.Ludo3DTheme
import com.example.update.ApkDownloadState
import com.example.update.AppUpdateManager
import com.example.update.UpdateGateState
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.random.Random

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            Ludo3DTheme {
                AppNavigation()
            }
        }
    }
}

@Composable
private fun AppNavigation() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val firebaseReady = remember(context) { isFirebaseConfigured(context) }
    val credentialManager = remember(context) {
        try {
            CredentialManager.create(context)
        } catch (_: Exception) {
            null
        }
    }

    var currentUser by remember(firebaseReady) {
        mutableStateOf(if (firebaseReady) Firebase.auth.currentUser else null)
    }
    var playOfflineWithoutFirebase by remember { mutableStateOf(false) }

    if (firebaseReady) {
        DisposableEffect(Unit) {
            val listener = FirebaseAuth.AuthStateListener { auth ->
                currentUser = auth.currentUser
            }
            Firebase.auth.addAuthStateListener(listener)
            onDispose { Firebase.auth.removeAuthStateListener(listener) }
        }

        LaunchedEffect(credentialManager) {
            val cm = credentialManager ?: return@LaunchedEffect
            if (Firebase.auth.currentUser == null) {
                attemptAutoSignIn(
                    context = context,
                    credentialManager = cm,
                    scope = scope,
                    onAuthSuccess = { currentUser = Firebase.auth.currentUser },
                    onUnauthenticated = { },
                )
            }
        }
    }

    val updateManager = remember(context) { AppUpdateManager(context) }
    val updateGateState by updateManager.gateState.collectAsStateWithLifecycle()
    val downloadState by updateManager.downloadState.collectAsStateWithLifecycle()
    val isCheckingUpdate by updateManager.isChecking.collectAsStateWithLifecycle()
    var pendingInstallPath by remember { mutableStateOf<String?>(null) }

    val installerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
    ) {
        pendingInstallPath?.let { path -> updateManager.markInstallReturned(path) }
    }

    fun launchInstaller(apkPath: String) {
        if (!updateManager.canRequestPackageInstalls()) {
            updateManager.refreshPermissionStateAfterSettings()
            return
        }
        updateManager.createInstallApkIntent(apkPath).onSuccess { intent ->
            pendingInstallPath = apkPath
            try {
                installerLauncher.launch(intent)
            } catch (e: Exception) {
                updateManager.setDownloadError(e.message ?: "Could not open Android package installer.")
            }
        }.onFailure { err ->
            updateManager.setDownloadError(err.message ?: "Could not prepare update installer.")
        }
    }

    val unknownSourcesLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
    ) {
        updateManager.refreshPermissionStateAfterSettings()
        val ready = updateManager.downloadState.value as? ApkDownloadState.ReadyToInstall
        if (ready != null && updateManager.canRequestPackageInstalls()) {
            launchInstaller(ready.apkPath)
        }
    }

    val remoteContentManager = remember(context) { RemoteContentManager(context) }
    val remoteContentConfig by remoteContentManager.remoteConfig.collectAsStateWithLifecycle()
    val remoteManifest by remoteContentManager.activeManifest.collectAsStateWithLifecycle()
    val contentSyncState by remoteContentManager.syncState.collectAsStateWithLifecycle()
    val contentAssetRevision by remoteContentManager.assetRevision.collectAsStateWithLifecycle()

    // Check Firebase Remote Config on app launch, then inspect remote content manifest (reusing activated RC).
    LaunchedEffect(updateManager, remoteContentManager, firebaseReady) {
        if (firebaseReady) {
            updateManager.checkForUpdates()
            remoteContentManager.checkForRemoteContent(fetchRemoteConfigFirst = false)
        }
    }

    // Maintenance mode takes top priority and blocks the entire game.
    val currentGate = updateGateState
    if (currentGate is UpdateGateState.Maintenance) {
        MaintenanceScreen(
            message = currentGate.message,
            isChecking = isCheckingUpdate,
            onRetry = { scope.launch { updateManager.checkForUpdates() } },
        )
        return
    }

    val user = currentUser
    Box(modifier = Modifier.fillMaxSize()) {
        // Hide underlying game UI completely during mandatory updates so it cannot be bypassed.
        val blockGameplay = currentGate is UpdateGateState.UpdateAvailable && currentGate.isMandatory
        if (!blockGameplay) {
            when {
                !firebaseReady && playOfflineWithoutFirebase -> {
                    OfflineLudoHost(onExit = { playOfflineWithoutFirebase = false })
                }

                user == null -> {
                    AuthScreen(
                        isFirebaseConfigured = firebaseReady,
                        onAuthSuccess = {
                            if (firebaseReady) currentUser = Firebase.auth.currentUser
                        },
                        onPlayOffline = if (!firebaseReady) {
                            { playOfflineWithoutFirebase = true }
                        } else {
                            null
                        },
                    )
                }

                else -> {
                    val uid = user.uid
                    val email = user.email.orEmpty()
                    val displayName = user.displayName ?: email.substringBefore("@").ifBlank { "Player" }
                    key(uid) {
                        AuthenticatedLudoHost(
                            currentUserId = uid,
                            currentUserEmail = email,
                            initialDisplayName = displayName,
                            remoteContentManager = remoteContentManager,
                            remoteContentConfig = remoteContentConfig,
                            remoteManifest = remoteManifest,
                            contentSyncState = contentSyncState,
                            contentAssetRevision = contentAssetRevision,
                            onDownloadRemoteContent = {
                                scope.launch { remoteContentManager.downloadPendingContent() }
                            },
                            onDismissContentNotification = { remoteContentManager.dismissNotification() },
                            onSignOut = {
                                signOutGoogle(credentialManager, scope) {
                                    currentUser = null
                                }
                            },
                        )
                    }
                }
            }
        }

        if (currentGate is UpdateGateState.UpdateAvailable) {
            UpdatePromptDialog(
                state = currentGate,
                downloadState = downloadState,
                onUpdateNow = {
                    val url = currentGate.config.downloadUrl
                    if (url.isBlank()) {
                        updateManager.setDownloadError(context.getString(R.string.update_missing_url))
                    } else {
                        scope.launch {
                            val result = updateManager.downloadUpdateApk(url)
                            result.onSuccess { file ->
                                if (updateManager.canRequestPackageInstalls()) {
                                    launchInstaller(file.absolutePath)
                                }
                            }
                        }
                    }
                },
                onInstallApk = { apkPath -> launchInstaller(apkPath) },
                onOpenUnknownSourcesSettings = {
                    val settingsIntent = updateManager.createUnknownSourcesSettingsIntent()
                    if (settingsIntent != null) {
                        try {
                            unknownSourcesLauncher.launch(settingsIntent)
                        } catch (e: Exception) {
                            updateManager.setDownloadError("Open Android Settings → Install unknown apps to allow this update.")
                        }
                    }
                },
                onLater = { updateManager.dismissOptionalUpdate() },
            )
        }
    }
}

/** Local-only 3D Ludo session used when a build omits google-services.json so the app remains playable offline. */
@Composable
private fun OfflineLudoHost(onExit: () -> Unit) {
    BackHandler(onBack = onExit)

    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()

    fun newOfflineState(): LudoGameState {
        val seatTypes = LudoGameEngine.buildLocalSeatTypes(humanCount = 1, totalPlayers = 4)
        val seatNames = listOf("You", "Emerald CPU", "Amber CPU", "Sapphire CPU")
        return LudoGameState(
            seatTypes = seatTypes,
            seatNames = seatNames,
            currentTurn = 0,
            turnPhase = TurnPhase.ROLL,
        )
    }

    var gameState by remember { mutableStateOf(newOfflineState()) }
    var selectedRollIndex by remember { mutableIntStateOf(0) }
    var isDiceAnimating by remember { mutableStateOf(false) }
    var isPawnAnimating by remember { mutableStateOf(false) }
    var isMuted by remember { mutableStateOf(false) }
    var bannerMessage by remember { mutableStateOf<String?>("Tap Roll Die or tap the 3D die!") }
    var pendingRollBanner by remember { mutableStateOf<String?>(null) }
    val seatSixDryStreaks = remember { IntArray(4) }
    var cameraResetTick by remember { mutableIntStateOf(0) }

    val soundAndHaptics = remember(context) { SoundAndHaptics(context) }
    val renderer = remember(soundAndHaptics) { LudoRenderer(soundAndHaptics) }
    val glView = remember(context, renderer) { LudoGLSurfaceView(context, renderer) }

    fun syncOfflineRollIdx(state: LudoGameState) {
        if (state.pendingRolls.isEmpty()) {
            selectedRollIndex = 0
            return
        }
        val cur = selectedRollIndex.coerceIn(0, state.pendingRolls.lastIndex)
        if (LudoGameEngine.legalMovesForValue(state, state.currentTurn, state.pendingRolls[cur]).isNotEmpty()) {
            selectedRollIndex = cur
        } else {
            selectedRollIndex = LudoGameEngine.usableRollIndices(state, state.currentTurn).firstOrNull() ?: cur
        }
    }

    fun canActNow(state: LudoGameState): Boolean =
        !isDiceAnimating &&
            !isPawnAnimating &&
            state.turnPhase != TurnPhase.FINISHED &&
            state.seatTypes[state.currentTurn] == SeatType.HUMAN

    fun canRollOffline(state: LudoGameState): Boolean =
        canActNow(state) && (state.hasBonusRoll || (state.pendingRolls.isEmpty() && state.turnPhase == TurnPhase.ROLL))

    fun triggerRoll(forceFromBot: Boolean = false) {
        val state = gameState
        if (state.turnPhase == TurnPhase.FINISHED || isDiceAnimating || isPawnAnimating) return
        if (!forceFromBot && !canRollOffline(state)) return
        val seat = state.currentTurn
        val allInYard = (0 until 4).all { state.pawnStep(seat, it) == LudoBoardGeometry.STEP_YARD }
        val rolled = LudoGameEngine.rollSmartDiceValue(
            dryStreakForSeat = seatSixDryStreaks[seat],
            allPawnsInYard = allInYard,
        )
        seatSixDryStreaks[seat] = if (rolled == 6) 0 else seatSixDryStreaks[seat] + 1
        val next = LudoGameEngine.applyRoll(
            state = state,
            diceValue = rolled,
            seed = Random.nextLong(1L, Long.MAX_VALUE),
        )
        isDiceAnimating = true
        pendingRollBanner = next.eventMessage.takeIf { it.isNotBlank() }
        gameState = next
        syncOfflineRollIdx(next)
    }

    fun triggerMove(pawnIndex: Int, rollIdx: Int = selectedRollIndex, forceFromBot: Boolean = false) {
        val state = gameState
        if (state.turnPhase == TurnPhase.FINISHED || isDiceAnimating || isPawnAnimating) return
        if (!forceFromBot && !canActNow(state)) return
        val outcome = LudoGameEngine.applyMove(state, pawnIndex, rollIdx) ?: return
        isPawnAnimating = true
        gameState = outcome.nextState
        syncOfflineRollIdx(outcome.nextState)
        if (outcome.nextState.eventMessage.isNotBlank()) bannerMessage = outcome.nextState.eventMessage
    }

    LaunchedEffect(isDiceAnimating, isPawnAnimating, gameState.turnPhase, gameState.currentTurn, gameState.rollSeq, gameState.moveSeq) {
        val state = gameState
        if (isDiceAnimating || isPawnAnimating || state.turnPhase == TurnPhase.FINISHED) return@LaunchedEffect
        if (state.seatTypes[state.currentTurn] == SeatType.BOT) {
            delay(500L)
            val live = gameState
            if (isDiceAnimating || isPawnAnimating || live.seatTypes[live.currentTurn] != SeatType.BOT) return@LaunchedEffect
            when {
                live.hasBonusRoll && live.pendingRolls.size < LudoGameEngine.MAX_BANKED_ROLLS -> triggerRoll(forceFromBot = true)
                live.pendingRolls.isNotEmpty() || live.turnPhase == TurnPhase.MOVE -> {
                    val action = LudoGameEngine.chooseBotAction(live)
                    if (action != null) triggerMove(action.second, rollIdx = action.first, forceFromBot = true)
                }
                else -> triggerRoll(forceFromBot = true)
            }
        } else if (!state.hasBonusRoll && state.pendingRolls.size <= 1 && state.turnPhase == TurnPhase.MOVE) {
            val legal = LudoGameEngine.legalMoves(state)
            if (legal.size == 1) {
                delay(260L)
                if (gameState.rollSeq == state.rollSeq && !gameState.hasBonusRoll && canActNow(gameState)) {
                    triggerMove(legal.first(), selectedRollIndex)
                }
            }
        }
    }

    DisposableEffect(glView) {
        renderer.onDieTapped = { glView.post { triggerRoll() } }
        renderer.onPawnTapped = { idx -> glView.post { triggerMove(idx) } }
        renderer.onDiceAnimationFinished = {
            glView.post {
                isDiceAnimating = false
                pendingRollBanner?.let { msg ->
                    pendingRollBanner = null
                    bannerMessage = msg
                }
            }
        }
        renderer.onMoveAnimationFinished = { glView.post { isPawnAnimating = false } }
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> glView.onResume()
                Lifecycle.Event.ON_PAUSE -> glView.onPause()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(isMuted) {
        soundAndHaptics.isMuted = isMuted
    }

    LaunchedEffect(bannerMessage) {
        if (bannerMessage != null) {
            delay(2400L)
            bannerMessage = null
        }
    }

    LaunchedEffect(cameraResetTick) {
        if (cameraResetTick > 0) {
            glView.queueEvent { renderer.resetCamera(0) }
        }
    }

    val canAct = canActNow(gameState)
    val canRollNow = canRollOffline(gameState)
    val activeDie = gameState.pendingRolls.getOrNull(selectedRollIndex.coerceIn(0, (gameState.pendingRolls.size - 1).coerceAtLeast(0)))
        ?: gameState.lastDiceValue
    val legalMoves = if (canAct && (gameState.pendingRolls.isNotEmpty() || gameState.turnPhase == TurnPhase.MOVE)) {
        LudoGameEngine.legalMovesForValue(gameState, gameState.currentTurn, activeDie).toSet()
    } else {
        emptySet()
    }

    LaunchedEffect(gameState, legalMoves, canRollNow) {
        glView.queueEvent {
            renderer.updateGameState(
                state = gameState,
                legalMoves = legalMoves,
                canRoll = canRollNow,
                isMenuPreview = false,
                triggerDicePhysics = true,
            )
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        AndroidView(
            factory = { glView },
            modifier = Modifier.fillMaxSize(),
        )
        GameHudOverlay(
            state = gameState,
            isOnline = false,
            roomCode = null,
            localSeat = 0,
            canAct = canAct,
            canRollNow = canRollNow,
            selectedRollIndex = selectedRollIndex,
            legalMovesCount = legalMoves.size,
            isDiceAnimating = isDiceAnimating,
            isPawnAnimating = isPawnAnimating,
            isMuted = isMuted,
            bannerMessage = bannerMessage,
            onSelectRollIndex = { idx -> selectedRollIndex = idx },
            onRollDice = { triggerRoll() },
            onQuickMove = {
                if (legalMoves.size == 1) triggerMove(legalMoves.first(), selectedRollIndex)
            },
            onResetCamera = { cameraResetTick += 1 },
            onToggleMute = { isMuted = !isMuted },
            onLeave = onExit,
            rewardSummary = CoinRewardSummary(
                won = gameState.winnerSeat == 0,
                totalCoins = 0L,
                prizePot = 0L,
                baseReward = 0L,
                captureBonus = 0L,
                sourceLabel = "Offline CPU Match · No Coins",
            ),
            onPlayAgain = {
                scope.launch {
                    isDiceAnimating = false
                    isPawnAnimating = false
                    pendingRollBanner = null
                    seatSixDryStreaks.fill(0)
                    selectedRollIndex = 0
                    gameState = newOfflineState()
                    cameraResetTick += 1
                    bannerMessage = "Tap Roll Die or tap the 3D die!"
                }
            },
        )
    }
}

@Composable
private fun AuthenticatedLudoHost(
    currentUserId: String,
    currentUserEmail: String,
    initialDisplayName: String,
    remoteContentManager: RemoteContentManager,
    remoteContentConfig: RemoteContentConfig,
    remoteManifest: RemoteContentManifest,
    contentSyncState: ContentSyncState,
    contentAssetRevision: Int,
    onDownloadRemoteContent: () -> Unit,
    onDismissContentNotification: () -> Unit,
    onSignOut: () -> Unit,
) {
    val viewModel: LudoViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                LudoViewModel(
                    repository = LudoRepository(db),
                    currentUserId = currentUserId,
                    initialDisplayName = initialDisplayName,
                    currentUserEmail = currentUserEmail,
                )
            }
        },
    )

    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val screen by viewModel.screen.collectAsStateWithLifecycle()
    val gameState by viewModel.gameState.collectAsStateWithLifecycle()
    val activeMatch by viewModel.activeMatch.collectAsStateWithLifecycle()
    val profileState by viewModel.userProfile.collectAsStateWithLifecycle()
    val openLobbiesState by viewModel.openLobbies.collectAsStateWithLifecycle()
    val leaderboardState by viewModel.leaderboard.collectAsStateWithLifecycle()
    val economyConfig by viewModel.economyConfig.collectAsStateWithLifecycle()
    val adminUsersState by viewModel.adminUsers.collectAsStateWithLifecycle()
    val adminMatchesState by viewModel.adminMatches.collectAsStateWithLifecycle()
    val isClaimingDaily by viewModel.isClaimingDaily.collectAsStateWithLifecycle()
    val walletStatusMessage by viewModel.walletStatusMessage.collectAsStateWithLifecycle()
    val dailyRewardStatus by viewModel.dailyRewardStatus.collectAsStateWithLifecycle()
    val claimingAchievementId by viewModel.claimingAchievementId.collectAsStateWithLifecycle()
    val achievementStatus by viewModel.achievementStatus.collectAsStateWithLifecycle()
    val lastRewardSummary by viewModel.lastRewardSummary.collectAsStateWithLifecycle()
    val coinRewardTick by viewModel.coinRewardTick.collectAsStateWithLifecycle()
    val preferredCount by viewModel.preferredPlayerCount.collectAsStateWithLifecycle()
    val selectedEntryFee by viewModel.selectedEntryFee.collectAsStateWithLifecycle()
    val selectedRules by viewModel.selectedRules.collectAsStateWithLifecycle()
    val selectedRollIndex by viewModel.selectedRollIndex.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()
    val errorMessage by viewModel.errorMessage.collectAsStateWithLifecycle()
    val bannerMessage by viewModel.bannerMessage.collectAsStateWithLifecycle()
    val isDiceAnimating by viewModel.isDiceAnimating.collectAsStateWithLifecycle()
    val isPawnAnimating by viewModel.isPawnAnimating.collectAsStateWithLifecycle()
    val isMuted by viewModel.isMuted.collectAsStateWithLifecycle()
    val displayName by viewModel.displayName.collectAsStateWithLifecycle()
    val playerTitle by viewModel.playerTitle.collectAsStateWithLifecycle()
    val playerBio by viewModel.playerBio.collectAsStateWithLifecycle()
    val characterLook by viewModel.characterLook.collectAsStateWithLifecycle()
    val avatarId by viewModel.avatarId.collectAsStateWithLifecycle()
    val avatarFrame by viewModel.avatarFrame.collectAsStateWithLifecycle()
    val customAvatarData by viewModel.customAvatarData.collectAsStateWithLifecycle()
    val equippedBoardTheme by viewModel.equippedBoardTheme.collectAsStateWithLifecycle()
    val equippedDiceTheme by viewModel.equippedDiceTheme.collectAsStateWithLifecycle()
    val ownedBoardThemes by viewModel.ownedBoardThemes.collectAsStateWithLifecycle()
    val ownedDiceThemes by viewModel.ownedDiceThemes.collectAsStateWithLifecycle()
    val purchasingThemeId by viewModel.purchasingThemeId.collectAsStateWithLifecycle()
    val themeStatusMessage by viewModel.themeStatusMessage.collectAsStateWithLifecycle()
    val cameraResetTick by viewModel.cameraResetTick.collectAsStateWithLifecycle()

    val soundAndHaptics = remember(context) { SoundAndHaptics(context) }
    val renderer = remember(soundAndHaptics) { LudoRenderer(soundAndHaptics) }
    val glView = remember(context, renderer) { LudoGLSurfaceView(context, renderer) }

    // Wire OpenGL thread callbacks cleanly onto Android main thread
    DisposableEffect(glView, viewModel) {
        renderer.onDieTapped = {
            glView.post { viewModel.rollDice() }
        }
        renderer.onPawnTapped = { pawnIdx ->
            glView.post { viewModel.movePawn(pawnIdx) }
        }
        renderer.onDiceAnimationFinished = {
            glView.post { viewModel.onDiceAnimationFinished() }
        }
        renderer.onMoveAnimationFinished = {
            glView.post { viewModel.onMoveAnimationFinished() }
        }
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> glView.onResume()
                Lifecycle.Event.ON_PAUSE -> glView.onPause()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    LaunchedEffect(isMuted) {
        soundAndHaptics.isMuted = isMuted
    }

    LaunchedEffect(coinRewardTick) {
        if (coinRewardTick > 0) {
            soundAndHaptics.playCoinChime()
        }
    }

    LaunchedEffect(cameraResetTick) {
        if (cameraResetTick > 0) {
            glView.queueEvent {
                renderer.resetCamera(viewModel.localOnlineSeat().coerceAtLeast(0))
            }
        }
    }

    val isMenuPreview = screen !is AppScreen.Game
    val canAct = viewModel.canCurrentUserAct()
    val canRollNow = viewModel.canRollNow()
    val legalMoves = viewModel.currentLegalMoves()

    // Apply equipped Board & Dice themes (including cached remote artwork if downloaded) live to the 3D scene
    LaunchedEffect(equippedBoardTheme, equippedDiceTheme, remoteManifest, contentAssetRevision) {
        val boardSpec = ThemeCatalog.findBoard(equippedBoardTheme, remoteManifest.boardThemes)
        val diceSpec = ThemeCatalog.findDice(equippedDiceTheme, remoteManifest.diceThemes)
        val (remoteBoardBmp, remoteDiceBmp) = withContext(Dispatchers.IO) {
            remoteContentManager.loadCachedBoardBitmap(boardSpec.id) to
                remoteContentManager.loadCachedDiceBitmap(diceSpec.id)
        }
        glView.queueEvent {
            renderer.applyBoardTheme(boardSpec, remoteBoardBmp)
            renderer.applyDiceTheme(diceSpec, remoteDiceBmp)
        }
    }

    LaunchedEffect(gameState, legalMoves, canRollNow, isMenuPreview) {
        glView.queueEvent {
            renderer.updateGameState(
                state = gameState,
                legalMoves = legalMoves,
                canRoll = canRollNow,
                isMenuPreview = isMenuPreview,
                triggerDicePhysics = !isMenuPreview,
            )
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        // Persistent full-bleed OpenGL 3D Ludo table!
        AndroidView(
            factory = { glView },
            modifier = Modifier.fillMaxSize(),
        )

        when (val activeScreen = screen) {
            is AppScreen.Lobby -> {
                LobbyScreen(
                    currentUserId = currentUserId,
                    displayName = displayName,
                    playerTitle = playerTitle,
                    playerBio = playerBio,
                    characterLook = characterLook,
                    avatarId = avatarId,
                    avatarFrame = avatarFrame,
                    customAvatarData = customAvatarData,
                    profileState = profileState,
                    openLobbiesState = openLobbiesState,
                    leaderboardState = leaderboardState,
                    economyConfig = economyConfig,
                    isAdmin = viewModel.isAdmin,
                    adminUsersState = adminUsersState,
                    adminMatchesState = adminMatchesState,
                    canClaimDaily = viewModel.canClaimDailyBonus(),
                    isClaimingDaily = isClaimingDaily,
                    walletStatusMessage = walletStatusMessage,
                    dailyRewardStatus = dailyRewardStatus,
                    claimingAchievementId = claimingAchievementId,
                    achievementStatus = achievementStatus,
                    preferredPlayerCount = preferredCount,
                    selectedEntryFee = selectedEntryFee,
                    selectedRules = selectedRules,
                    isBusy = isBusy,
                    errorMessage = errorMessage,
                    onSelectPlayerCount = viewModel::setPreferredPlayerCount,
                    onSelectEntryFee = viewModel::setSelectedEntryFee,
                    onSetRules = viewModel::setRules,
                    onQuickMatch = viewModel::startQuickMatch,
                    onCreatePrivateRoom = viewModel::createPrivateRoom,
                    onJoinByCode = viewModel::joinRoomByCode,
                    onStartLocalMatch = viewModel::startLocalMatch,
                    onSaveProfile = viewModel::updateProfile,
                    onClaimDailyBonus = { viewModel.claimDailyBonus(remoteManifest.dailyRewardCoins) },
                    onClearWalletStatus = viewModel::clearWalletStatus,
                    onClearDailyRewardStatus = viewModel::clearDailyRewardStatus,
                    onClaimAchievement = viewModel::claimAchievement,
                    onClearAchievementStatus = viewModel::clearAchievementStatus,
                    onAdminUpdateUser = viewModel::adminUpdateUser,
                    onAdminDeleteMatch = viewModel::adminDeleteMatch,
                    onAdminSaveEconomy = viewModel::adminSaveEconomy,
                    onDismissError = viewModel::dismissError,
                    onSignOut = onSignOut,
                    remoteContentConfig = remoteContentConfig,
                    remoteManifest = remoteManifest,
                    contentSyncState = contentSyncState,
                    equippedBoardTheme = equippedBoardTheme,
                    equippedDiceTheme = equippedDiceTheme,
                    ownedBoardThemes = ownedBoardThemes,
                    ownedDiceThemes = ownedDiceThemes,
                    purchasingThemeId = purchasingThemeId,
                    themeStatusMessage = themeStatusMessage,
                    onDownloadRemoteContent = onDownloadRemoteContent,
                    onDismissContentNotification = onDismissContentNotification,
                    onBuyOrEquipBoardTheme = viewModel::buyOrEquipBoardTheme,
                    onBuyOrEquipDiceTheme = viewModel::buyOrEquipDiceTheme,
                    onClearThemeStatus = viewModel::clearThemeStatus,
                )
            }

            is AppScreen.WaitingRoom -> {
                WaitingRoomScreen(
                    match = activeMatch,
                    currentUserId = currentUserId,
                    isBusy = isBusy,
                    onStartWithBots = viewModel::startWaitingMatchNow,
                    onLeave = viewModel::leaveCurrentScreen,
                )
            }

            is AppScreen.Game -> {
                val coins = (profileState as? UiState.Success)?.data?.coins
                val pot = activeMatch?.let { m ->
                    if (m.entryFee > 0L) m.entryFee * m.memberUids.size.coerceAtLeast(1) else 0L
                } ?: 0L
                GameHudOverlay(
                    state = gameState,
                    isOnline = activeScreen.isOnline,
                    roomCode = activeMatch?.roomCode,
                    localSeat = viewModel.localOnlineSeat(),
                    canAct = canAct,
                    canRollNow = canRollNow,
                    selectedRollIndex = selectedRollIndex,
                    legalMovesCount = legalMoves.size,
                    isDiceAnimating = isDiceAnimating,
                    isPawnAnimating = isPawnAnimating,
                    isMuted = isMuted,
                    bannerMessage = bannerMessage,
                    onSelectRollIndex = viewModel::selectRollIndex,
                    onRollDice = { viewModel.rollDice() },
                    onQuickMove = viewModel::moveSingleLegalPawnIfAvailable,
                    onResetCamera = viewModel::requestCameraReset,
                    onToggleMute = viewModel::toggleMute,
                    onLeave = viewModel::leaveCurrentScreen,
                    onPlayAgain = viewModel::playAgain,
                    rewardSummary = lastRewardSummary,
                    playerCoins = coins,
                    prizePot = pot,
                )
            }
        }
    }
}
