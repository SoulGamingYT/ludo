package com.example

import com.example.game3d.DicePhysicsEngine
import com.example.game3d.LudoBoardGeometry
import com.example.game3d.LudoGameEngine
import com.example.game3d.LudoGameState
import com.example.game3d.SeatType
import com.example.game3d.TurnPhase
import com.example.game3d.Vec3
import org.junit.Assert.assertEquals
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
    fun rollingSixUnlocksYardPawnAndGrantsBonusTurn() {
        val initial = LudoGameState(currentTurn = 0, turnPhase = TurnPhase.ROLL)
        val rolled = LudoGameEngine.applyRoll(initial, diceValue = 6, seed = 42L)
        assertEquals(TurnPhase.MOVE, rolled.turnPhase)
        assertEquals(listOf(0, 1, 2, 3), LudoGameEngine.legalMoves(rolled))

        val outcome = LudoGameEngine.applyMove(rolled, 0)
        assertNotNull(outcome)
        assertEquals(0, outcome!!.nextState.pawns[0])
        assertEquals(0, outcome.nextState.currentTurn) // bonus turn for rolling 6
        assertEquals(TurnPhase.ROLL, outcome.nextState.turnPhase)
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
            lastDiceValue = 2,
        )
        val outcome = LudoGameEngine.applyMove(state, 0)
        assertNotNull(outcome)
        assertEquals(4, outcome!!.capturedGlobalPawn)
        assertEquals(-1, outcome.nextState.pawns[4])
        assertTrue(outcome.bonusTurn)
        assertEquals(0, outcome.nextState.currentTurn)
    }

    @Test
    fun threeConsecutiveSixesForfeitsTurn() {
        val state = LudoGameState(
            currentTurn = 0,
            turnPhase = TurnPhase.ROLL,
            consecutiveSixes = 2,
            seatTypes = listOf(SeatType.HUMAN, SeatType.BOT, SeatType.EMPTY, SeatType.EMPTY),
        )
        val next = LudoGameEngine.applyRoll(state, diceValue = 6, seed = 99L)
        assertEquals(1, next.currentTurn)
        assertEquals(0, next.consecutiveSixes)
        assertEquals(TurnPhase.ROLL, next.turnPhase)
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
}
