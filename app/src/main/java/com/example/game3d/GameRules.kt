package com.example.game3d

enum class GameMode(val id: String, val label: String, val shortSummary: String) {
    CLASSIC("classic", "Classic", "Kill for Home · 4 Pawns"),
    QUICK("quick", "Quick", "No Kill · 1 Pawn Wins"),
    ;

    companion object {
        fun fromId(id: String?): GameMode =
            entries.firstOrNull { it.id.equals(id?.trim(), ignoreCase = true) } ?: CLASSIC
    }
}

/** Configurable Ludo match rules shared between Lobby, Private Rooms, Local Play, and Firestore. */
data class GameRules(
    val mode: GameMode = GameMode.CLASSIC,
    val killRequiredForHome: Boolean = true,
    val singlePawnWins: Boolean = false,
    val safeStarsEnabled: Boolean = true,
    val threeSixesCancel: Boolean = true,
    val openOnOneOrSix: Boolean = false,
    val stackSixRolls: Boolean = true,
) {
    val pawnsToWin: Int get() = if (singlePawnWins) 1 else 4

    /** Compact ASCII encoding stored cleanly in Firestore matches (<= 32 chars). */
    fun encode(): String = listOf(
        mode.id,
        flag(killRequiredForHome),
        flag(singlePawnWins),
        flag(safeStarsEnabled),
        flag(threeSixesCancel),
        flag(openOnOneOrSix),
        flag(stackSixRolls),
    ).joinToString("|")

    fun summaryBadges(): List<String> = buildList {
        add(mode.label)
        add(if (killRequiredForHome) "Kill for Home" else "No Kill Needed")
        add(if (singlePawnWins) "1 Pawn Wins" else "4 Pawns Win")
        if (stackSixRolls) add("Stack 6s")
        if (openOnOneOrSix) add("Open 1/6")
        if (!safeStarsEnabled) add("No Safe Stars")
        if (!threeSixesCancel) add("Keep Triple 6")
    }

    companion object {
        const val DEFAULT_ENCODED = "classic|1|0|1|1|0|1"

        fun classicPreset(): GameRules = GameRules(
            mode = GameMode.CLASSIC,
            killRequiredForHome = true,
            singlePawnWins = false,
            safeStarsEnabled = true,
            threeSixesCancel = true,
            openOnOneOrSix = false,
            stackSixRolls = true,
        )

        fun quickPreset(): GameRules = GameRules(
            mode = GameMode.QUICK,
            killRequiredForHome = false,
            singlePawnWins = true,
            safeStarsEnabled = true,
            threeSixesCancel = true,
            openOnOneOrSix = false,
            stackSixRolls = true,
        )

        fun decode(raw: String?): GameRules {
            if (raw.isNullOrBlank()) return classicPreset()
            val parts = raw.split("|")
            if (parts.size < 3) return classicPreset()
            val mode = GameMode.fromId(parts[0])
            return GameRules(
                mode = mode,
                killRequiredForHome = parts.getOrNull(1)?.let { it == "1" } ?: (mode == GameMode.CLASSIC),
                singlePawnWins = parts.getOrNull(2)?.let { it == "1" } ?: (mode == GameMode.QUICK),
                safeStarsEnabled = parts.getOrNull(3)?.let { it == "1" } ?: true,
                threeSixesCancel = parts.getOrNull(4)?.let { it == "1" } ?: true,
                openOnOneOrSix = parts.getOrNull(5)?.let { it == "1" } ?: false,
                stackSixRolls = parts.getOrNull(6)?.let { it == "1" } ?: true,
            )
        }

        private fun flag(value: Boolean): String = if (value) "1" else "0"
    }
}
