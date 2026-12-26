package com.example.game3d

import kotlin.random.Random

enum class TurnPhase { ROLL, MOVE, FINISHED }

enum class SeatType { HUMAN, BOT, EMPTY }

data class LudoGameState(
    val pawns: IntArray = IntArray(16) { LudoBoardGeometry.STEP_YARD },
    val seatTypes: List<SeatType> = listOf(SeatType.HUMAN, SeatType.BOT, SeatType.BOT, SeatType.BOT),
    val seatNames: List<String> = listOf("You", "Emerald CPU", "Amber CPU", "Sapphire CPU"),
    val seatLooks: List<CharacterLook> = List(4) { seat ->
        if (seat == 0) CharacterLook.defaultForSeat(0) else CharacterLook.defaultBotLook(seat)
    },
    val rules: GameRules = GameRules.classicPreset(),
    val seatKills: IntArray = IntArray(4),
    val pendingRolls: List<Int> = emptyList(),
    val hasBonusRoll: Boolean = true,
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

    fun killsFor(seat: Int): Int = seatKills.getOrElse(seat) { 0 }

    fun canEnterHome(seat: Int): Boolean =
        !rules.killRequiredForHome || killsFor(seat) > 0

    fun isActiveSeat(seat: Int): Boolean = seatTypes[seat] != SeatType.EMPTY

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is LudoGameState) return false
        return pawns.contentEquals(other.pawns) &&
            seatTypes == other.seatTypes &&
            seatNames == other.seatNames &&
            seatLooks == other.seatLooks &&
            rules == other.rules &&
            seatKills.contentEquals(other.seatKills) &&
            pendingRolls == other.pendingRolls &&
            hasBonusRoll == other.hasBonusRoll &&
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
        pawns.contentHashCode() * 31 +
            seatKills.contentHashCode() * 19 +
            pendingRolls.hashCode() * 11 +
            rollSeq * 17 +
            moveSeq * 13 +
            currentTurn
}

data class MoveOutcome(
    val nextState: LudoGameState,
    val movedGlobalPawn: Int,
    val fromStep: Int,
    val toStep: Int,
    val loopedAround: Boolean,
    val capturedGlobalPawn: Int,
    val capturedFromStep: Int,
    val enteredHome: Boolean,
    val bonusTurn: Boolean,
    val wonMatch: Boolean,
)

/** Pure Kotlin Ludo rules engine supporting Classic/Quick modes, kill-to-enter-home looping, and banked 6 rolls. */
object LudoGameEngine {

    const val MAX_BANKED_ROLLS = 6

    /**
     * Fair per-seat dice roller tuned for lively tabletop pacing without punishing dry streaks.
     * Grants a healthy baseline chance for 6s and ramps odds progressively after consecutive
     * non-6 rolls (faster when all four pawns are still waiting in the yard).
     */
    fun rollSmartDiceValue(
        dryStreakForSeat: Int,
        allPawnsInYard: Boolean,
        random: Random = Random.Default,
    ): Int {
        val dry = dryStreakForSeat.coerceAtLeast(0)
        val sixChance = when {
            allPawnsInYard && dry >= 6 -> 1.0f
            allPawnsInYard && dry >= 4 -> 0.56f
            allPawnsInYard && dry >= 2 -> 0.36f
            allPawnsInYard -> 0.28f
            dry >= 9 -> 1.0f
            dry >= 6 -> 0.48f
            dry >= 4 -> 0.32f
            else -> 0.22f
        }
        return if (random.nextFloat() < sixChance) 6 else random.nextInt(1, 6)
    }

    private fun isYardUnlockDice(rules: GameRules, dice: Int): Boolean =
        dice == 6 || (rules.openOnOneOrSix && dice == 1)

