package com.example

import com.example.game3d.CharacterLook
import com.example.game3d.DicePhysicsEngine
import com.example.game3d.GameRules
import com.example.game3d.LudoBoardGeometry
import com.example.game3d.LudoGameEngine
import com.example.game3d.LudoGameState
import com.example.game3d.SeatType
import com.example.game3d.TurnPhase
import com.example.game3d.Vec3
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LudoGameEngineTest {

    @Test
    fun outerTrackHas52UniqueCells() {
        assertEquals(52, LudoBoardGeometry.OUTER_TRACK.size)
        assertEquals(52, LudoBoardGeometry.OUTER_TRACK.toSet().size)
    }

    @Test
    fun rollingSixBanksRollAndAllowsNextRollOrImmediateMove() {
        val initial = LudoGameState(currentTurn = 0, turnPhase = TurnPhase.ROLL, rules = GameRules.classicPreset())
        val afterSix = LudoGameEngine.applyRoll(initial, diceValue = 6, seed = 42L)
        assertEquals(listOf(6), afterSix.pendingRolls)
        assertTrue(afterSix.hasBonusRoll)
        assertEquals(listOf(0, 1, 2, 3), LudoGameEngine.legalMovesForValue(afterSix, 0, 6))

        // Player decides to roll again and gets 4 -> both 6 and 4 are banked!
        val afterFour = LudoGameEngine.applyRoll(afterSix, diceValue = 4, seed = 43L)
        assertEquals(listOf(6, 4), afterFour.pendingRolls)
        assertFalse(afterFour.hasBonusRoll)
        assertEquals(TurnPhase.MOVE, afterFour.turnPhase)

        // Spend the 6 first (index 0) -> pawn leaves yard and 4 remains waiting!
        val moveSix = LudoGameEngine.applyMove(afterFour, pawnIndex = 0, rollIndex = 0)
        assertNotNull(moveSix)
        assertEquals(0, moveSix!!.nextState.pawns[0])
        assertEquals(listOf(4), moveSix.nextState.pendingRolls)
        assertEquals(0, moveSix.nextState.currentTurn)

        // Now spend the remaining 4 -> pawn advances to step 4 and turn passes!
        val moveFour = LudoGameEngine.applyMove(moveSix.nextState, pawnIndex = 0, rollIndex = 0)
        assertNotNull(moveFour)
        assertEquals(4, moveFour!!.nextState.pawns[0])
        assertTrue(moveFour.nextState.pendingRolls.isEmpty())
        assertEquals(1, moveFour.nextState.currentTurn)
    }

    @Test
    fun classicModeLoopsAroundWithoutKillAndUnlocksHomeAfterKill() {
        val pawns = IntArray(16) { -1 }
        pawns[0] = 49 // Red near home entrance (50) with 0 kills!
        val noKillState = LudoGameState(
            pawns = pawns,
            rules = GameRules.classicPreset(),
            seatKills = intArrayOf(0, 0, 0, 0),
            currentTurn = 0,
            turnPhase = TurnPhase.MOVE,
            pendingRolls = listOf(4),
            hasBonusRoll = false,
            lastDiceValue = 4,
        )
        val looped = LudoGameEngine.applyMove(noKillState, pawnIndex = 0, rollIndex = 0)
        assertNotNull(looped)
        assertTrue(looped!!.loopedAround)
        // (49 + 4) % 52 = 1 -> loops cleanly back onto outer ring!
        assertEquals(1, looped.nextState.pawns[0])

        // Once Red has 1 kill, the same roll from step 49 enters Home lane (step 53)!
        val withKillState = noKillState.copy(seatKills = intArrayOf(1, 0, 0, 0))
        val enteredLane = LudoGameEngine.applyMove(withKillState, pawnIndex = 0, rollIndex = 0)
        assertNotNull(enteredLane)
        assertFalse(enteredLane!!.loopedAround)
        assertEquals(53, enteredLane.nextState.pawns[0])
    }

    @Test
    fun quickModeAllowsHomeWithoutKillAndSinglePawnWins() {
        val pawns = IntArray(16) { -1 }
        pawns[0] = 52
        val state = LudoGameState(
            pawns = pawns,
            rules = GameRules.quickPreset(),
            seatKills = intArrayOf(0, 0, 0, 0),
            currentTurn = 0,
            turnPhase = TurnPhase.MOVE,
            pendingRolls = listOf(4),
            hasBonusRoll = false,
            lastDiceValue = 4,
        )
        val winOutcome = LudoGameEngine.applyMove(state, pawnIndex = 0, rollIndex = 0)
        assertNotNull(winOutcome)
        assertTrue(winOutcome!!.enteredHome)
        assertTrue(winOutcome.wonMatch)
        assertEquals(TurnPhase.FINISHED, winOutcome.nextState.turnPhase)
        assertEquals(0, winOutcome.nextState.winnerSeat)
    }

    @Test
    fun landingOnOpponentNonSafeTileCapturesAndGrantsBonusRoll() {
        val pawns = IntArray(16) { -1 }
        pawns[0] = 2 // Red at global track 2
        pawns[4] = 43 // Green start=13, 13+43=56 -> global 4. With Red rolling 2 -> captures Green!
        val state = LudoGameState(
            pawns = pawns,
            seatTypes = listOf(SeatType.HUMAN, SeatType.HUMAN, SeatType.EMPTY, SeatType.EMPTY),
            currentTurn = 0,
            turnPhase = TurnPhase.MOVE,
            pendingRolls = listOf(2),
            hasBonusRoll = false,
            lastDiceValue = 2,
        )
        val outcome = LudoGameEngine.applyMove(state, 0, rollIndex = 0)
        assertNotNull(outcome)
        assertEquals(4, outcome!!.capturedGlobalPawn)
        assertEquals(-1, outcome.nextState.pawns[4])
        assertEquals(1, outcome.nextState.killsFor(0))
        assertTrue(outcome.bonusTurn)
        assertEquals(0, outcome.nextState.currentTurn)
    }

    @Test
    fun threeConsecutiveSixesForfeitsTurnAndPendingRolls() {
        val state = LudoGameState(
            currentTurn = 0,
            turnPhase = TurnPhase.ROLL,
            pendingRolls = listOf(6, 6),
            hasBonusRoll = true,
            consecutiveSixes = 2,
            seatTypes = listOf(SeatType.HUMAN, SeatType.BOT, SeatType.EMPTY, SeatType.EMPTY),
        )
        val next = LudoGameEngine.applyRoll(state, diceValue = 6, seed = 99L)
        assertEquals(1, next.currentTurn)
        assertEquals(0, next.consecutiveSixes)
        assertTrue(next.pendingRolls.isEmpty())
        assertEquals(TurnPhase.ROLL, next.turnPhase)
    }

    @Test
    fun characterLookAndRulesRoundTripEncoding() {
        val original = CharacterLook.defaultForSeat(2)
        assertEquals(original, CharacterLook.decode(original.encode()))
        val legacy = CharacterLook.decode("knight|2|4|1|glasses")
        assertEquals("knight", legacy.style.id)
        assertEquals("shades", legacy.face.id)

        val quick = GameRules.quickPreset().copy(openOnOneOrSix = true)
        assertEquals(quick, GameRules.decode(quick.encode()))
    }

    @Test
    fun deterministicDicePhysicsLandsOnTargetFaceUp() {
        for (targetFace in 1..6) {
            val engine = DicePhysicsEngine()
            engine.launchRoll(seed = 12345L + targetFace * 7L, targetFace = targetFace, launchOrigin = Vec3(2.6f, 0.55f, 2.6f))
            var settled = false
            engine.onRollSettled = { settled = true }
            repeat(200) {
                if (!settled) engine.update(1f / 60f)
            }
            assertTrue("Die should settle within 200 frames", settled)
            val worldNormal = engine.renderOrientation().rotate(DicePhysicsEngine.FACE_NORMALS[targetFace - 1])
            assertTrue("Face $targetFace should point +Y, got $worldNormal", worldNormal.y > 0.98f)
        }
    }

    @Test
    fun threePlayerSeatConfigurationAndRotationSkipsClosedSeat() {
        val soloVsTwo = LudoGameEngine.buildLocalSeatTypes(humanCount = 1, totalPlayers = 3)
        assertEquals(
            listOf(SeatType.HUMAN, SeatType.BOT, SeatType.BOT, SeatType.EMPTY),
            soloVsTwo,
        )
        val passPlay3 = LudoGameEngine.buildLocalSeatTypes(humanCount = 3, totalPlayers = 3)
        assertEquals(
            listOf(SeatType.HUMAN, SeatType.HUMAN, SeatType.HUMAN, SeatType.EMPTY),
            passPlay3,
        )

        var state = LudoGameState(
            seatTypes = passPlay3,
            currentTurn = 0,
            turnPhase = TurnPhase.ROLL,
            rules = GameRules.classicPreset(),
        )
        // Roll non-6 values to confirm turn order cycles 0 -> 1 -> 2 -> 0 (skipping closed seat 3)
        state = LudoGameEngine.applyRoll(state, diceValue = 2, seed = 1L)
        assertEquals(1, state.currentTurn)
        state = LudoGameEngine.applyRoll(state, diceValue = 3, seed = 2L)
        assertEquals(2, state.currentTurn)
        state = LudoGameEngine.applyRoll(state, diceValue = 4, seed = 3L)
        assertEquals(0, state.currentTurn)
    }

    @Test
    fun smartDiceRollerProducesHealthySixRateAndUnlocksYard() {
        val rng = kotlin.random.Random(2026)
        var sixes = 0
        repeat(600) {
            val v = LudoGameEngine.rollSmartDiceValue(dryStreakForSeat = 0, allPawnsInYard = false, random = rng)
            assertTrue("Roll must be in 1..6, got $v", v in 1..6)
            if (v == 6) sixes++
        }
        assertTrue("Expected lively 6 rate (>16%), got $sixes/600", sixes >= 95)

        // After 6 dry rolls with all pawns locked in yard, next roll must guarantee a 6
        repeat(20) {
            assertEquals(
                6,
                LudoGameEngine.rollSmartDiceValue(dryStreakForSeat = 6, allPawnsInYard = true, random = rng),
            )
        }
        // After 9 dry rolls anywhere on the board, next roll must guarantee a 6
        repeat(20) {
            assertEquals(
                6,
                LudoGameEngine.rollSmartDiceValue(dryStreakForSeat = 9, allPawnsInYard = false, random = rng),
            )
        }
    }
}
