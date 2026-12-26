package com.example.game3d

/**
 * Canonical 15x15 Ludo board coordinates mapped to OpenGL world space.
 * The playing surface lies at y = 0, spanning [-7.5, +7.5] on X and Z.
 *
 * Seats:
 *  0 = Ruby (Red)      - top-left yard, start track index 0
 *  1 = Emerald (Green) - top-right yard, start track index 13
 *  2 = Amber (Yellow)  - bottom-right yard, start track index 26
 *  3 = Sapphire (Blue) - bottom-left yard, start track index 39
 */
object LudoBoardGeometry {
    const val BOARD_CELLS = 15
    const val BOARD_SIZE = 15f
    const val BOARD_HALF = BOARD_SIZE / 2f
    const val FRAME_PADDING = 1.15f
    const val OUTER_HALF = BOARD_HALF + FRAME_PADDING

    /** Step constants for pawn positions relative to each seat. */
    const val STEP_YARD = -1
    const val STEP_START = 0
    const val STEP_HOME_STRETCH_START = 51
    const val STEP_FINISHED = 56
    const val OUTER_TRACK_COUNT = 52
    /** Encodes outer-track step 51 (right before seat start) when looping without a kill. */
    const val STEP_OUTER_51 = 60

    val START_INDEX = intArrayOf(0, 13, 26, 39)
    val SAFE_TRACK_INDICES = setOf(0, 8, 13, 21, 26, 34, 39, 47)

    data class GridCell(val col: Float, val row: Float)

    /** 52-square clockwise outer ring matching classic Ludo layout. */
    val OUTER_TRACK: List<GridCell> = listOf(
        // 0..4: Red exit going right
        GridCell(1f, 6f), GridCell(2f, 6f), GridCell(3f, 6f), GridCell(4f, 6f), GridCell(5f, 6f),
        // 5..10: heading up
        GridCell(6f, 5f), GridCell(6f, 4f), GridCell(6f, 3f), GridCell(6f, 2f), GridCell(6f, 1f), GridCell(6f, 0f),
        // 11..12: top bridge
        GridCell(7f, 0f), GridCell(8f, 0f),
        // 13..17: Green exit going down
        GridCell(8f, 1f), GridCell(8f, 2f), GridCell(8f, 3f), GridCell(8f, 4f), GridCell(8f, 5f),
        // 18..23: heading right
        GridCell(9f, 6f), GridCell(10f, 6f), GridCell(11f, 6f), GridCell(12f, 6f), GridCell(13f, 6f), GridCell(14f, 6f),
        // 24..25: right bridge
        GridCell(14f, 7f), GridCell(14f, 8f),
        // 26..30: Yellow exit going left
        GridCell(13f, 8f), GridCell(12f, 8f), GridCell(11f, 8f), GridCell(10f, 8f), GridCell(9f, 8f),
        // 31..36: heading down
        GridCell(8f, 9f), GridCell(8f, 10f), GridCell(8f, 11f), GridCell(8f, 12f), GridCell(8f, 13f), GridCell(8f, 14f),
        // 37..38: bottom bridge
        GridCell(7f, 14f), GridCell(6f, 14f),
        // 39..43: Blue exit going up
        GridCell(6f, 13f), GridCell(6f, 12f), GridCell(6f, 11f), GridCell(6f, 10f), GridCell(6f, 9f),
        // 44..49: heading left
        GridCell(5f, 8f), GridCell(4f, 8f), GridCell(3f, 8f), GridCell(2f, 8f), GridCell(1f, 8f), GridCell(0f, 8f),
        // 50..51: left bridge
        GridCell(0f, 7f), GridCell(0f, 6f),
    )

    val HOME_STRETCHES: List<List<GridCell>> = listOf(
        // Seat 0: Red (left -> center)
        listOf(GridCell(1f, 7f), GridCell(2f, 7f), GridCell(3f, 7f), GridCell(4f, 7f), GridCell(5f, 7f)),
        // Seat 1: Green (top -> center)
        listOf(GridCell(7f, 1f), GridCell(7f, 2f), GridCell(7f, 3f), GridCell(7f, 4f), GridCell(7f, 5f)),
        // Seat 2: Yellow (right -> center)
        listOf(GridCell(13f, 7f), GridCell(12f, 7f), GridCell(11f, 7f), GridCell(10f, 7f), GridCell(9f, 7f)),
        // Seat 3: Blue (bottom -> center)
        listOf(GridCell(7f, 13f), GridCell(7f, 12f), GridCell(7f, 11f), GridCell(7f, 10f), GridCell(7f, 9f)),
    )

