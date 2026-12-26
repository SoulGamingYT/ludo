package com.example.game3d

import android.graphics.Bitmap
import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.opengl.GLUtils
import android.opengl.Matrix
import android.os.SystemClock
import com.example.data.BoardThemeSpec
import com.example.data.DiceThemeSpec
import com.example.data.ThemeCatalog
import java.util.concurrent.CopyOnWriteArrayList
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/** High-craft OpenGL ES 2.0 renderer for Ludo 3D with Blinn-Phong lighting, soft shadows, rigid-body dice, and smooth pawn hops. */
class LudoRenderer(
    private val soundAndHaptics: SoundAndHaptics? = null,
) : GLSurfaceView.Renderer {

    private var litProgram = 0
    private var unlitProgram = 0

    // Meshes
    private lateinit var boardSurfaceMesh: GlMesh
    private lateinit var tableMesh: GlMesh
    private lateinit var frameSlabMesh: GlMesh
    private lateinit var railXMesh: GlMesh
    private lateinit var railZMesh: GlMesh
    private lateinit var brassTrimXMesh: GlMesh
    private lateinit var brassTrimZMesh: GlMesh
    private lateinit var pawnBodyMesh: GlMesh
    private lateinit var pawnCollarMesh: GlMesh
    private lateinit var diceMesh: GlMesh
    private lateinit var quadUnitMesh: GlMesh
    private lateinit var particleMesh: GlMesh
    private lateinit var charMeshes: CharacterMeshSet

    // VIP Mansion / Parlor surroundings meshes
    private lateinit var tableApronMesh: GlMesh
    private lateinit var tableTrimXMesh: GlMesh
    private lateinit var tableTrimZMesh: GlMesh
    private lateinit var tablePedestalMesh: GlMesh
    private lateinit var parlorFloorMesh: GlMesh
    private lateinit var velvetRugMesh: GlMesh
    private lateinit var rugTrimXMesh: GlMesh
    private lateinit var rugTrimZMesh: GlMesh
    private lateinit var wallXMesh: GlMesh
    private lateinit var wallZMesh: GlMesh
    private lateinit var wainscotXMesh: GlMesh
    private lateinit var wainscotZMesh: GlMesh
    private lateinit var moldingXMesh: GlMesh
    private lateinit var moldingZMesh: GlMesh
    private lateinit var cornerPillarMesh: GlMesh
    private lateinit var pillarCapMesh: GlMesh
    private lateinit var sconceBackMesh: GlMesh
    private lateinit var sconceShadeMesh: GlMesh
    private lateinit var accentPedestalMesh: GlMesh
    private lateinit var accentCapMesh: GlMesh

    // Textures
    private var boardTexId = 0
    private var diceTexId = 0
    private var walnutTexId = 0
    private var shadowTexId = 0
    private var haloTexId = 0

    // Matrices
    private val projMatrix = FloatArray(16)
    private val viewMatrix = FloatArray(16)
    private val vpMatrix = FloatArray(16)
    private val invVpMatrix = FloatArray(16)
    private val modelMatrix = FloatArray(16)
    private val mvpMatrix = FloatArray(16)
    private val rotMatrix = FloatArray(16)

    // Camera (spherical orbit around board center)
    @Volatile var autoOrbit: Boolean = true
    private var targetYaw = 0f
    private var targetPitch = 0.86f // Classic elevated view showing both board and seated characters
    private var targetDistance = 28.5f
    private var camYaw = 0f
    private var camPitch = 0.86f
    private var camDistance = 28.5f
    private var shakeIntensity = 0f

    private var viewportWidth = 1
    private var viewportHeight = 1
    private var lastFrameMs = 0L
    private var elapsedSec = 0f

    // Game visual state (updated safely from main thread)
    @Volatile private var gameState: LudoGameState = LudoGameState()
    @Volatile private var legalMoveIndices: Set<Int> = emptySet()
    @Volatile private var canRollDieNow: Boolean = false
    @Volatile private var localViewerMode: Boolean = true

    // Physics die
    val dicePhysics = DicePhysicsEngine()
    private var pendingRollCallback: (() -> Unit)? = null
    private var lastSeenRollSeq = 0
    private var lastSeenMoveSeq = 0

    // Per-pawn smooth visual state
    private class PawnVisual(var pos: Vec3) {
        var scaleY = 1f
        var scaleXZ = 1f
        var spinAngle = 0f
        var activeAnim: PawnAnimation? = null
    }

    private data class PawnAnimation(
        val waypoints: List<Vec3>,
        val durationPerHop: Float,
        val isCaptureKnockback: Boolean = false,
        var elapsed: Float = 0f,
        val onComplete: (() -> Unit)? = null,
    )

    private val pawnVisuals = Array(16) { idx ->
        val seat = idx / 4
        val pIdx = idx % 4
        PawnVisual(LudoBoardGeometry.pawnWorldPosition(seat, pIdx, LudoBoardGeometry.STEP_YARD))
    }

    // 3D particle sparks (bursts on sixes, captures, home arrival, victory)
    private class Particle(
        var pos: Vec3,
        var vel: Vec3,
        var color: FloatArray,
        var life: Float,
        var maxLife: Float,
        var size: Float,
    )
    private val particles = CopyOnWriteArrayList<Particle>()

    // Per-seat celebration timer for seated 3D characters
    private val seatCelebrateTimer = FloatArray(4)
    private val charBaseMatrix = FloatArray(16)
    private val charLocalMatrix = FloatArray(16)
    private val seatDarkWoodTint = floatArrayOf(0.38f, 0.25f, 0.17f, 1f)
    private val eyeDarkRgba = floatArrayOf(0.10f, 0.09f, 0.13f, 1f)
    private val hatDarkRgba = floatArrayOf(0.19f, 0.15f, 0.28f, 1f)
    private val shoeDarkRgba = floatArrayOf(0.20f, 0.15f, 0.14f, 1f)
    private val lensTintRgba = floatArrayOf(0.16f, 0.20f, 0.26f, 1f)

    // Callbacks invoked on GL thread -> caller should post to main/coroutine
    var onPawnTapped: ((Int) -> Unit)? = null
    var onDieTapped: (() -> Unit)? = null
    var onDiceAnimationFinished: (() -> Unit)? = null
    var onMoveAnimationFinished: (() -> Unit)? = null

    private val seatRgb = arrayOf(
        floatArrayOf(0.89f, 0.21f, 0.27f, 1f), // Ruby
        floatArrayOf(0.14f, 0.68f, 0.39f, 1f), // Emerald
        floatArrayOf(0.94f, 0.66f, 0.08f, 1f), // Amber
        floatArrayOf(0.17f, 0.51f, 1.00f, 1f), // Sapphire
    )
    private val goldRgb = floatArrayOf(0.94f, 0.76f, 0.32f, 1f)
    private val whiteRgb = floatArrayOf(1f, 1f, 1f, 1f)
    private val walnutTint = floatArrayOf(0.88f, 0.76f, 0.66f, 1f)
    private val espressoTint = floatArrayOf(0.24f, 0.16f, 0.13f, 1f)
    private var parlorWallRgba = floatArrayOf(0.24f, 0.11f, 0.13f, 1f) // Deep royal burgundy velvet walls
    private val wainscotTint = floatArrayOf(0.36f, 0.23f, 0.17f, 1f)
    private var velvetCarpetRgba = floatArrayOf(0.08f, 0.28f, 0.21f, 1f) // Classic emerald casino baize rug
    private var tableFeltRgba = floatArrayOf(0.11f, 0.29f, 0.22f, 1f)
    private var warmBrassRgba = floatArrayOf(0.90f, 0.71f, 0.28f, 1f)
    private val sconceGlowRgba = floatArrayOf(1.0f, 0.86f, 0.56f, 1f)
    private val pillarDarkRgba = floatArrayOf(0.28f, 0.18f, 0.14f, 1f)
    private val ambientMoteRgba = floatArrayOf(1.0f, 0.88f, 0.55f, 1f)

    // Live theme hot-swap state (written from GL queueEvent or main thread, consumed in onDrawFrame)
    @Volatile private var activeBoardTheme: BoardThemeSpec = ThemeCatalog.BUILT_IN_BOARDS.first()
    @Volatile private var activeDiceTheme: DiceThemeSpec = ThemeCatalog.BUILT_IN_DICE.first()
    @Volatile private var boardThemeDirty = false
    @Volatile private var diceThemeDirty = false
    @Volatile private var pendingBoardBitmap: Bitmap? = null
    @Volatile private var pendingDiceBitmap: Bitmap? = null

    fun applyBoardTheme(theme: BoardThemeSpec, remoteBitmap: Bitmap? = null) {
        activeBoardTheme = theme
        pendingBoardBitmap = remoteBitmap
        tableFeltRgba = ThemeCatalog.parseColorFloatRgba(theme.tableFeltHex, floatArrayOf(0.11f, 0.29f, 0.22f, 1f))
        velvetCarpetRgba = ThemeCatalog.parseColorFloatRgba(theme.carpetHex, floatArrayOf(0.08f, 0.28f, 0.21f, 1f))
        parlorWallRgba = ThemeCatalog.parseColorFloatRgba(theme.wallHex, floatArrayOf(0.24f, 0.11f, 0.13f, 1f))
        warmBrassRgba = ThemeCatalog.parseColorFloatRgba(theme.trimGoldHex, floatArrayOf(0.90f, 0.71f, 0.28f, 1f))
        boardThemeDirty = true
    }

    fun applyDiceTheme(theme: DiceThemeSpec, remoteBitmap: Bitmap? = null) {
        activeDiceTheme = theme
        pendingDiceBitmap = remoteBitmap
        diceThemeDirty = true
    }

    init {
        dicePhysics.placeRest(Vec3(0f, DicePhysicsEngine.HALF_SIZE, 0f), 6)
        dicePhysics.onBounce = { intensity ->
            shakeIntensity = maxOf(shakeIntensity, intensity * 0.14f)
            soundAndHaptics?.playDiceBounce(intensity)
        }
        dicePhysics.onRollSettled = {
            if (gameState.lastDiceValue == 6) {
                spawnBurst(dicePhysics.position + Vec3(0f, 0.4f, 0f), goldRgb, 22, 6.2f)
                soundAndHaptics?.playSixChime()
                val turnSeat = gameState.currentTurn.coerceIn(0, 3)
                seatCelebrateTimer[turnSeat] = maxOf(seatCelebrateTimer[turnSeat], 1.4f)
            }
            pendingRollCallback?.invoke()
            pendingRollCallback = null
            onDiceAnimationFinished?.invoke()
        }
    }

    fun updateGameState(
        state: LudoGameState,
        legalMoves: Set<Int>,
        canRoll: Boolean,
        isMenuPreview: Boolean,
        triggerDicePhysics: Boolean = true,
    ) {
        val prev = gameState
        gameState = state
        legalMoveIndices = legalMoves
        canRollDieNow = canRoll
        autoOrbit = isMenuPreview
        localViewerMode = isMenuPreview

        // Detect new dice roll
        if (triggerDicePhysics && state.rollSeq != lastSeenRollSeq && state.lastDiceValue in 1..6) {
            lastSeenRollSeq = state.rollSeq
            val origin = LudoBoardGeometry.diceAnchorPosition(prev.currentTurn)
            soundAndHaptics?.playDiceRollStart()
            dicePhysics.launchRoll(state.lastDiceSeed, state.lastDiceValue, origin)
        } else if (!triggerDicePhysics && state.rollSeq != lastSeenRollSeq) {
            lastSeenRollSeq = state.rollSeq
            if (state.lastDiceValue in 1..6) {
                dicePhysics.placeRest(Vec3(0f, DicePhysicsEngine.HALF_SIZE, 0f), state.lastDiceValue)
            }
        }

        // Detect pawn move / capture animation
        if (state.moveSeq != lastSeenMoveSeq) {
            lastSeenMoveSeq = state.moveSeq
            val movedIdx = state.lastMovedPawn
            val capturedIdx = state.lastCapturedPawn
            if (movedIdx in 0..15) {
                val seat = movedIdx / 4
                val pIdx = movedIdx % 4
                val fromStep = prev.pawns[movedIdx]
                val toStep = state.pawns[movedIdx]
                val waypoints = buildStepWaypoints(seat, pIdx, fromStep, toStep)
                pawnVisuals[movedIdx].activeAnim = PawnAnimation(
                    waypoints = waypoints,
                    durationPerHop = if (waypoints.size > 4) 0.115f else 0.145f,
                    onComplete = {
                        pawnVisuals[movedIdx].scaleY = 0.78f
                        pawnVisuals[movedIdx].scaleXZ = 1.18f
                        if (toStep == LudoBoardGeometry.STEP_FINISHED) {
                            spawnBurst(pawnVisuals[movedIdx].pos + Vec3(0f, 1.1f, 0f), goldRgb, 28, 7.5f)
                            soundAndHaptics?.playHomeArrival()
                            seatCelebrateTimer[seat.coerceIn(0, 3)] = maxOf(seatCelebrateTimer[seat.coerceIn(0, 3)], 1.8f)
                        }
                        if (state.turnPhase == TurnPhase.FINISHED) {
                            spawnVictoryConfetti()
                            soundAndHaptics?.playVictory()
                            if (state.winnerSeat in 0..3) {
                                seatCelebrateTimer[state.winnerSeat] = 4.5f
                            }
                        }
                        onMoveAnimationFinished?.invoke()
                    },
                )
            }
            if (capturedIdx in 0..15) {
                val cSeat = capturedIdx / 4
                val cIdx = capturedIdx % 4
                val fromPos = pawnVisuals[capturedIdx].pos
                val yardPos = LudoBoardGeometry.pawnWorldPosition(cSeat, cIdx, LudoBoardGeometry.STEP_YARD)
                shakeIntensity = maxOf(shakeIntensity, 0.36f)
                spawnBurst(fromPos + Vec3(0f, 0.7f, 0f), seatRgb[cSeat], 24, 8.2f)
                soundAndHaptics?.playCapture()
                if (movedIdx in 0..15) {
                    val attackerSeat = movedIdx / 4
                    seatCelebrateTimer[attackerSeat.coerceIn(0, 3)] = maxOf(seatCelebrateTimer[attackerSeat.coerceIn(0, 3)], 1.6f)
                }
                pawnVisuals[capturedIdx].activeAnim = PawnAnimation(
                    waypoints = listOf(fromPos, yardPos),
                    durationPerHop = 0.42f,
                    isCaptureKnockback = true,
                )
            }
            // Snap any non-animated pawns that changed (e.g., match reset / reconnect sync)
            for (i in 0 until 16) {
                if (i != movedIdx && i != capturedIdx && pawnVisuals[i].activeAnim == null) {
                    val s = i / 4
                    val p = i % 4
                    pawnVisuals[i].pos = LudoBoardGeometry.pawnWorldPosition(s, p, state.pawns[i])
                }
            }
        } else if (prev.pawns.contentEquals(state.pawns).not()) {
            // Hard reset or fresh match loaded
            for (i in 0 until 16) {
                pawnVisuals[i].activeAnim = null
                pawnVisuals[i].pos = LudoBoardGeometry.pawnWorldPosition(i / 4, i % 4, state.pawns[i])
            }
        }
    }

    fun resetCamera(seatPerspective: Int = 0) {
        autoOrbit = false
        targetYaw = when (seatPerspective) {
            0 -> (-Math.PI * 0.75).toFloat()
            1 -> (Math.PI * 0.75).toFloat()
            2 -> (Math.PI * 0.25).toFloat()
            3 -> (-Math.PI * 0.25).toFloat()
            else -> 0f
        } * 0f // Keep intuitive North-up angle slightly tilted for instant board readability
        targetPitch = 0.86f
        targetDistance = 28.5f
    }

    fun orbitBy(dx: Float, dy: Float) {
        if (autoOrbit) return
        targetYaw -= dx * 0.0065f
        targetPitch = (targetPitch + dy * 0.005f).coerceIn(0.42f, 1.42f)
    }

    fun zoomBy(scaleFactor: Float) {
        if (autoOrbit) return
        targetDistance = (targetDistance / scaleFactor).coerceIn(13.5f, 30.5f)
    }

    fun handleTap(screenX: Float, screenY: Float) {
        if (autoOrbit) return
        val ray = screenPointToRay(screenX, screenY) ?: return

        // 1. Check 3D die hit first when rolling is enabled
        if (canRollDieNow && !dicePhysics.isRolling) {
            val dieHit = rayIntersectSphere(ray, dicePhysics.position, 1.25f)
            if (dieHit != null) {
                onDieTapped?.invoke()
                return
            }
        }

        // 2. Check legal movable 3D pawns using generous touch sphere for ergonomic mobile taps
        val seat = gameState.currentTurn
        val moves = legalMoveIndices
        if (moves.isNotEmpty() && !dicePhysics.isRolling) {
            var bestPawn = -1
            var bestDist = Float.MAX_VALUE
            for (pIdx in moves) {
                val visual = pawnVisuals[seat * 4 + pIdx]
                val center = visual.pos + Vec3(0f, 0.78f, 0f)
                val t = rayIntersectSphere(ray, center, 0.92f)
                if (t != null && t < bestDist) {
                    bestDist = t
                    bestPawn = pIdx
                }
            }
            if (bestPawn >= 0) {
                onPawnTapped?.invoke(bestPawn)
                return
            }
            // Fallback plane intersection near a legal pawn footprint
            val hitBoard = rayIntersectPlaneY(ray, 0f)
            if (hitBoard != null) {
                for (pIdx in moves) {
                    val pos = pawnVisuals[seat * 4 + pIdx].pos
                    val dist = (Vec3(hitBoard.x, 0f, hitBoard.z) - Vec3(pos.x, 0f, pos.z)).length()
                    if (dist < 0.95f && dist < bestDist) {
                        bestDist = dist
                        bestPawn = pIdx
                    }
                }
                if (bestPawn >= 0) {
                    onPawnTapped?.invoke(bestPawn)
                }
            }
        }
    }

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES20.glClearColor(0.082f, 0.052f, 0.045f, 1f)
        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
        GLES20.glDepthFunc(GLES20.GL_LEQUAL)
        GLES20.glEnable(GLES20.GL_CULL_FACE)
        GLES20.glCullFace(GLES20.GL_BACK)

        litProgram = createProgram(LIT_VERTEX_SHADER, LIT_FRAGMENT_SHADER)
        unlitProgram = createProgram(UNLIT_VERTEX_SHADER, UNLIT_FRAGMENT_SHADER)

        // Procedural geometry
        boardSurfaceMesh = MeshBuilder.buildPlaneQuad(LudoBoardGeometry.BOARD_HALF, LudoBoardGeometry.BOARD_HALF, 1f)
        tableMesh = MeshBuilder.buildPlaneQuad(14.5f, 14.5f, 4f)
        val outer = LudoBoardGeometry.OUTER_HALF
        val inner = LudoBoardGeometry.BOARD_HALF
        val railW = outer - inner
        frameSlabMesh = MeshBuilder.buildBoxMesh(outer * 2f, 0.65f, outer * 2f, 2.5f)
        railXMesh = MeshBuilder.buildBoxMesh(outer * 2f, 0.42f, railW, 3f)
        railZMesh = MeshBuilder.buildBoxMesh(railW, 0.42f, inner * 2f, 3f)
        brassTrimXMesh = MeshBuilder.buildBoxMesh(outer * 2f + 0.06f, 0.08f, 0.12f, 1f)
        brassTrimZMesh = MeshBuilder.buildBoxMesh(0.12f, 0.08f, outer * 2f + 0.06f, 1f)
        pawnBodyMesh = MeshBuilder.buildPawnBodyMesh(26)
        pawnCollarMesh = MeshBuilder.buildPawnCollarMesh(24)
        diceMesh = MeshBuilder.buildBeveledDiceMesh()
        quadUnitMesh = MeshBuilder.buildPlaneQuad(0.5f, 0.5f, 1f)
        particleMesh = MeshBuilder.buildBoxMesh(1f, 1f, 1f, 1f)
        charMeshes = CharacterMeshSet()

        // VIP Mansion / Casino Parlor architecture meshes
        tableApronMesh = MeshBuilder.buildBoxMesh(29.2f, 0.85f, 29.2f, 5f)
        tableTrimXMesh = MeshBuilder.buildBoxMesh(29.6f, 0.22f, 0.34f, 1f)
        tableTrimZMesh = MeshBuilder.buildBoxMesh(0.34f, 0.22f, 29.6f, 1f)
        tablePedestalMesh = MeshBuilder.buildBoxMesh(12.5f, 3.0f, 12.5f, 2f)
        parlorFloorMesh = MeshBuilder.buildPlaneQuad(38f, 38f, 10f)
        velvetRugMesh = MeshBuilder.buildPlaneQuad(21.5f, 21.5f, 1f)
        rugTrimXMesh = MeshBuilder.buildBoxMesh(43.2f, 0.05f, 0.55f, 1f)
        rugTrimZMesh = MeshBuilder.buildBoxMesh(0.55f, 0.05f, 43.2f, 1f)
        wallXMesh = MeshBuilder.buildBoxMesh(74f, 22f, 1.0f, 1f)
        wallZMesh = MeshBuilder.buildBoxMesh(1.0f, 22f, 74f, 1f)
        wainscotXMesh = MeshBuilder.buildBoxMesh(72f, 7.6f, 0.7f, 6f)
        wainscotZMesh = MeshBuilder.buildBoxMesh(0.7f, 7.6f, 72f, 6f)
        moldingXMesh = MeshBuilder.buildBoxMesh(72f, 0.38f, 0.95f, 1f)
        moldingZMesh = MeshBuilder.buildBoxMesh(0.95f, 0.38f, 72f, 1f)
        cornerPillarMesh = MeshBuilder.buildBoxMesh(2.8f, 22f, 2.8f, 2f)
        pillarCapMesh = MeshBuilder.buildBoxMesh(3.4f, 0.65f, 3.4f, 1f)
        sconceBackMesh = MeshBuilder.buildBoxMesh(1.1f, 2.2f, 0.5f, 1f)
        sconceShadeMesh = MeshBuilder.buildBoxMesh(0.9f, 1.15f, 0.9f, 1f)
        accentPedestalMesh = MeshBuilder.buildBoxMesh(2.4f, 6.2f, 2.4f, 1f)
        accentCapMesh = MeshBuilder.buildBoxMesh(2.85f, 0.36f, 2.85f, 1f)

        // Procedural textures (respects any theme already selected before surface creation)
        val initialBoardBmp = pendingBoardBitmap?.takeIf { !it.isRecycled }
            ?: BoardTextureGenerator.createBoardTexture(activeBoardTheme)
        pendingBoardBitmap = null
        boardThemeDirty = false
        boardTexId = uploadTexture(initialBoardBmp, repeat = false)

        val initialDiceBmp = pendingDiceBitmap?.takeIf { !it.isRecycled }
            ?: BoardTextureGenerator.createDiceAtlasTexture(activeDiceTheme)
        pendingDiceBitmap = null
        diceThemeDirty = false
        diceTexId = uploadTexture(initialDiceBmp, repeat = false)

        walnutTexId = uploadTexture(BoardTextureGenerator.createWalnutTexture(), repeat = true)
        shadowTexId = uploadTexture(BoardTextureGenerator.createContactShadowTexture(), repeat = false)
        haloTexId = uploadTexture(BoardTextureGenerator.createHaloRingTexture(), repeat = false)

        lastFrameMs = SystemClock.elapsedRealtime()
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        viewportWidth = width.coerceAtLeast(1)
        viewportHeight = height.coerceAtLeast(1)
        GLES20.glViewport(0, 0, viewportWidth, viewportHeight)
        val aspect = viewportWidth.toFloat() / viewportHeight.toFloat()
        val fov = if (aspect < 0.72f) 48f else 42f
        Matrix.perspectiveM(projMatrix, 0, fov, aspect, 1.0f, 100f)
    }

    override fun onDrawFrame(gl: GL10?) {
        val now = SystemClock.elapsedRealtime()
        val dt = ((now - lastFrameMs) / 1000f).coerceIn(0.001f, 0.05f)
        lastFrameMs = now
        elapsedSec += dt

        // Apply any queued board or dice theme texture swaps cleanly on the GL thread
        if (boardThemeDirty) {
            boardThemeDirty = false
            val bmp = pendingBoardBitmap?.takeIf { !it.isRecycled }
                ?: BoardTextureGenerator.createBoardTexture(activeBoardTheme)
            pendingBoardBitmap = null
            if (boardTexId != 0) GLES20.glDeleteTextures(1, intArrayOf(boardTexId), 0)
            boardTexId = uploadTexture(bmp, repeat = false)
        }
        if (diceThemeDirty) {
            diceThemeDirty = false
            val bmp = pendingDiceBitmap?.takeIf { !it.isRecycled }
                ?: BoardTextureGenerator.createDiceAtlasTexture(activeDiceTheme)
            pendingDiceBitmap = null
            if (diceTexId != 0) GLES20.glDeleteTextures(1, intArrayOf(diceTexId), 0)
            diceTexId = uploadTexture(bmp, repeat = false)
        }

        updateSimulation(dt)
        updateCamera(dt)

        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)

        // 1. Draw solid lit 3D scene
        GLES20.glUseProgram(litProgram)
        val uLightDir = GLES20.glGetUniformLocation(litProgram, "uLightDir")
        val uCamPos = GLES20.glGetUniformLocation(litProgram, "uCamPos")
        GLES20.glUniform3f(uLightDir, 0.36f, 0.86f, 0.35f)
        val eyeX = sin(camYaw) * cos(camPitch) * camDistance
        val eyeY = sin(camPitch) * camDistance
        val eyeZ = cos(camYaw) * cos(camPitch) * camDistance
        GLES20.glUniform3f(uCamPos, eyeX, eyeY, eyeZ)

        // VIP Mansion / Casino Parlor room, velvet carpet, wainscot walls, pillars & glowing brass sconces
        drawMansionRoom()

        // Carved walnut plinth + raised outer rim walls + brass trim
        drawWalnutBoardFrame()

        // Main painted 15x15 Ludo board playing surface
        drawLitTextured(
            boardSurfaceMesh, boardTexId,
            translation = Vec3(0f, 0f, 0f),
            tint = whiteRgb,
            specular = 0.28f, shininess = 32f,
        )

        // Compute multi-pawn fan offsets for stacked squares
        val fanOffsets = computeStackOffsets()

        // Draw 16 lacquered 3D pawns + metallic brass collars
        val curTurn = gameState.currentTurn
        for (i in 0 until 16) {
            val seat = i / 4
            val pIdx = i % 4
            val visual = pawnVisuals[i]
            val isMovable = (seat == curTurn) && (pIdx in legalMoveIndices) && !dicePhysics.isRolling
            val offset = fanOffsets[i]
            val baseScale = offset.scale
            val pulse = if (isMovable) 1f + sin(elapsedSec * 6.5f) * 0.06f else 1f
            val lift = if (isMovable) (sin(elapsedSec * 6.5f) * 0.5f + 0.5f) * 0.14f else 0f

            val drawPos = Vec3(visual.pos.x + offset.dx, visual.pos.y + lift, visual.pos.z + offset.dz)
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, drawPos.x, drawPos.y, drawPos.z)
            if (visual.spinAngle != 0f) {
                Matrix.rotateM(modelMatrix, 0, visual.spinAngle, 1f, 0.4f, 0.7f)
            }
            Matrix.scaleM(modelMatrix, 0, baseScale * visual.scaleXZ * pulse, baseScale * visual.scaleY * pulse, baseScale * visual.scaleXZ * pulse)

            val tint = if (isMovable) {
                floatArrayOf(
                    (seatRgb[seat][0] * 1.18f).coerceAtMost(1f),
                    (seatRgb[seat][1] * 1.18f).coerceAtMost(1f),
                    (seatRgb[seat][2] * 1.18f).coerceAtMost(1f),
                    1f,
                )
            } else seatRgb[seat]

            drawLitColorMatrix(pawnBodyMesh, tint, specular = 0.85f, shininess = 48f)
            drawLitColorMatrix(pawnCollarMesh, goldRgb, specular = 1.0f, shininess = 72f)
        }

        // Draw beveled rigid-body 3D die
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, dicePhysics.position.x, dicePhysics.position.y, dicePhysics.position.z)
        dicePhysics.renderOrientation().toRotationMatrix(rotMatrix)
        val combined = FloatArray(16)
        Matrix.multiplyMM(combined, 0, modelMatrix, 0, rotMatrix, 0)
        System.arraycopy(combined, 0, modelMatrix, 0, 16)
        drawLitTexturedMatrix(diceMesh, diceTexId, whiteRgb, specular = 0.58f, shininess = 42f)

        // Draw customizable 3D seated characters at the 4 corners beside the board
        drawSeatedCharacters()

        // 2. Draw alpha-blended shadows & glowing selection rings
        GLES20.glEnable(GLES20.GL_BLEND)
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
        GLES20.glDepthMask(false)
        GLES20.glUseProgram(unlitProgram)

        // Pawn contact shadows + movable gold halo rings
        for (i in 0 until 16) {
            val seat = i / 4
            val pIdx = i % 4
            val visual = pawnVisuals[i]
            val offset = fanOffsets[i]
            val sx = visual.pos.x + offset.dx
            val sz = visual.pos.z + offset.dz
            val heightFactor = (1f - visual.pos.y * 0.16f).coerceIn(0.32f, 1f)
            val shadowScale = (1.15f * offset.scale) * heightFactor
            drawUnlitQuad(
                shadowTexId,
                Vec3(sx, 0.014f, sz),
                shadowScale,
                floatArrayOf(0f, 0f, 0f, 0.65f * heightFactor),
            )
            if (seat == curTurn && pIdx in legalMoveIndices && !dicePhysics.isRolling) {
                val ringScale = 1.32f + sin(elapsedSec * 7f) * 0.14f
                val alpha = 0.72f + sin(elapsedSec * 7f) * 0.24f
                drawUnlitQuad(
                    haloTexId,
                    Vec3(sx, 0.022f, sz),
                    ringScale,
                    floatArrayOf(1f, 0.88f, 0.42f, alpha),
                )
            }
        }

        // Die contact shadow & pulsing roll-me halo
        val dieHeightFactor = (1f - (dicePhysics.position.y - DicePhysicsEngine.HALF_SIZE) * 0.14f).coerceIn(0.28f, 1f)
        drawUnlitQuad(
            shadowTexId,
            Vec3(dicePhysics.position.x, 0.018f, dicePhysics.position.z),
            1.65f * dieHeightFactor + 0.2f,
            floatArrayOf(0f, 0f, 0f, 0.68f * dieHeightFactor),
        )
        if (canRollDieNow && !dicePhysics.isRolling) {
            val ringScale = 2.0f + sin(elapsedSec * 6f) * 0.22f
            val alpha = 0.65f + sin(elapsedSec * 6f) * 0.3f
            val sc = seatRgb[gameState.currentTurn]
            drawUnlitQuad(
                haloTexId,
                Vec3(dicePhysics.position.x, 0.026f, dicePhysics.position.z),
                ringScale,
                floatArrayOf(sc[0], sc[1], sc[2], alpha),
            )
        }

        // Seated character contact shadows & active-turn floor halo rings
        drawSeatedCharacterGroundEffects()

        GLES20.glDepthMask(true)
        GLES20.glDisable(GLES20.GL_BLEND)

        // 3. Draw 3D spark particles (opaque, solid lit for punchy look)
        if (particles.isNotEmpty()) {
            GLES20.glUseProgram(litProgram)
            for (pt in particles) {
                val frac = (1f - pt.life / pt.maxLife).coerceIn(0f, 1f)
                Matrix.setIdentityM(modelMatrix, 0)
                Matrix.translateM(modelMatrix, 0, pt.pos.x, pt.pos.y, pt.pos.z)
                Matrix.rotateM(modelMatrix, 0, pt.life * 420f, 1f, 0.6f, 0.2f)
                val sz = pt.size * frac
                Matrix.scaleM(modelMatrix, 0, sz, sz, sz)
                drawLitColorMatrix(particleMesh, pt.color, specular = 0.9f, shininess = 40f)
            }
        }
    }

    private fun drawMansionRoom() {
        // 1. Parlor hardwood floor + emerald velvet casino carpet + gold inlay border
        drawLitTextured(parlorFloorMesh, walnutTexId, Vec3(0f, -3.82f, 0f), espressoTint, 0.16f, 10f)
        drawLitColor(velvetRugMesh, Vec3(0f, -3.76f, 0f), velvetCarpetRgba, 0.06f, 8f)
        drawLitColor(rugTrimXMesh, Vec3(0f, -3.74f, -21.5f), warmBrassRgba, 0.85f, 52f, emissive = 0.05f)
        drawLitColor(rugTrimXMesh, Vec3(0f, -3.74f, 21.5f), warmBrassRgba, 0.85f, 52f, emissive = 0.05f)
        drawLitColor(rugTrimZMesh, Vec3(-21.5f, -3.74f, 0f), warmBrassRgba, 0.85f, 52f, emissive = 0.05f)
        drawLitColor(rugTrimZMesh, Vec3(21.5f, -3.74f, 0f), warmBrassRgba, 0.85f, 52f, emissive = 0.05f)

        // 2. Luxury VIP gaming table pedestal, carved mahogany apron, brass lip & emerald felt top
        drawLitTextured(tablePedestalMesh, walnutTexId, Vec3(0f, -2.3f, 0f), espressoTint, 0.22f, 16f)
        drawLitTextured(tableApronMesh, walnutTexId, Vec3(0f, -1.12f, 0f), wainscotTint, 0.30f, 24f)
        drawLitColor(tableTrimXMesh, Vec3(0f, -0.74f, -14.65f), warmBrassRgba, 0.92f, 64f, emissive = 0.06f)
        drawLitColor(tableTrimXMesh, Vec3(0f, -0.74f, 14.65f), warmBrassRgba, 0.92f, 64f, emissive = 0.06f)
        drawLitColor(tableTrimZMesh, Vec3(-14.65f, -0.74f, 0f), warmBrassRgba, 0.92f, 64f, emissive = 0.06f)
        drawLitColor(tableTrimZMesh, Vec3(14.65f, -0.74f, 0f), warmBrassRgba, 0.92f, 64f, emissive = 0.06f)
        drawLitTextured(tableMesh, walnutTexId, Vec3(0f, -0.68f, 0f), tableFeltRgba, 0.14f, 14f)

        // 3. Four royal burgundy mansion walls with dark walnut wainscoting & gold moldings
        val wallDist = 36.2f
        val wainDist = 35.4f
        drawLitColor(wallXMesh, Vec3(0f, 7.0f, -wallDist), parlorWallRgba, 0.08f, 8f)
        drawLitColor(wallXMesh, Vec3(0f, 7.0f, wallDist), parlorWallRgba, 0.08f, 8f)
        drawLitColor(wallZMesh, Vec3(-wallDist, 7.0f, 0f), parlorWallRgba, 0.08f, 8f)
        drawLitColor(wallZMesh, Vec3(wallDist, 7.0f, 0f), parlorWallRgba, 0.08f, 8f)

        drawLitTextured(wainscotXMesh, walnutTexId, Vec3(0f, 0.0f, -wainDist), wainscotTint, 0.24f, 18f)
        drawLitTextured(wainscotXMesh, walnutTexId, Vec3(0f, 0.0f, wainDist), wainscotTint, 0.24f, 18f)
        drawLitTextured(wainscotZMesh, walnutTexId, Vec3(-wainDist, 0.0f, 0f), wainscotTint, 0.24f, 18f)
        drawLitTextured(wainscotZMesh, walnutTexId, Vec3(wainDist, 0.0f, 0f), wainscotTint, 0.24f, 18f)

        // Gold dado chair rail & upper crown molding
        val railHeights = floatArrayOf(3.9f, 14.5f)
        for (h in railHeights) {
            drawLitColor(moldingXMesh, Vec3(0f, h, -wainDist + 0.15f), warmBrassRgba, 0.90f, 56f, emissive = 0.06f)
            drawLitColor(moldingXMesh, Vec3(0f, h, wainDist - 0.15f), warmBrassRgba, 0.90f, 56f, emissive = 0.06f)
            drawLitColor(moldingZMesh, Vec3(-wainDist + 0.15f, h, 0f), warmBrassRgba, 0.90f, 56f, emissive = 0.06f)
            drawLitColor(moldingZMesh, Vec3(wainDist - 0.15f, h, 0f), warmBrassRgba, 0.90f, 56f, emissive = 0.06f)
        }

        // 4. Corner mahogany pillars with gleaming brass capitals & bases
        val pillarPos = 34.4f
        val corners = arrayOf(-1f to -1f, 1f to -1f, 1f to 1f, -1f to 1f)
        for ((sx, sz) in corners) {
            drawLitTextured(cornerPillarMesh, walnutTexId, Vec3(sx * pillarPos, 7.0f, sz * pillarPos), pillarDarkRgba, 0.28f, 20f)
            drawLitColor(pillarCapMesh, Vec3(sx * pillarPos, 3.9f, sz * pillarPos), warmBrassRgba, 0.92f, 64f, emissive = 0.05f)
            drawLitColor(pillarCapMesh, Vec3(sx * pillarPos, 14.2f, sz * pillarPos), warmBrassRgba, 0.92f, 64f, emissive = 0.05f)
            drawLitColor(pillarCapMesh, Vec3(sx * pillarPos, -3.48f, sz * pillarPos), warmBrassRgba, 0.85f, 50f)
        }

        // 5. Four glowing brass wall sconces per pair of opposing walls (warm chandelier ambience)
        val sconceOffsets = floatArrayOf(-14.5f, 14.5f)
        val sconceY = 7.4f
        val wallSconceD = 35.1f
        for (off in sconceOffsets) {
            // North & South walls
            for (dir in floatArrayOf(-1f, 1f)) {
                val z = dir * wallSconceD
                drawLitColor(sconceBackMesh, Vec3(off, sconceY, z), warmBrassRgba, 0.94f, 68f)
                drawLitColor(sconceShadeMesh, Vec3(off, sconceY + 0.55f, z - dir * 0.45f), sconceGlowRgba, 0.5f, 20f, emissive = 0.88f)
            }
            // West & East walls
            for (dir in floatArrayOf(-1f, 1f)) {
                val x = dir * wallSconceD
                Matrix.setIdentityM(modelMatrix, 0)
                Matrix.translateM(modelMatrix, 0, x, sconceY, off)
                Matrix.rotateM(modelMatrix, 0, 90f, 0f, 1f, 0f)
                drawLitColorMatrix(sconceBackMesh, warmBrassRgba, 0.94f, 68f)
                drawLitColor(sconceShadeMesh, Vec3(x - dir * 0.45f, sconceY + 0.55f, off), sconceGlowRgba, 0.5f, 20f, emissive = 0.88f)
            }
        }

        // 6. Four luxury parlor accent pedestals flanking the velvet rug
        val pedDist = 21.8f
        for ((sx, sz) in corners) {
            drawLitTextured(accentPedestalMesh, walnutTexId, Vec3(sx * pedDist, -0.7f, sz * pedDist), pillarDarkRgba, 0.25f, 18f)
            drawLitColor(accentCapMesh, Vec3(sx * pedDist, 2.52f, sz * pedDist), warmBrassRgba, 0.94f, 66f, emissive = 0.08f)
            drawLitColor(sconceShadeMesh, Vec3(sx * pedDist, 3.25f, sz * pedDist), sconceGlowRgba, 0.6f, 24f, emissive = 0.72f)
        }

        // 7. Gentle floating golden chandelier dust motes above the parlor table
        for (i in 0 until 12) {
            val angle = elapsedSec * 0.14f + i * (2f * PI.toFloat() / 12f)
            val rad = 11.5f + (i % 3) * 3.8f
            val my = 2.6f + sin(elapsedSec * 0.9f + i * 1.3f) * 1.4f + (i % 2) * 1.8f
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, cos(angle) * rad, my, sin(angle) * rad)
            Matrix.rotateM(modelMatrix, 0, elapsedSec * 28f + i * 25f, 1f, 0.5f, 0.2f)
            val moteSize = 0.09f + (i % 2) * 0.04f
            Matrix.scaleM(modelMatrix, 0, moteSize, moteSize, moteSize)
            drawLitColorMatrix(particleMesh, ambientMoteRgba, 0.8f, 40f, emissive = 0.85f)
        }
    }

    private fun drawWalnutBoardFrame() {
        val outer = LudoBoardGeometry.OUTER_HALF
        val inner = LudoBoardGeometry.BOARD_HALF
        val midRail = (outer + inner) / 2f

        // Base slab underneath surface
        drawLitTextured(frameSlabMesh, walnutTexId, Vec3(0f, -0.35f, 0f), walnutTint, 0.25f, 18f)
        // Raised border rails
        drawLitTextured(railXMesh, walnutTexId, Vec3(0f, 0.14f, -midRail), walnutTint, 0.32f, 24f)
        drawLitTextured(railXMesh, walnutTexId, Vec3(0f, 0.14f, midRail), walnutTint, 0.32f, 24f)
        drawLitTextured(railZMesh, walnutTexId, Vec3(-midRail, 0.14f, 0f), walnutTint, 0.32f, 24f)
        drawLitTextured(railZMesh, walnutTexId, Vec3(midRail, 0.14f, 0f), walnutTint, 0.32f, 24f)

        // Brass perimeter inlay strips
        drawLitColor(brassTrimXMesh, Vec3(0f, 0.355f, -outer + 0.08f), goldRgb, 0.95f, 70f, emissive = 0.06f)
        drawLitColor(brassTrimXMesh, Vec3(0f, 0.355f, outer - 0.08f), goldRgb, 0.95f, 70f, emissive = 0.06f)
        drawLitColor(brassTrimZMesh, Vec3(-outer + 0.08f, 0.355f, 0f), goldRgb, 0.95f, 70f, emissive = 0.06f)
        drawLitColor(brassTrimZMesh, Vec3(outer - 0.08f, 0.355f, 0f), goldRgb, 0.95f, 70f, emissive = 0.06f)
    }

    private fun drawSeatedCharacters() {
        val curTurn = gameState.currentTurn
        val tableY = -0.68f
        val seatTypes = gameState.seatTypes
        val seatLooks = gameState.seatLooks
        val orbGlowRgba = floatArrayOf(0.45f, 0.90f, 1.0f, 1f)
        val capeDarkRgba = floatArrayOf(0.16f, 0.14f, 0.22f, 1f)
        val plumeRgba = floatArrayOf(0.95f, 0.24f, 0.30f, 1f)

        for (seat in 0 until 4) {
            if (seatTypes.getOrNull(seat) == SeatType.EMPTY) continue
            val (px, pz, yawDeg) = SEAT_CHARACTER_ANCHORS[seat]
            val look = (seatLooks.getOrNull(seat) ?: CharacterLook.defaultForSeat(seat)).normalized()
            val skin = look.skinRgba()
            val outfit = look.outfitRgba()
            val hair = look.hairRgba()
            val seatTint = seatRgb[seat]
            val isTurn = (seat == curTurn) && (gameState.turnPhase != TurnPhase.FINISHED)
            val celeb = seatCelebrateTimer[seat]
            val isCelebrating = celeb > 0f

            val styleScale = when (look.style) {
                CharacterStyle.TITAN -> 1.54f
                CharacterStyle.ROGUE -> 1.32f
                CharacterStyle.MONARCH -> 1.40f
                else -> 1.38f
            }

            // Subtle idle breath, active-turn forward lean, and celebration bounce
            val breath = sin(elapsedSec * 2.4f + seat * 1.55f) * 0.045f
            val hop = if (isCelebrating) kotlin.math.abs(sin(elapsedSec * 12f)) * 0.34f else 0f
            val leanDeg = when {
                isCelebrating -> sin(elapsedSec * 12f) * 5f
                isTurn -> 8f + sin(elapsedSec * 4.5f) * 2.5f
                look.style == CharacterStyle.ROGUE -> 5f + sin(elapsedSec * 2.0f + seat) * 2f
                else -> sin(elapsedSec * 1.6f + seat) * 1.5f
            }

            Matrix.setIdentityM(charBaseMatrix, 0)
            Matrix.translateM(charBaseMatrix, 0, px, tableY, pz)
            Matrix.rotateM(charBaseMatrix, 0, yawDeg, 0f, 1f, 0f)
            Matrix.scaleM(charBaseMatrix, 0, styleScale, styleScale, styleScale)

            // 1. Carved walnut stool + seat-colored velvet cushion (stays planted on table)
            drawCharPart(charMeshes.stoolSeat, 0f, 0.62f, 0f, seatDarkWoodTint, 0.24f, 18f)
            drawCharPart(charMeshes.stoolCushion, 0f, 0.77f, 0f, seatTint, 0.32f, 20f)
            val legOffset = 0.48f
            drawCharPart(charMeshes.stoolLeg, -legOffset, 0.28f, -legOffset, seatDarkWoodTint, 0.22f, 14f)
            drawCharPart(charMeshes.stoolLeg, legOffset, 0.28f, -legOffset, seatDarkWoodTint, 0.22f, 14f)
            drawCharPart(charMeshes.stoolLeg, -legOffset, 0.28f, legOffset, seatDarkWoodTint, 0.22f, 14f)
            drawCharPart(charMeshes.stoolLeg, legOffset, 0.28f, legOffset, seatDarkWoodTint, 0.22f, 14f)

            // 2. Legs resting forward toward the board
            drawCharPart(charMeshes.legThigh, -0.22f, 0.94f + hop * 0.2f, 0.38f, outfit, 0.28f, 18f)
            drawCharPart(charMeshes.legThigh, 0.22f, 0.94f + hop * 0.2f, 0.38f, outfit, 0.28f, 18f)
            drawCharPart(charMeshes.legShin, -0.22f, 0.56f + hop * 0.2f, 0.66f, outfit, 0.28f, 18f)
            drawCharPart(charMeshes.legShin, 0.22f, 0.56f + hop * 0.2f, 0.66f, outfit, 0.28f, 18f)
            drawCharPart(charMeshes.shoe, -0.22f, 0.20f + hop * 0.2f, 0.76f, shoeDarkRgba, 0.46f, 26f)
            drawCharPart(charMeshes.shoe, 0.22f, 0.20f + hop * 0.2f, 0.76f, shoeDarkRgba, 0.46f, 26f)

            // 3. Upper body matrix (hinges softly from hip so breathing & turn lean feel alive)
            val hipY = 0.86f + breath + hop
            Matrix.translateM(charBaseMatrix, 0, 0f, hipY, 0f)
            Matrix.rotateM(charBaseMatrix, 0, leanDeg, 1f, 0f, 0f)

            val torsoMesh = when (look.style) {
                CharacterStyle.SAGE, CharacterStyle.MONARCH -> charMeshes.torsoRobe
                CharacterStyle.TITAN -> charMeshes.torsoTitan
                else -> charMeshes.torsoClassic
            }
            drawCharPart(torsoMesh, 0f, 0f, 0f, outfit, 0.38f, 24f)

            // Archetype silhouette extras
            when (look.style) {
                CharacterStyle.KNIGHT -> {
                    drawCharPart(charMeshes.shoulderMantle, 0f, 0.02f, 0f, goldRgb, 0.86f, 52f)
                    drawCharPart(charMeshes.pauldron, -0.68f, 1.08f, 0f, goldRgb, 0.90f, 60f)
                    drawCharPart(charMeshes.pauldron, 0.68f, 1.08f, 0f, goldRgb, 0.90f, 60f)
                    drawCharPart(charMeshes.cape, 0f, 0.56f, -0.56f, seatTint, 0.28f, 16f, rotX = 12f)
                }
                CharacterStyle.SAGE -> {
                    drawCharPart(charMeshes.shoulderMantle, 0f, 0.04f, 0f, seatTint, 0.42f, 28f)
                    drawCharPart(charMeshes.belt, 0f, 0.52f, 0f, goldRgb, 0.88f, 56f)
                }
                CharacterStyle.MONARCH -> {
                    drawCharPart(charMeshes.royalRuff, 0f, 1.24f, 0f, goldRgb, 0.94f, 64f)
                    drawCharPart(charMeshes.belt, 0f, 0.56f, 0f, goldRgb, 0.94f, 64f)
                    drawCharPart(charMeshes.cape, 0f, 0.58f, -0.58f, capeDarkRgba, 0.30f, 18f, rotX = 14f)
                }
                CharacterStyle.ROGUE -> {
                    drawCharPart(charMeshes.scarfCollar, 0f, 1.22f, 0f, seatTint, 0.34f, 20f)
                    drawCharPart(charMeshes.scarfTail, -0.18f, 0.82f, -0.58f, seatTint, 0.34f, 20f, rotX = 24f)
                    drawCharPart(charMeshes.scarfTail, 0.22f, 0.72f, -0.62f, capeDarkRgba, 0.30f, 18f, rotX = 28f)
                }
                CharacterStyle.TITAN -> {
                    drawCharPart(charMeshes.pauldron, -0.82f, 1.12f, 0f, seatDarkWoodTint, 0.45f, 28f, scale = 1.28f)
                    drawCharPart(charMeshes.pauldron, 0.82f, 1.12f, 0f, seatDarkWoodTint, 0.45f, 28f, scale = 1.28f)
                    drawCharPart(charMeshes.belt, 0f, 0.46f, 0f, goldRgb, 0.94f, 64f, scale = 1.16f)
                }
                CharacterStyle.CLASSIC -> Unit
            }
            drawCharPart(charMeshes.chestBadge, 0f, 0.78f, if (look.style == CharacterStyle.TITAN) 0.72f else 0.56f, goldRgb, 0.92f, 64f, rotX = -6f)

            // 4. Arms, hands & signature archetype props (shield / glowing staff / scepter!)
            val shoulderX = if (look.style == CharacterStyle.TITAN) 0.82f else 0.68f
            val handScale = if (look.style == CharacterStyle.TITAN) 1.32f else 1f
            val leftSwing = when {
                isCelebrating -> -132f + sin(elapsedSec * 15f) * 22f
                isTurn -> -56f + sin(elapsedSec * 5.2f) * 16f
                else -> -24f + sin(elapsedSec * 2.1f + seat) * 6f
            }
            val rightSwing = when {
                isCelebrating -> -132f - sin(elapsedSec * 15f) * 22f
                isTurn -> -78f - sin(elapsedSec * 6.0f) * 24f
                else -> -28f - sin(elapsedSec * 2.1f + seat) * 6f
            }
            drawCharArm(side = -1f, shoulderX = shoulderX, swingDeg = leftSwing, sleeveColor = outfit, handColor = skin, handScale = handScale)
            drawCharArm(side = 1f, shoulderX = shoulderX, swingDeg = rightSwing, sleeveColor = outfit, handColor = skin, handScale = handScale)

            when (look.style) {
                CharacterStyle.KNIGHT -> {
                    // Hexagonal heraldic shield beside left forearm
                    drawCharPart(charMeshes.shield, -0.96f, 0.86f, 0.48f, goldRgb, 0.92f, 64f, rotX = 76f)
                }
                CharacterStyle.SAGE -> {
                    // Glowing arcane orb staff in right side
                    drawCharPart(charMeshes.staffPole, 0.92f, 1.05f, 0.40f, seatDarkWoodTint, 0.30f, 18f)
                    val orbPulse = 1f + sin(elapsedSec * 5f + seat) * 0.14f
                    drawCharPart(charMeshes.staffOrb, 0.92f, 2.22f, 0.40f, orbGlowRgba, 1.0f, 80f, scale = orbPulse)
                }
                CharacterStyle.MONARCH -> {
                    // Regal golden scepter
                    drawCharPart(charMeshes.staffPole, 0.88f, 0.98f, 0.38f, goldRgb, 0.96f, 72f, scale = 0.78f)
                    drawCharPart(charMeshes.staffOrb, 0.88f, 1.88f, 0.38f, seatTint, 0.98f, 78f, scale = 0.82f)
                }
                else -> Unit
            }

            // 5. Neck, head, expressive face/beard & distinct hair style
            drawCharPart(charMeshes.neck, 0f, 1.28f, 0f, skin, 0.25f, 16f)
            val headY = 1.76f
            drawCharPart(charMeshes.head, 0f, headY, 0f, skin, 0.28f, 20f)
            drawCharPart(charMeshes.eye, -0.19f, headY + 0.05f, 0.49f, eyeDarkRgba, 0.8f, 52f)
            drawCharPart(charMeshes.eye, 0.19f, headY + 0.05f, 0.49f, eyeDarkRgba, 0.8f, 52f)
            drawCharPart(charMeshes.eyeShine, -0.165f, headY + 0.08f, 0.55f, whiteRgb, 0.9f, 64f)
            drawCharPart(charMeshes.eyeShine, 0.215f, headY + 0.08f, 0.55f, whiteRgb, 0.9f, 64f)

            // Face customization
            when (look.face) {
                CharacterFace.FIERCE -> {
                    drawCharPart(charMeshes.brow, -0.19f, headY + 0.19f, 0.51f, hair, 0.3f, 18f, rotZ = -18f)
                    drawCharPart(charMeshes.brow, 0.19f, headY + 0.19f, 0.51f, hair, 0.3f, 18f, rotZ = 18f)
                }
                CharacterFace.BEARD -> {
                    drawCharPart(charMeshes.beard, 0f, headY - 0.16f, 0.34f, hair, 0.28f, 18f, rotX = 166f)
                }
                CharacterFace.SHADES -> {
                    drawCharPart(charMeshes.glassesLens, -0.20f, headY + 0.05f, 0.54f, lensTintRgba, 0.95f, 68f, rotX = 90f)
                    drawCharPart(charMeshes.glassesLens, 0.20f, headY + 0.05f, 0.54f, lensTintRgba, 0.95f, 68f, rotX = 90f)
                    drawCharPart(charMeshes.glassesBridge, 0f, headY + 0.05f, 0.55f, goldRgb, 0.95f, 68f)
                }
                CharacterFace.SMILE -> Unit
            }

            // Hair style
            when (look.hairStyle) {
                CharacterHairStyle.SHORT -> {
                    drawCharPart(charMeshes.hairCap, 0f, headY + 0.02f, -0.02f, hair, 0.30f, 20f)
                }
                CharacterHairStyle.SPIKY -> {
                    drawCharPart(charMeshes.hairCap, 0f, headY + 0.02f, -0.02f, hair, 0.30f, 20f)
                    drawCharPart(charMeshes.hairSpike, 0f, headY + 0.42f, 0.12f, hair, 0.30f, 20f, rotX = 18f)
                    drawCharPart(charMeshes.hairSpike, -0.28f, headY + 0.34f, 0.02f, hair, 0.30f, 20f, rotZ = 34f)
                    drawCharPart(charMeshes.hairSpike, 0.28f, headY + 0.34f, 0.02f, hair, 0.30f, 20f, rotZ = -34f)
                    drawCharPart(charMeshes.hairSpike, -0.18f, headY + 0.36f, -0.26f, hair, 0.30f, 20f, rotX = -28f)
                    drawCharPart(charMeshes.hairSpike, 0.18f, headY + 0.36f, -0.26f, hair, 0.30f, 20f, rotX = -28f)
                }
                CharacterHairStyle.PONYTAIL -> {
                    drawCharPart(charMeshes.hairCap, 0f, headY + 0.02f, -0.02f, hair, 0.30f, 20f)
                    drawCharPart(charMeshes.hairPonytail, 0f, headY + 0.06f, -0.66f, hair, 0.30f, 20f)
                    drawCharPart(charMeshes.hairPonytail, 0f, headY - 0.18f, -0.78f, hair, 0.30f, 20f, scale = 0.72f)
                }
                CharacterHairStyle.LONG -> {
                    drawCharPart(charMeshes.hairCap, 0f, headY + 0.02f, -0.02f, hair, 0.30f, 20f)
                    drawCharPart(charMeshes.hairSideCurtain, -0.50f, headY - 0.26f, -0.06f, hair, 0.30f, 20f)
                    drawCharPart(charMeshes.hairSideCurtain, 0.50f, headY - 0.26f, -0.06f, hair, 0.30f, 20f)
                }
                CharacterHairStyle.MOHAWK -> {
                    drawCharPart(charMeshes.hairMohawkFin, 0f, headY + 0.48f, -0.04f, hair, 0.30f, 20f)
                }
                CharacterHairStyle.BALD -> Unit
            }

            // 6. Accessory
            when (look.accessory) {
                CharacterAccessory.CROWN -> {
                    val cy = headY + 0.46f
                    drawCharPart(charMeshes.crownBand, 0f, cy, 0f, goldRgb, 0.98f, 74f)
                    for (k in 0 until 5) {
                        val ang = (k.toFloat() / 5f * 2f * PI.toFloat())
                        drawCharPart(charMeshes.crownSpike, cos(ang) * 0.38f, cy + 0.08f, sin(ang) * 0.38f, goldRgb, 0.98f, 74f)
                    }
                }
                CharacterAccessory.HAT -> {
                    val hy = headY + 0.44f
                    drawCharPart(charMeshes.wizardBrim, 0f, hy, 0f, hatDarkRgba, 0.28f, 18f)
                    drawCharPart(charMeshes.wizardBand, 0f, hy + 0.09f, 0f, goldRgb, 0.92f, 60f)
                    drawCharPart(charMeshes.wizardCone, 0f, hy + 0.04f, -0.04f, hatDarkRgba, 0.30f, 18f, rotX = -8f)
                }
                CharacterAccessory.CAP -> {
                    val hy = headY + 0.08f
                    drawCharPart(charMeshes.capDome, 0f, hy, 0f, seatTint, 0.38f, 24f)
                    drawCharPart(charMeshes.capBrim, 0f, hy + 0.05f, 0.52f, seatTint, 0.38f, 24f, rotX = 8f)
                }
                CharacterAccessory.HELMET -> {
                    val hy = headY + 0.52f
                    drawCharPart(charMeshes.helmetRidge, 0f, hy, -0.02f, goldRgb, 0.96f, 70f)
                    drawCharPart(charMeshes.helmetPlume, 0f, hy + 0.08f, -0.18f, plumeRgba, 0.35f, 22f, rotX = -32f)
                }
                CharacterAccessory.HEADPHONES -> {
                    drawCharPart(charMeshes.headphoneBand, 0f, headY + 0.30f, 0f, goldRgb, 0.88f, 54f, scale = 0.98f)
                    drawCharPart(charMeshes.headphoneCup, -0.60f, headY + 0.04f, 0f, seatTint, 0.80f, 44f, rotZ = 90f)
                    drawCharPart(charMeshes.headphoneCup, 0.60f, headY + 0.04f, 0f, seatTint, 0.80f, 44f, rotZ = 90f)
                }
                CharacterAccessory.HALO -> {
                    val floatY = sin(elapsedSec * 3.8f + seat) * 0.06f
                    drawCharPart(charMeshes.haloRing, 0f, headY + 0.84f + floatY, 0f, goldRgb, 1.0f, 84f)
                }
                CharacterAccessory.NONE -> Unit
            }
        }
    }

    private fun drawCharArm(
        side: Float,
        shoulderX: Float,
        swingDeg: Float,
        sleeveColor: FloatArray,
        handColor: FloatArray,
        handScale: Float = 1f,
    ) {
        Matrix.setIdentityM(charLocalMatrix, 0)
        Matrix.translateM(charLocalMatrix, 0, side * shoulderX, 1.04f, 0.04f)
        Matrix.rotateM(charLocalMatrix, 0, swingDeg, 1f, 0f, 0f)
        Matrix.rotateM(charLocalMatrix, 0, side * -12f, 0f, 0f, 1f)
        Matrix.translateM(charLocalMatrix, 0, 0f, -0.32f, 0f)
        Matrix.multiplyMM(modelMatrix, 0, charBaseMatrix, 0, charLocalMatrix, 0)
        drawLitColorMatrix(charMeshes.arm, sleeveColor, specular = 0.32f, shininess = 20f)

        Matrix.translateM(charLocalMatrix, 0, 0f, -0.40f, 0f)
        if (handScale != 1f) Matrix.scaleM(charLocalMatrix, 0, handScale, handScale, handScale)
        Matrix.multiplyMM(modelMatrix, 0, charBaseMatrix, 0, charLocalMatrix, 0)
        drawLitColorMatrix(charMeshes.hand, handColor, specular = 0.25f, shininess = 18f)
    }

    private fun drawCharPart(
        mesh: GlMesh,
        x: Float,
        y: Float,
        z: Float,
        color: FloatArray,
        specular: Float,
        shininess: Float,
        rotX: Float = 0f,
        rotZ: Float = 0f,
        scale: Float = 1f,
    ) {
        Matrix.setIdentityM(charLocalMatrix, 0)
        Matrix.translateM(charLocalMatrix, 0, x, y, z)
        if (rotX != 0f) Matrix.rotateM(charLocalMatrix, 0, rotX, 1f, 0f, 0f)
        if (rotZ != 0f) Matrix.rotateM(charLocalMatrix, 0, rotZ, 0f, 0f, 1f)
        if (scale != 1f) Matrix.scaleM(charLocalMatrix, 0, scale, scale, scale)
        Matrix.multiplyMM(modelMatrix, 0, charBaseMatrix, 0, charLocalMatrix, 0)
        drawLitColorMatrix(mesh, color, specular = specular, shininess = shininess)
    }

    private fun drawSeatedCharacterGroundEffects() {
        val curTurn = gameState.currentTurn
        val tableY = -0.68f
        val seatTypes = gameState.seatTypes
        for (seat in 0 until 4) {
            if (seatTypes.getOrNull(seat) == SeatType.EMPTY) continue
            val (px, pz, _) = SEAT_CHARACTER_ANCHORS[seat]
            drawUnlitQuad(
                shadowTexId,
                Vec3(px, tableY + 0.015f, pz),
                3.4f,
                floatArrayOf(0f, 0f, 0f, 0.56f),
            )
            if (seat == curTurn && gameState.turnPhase != TurnPhase.FINISHED) {
                val sc = seatRgb[seat]
                val ringScale = 3.65f + sin(elapsedSec * 5f) * 0.22f
                val alpha = 0.58f + sin(elapsedSec * 5f) * 0.26f
                drawUnlitQuad(
                    haloTexId,
                    Vec3(px, tableY + 0.025f, pz),
                    ringScale,
                    floatArrayOf(sc[0], sc[1], sc[2], alpha),
                )
            }
        }
    }

    private fun updateSimulation(dt: Float) {
        dicePhysics.update(dt)
        for (s in 0 until 4) {
            if (seatCelebrateTimer[s] > 0f) {
                seatCelebrateTimer[s] = (seatCelebrateTimer[s] - dt).coerceAtLeast(0f)
            }
        }

        // Update pawn hop animations & squash-stretch recovery
        for (i in 0 until 16) {
            val v = pawnVisuals[i]
            val anim = v.activeAnim
            if (anim != null) {
                anim.elapsed += dt
                val segCount = (anim.waypoints.size - 1).coerceAtLeast(1)
                val totalDur = segCount * anim.durationPerHop
                if (anim.elapsed >= totalDur) {
                    v.pos = anim.waypoints.last()
                    v.spinAngle = 0f
                    v.activeAnim = null
                    anim.onComplete?.invoke()
                } else {
                    val f = anim.elapsed / anim.durationPerHop
                    val segIdx = f.toInt().coerceIn(0, segCount - 1)
                    val t = f - segIdx
                    val start = anim.waypoints[segIdx]
                    val end = anim.waypoints[segIdx + 1]
                    val arcHeight = if (anim.isCaptureKnockback) 4.2f else 1.25f
                    val y = 4f * arcHeight * t * (1f - t)
                    v.pos = Vec3(
                        start.x + (end.x - start.x) * t,
                        y,
                        start.z + (end.z - start.z) * t,
                    )
                    if (anim.isCaptureKnockback) {
                        v.spinAngle = t * 720f
                    } else {
                        // Subtle stretch at apex, squash at lift/land
                        val stretch = 1f + sin(t * PI.toFloat()) * 0.14f
                        v.scaleY = stretch
                        v.scaleXZ = 1f / kotlin.math.sqrt(stretch)
                    }
                    // Play wooden hop sound once per tile transition
                    val prevSeg = ((anim.elapsed - dt) / anim.durationPerHop).toInt()
                    if (!anim.isCaptureKnockback && segIdx > prevSeg && segIdx > 0) {
                        soundAndHaptics?.playPawnHop()
                    }
                }
            } else {
                // Spring back to neutral scale
                v.scaleY += (1f - v.scaleY) * (12f * dt).coerceAtMost(1f)
                v.scaleXZ += (1f - v.scaleXZ) * (12f * dt).coerceAtMost(1f)
                v.spinAngle = 0f
            }
        }

        // Update particles
        if (particles.isNotEmpty()) {
            val expired = mutableListOf<Particle>()
            for (pt in particles) {
                pt.life += dt
                if (pt.life >= pt.maxLife) {
                    expired.add(pt)
                } else {
                    pt.vel = Vec3(pt.vel.x, pt.vel.y - 18f * dt, pt.vel.z)
                    pt.pos += pt.vel * dt
                    if (pt.pos.y < 0.08f) {
                        pt.pos = Vec3(pt.pos.x, 0.08f, pt.pos.z)
                        pt.vel = Vec3(pt.vel.x * 0.65f, -pt.vel.y * 0.45f, pt.vel.z * 0.65f)
                    }
                }
            }
            if (expired.isNotEmpty()) particles.removeAll(expired)
        }
    }

    private fun updateCamera(dt: Float) {
        if (autoOrbit) {
            targetYaw += dt * 0.16f
            targetPitch = 0.72f + sin(elapsedSec * 0.38f) * 0.06f
            targetDistance = 27.6f
        }
        val smooth = (7.5f * dt).coerceAtMost(1f)
        camYaw += (targetYaw - camYaw) * smooth
        camPitch += (targetPitch - camPitch) * smooth
        camDistance += (targetDistance - camDistance) * smooth

        shakeIntensity *= kotlin.math.exp(-dt * 12f)
        val sx = if (shakeIntensity > 0.004f) (sin(elapsedSec * 91f) * shakeIntensity) else 0f
        val sy = if (shakeIntensity > 0.004f) (cos(elapsedSec * 73f) * shakeIntensity * 0.7f) else 0f

        val eyeX = sin(camYaw) * cos(camPitch) * camDistance + sx
        val eyeY = sin(camPitch) * camDistance + sy
        val eyeZ = cos(camYaw) * cos(camPitch) * camDistance

        Matrix.setLookAtM(viewMatrix, 0, eyeX, eyeY, eyeZ, 0f, 0.0f, 0f, 0f, 1f, 0f)
        Matrix.multiplyMM(vpMatrix, 0, projMatrix, 0, viewMatrix, 0)
        Mat4.invert(vpMatrix, invVpMatrix)
    }

    private fun buildStepWaypoints(seat: Int, pawnIndex: Int, fromStep: Int, toStep: Int): List<Vec3> {
        val list = mutableListOf<Vec3>()
        if (fromStep <= LudoBoardGeometry.STEP_YARD) {
            list.add(LudoBoardGeometry.pawnWorldPosition(seat, pawnIndex, LudoBoardGeometry.STEP_YARD))
            list.add(LudoBoardGeometry.pawnWorldPosition(seat, pawnIndex, toStep))
            return list
        }

        // Handle outer-ring wrap-around cleanly (when looping without a kill in Classic mode!)
        val fromOuter = LudoBoardGeometry.toOuterStep(fromStep)
        val toOuter = LudoBoardGeometry.toOuterStep(toStep)
        if (fromOuter >= 0 && toOuter >= 0 && toOuter < fromOuter) {
            var cur = fromOuter
            var guard = 0
            list.add(LudoBoardGeometry.pawnWorldPosition(seat, pawnIndex, LudoBoardGeometry.fromOuterStep(cur)))
            while (cur != toOuter && guard < 12) {
                cur = (cur + 1) % LudoBoardGeometry.OUTER_TRACK_COUNT
                list.add(LudoBoardGeometry.pawnWorldPosition(seat, pawnIndex, LudoBoardGeometry.fromOuterStep(cur)))
                guard++
            }
            return list
        }

        val start = if (fromStep == LudoBoardGeometry.STEP_OUTER_51) 51 else fromStep.coerceAtLeast(0)
        val end = if (toStep == LudoBoardGeometry.STEP_OUTER_51) 51 else toStep.coerceAtMost(LudoBoardGeometry.STEP_FINISHED)
        for (s in start..end) {
            val mapped = if (toStep == LudoBoardGeometry.STEP_OUTER_51 && s == 51) LudoBoardGeometry.STEP_OUTER_51 else s
            list.add(LudoBoardGeometry.pawnWorldPosition(seat, pawnIndex, mapped))
        }
        if (list.size < 2) {
            list.add(LudoBoardGeometry.pawnWorldPosition(seat, pawnIndex, toStep))
        }
        return list
    }

    private data class StackOffset(val dx: Float, val dz: Float, val scale: Float)

    private fun computeStackOffsets(): Array<StackOffset> {
        val result = Array(16) { StackOffset(0f, 0f, 1f) }
        val groups = mutableMapOf<Int, MutableList<Int>>()
        for (i in 0 until 16) {
            val seat = i / 4
            val step = gameState.pawns[i]
            if (step == LudoBoardGeometry.STEP_YARD || step == LudoBoardGeometry.STEP_FINISHED) continue
            if (pawnVisuals[i].activeAnim != null) continue
            val key = if (step == LudoBoardGeometry.STEP_OUTER_51 || step < LudoBoardGeometry.STEP_HOME_STRETCH_START) {
                LudoBoardGeometry.toGlobalTrackIndex(seat, step)
            } else {
                1000 + seat * 10 + step
            }
            groups.getOrPut(key) { mutableListOf() }.add(i)
        }
        for ((_, list) in groups) {
            if (list.size <= 1) continue
            val rad = 0.25f
            val scale = if (list.size == 2) 0.84f else 0.72f
            for ((k, pawnGlobal) in list.withIndex()) {
                val angle = (k.toFloat() / list.size * 2.0 * PI + PI * 0.25).toFloat()
                result[pawnGlobal] = StackOffset(cos(angle) * rad, sin(angle) * rad, scale)
            }
        }
        return result
    }

    private fun spawnBurst(origin: Vec3, color: FloatArray, count: Int, speed: Float) {
        val rng = Random(SystemClock.elapsedRealtime())
        repeat(count) {
            val theta = rng.nextFloat() * 2f * PI.toFloat()
            val spd = speed * (0.4f + rng.nextFloat() * 0.8f)
            val vy = speed * (0.55f + rng.nextFloat() * 0.9f)
            particles.add(
                Particle(
                    pos = origin,
                    vel = Vec3(cos(theta) * spd, vy, sin(theta) * spd),
                    color = color,
                    life = 0f,
                    maxLife = 0.55f + rng.nextFloat() * 0.5f,
                    size = 0.14f + rng.nextFloat() * 0.12f,
                ),
            )
        }
    }

    private fun spawnVictoryConfetti() {
        for (seat in 0 until 4) {
            spawnBurst(Vec3(0f, 1.5f, 0f), seatRgb[seat], 18, 9.5f)
        }
        spawnBurst(Vec3(0f, 2.1f, 0f), goldRgb, 26, 10.5f)
    }

    private fun screenPointToRay(x: Float, y: Float): Ray3D? {
        val nx = (2f * x) / viewportWidth - 1f
        val ny = 1f - (2f * y) / viewportHeight
        val near = Mat4.mulVec4(invVpMatrix, nx, ny, -1f, 1f)
        val far = Mat4.mulVec4(invVpMatrix, nx, ny, 1f, 1f)
        if (kotlin.math.abs(near[3]) < 1e-6f || kotlin.math.abs(far[3]) < 1e-6f) return null
        val n = Vec3(near[0] / near[3], near[1] / near[3], near[2] / near[3])
        val f = Vec3(far[0] / far[3], far[1] / far[3], far[2] / far[3])
        return Ray3D(n, (f - n).normalized())
    }

    // --- OpenGL Draw Helpers ---

    private fun drawLitTextured(
        mesh: GlMesh,
        texId: Int,
        translation: Vec3,
        tint: FloatArray,
        specular: Float,
        shininess: Float,
    ) {
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, translation.x, translation.y, translation.z)
        drawLitTexturedMatrix(mesh, texId, tint, specular, shininess)
    }

    private fun drawLitTexturedMatrix(
        mesh: GlMesh,
        texId: Int,
        tint: FloatArray,
        specular: Float,
        shininess: Float,
    ) {
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
        GLES20.glUniformMatrix4fv(GLES20.glGetUniformLocation(litProgram, "uMVP"), 1, false, mvpMatrix, 0)
        GLES20.glUniformMatrix4fv(GLES20.glGetUniformLocation(litProgram, "uModel"), 1, false, modelMatrix, 0)
        GLES20.glUniform4fv(GLES20.glGetUniformLocation(litProgram, "uColor"), 1, tint, 0)
        GLES20.glUniform1f(GLES20.glGetUniformLocation(litProgram, "uUseTexture"), 1f)
        GLES20.glUniform1f(GLES20.glGetUniformLocation(litProgram, "uSpecular"), specular)
        GLES20.glUniform1f(GLES20.glGetUniformLocation(litProgram, "uShininess"), shininess)
        GLES20.glUniform1f(GLES20.glGetUniformLocation(litProgram, "uEmissive"), 0f)
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texId)
        GLES20.glUniform1i(GLES20.glGetUniformLocation(litProgram, "uTex"), 0)
        bindAndDrawMesh(litProgram, mesh)
    }

    private fun drawLitColor(
        mesh: GlMesh,
        translation: Vec3,
        color: FloatArray,
        specular: Float,
        shininess: Float,
        emissive: Float = 0f,
    ) {
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, translation.x, translation.y, translation.z)
        drawLitColorMatrix(mesh, color, specular, shininess, emissive)
    }

    private fun drawLitColorMatrix(
        mesh: GlMesh,
        color: FloatArray,
        specular: Float,
        shininess: Float,
        emissive: Float = 0f,
    ) {
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
        GLES20.glUniformMatrix4fv(GLES20.glGetUniformLocation(litProgram, "uMVP"), 1, false, mvpMatrix, 0)
        GLES20.glUniformMatrix4fv(GLES20.glGetUniformLocation(litProgram, "uModel"), 1, false, modelMatrix, 0)
        GLES20.glUniform4fv(GLES20.glGetUniformLocation(litProgram, "uColor"), 1, color, 0)
        GLES20.glUniform1f(GLES20.glGetUniformLocation(litProgram, "uUseTexture"), 0f)
        GLES20.glUniform1f(GLES20.glGetUniformLocation(litProgram, "uSpecular"), specular)
        GLES20.glUniform1f(GLES20.glGetUniformLocation(litProgram, "uShininess"), shininess)
        GLES20.glUniform1f(GLES20.glGetUniformLocation(litProgram, "uEmissive"), emissive)
        bindAndDrawMesh(litProgram, mesh)
    }

    private fun drawUnlitQuad(texId: Int, center: Vec3, scale: Float, tint: FloatArray) {
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, center.x, center.y, center.z)
        Matrix.scaleM(modelMatrix, 0, scale, 1f, scale)
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
        GLES20.glUniformMatrix4fv(GLES20.glGetUniformLocation(unlitProgram, "uMVP"), 1, false, mvpMatrix, 0)
        GLES20.glUniform4fv(GLES20.glGetUniformLocation(unlitProgram, "uColor"), 1, tint, 0)
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texId)
        GLES20.glUniform1i(GLES20.glGetUniformLocation(unlitProgram, "uTex"), 0)
        bindAndDrawMesh(unlitProgram, quadUnitMesh, withNormals = false)
    }

    private fun bindAndDrawMesh(program: Int, mesh: GlMesh, withNormals: Boolean = true) {
        val posLoc = GLES20.glGetAttribLocation(program, "aPos")
        val normLoc = if (withNormals) GLES20.glGetAttribLocation(program, "aNormal") else -1
        val uvLoc = GLES20.glGetAttribLocation(program, "aUv")

        mesh.buffer.position(0)
        GLES20.glEnableVertexAttribArray(posLoc)
        GLES20.glVertexAttribPointer(posLoc, 3, GLES20.GL_FLOAT, false, GlMesh.STRIDE_BYTES, mesh.buffer)

        if (normLoc >= 0) {
            mesh.buffer.position(3)
            GLES20.glEnableVertexAttribArray(normLoc)
            GLES20.glVertexAttribPointer(normLoc, 3, GLES20.GL_FLOAT, false, GlMesh.STRIDE_BYTES, mesh.buffer)
        }

        if (uvLoc >= 0) {
            mesh.buffer.position(6)
            GLES20.glEnableVertexAttribArray(uvLoc)
            GLES20.glVertexAttribPointer(uvLoc, 2, GLES20.GL_FLOAT, false, GlMesh.STRIDE_BYTES, mesh.buffer)
        }

        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, mesh.vertexCount)

        GLES20.glDisableVertexAttribArray(posLoc)
        if (normLoc >= 0) GLES20.glDisableVertexAttribArray(normLoc)
        if (uvLoc >= 0) GLES20.glDisableVertexAttribArray(uvLoc)
    }

    private fun uploadTexture(bitmap: Bitmap, repeat: Boolean): Int {
        val ids = IntArray(1)
        GLES20.glGenTextures(1, ids, 0)
        val texId = ids[0]
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texId)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR_MIPMAP_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
        val wrap = if (repeat) GLES20.GL_REPEAT else GLES20.GL_CLAMP_TO_EDGE
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, wrap)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, wrap)
        GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, bitmap, 0)
        GLES20.glGenerateMipmap(GLES20.GL_TEXTURE_2D)
        bitmap.recycle()
        return texId
    }

    private fun createProgram(vertSrc: String, fragSrc: String): Int {
        val vs = compileShader(GLES20.GL_VERTEX_SHADER, vertSrc)
        val fs = compileShader(GLES20.GL_FRAGMENT_SHADER, fragSrc)
        val prog = GLES20.glCreateProgram()
        GLES20.glAttachShader(prog, vs)
        GLES20.glAttachShader(prog, fs)
        GLES20.glLinkProgram(prog)
        return prog
    }

    private fun compileShader(type: Int, src: String): Int {
        val shader = GLES20.glCreateShader(type)
        GLES20.glShaderSource(shader, src)
        GLES20.glCompileShader(shader)
        return shader
    }

    companion object {
        // Seated character positions (x, z, yawDeg facing inward toward board center 0,0)
        private val SEAT_CHARACTER_ANCHORS = arrayOf(
            Triple(-10.15f, -10.15f, 45f),   // Seat 0: Ruby (top-left)
            Triple(10.15f, -10.15f, -45f),   // Seat 1: Emerald (top-right)
            Triple(10.15f, 10.15f, -135f),   // Seat 2: Amber (bottom-right)
            Triple(-10.15f, 10.15f, 135f),   // Seat 3: Sapphire (bottom-left)
        )

        private const val LIT_VERTEX_SHADER = """
            uniform mat4 uMVP;
            uniform mat4 uModel;
            attribute vec3 aPos;
            attribute vec3 aNormal;
            attribute vec2 aUv;
            varying vec3 vWorldPos;
            varying vec3 vNormal;
            varying vec2 vUv;
            void main() {
                vec4 wp = uModel * vec4(aPos, 1.0);
                vWorldPos = wp.xyz;
                vNormal = normalize(mat3(uModel[0].xyz, uModel[1].xyz, uModel[2].xyz) * aNormal);
                vUv = aUv;
                gl_Position = uMVP * vec4(aPos, 1.0);
            }
        """

        private const val LIT_FRAGMENT_SHADER = """
            precision mediump float;
            uniform vec3 uLightDir;
            uniform vec3 uCamPos;
            uniform vec4 uColor;
            uniform sampler2D uTex;
            uniform float uUseTexture;
            uniform float uSpecular;
            uniform float uShininess;
            uniform float uEmissive;
            varying vec3 vWorldPos;
            varying vec3 vNormal;
            varying vec2 vUv;
            void main() {
                vec4 baseCol = mix(uColor, texture2D(uTex, vUv) * uColor, uUseTexture);
                vec3 N = normalize(vNormal);
                vec3 L = normalize(uLightDir);
                vec3 V = normalize(uCamPos - vWorldPos);
                vec3 H = normalize(L + V);

                float diff = max(dot(N, L), 0.0);
                // Warm chandelier radial spotlight centered directly over the Ludo board
                float radialDist = length(vWorldPos.xz);
                float spotlight = clamp(1.18 - radialDist * 0.022, 0.42, 1.18);
                // Soft fill light opposite the key light
                vec3 fillL = normalize(vec3(-0.55, 0.45, -0.5));
                float fill = max(dot(N, fillL), 0.0) * 0.28;
                // Warm rim light for porcelain/brass pop
                float rim = pow(1.0 - max(dot(N, V), 0.0), 3.0) * 0.24;
                float spec = pow(max(dot(N, H), 0.0), uShininess) * uSpecular * diff;

                vec3 ambient = baseCol.rgb * vec3(0.36, 0.29, 0.26);
                vec3 keyColor = vec3(1.0, 0.94, 0.80);
                vec3 col = ambient
                    + baseCol.rgb * keyColor * diff * 0.86 * spotlight
                    + baseCol.rgb * vec3(0.95, 0.78, 0.62) * fill
                    + keyColor * spec * spotlight
                    + baseCol.rgb * rim * 0.62
                    + baseCol.rgb * uEmissive;

                // Subtle warm parlor distance fog blending far mansion corners gracefully
                float camDist = length(uCamPos - vWorldPos);
                float fog = clamp((camDist - 36.0) / 48.0, 0.0, 0.58);
                vec3 fogColor = vec3(0.11, 0.064, 0.052);
                col = mix(col, fogColor * (1.0 - uEmissive * 0.7) + baseCol.rgb * uEmissive * 0.7, fog);

                gl_FragColor = vec4(col, baseCol.a);
            }
        """

        private const val UNLIT_VERTEX_SHADER = """
            uniform mat4 uMVP;
            attribute vec3 aPos;
            attribute vec2 aUv;
            varying vec2 vUv;
            void main() {
                vUv = aUv;
                gl_Position = uMVP * vec4(aPos, 1.0);
            }
        """

        private const val UNLIT_FRAGMENT_SHADER = """
            precision mediump float;
            uniform sampler2D uTex;
            uniform vec4 uColor;
            varying vec2 vUv;
            void main() {
                vec4 t = texture2D(uTex, vUv);
                gl_FragColor = vec4(uColor.rgb, t.a * uColor.a);
            }
        """
    }
}
