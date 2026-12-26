package com.example.game3d

import kotlin.random.Random

enum class TurnPhase { ROLL, MOVE, FINISHED }

enum class SeatType { HUMAN, BOT, EMPTY }

data class LudoGameState(
    val pawns: IntArray = IntArray(16) { LudoBoardGeometry.STEP_YARD },
    val seatTypes: List<SeatType> = listOf(SeatType.HUMAN, SeatType.BOT, SeatType.BOT, SeatType.BOT),
    val seatNames: List<String> = listOf("You", "Emerald AI", "Amber AI", "Sapphire AI"),
    val seatLooks: List<CharacterLook> = List(4) { seat ->
        if (seat == 0) CharacterLook.defaultForSeat(0) else CharacterLook.defaultBotLook(seat)
    },
    val currentTurn: Int = 0,
    val turnPhase: TurnPhase = TurnPhase.ROLL,
    val lastDiceValue: Int = 0,
    val lastDiceSeed: Long = 1L,
    val consecutiveSixes: Int = 0,
    val rollSeq: Int = 0,
    val moveSeq: Int = 0,
    val lastMovedPawn: Int = -1,
    val lastCapturedPawn: Int = -1,
    val winnerSeat: Int = -1,
    val eventMessage: String = "",
) {
    fun pawnStep(seat: Int, pawnIndex: Int): Int = pawns[seat * 4 + pawnIndex]

    fun finishedCount(seat: Int): Int {
        var count = 0
        for (i in 0 until 4) if (pawns[seat * 4 + i] == LudoBoardGeometry.STEP_FINISHED) count++
        return count
    }

    fun isActiveSeat(seat: Int): Boolean = seatTypes[seat] != SeatType.EMPTY

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is LudoGameState) return false
        return pawns.contentEquals(other.pawns) &&
            seatTypes == other.seatTypes &&
            seatNames == other.seatNames &&
            seatLooks == other.seatLooks &&
            currentTurn == other.currentTurn &&
            turnPhase == other.turnPhase &&
            lastDiceValue == other.lastDiceValue &&
            lastDiceSeed == other.lastDiceSeed &&
            consecutiveSixes == other.consecutiveSixes &&
            rollSeq == other.rollSeq &&
            moveSeq == other.moveSeq &&
            lastMovedPawn == other.lastMovedPawn &&
            lastCapturedPawn == other.lastCapturedPawn &&
            winnerSeat == other.winnerSeat &&
            eventMessage == other.eventMessage
    }

    override fun hashCode(): Int =
        pawns.contentHashCode() * 31 + rollSeq * 17 + moveSeq * 13 + currentTurn
}

data class MoveOutcome(
    val nextState: LudoGameState,
    val movedGlobalPawn: Int,
    val fromStep: Int,
    val toStep: Int,
    val capturedGlobalPawn: Int,
    val capturedFromStep: Int,
    val enteredHome: Boolean,
    val bonusTurn: Boolean,
    val wonMatch: Boolean,
)

/** Pure Kotlin Ludo rules engine shared between local matches, bot AI, and Firestore sync. */
object LudoGameEngine {

    fun legalMoves(state: LudoGameState, seat: Int = state.currentTurn, dice: Int = state.lastDiceValue): List<Int> {
        if (dice !in 1..6 || state.turnPhase != TurnPhase.MOVE) return emptyList()
        val result = mutableListOf<Int>()
        for (i in 0 until 4) {
            val step = state.pawnStep(seat, i)
            if (step == LudoBoardGeometry.STEP_YARD) {
                if (dice == 6) result.add(i)
            } else if (step + dice <= LudoBoardGeometry.STEP_FINISHED) {
                result.add(i)
            }
        }
        return result
    }