    /** Computes the destination step for a pawn, or null if the move is illegal. */
    fun computeDestination(state: LudoGameState, seat: Int, fromStep: Int, dice: Int): Int? {
        if (dice !in 1..6) return null
        if (fromStep == LudoBoardGeometry.STEP_FINISHED) return null
        if (fromStep == LudoBoardGeometry.STEP_YARD) {
            return if (isYardUnlockDice(state.rules, dice)) LudoBoardGeometry.STEP_START else null
        }

        // Handle pawns sitting on the outer-ring loop square 51 (STEP_OUTER_51)
        if (fromStep == LudoBoardGeometry.STEP_OUTER_51) {
            val wrapped = (51 + dice) % LudoBoardGeometry.OUTER_TRACK_COUNT
            return wrapped
        }

        // Already inside colored home lane (51..55)
        if (fromStep >= LudoBoardGeometry.STEP_HOME_STRETCH_START) {
            val dest = fromStep + dice
            return if (dest <= LudoBoardGeometry.STEP_FINISHED) dest else null
        }

        // On outer ring (0..50)
        val rawDest = fromStep + dice
        return if (rawDest < LudoBoardGeometry.STEP_HOME_STRETCH_START) {
            rawDest
        } else if (state.canEnterHome(seat)) {
            if (rawDest <= LudoBoardGeometry.STEP_FINISHED) rawDest else null
        } else {
            // Classic rule: without a kill, pawn continues straight around the full outer track!
            val wrapped = rawDest % LudoBoardGeometry.OUTER_TRACK_COUNT
            LudoBoardGeometry.fromOuterStep(wrapped)
        }
    }

    /** Returns pawn indices (0..3) that can legally move with the given die value. */
    fun legalMovesForValue(state: LudoGameState, seat: Int = state.currentTurn, dice: Int): List<Int> {
        if (dice !in 1..6 || state.turnPhase == TurnPhase.FINISHED) return emptyList()
        val result = mutableListOf<Int>()
        for (i in 0 until 4) {
            if (computeDestination(state, seat, state.pawnStep(seat, i), dice) != null) {
                result.add(i)
            }
        }
        return result
    }

    /** Backward-compatible helper returning legal pawn indices for the currently active/selected die value. */
    fun legalMoves(
        state: LudoGameState,
        seat: Int = state.currentTurn,
        dice: Int = activeDiceValue(state),
    ): List<Int> {
        if (state.turnPhase == TurnPhase.FINISHED) return emptyList()
        if (state.pendingRolls.isEmpty() && state.turnPhase != TurnPhase.MOVE) return emptyList()
        return legalMovesForValue(state, seat, dice)
    }

    /** Returns the indices inside state.pendingRolls that have at least one legal pawn move. */
    fun usableRollIndices(state: LudoGameState, seat: Int = state.currentTurn): List<Int> {
        if (state.turnPhase == TurnPhase.FINISHED) return emptyList()
        return state.pendingRolls.indices.filter { idx ->
            legalMovesForValue(state, seat, state.pendingRolls[idx]).isNotEmpty()
        }
    }

    fun activeDiceValue(state: LudoGameState, selectedRollIndex: Int = 0): Int =
        state.pendingRolls.getOrNull(selectedRollIndex) ?: state.lastDiceValue