    val YARD_PEDESTALS: List<List<GridCell>> = listOf(
        // Seat 0: Red top-left (cols 0..5, rows 0..5)
        listOf(GridCell(1.65f, 1.65f), GridCell(3.35f, 1.65f), GridCell(1.65f, 3.35f), GridCell(3.35f, 3.35f)),
        // Seat 1: Green top-right (cols 9..14, rows 0..5)
        listOf(GridCell(10.65f, 1.65f), GridCell(12.35f, 1.65f), GridCell(10.65f, 3.35f), GridCell(12.35f, 3.35f)),
        // Seat 2: Yellow bottom-right (cols 9..14, rows 9..14)
        listOf(GridCell(10.65f, 10.65f), GridCell(12.35f, 10.65f), GridCell(10.65f, 12.35f), GridCell(12.35f, 12.35f)),
        // Seat 3: Blue bottom-left (cols 0..5, rows 9..14)
        listOf(GridCell(1.65f, 10.65f), GridCell(3.35f, 10.65f), GridCell(1.65f, 12.35f), GridCell(3.35f, 12.35f)),
    )

    val FINISHED_SLOTS: List<List<GridCell>> = listOf(
        // Red (left triangle)
        listOf(GridCell(6.0f, 6.6f), GridCell(6.0f, 7.4f), GridCell(6.45f, 6.82f), GridCell(6.45f, 7.18f)),
        // Green (top triangle)
        listOf(GridCell(6.6f, 6.0f), GridCell(7.4f, 6.0f), GridCell(6.82f, 6.45f), GridCell(7.18f, 6.45f)),
        // Yellow (right triangle)
        listOf(GridCell(8.0f, 6.6f), GridCell(8.0f, 7.4f), GridCell(7.55f, 6.82f), GridCell(7.55f, 7.18f)),
        // Blue (bottom triangle)
        listOf(GridCell(6.6f, 8.0f), GridCell(7.4f, 8.0f), GridCell(6.82f, 7.55f), GridCell(7.18f, 7.55f)),
    )

    fun gridToWorld(cell: GridCell): Vec3 = Vec3(
        x = cell.col - 7f,
        y = 0f,
        z = cell.row - 7f,
    )

    /** Maps an outer-ring relative step (0..51) into its stored pawn step encoding. */
    fun fromOuterStep(outerStep: Int): Int =
        if (outerStep == 51) STEP_OUTER_51 else outerStep

    /** Converts a stored step into 0..51 outer-ring relative step, or -1 if yard / home lane / finished. */
    fun toOuterStep(step: Int): Int = when {
        step == STEP_OUTER_51 -> 51
        step in 0 until STEP_HOME_STRETCH_START -> step
        else -> -1
    }

    /** Returns global outer track index (0..51), or -1 if pawn is in yard / home stretch / finished. */
    fun toGlobalTrackIndex(seat: Int, step: Int): Int {
        val outer = toOuterStep(step)
        if (outer < 0) return -1
        return (START_INDEX[seat] + outer) % OUTER_TRACK_COUNT
    }

    fun isSafeStep(seat: Int, step: Int): Boolean {
        if (step == STEP_OUTER_51) {
            return ((START_INDEX[seat] + 51) % OUTER_TRACK_COUNT) in SAFE_TRACK_INDICES
        }
        if (step < 0 || step >= STEP_HOME_STRETCH_START) return true
        val globalIdx = toGlobalTrackIndex(seat, step)
        return globalIdx in SAFE_TRACK_INDICES
    }

    fun pawnWorldPosition(seat: Int, pawnIndex: Int, step: Int): Vec3 {
        val cell = when {
            step <= STEP_YARD -> YARD_PEDESTALS[seat][pawnIndex]
            step == STEP_OUTER_51 -> OUTER_TRACK[(START_INDEX[seat] + 51) % OUTER_TRACK_COUNT]
            step < STEP_HOME_STRETCH_START -> OUTER_TRACK[toGlobalTrackIndex(seat, step)]
            step < STEP_FINISHED -> HOME_STRETCHES[seat][step - STEP_HOME_STRETCH_START]
            else -> FINISHED_SLOTS[seat][pawnIndex]
        }
        return gridToWorld(cell)
    }

    /** Resting dice spot inside the active player's corner rail or center tray edge. */
    fun diceAnchorPosition(seat: Int): Vec3 = when (seat) {
        0 -> Vec3(-2.6f, 0.55f, -2.6f)
        1 -> Vec3(2.6f, 0.55f, -2.6f)
        2 -> Vec3(2.6f, 0.55f, 2.6f)
        else -> Vec3(-2.6f, 0.55f, 2.6f)
    }
}