    fun applyRoll(state: LudoGameState, diceValue: Int, seed: Long): LudoGameState {
        val seat = state.currentTurn
        val sixes = if (diceValue == 6) state.consecutiveSixes + 1 else 0

        // Three consecutive sixes forfeits the turn
        if (sixes >= 3) {
            val nextSeat = nextActiveSeat(state, seat)
            return state.copy(
                lastDiceValue = diceValue,
                lastDiceSeed = seed,
                consecutiveSixes = 0,
                rollSeq = state.rollSeq + 1,
                currentTurn = nextSeat,
                turnPhase = TurnPhase.ROLL,
                lastCapturedPawn = -1,
                eventMessage = "${state.seatNames[seat]} rolled three 6s — turn passed!",
            )
        }

        val rolledState = state.copy(
            lastDiceValue = diceValue,
            lastDiceSeed = seed,
            consecutiveSixes = sixes,
            rollSeq = state.rollSeq + 1,
            turnPhase = TurnPhase.MOVE,
            lastCapturedPawn = -1,
        )

        val moves = legalMoves(rolledState, seat, diceValue)
        return if (moves.isEmpty()) {
            val nextSeat = if (diceValue == 6) seat else nextActiveSeat(state, seat)
            rolledState.copy(
                currentTurn = nextSeat,
                turnPhase = TurnPhase.ROLL,
                consecutiveSixes = if (diceValue == 6) sixes else 0,
                eventMessage = if (diceValue == 6) {
                    "No moves for ${state.seatNames[seat]} — roll again!"
                } else {
                    "No legal moves for ${state.seatNames[seat]}"
                },
            )
        } else {
            rolledState.copy(
                eventMessage = if (diceValue == 6) {
                    "${state.seatNames[seat]} rolled a 6! Choose a pawn."
                } else {
                    "${state.seatNames[seat]} rolled $diceValue — pick a pawn."
                },
            )
        }
    }

    fun applyMove(state: LudoGameState, pawnIndex: Int): MoveOutcome? {
        val seat = state.currentTurn
        val dice = state.lastDiceValue
        if (pawnIndex !in legalMoves(state, seat, dice)) return null

        val newPawns = state.pawns.copyOf()
        val globalPawn = seat * 4 + pawnIndex
        val fromStep = newPawns[globalPawn]
        val toStep = if (fromStep == LudoBoardGeometry.STEP_YARD) {
            LudoBoardGeometry.STEP_START
        } else {
            fromStep + dice
        }
        newPawns[globalPawn] = toStep

        var capturedGlobal = -1
        var capturedFrom = -1
        val destGlobalTrack = LudoBoardGeometry.toGlobalTrackIndex(seat, toStep)
        if (destGlobalTrack >= 0 && destGlobalTrack !in LudoBoardGeometry.SAFE_TRACK_INDICES) {
            for (otherSeat in 0 until 4) {
                if (otherSeat == seat || !state.isActiveSeat(otherSeat)) continue
                for (otherIdx in 0 until 4) {
                    val otherGlobal = otherSeat * 4 + otherIdx
                    val otherStep = newPawns[otherGlobal]
                    val otherTrack = LudoBoardGeometry.toGlobalTrackIndex(otherSeat, otherStep)
                    if (otherTrack == destGlobalTrack) {
                        // Do not capture safe stacked blocks? Classic casual rule captures single opponent pawn
                        // or stack; let's capture the matched opponent pawn cleanly.
                        capturedGlobal = otherGlobal
                        capturedFrom = otherStep
                        newPawns[otherGlobal] = LudoBoardGeometry.STEP_YARD
                        break
                    }
                }
                if (capturedGlobal != -1) break
            }
        }

        val enteredHome = toStep == LudoBoardGeometry.STEP_FINISHED
        val wonMatch = (0 until 4).all { newPawns[seat * 4 + it] == LudoBoardGeometry.STEP_FINISHED }
        val bonusTurn = !wonMatch && (dice == 6 || capturedGlobal != -1 || enteredHome)
        val nextSeat = if (bonusTurn) seat else nextActiveSeat(state, seat)

        val msg = when {
            wonMatch -> "${state.seatNames[seat]} wins the crown!"
            capturedGlobal != -1 -> "${state.seatNames[seat]} captured ${state.seatNames[capturedGlobal / 4]}! Bonus roll."
            enteredHome -> "${state.seatNames[seat]} reached Home! Bonus roll."
            dice == 6 -> "${state.seatNames[seat]} gets a bonus roll!"
            else -> ""
        }

        val next = state.copy(
            pawns = newPawns,
            currentTurn = if (wonMatch) seat else nextSeat,
            turnPhase = if (wonMatch) TurnPhase.FINISHED else TurnPhase.ROLL,
            consecutiveSixes = if (bonusTurn && dice == 6) state.consecutiveSixes else 0,
            moveSeq = state.moveSeq + 1,
            lastMovedPawn = globalPawn,
            lastCapturedPawn = capturedGlobal,
            winnerSeat = if (wonMatch) seat else -1,
            eventMessage = msg,
        )

        return MoveOutcome(
            nextState = next,
            movedGlobalPawn = globalPawn,
            fromStep = fromStep,
            toStep = toStep,
            capturedGlobalPawn = capturedGlobal,
            capturedFromStep = capturedFrom,
            enteredHome = enteredHome,
            bonusTurn = bonusTurn,
            wonMatch = wonMatch,
        )
    }