    fun applyRoll(state: LudoGameState, diceValue: Int, seed: Long): LudoGameState {
        if (state.turnPhase == TurnPhase.FINISHED) return state
        val seat = state.currentTurn
        val canRoll = state.hasBonusRoll || (state.pendingRolls.isEmpty() && state.turnPhase == TurnPhase.ROLL)
        if (!canRoll) return state

        val sixes = if (diceValue == 6) state.consecutiveSixes + 1 else 0

        // Three consecutive sixes forfeits the turn when rule is enabled
        if (state.rules.threeSixesCancel && sixes >= 3) {
            val nextSeat = nextActiveSeat(state, seat)
            return state.copy(
                lastDiceValue = diceValue,
                lastDiceSeed = seed,
                consecutiveSixes = 0,
                pendingRolls = emptyList(),
                hasBonusRoll = true,
                rollSeq = state.rollSeq + 1,
                currentTurn = nextSeat,
                turnPhase = TurnPhase.ROLL,
                lastCapturedPawn = -1,
                eventMessage = "${state.seatNames[seat]} rolled three 6s — turn passed!",
            )
        }

        val updatedRolls = (state.pendingRolls + diceValue).take(MAX_BANKED_ROLLS)
        val canStackAnotherRoll = diceValue == 6 && state.rules.stackSixRolls && updatedRolls.size < MAX_BANKED_ROLLS

        if (canStackAnotherRoll) {
            return state.copy(
                lastDiceValue = diceValue,
                lastDiceSeed = seed,
                consecutiveSixes = sixes,
                pendingRolls = updatedRolls,
                hasBonusRoll = true,
                rollSeq = state.rollSeq + 1,
                turnPhase = TurnPhase.ROLL,
                lastCapturedPawn = -1,
                eventMessage = "${state.seatNames[seat]} rolled 6! Roll again or pick a die to move.",
            )
        }

        val intermediate = state.copy(
            lastDiceValue = diceValue,
            lastDiceSeed = seed,
            consecutiveSixes = if (diceValue == 6) sixes else 0,
            pendingRolls = updatedRolls,
            hasBonusRoll = false,
            rollSeq = state.rollSeq + 1,
            turnPhase = TurnPhase.MOVE,
            lastCapturedPawn = -1,
        )

        val usable = usableRollIndices(intermediate, seat)
        return if (usable.isEmpty()) {
            // If non-stacking 6 had no moves, classic rule still grants a fresh roll
            if (diceValue == 6 && !state.rules.stackSixRolls) {
                intermediate.copy(
                    pendingRolls = emptyList(),
                    hasBonusRoll = true,
                    currentTurn = seat,
                    turnPhase = TurnPhase.ROLL,
                    eventMessage = "No moves for ${state.seatNames[seat]} — roll again!",
                )
            } else {
                val nextSeat = nextActiveSeat(state, seat)
                intermediate.copy(
                    pendingRolls = emptyList(),
                    hasBonusRoll = true,
                    consecutiveSixes = 0,
                    currentTurn = nextSeat,
                    turnPhase = TurnPhase.ROLL,
                    eventMessage = "No legal moves for ${state.seatNames[seat]}",
                )
            }
        } else {
            val msg = if (updatedRolls.size > 1) {
                "${state.seatNames[seat]} has ${updatedRolls.joinToString(" & ")} — choose which die to move!"
            } else if (diceValue == 6) {
                "${state.seatNames[seat]} rolled a 6! Choose a pawn."
            } else {
                "${state.seatNames[seat]} rolled $diceValue — pick a pawn."
            }
            intermediate.copy(eventMessage = msg)
        }
    }

