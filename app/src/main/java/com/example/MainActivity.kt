package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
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
import com.example.data.LudoRepository
import com.example.data.attemptAutoSignIn
import com.example.data.signOutGoogle
import com.example.game3d.LudoGLSurfaceView
import com.example.game3d.LudoRenderer
import com.example.game3d.SoundAndHaptics
import com.example.ui.AppScreen
import com.example.ui.AuthScreen
import com.example.ui.GameHudOverlay
import com.example.ui.LobbyScreen
import com.example.ui.LudoViewModel
import com.example.ui.WaitingRoomScreen
import com.example.ui.theme.Ludo3DTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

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
    val credentialManager = remember(context) { CredentialManager.create(context) }

    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    LaunchedEffect(Unit) {
        if (Firebase.auth.currentUser == null) {
            attemptAutoSignIn(
                context = context,
                credentialManager = credentialManager,
                scope = scope,
                onAuthSuccess = { currentUser = Firebase.auth.currentUser },
                onUnauthenticated = { },
            )
        }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(onAuthSuccess = { currentUser = Firebase.auth.currentUser })
    } else {
        val uid = user.uid
        val displayName = user.displayName ?: user.email?.substringBefore("@") ?: "Player"
        key(uid) {
            AuthenticatedLudoHost(
                currentUserId = uid,
                initialDisplayName = displayName,
                onSignOut = {
                    signOutGoogle(credentialManager, scope) {
                        currentUser = null
                    }
                },
            )
        }
    }
}

@Composable
private fun AuthenticatedLudoHost(
    currentUserId: String,
    initialDisplayName: String,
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
    val preferredCount by viewModel.preferredPlayerCount.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()
    val errorMessage by viewModel.errorMessage.collectAsStateWithLifecycle()
    val bannerMessage by viewModel.bannerMessage.collectAsStateWithLifecycle()
    val isDiceAnimating by viewModel.isDiceAnimating.collectAsStateWithLifecycle()
    val isPawnAnimating by viewModel.isPawnAnimating.collectAsStateWithLifecycle()
    val isMuted by viewModel.isMuted.collectAsStateWithLifecycle()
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

    LaunchedEffect(cameraResetTick) {
        if (cameraResetTick > 0) {
            glView.queueEvent {
                renderer.resetCamera(viewModel.localOnlineSeat().coerceAtLeast(0))
            }
        }
    }

    val isMenuPreview = screen !is AppScreen.Game
    val canAct = viewModel.canCurrentUserAct()
    val legalMoves = viewModel.currentLegalMoves()

    LaunchedEffect(gameState, legalMoves, canAct, isMenuPreview) {
        val canRollNow = canAct && gameState.turnPhase == com.example.game3d.TurnPhase.ROLL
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
                    displayName = viewModel.displayName,
                    profileState = profileState,
                    openLobbiesState = openLobbiesState,
                    preferredPlayerCount = preferredCount,
                    isBusy = isBusy,
                    errorMessage = errorMessage,
                    onSelectPlayerCount = viewModel::setPreferredPlayerCount,
                    onQuickMatch = viewModel::startQuickMatch,
                    onCreatePrivateRoom = viewModel::createPrivateRoom,
                    onJoinByCode = viewModel::joinRoomByCode,
                    onStartLocalMatch = viewModel::startLocalMatch,
                    onDismissError = viewModel::dismissError,
                    onSignOut = onSignOut,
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
                GameHudOverlay(
                    state = gameState,
                    isOnline = activeScreen.isOnline,
                    roomCode = activeMatch?.roomCode,
                    localSeat = viewModel.localOnlineSeat(),
                    canAct = canAct,
                    legalMovesCount = legalMoves.size,
                    isDiceAnimating = isDiceAnimating,
                    isPawnAnimating = isPawnAnimating,
                    isMuted = isMuted,
                    bannerMessage = bannerMessage,
                    onRollDice = { viewModel.rollDice() },
                    onQuickMove = viewModel::moveSingleLegalPawnIfAvailable,
                    onResetCamera = viewModel::requestCameraReset,
                    onToggleMute = viewModel::toggleMute,
                    onLeave = viewModel::leaveCurrentScreen,
                    onPlayAgain = viewModel::playAgain,
                )
            }
        }
    }
}