    fun nextActiveSeat(state: LudoGameState, currentSeat: Int): Int {
        for (offset in 1..4) {
            val candidate = (currentSeat + offset) % 4
            if (state.isActiveSeat(candidate)) return candidate
        }
        return currentSeat
    }

    /** Smart tactical AI preferring captures, home entry, escaping danger, and exiting yard. */
    fun chooseBotMove(state: LudoGameState, random: Random = Random.Default): Int {
        val seat = state.currentTurn
        val dice = state.lastDiceValue
        val candidates = legalMoves(state, seat, dice)
        if (candidates.isEmpty()) return -1
        if (candidates.size == 1) return candidates.first()

        var bestPawn = candidates.first()
        var bestScore = Int.MIN_VALUE

        for (pawnIndex in candidates) {
            val curStep = state.pawnStep(seat, pawnIndex)
            val destStep = if (curStep == LudoBoardGeometry.STEP_YARD) 0 else curStep + dice
            var score = destStep * 2 // general forward progress

            if (destStep == LudoBoardGeometry.STEP_FINISHED) score += 260
            if (curStep == LudoBoardGeometry.STEP_YARD) score += 110
            if (destStep >= LudoBoardGeometry.STEP_HOME_STRETCH_START) score += 90
            if (LudoBoardGeometry.isSafeStep(seat, destStep)) score += 35

            // Prefer capturing an opponent
            val destGlobal = LudoBoardGeometry.toGlobalTrackIndex(seat, destStep)
            if (destGlobal >= 0 && destGlobal !in LudoBoardGeometry.SAFE_TRACK_INDICES) {
                for (otherSeat in 0 until 4) {
                    if (otherSeat == seat || !state.isActiveSeat(otherSeat)) continue
                    for (otherIdx in 0 until 4) {
                        val otherGlobal = LudoBoardGeometry.toGlobalTrackIndex(otherSeat, state.pawnStep(otherSeat, otherIdx))
                        if (otherGlobal == destGlobal) {
                            score += 220 + state.pawnStep(otherSeat, otherIdx)
                        }
                    }
                }
            }

            // Slight bonus for escaping threatened tiles
            val curGlobal = LudoBoardGeometry.toGlobalTrackIndex(seat, curStep)
            if (curGlobal >= 0 && curGlobal !in LudoBoardGeometry.SAFE_TRACK_INDICES) {
                for (otherSeat in 0 until 4) {
                    if (otherSeat == seat || !state.isActiveSeat(otherSeat)) continue
                    for (otherIdx in 0 until 4) {
                        val otherGlobal = LudoBoardGeometry.toGlobalTrackIndex(otherSeat, state.pawnStep(otherSeat, otherIdx))
                        if (otherGlobal >= 0) {
                            val dist = (curGlobal - otherGlobal + 52) % 52
                            if (dist in 1..6) score += 55
                        }
                    }
                }
            }

            score += random.nextInt(0, 12)
            if (score > bestScore) {
                bestScore = score
                bestPawn = pawnIndex
            }
        }
        return bestPawn
    }

    fun buildLocalSeatTypes(humanCount: Int, totalPlayers: Int): List<SeatType> =
        if (totalPlayers == 2) {
            listOf(
                SeatType.HUMAN,
                SeatType.EMPTY,
                if (humanCount >= 2) SeatType.HUMAN else SeatType.BOT,
                SeatType.EMPTY,
            )
        } else {
            (0 until 4).map { seat -> if (seat < humanCount) SeatType.HUMAN else SeatType.BOT }
        }
}