    /**
     * Applies a pawn move using the selected die index from [LudoGameState.pendingRolls]
     * (or [LudoGameState.lastDiceValue] when pendingRolls is empty for legacy/direct test states).
     */
    fun applyMove(state: LudoGameState, pawnIndex: Int, rollIndex: Int = 0): MoveOutcome? {
        if (state.turnPhase == TurnPhase.FINISHED) return null
        val seat = state.currentTurn
        val usingBanked = state.pendingRolls.isNotEmpty()
        val chosenIdx = if (usingBanked) {
            rollIndex.coerceIn(0, state.pendingRolls.lastIndex)
        } else {
            -1
        }
        val dice = if (usingBanked) state.pendingRolls[chosenIdx] else state.lastDiceValue
        if (dice !in 1..6) return null

        val fromStep = state.pawnStep(seat, pawnIndex)
        val toStep = computeDestination(state, seat, fromStep, dice) ?: return null

        val loopedAround = fromStep in 0..50 &&
            (fromStep + dice) >= LudoBoardGeometry.STEP_HOME_STRETCH_START &&
            !state.canEnterHome(seat)

        val newPawns = state.pawns.copyOf()
        val newKills = state.seatKills.copyOf()
        val globalPawn = seat * 4 + pawnIndex
        newPawns[globalPawn] = toStep

        var capturedGlobal = -1
        var capturedFrom = -1
        val destGlobalTrack = LudoBoardGeometry.toGlobalTrackIndex(seat, toStep)
        val protectedByStar = state.rules.safeStarsEnabled && destGlobalTrack in LudoBoardGeometry.SAFE_TRACK_INDICES
        if (destGlobalTrack >= 0 && !protectedByStar) {
            for (otherSeat in 0 until 4) {
                if (otherSeat == seat || !state.isActiveSeat(otherSeat)) continue
                for (otherIdx in 0 until 4) {
                    val otherGlobal = otherSeat * 4 + otherIdx
                    val otherStep = newPawns[otherGlobal]
                    val otherTrack = LudoBoardGeometry.toGlobalTrackIndex(otherSeat, otherStep)
                    if (otherTrack == destGlobalTrack) {
                        capturedGlobal = otherGlobal
                        capturedFrom = otherStep
                        newPawns[otherGlobal] = LudoBoardGeometry.STEP_YARD
                        newKills[seat] = newKills[seat] + 1
                        break
                    }
                }
                if (capturedGlobal != -1) break
            }
        }

        val enteredHome = toStep == LudoBoardGeometry.STEP_FINISHED
        val finishedNow = (0 until 4).count { newPawns[seat * 4 + it] == LudoBoardGeometry.STEP_FINISHED }
        val wonMatch = finishedNow >= state.rules.pawnsToWin

        val remainingRolls = if (usingBanked) {
            state.pendingRolls.toMutableList().also { it.removeAt(chosenIdx) }
        } else {
            emptyList()
        }

        val earnedActionBonus = capturedGlobal != -1 || enteredHome || (!state.rules.stackSixRolls && dice == 6)
        val keepBonusRoll = !wonMatch && (
            earnedActionBonus ||
                (usingBanked && state.hasBonusRoll)
            )

        // Build provisional next state to inspect remaining banked rolls
        val provisional = state.copy(
            pawns = newPawns,
            seatKills = newKills,
            pendingRolls = remainingRolls,
            hasBonusRoll = keepBonusRoll,
        )

        val anyRemainingUsable = usableRollIndices(provisional, seat).isNotEmpty()
        val finalPending: List<Int>
        val finalHasBonus: Boolean
        val finalTurn: Int
        val finalPhase: TurnPhase
        val finalConsecutiveSixes: Int
        val extraDroppedNote: String

        when {
            wonMatch -> {
                finalPending = emptyList()
                finalHasBonus = false
                finalTurn = seat
                finalPhase = TurnPhase.FINISHED
                finalConsecutiveSixes = 0
                extraDroppedNote = ""
            }
            keepBonusRoll -> {
                finalPending = remainingRolls
                finalHasBonus = true
                finalTurn = seat
                finalPhase = TurnPhase.ROLL
                finalConsecutiveSixes = if (earnedActionBonus && dice != 6) 0 else state.consecutiveSixes
                extraDroppedNote = ""
            }
            remainingRolls.isNotEmpty() && anyRemainingUsable -> {
                finalPending = remainingRolls
                finalHasBonus = false
                finalTurn = seat
                finalPhase = TurnPhase.MOVE
                finalConsecutiveSixes = state.consecutiveSixes
                extraDroppedNote = ""
            }
            remainingRolls.isNotEmpty() -> {
                // Remaining banked rolls have no legal moves -> pass turn cleanly
                finalPending = emptyList()
                finalHasBonus = true
                finalTurn = nextActiveSeat(state, seat)
                finalPhase = TurnPhase.ROLL
                finalConsecutiveSixes = 0
                extraDroppedNote = " (no moves left)"
            }
            else -> {
                finalPending = emptyList()
                finalHasBonus = true
                finalTurn = nextActiveSeat(state, seat)
                finalPhase = TurnPhase.ROLL
                finalConsecutiveSixes = 0
                extraDroppedNote = ""
            }
        }

        val bonusTurn = !wonMatch && finalTurn == seat

        val msg = when {
            wonMatch -> "${state.seatNames[seat]} wins the crown!"
            capturedGlobal != -1 -> {
                val unlockedHome = state.rules.killRequiredForHome && state.killsFor(seat) == 0
                if (unlockedHome) {
                    "${state.seatNames[seat]} scored a kill — Home unlocked! Bonus roll."
                } else {
                    "${state.seatNames[seat]} captured ${state.seatNames[capturedGlobal / 4]}! Bonus roll."
                }
            }
            enteredHome -> "${state.seatNames[seat]} reached Home! Bonus roll."
            loopedAround -> "Need a kill to enter Home — looping around!$extraDroppedNote"
            remainingRolls.isNotEmpty() && bonusTurn -> {
                if (finalHasBonus) {
                    "Roll again or use ${remainingRolls.joinToString(" & ")}!"
                } else {
                    "Next roll ready: ${remainingRolls.joinToString(" & ")}"
                }
            }
            finalHasBonus && bonusTurn -> "${state.seatNames[seat]} gets a bonus roll!"
            extraDroppedNote.isNotEmpty() -> "No moves left for remaining roll."
            else -> ""
        }

        val next = state.copy(
            pawns = newPawns,
            seatKills = newKills,
            pendingRolls = finalPending,
            hasBonusRoll = finalHasBonus,
            currentTurn = finalTurn,
            turnPhase = finalPhase,
            lastDiceValue = finalPending.firstOrNull() ?: dice,
            consecutiveSixes = finalConsecutiveSixes,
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
            loopedAround = loopedAround,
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

    /** Automated CPU move chooser selecting both which banked die to spend and which pawn to move. */
    fun chooseBotAction(state: LudoGameState, random: Random = Random.Default): Pair<Int, Int>? {
        val seat = state.currentTurn
        val rollIndices = if (state.pendingRolls.isNotEmpty()) {
            state.pendingRolls.indices.toList()
        } else {
            listOf(-1)
        }

        var bestPair: Pair<Int, Int>? = null
        var bestScore = Int.MIN_VALUE

        for (rIdx in rollIndices) {
            val dice = if (rIdx >= 0) state.pendingRolls[rIdx] else state.lastDiceValue
            val candidates = legalMovesForValue(state, seat, dice)
            for (pawnIndex in candidates) {
                val curStep = state.pawnStep(seat, pawnIndex)
                val destStep = computeDestination(state, seat, curStep, dice) ?: continue
                var score = destStep * 2

                val looped = curStep in 0..50 &&
                    (curStep + dice) >= LudoBoardGeometry.STEP_HOME_STRETCH_START &&
                    !state.canEnterHome(seat)

                if (destStep == LudoBoardGeometry.STEP_FINISHED) score += 300
                if (curStep == LudoBoardGeometry.STEP_YARD) score += 115
                if (destStep in LudoBoardGeometry.STEP_HOME_STRETCH_START until LudoBoardGeometry.STEP_FINISHED) score += 95
                if (LudoBoardGeometry.isSafeStep(seat, destStep) && state.rules.safeStarsEnabled) score += 35
                if (looped) score -= 70

                // Capture preference (huge priority if kill is required to unlock Home!)
                val destGlobal = LudoBoardGeometry.toGlobalTrackIndex(seat, destStep)
                val protected = state.rules.safeStarsEnabled && destGlobal in LudoBoardGeometry.SAFE_TRACK_INDICES
                if (destGlobal >= 0 && !protected) {
                    for (otherSeat in 0 until 4) {
                        if (otherSeat == seat || !state.isActiveSeat(otherSeat)) continue
                        for (otherIdx in 0 until 4) {
                            val otherGlobal = LudoBoardGeometry.toGlobalTrackIndex(otherSeat, state.pawnStep(otherSeat, otherIdx))
                            if (otherGlobal == destGlobal) {
                                score += 230 + (if (!state.canEnterHome(seat)) 180 else 0) + state.pawnStep(otherSeat, otherIdx)
                            }
                        }
                    }
                }

                // Slight bonus for escaping threatened tiles
                val curGlobal = LudoBoardGeometry.toGlobalTrackIndex(seat, curStep)
                val curProtected = state.rules.safeStarsEnabled && curGlobal in LudoBoardGeometry.SAFE_TRACK_INDICES
                if (curGlobal >= 0 && !curProtected) {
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
                    bestPair = rIdx.coerceAtLeast(0) to pawnIndex
                }
            }
        }
        return bestPair
    }

    fun chooseBotMove(state: LudoGameState, random: Random = Random.Default): Int =
        chooseBotAction(state, random)?.second ?: -1

    fun buildLocalSeatTypes(humanCount: Int, totalPlayers: Int): List<SeatType> =
        when (totalPlayers) {
            2 -> listOf(
                SeatType.HUMAN,
                SeatType.EMPTY,
                if (humanCount >= 2) SeatType.HUMAN else SeatType.BOT,
                SeatType.EMPTY,
            )
            3 -> listOf(
                SeatType.HUMAN,
                if (humanCount >= 2) SeatType.HUMAN else SeatType.BOT,
                if (humanCount >= 3) SeatType.HUMAN else SeatType.BOT,
                SeatType.EMPTY,
            )
            else -> (0 until 4).map { seat -> if (seat < humanCount) SeatType.HUMAN else SeatType.BOT }
        }
}
