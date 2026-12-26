package com.example.game3d

import androidx.compose.ui.graphics.Color

enum class CharacterStyle(val id: String, val label: String) {
    CLASSIC("classic", "Classic"),
    KNIGHT("knight", "Knight"),
    SAGE("sage", "Sage"),
    ACE("ace", "Ace"),
    ;

    companion object {
        fun fromId(id: String?): CharacterStyle =
            entries.firstOrNull { it.id.equals(id?.trim(), ignoreCase = true) } ?: CLASSIC
    }
}

enum class CharacterAccessory(val id: String, val label: String) {
    NONE("none", "None"),
    CROWN("crown", "Crown"),
    HAT("hat", "Hat"),
    CAP("cap", "Cap"),
    GLASSES("glasses", "Specs"),
    ;

    companion object {
        fun fromId(id: String?): CharacterAccessory =
            entries.firstOrNull { it.id.equals(id?.trim(), ignoreCase = true) } ?: NONE
    }
}

/** Shared player avatar configuration rendered in both the 3D OpenGL scene and Compose preview. */
data class CharacterLook(
    val style: CharacterStyle = CharacterStyle.CLASSIC,
    val skinIndex: Int = 1,
    val outfitIndex: Int = 0,
    val hairIndex: Int = 0,
    val accessory: CharacterAccessory = CharacterAccessory.CROWN,
) {
    fun normalized(): CharacterLook = copy(
        skinIndex = skinIndex.coerceIn(0, CharacterPalettes.SKIN_HEX.lastIndex),
        outfitIndex = outfitIndex.coerceIn(0, CharacterPalettes.OUTFIT_HEX.lastIndex),
        hairIndex = hairIndex.coerceIn(0, CharacterPalettes.HAIR_HEX.lastIndex),
    )

    /** Compact ASCII encoding stored cleanly in Firestore (e.g. "knight|1|3|0|crown"). */
    fun encode(): String {
        val safe = normalized()
        return "${safe.style.id}|${safe.skinIndex}|${safe.outfitIndex}|${safe.hairIndex}|${safe.accessory.id}"
    }

    fun skinRgba(): FloatArray = hexToRgba(CharacterPalettes.SKIN_HEX[normalized().skinIndex])
    fun outfitRgba(): FloatArray = hexToRgba(CharacterPalettes.OUTFIT_HEX[normalized().outfitIndex])
    fun hairRgba(): FloatArray = hexToRgba(CharacterPalettes.HAIR_HEX[normalized().hairIndex])

    companion object {
        const val DEFAULT_ENCODED = "classic|1|0|0|crown"

        fun decode(raw: String?, fallbackSeat: Int = 0): CharacterLook {
            if (raw.isNullOrBlank()) return defaultForSeat(fallbackSeat)
            val parts = raw.split("|")
            if (parts.size < 5) return defaultForSeat(fallbackSeat)
            return CharacterLook(
                style = CharacterStyle.fromId(parts[0]),
                skinIndex = parts[1].toIntOrNull() ?: 1,
                outfitIndex = parts[2].toIntOrNull() ?: fallbackSeat.coerceIn(0, 5),
                hairIndex = parts[3].toIntOrNull() ?: 0,
                accessory = CharacterAccessory.fromId(parts[4]),
            ).normalized()
        }

        fun defaultForSeat(seat: Int): CharacterLook = when (seat.coerceIn(0, 3)) {
            0 -> CharacterLook(CharacterStyle.CLASSIC, skinIndex = 1, outfitIndex = 0, hairIndex = 0, accessory = CharacterAccessory.CROWN)
            1 -> CharacterLook(CharacterStyle.SAGE, skinIndex = 2, outfitIndex = 1, hairIndex = 3, accessory = CharacterAccessory.HAT)
            2 -> CharacterLook(CharacterStyle.KNIGHT, skinIndex = 0, outfitIndex = 2, hairIndex = 2, accessory = CharacterAccessory.CROWN)
            else -> CharacterLook(CharacterStyle.ACE, skinIndex = 3, outfitIndex = 3, hairIndex = 4, accessory = CharacterAccessory.CAP)
        }

        fun defaultBotLook(seat: Int): CharacterLook = when (seat.coerceIn(0, 3)) {
            0 -> CharacterLook(CharacterStyle.KNIGHT, skinIndex = 2, outfitIndex = 0, hairIndex = 4, accessory = CharacterAccessory.CROWN)
            1 -> CharacterLook(CharacterStyle.SAGE, skinIndex = 1, outfitIndex = 1, hairIndex = 3, accessory = CharacterAccessory.HAT)
            2 -> CharacterLook(CharacterStyle.CLASSIC, skinIndex = 3, outfitIndex = 2, hairIndex = 1, accessory = CharacterAccessory.GLASSES)
            else -> CharacterLook(CharacterStyle.ACE, skinIndex = 0, outfitIndex = 3, hairIndex = 4, accessory = CharacterAccessory.CAP)
        }
    }
}

object CharacterPalettes {
    val SKIN_HEX = listOf(0xFFF3D4BE, 0xFFE2B492, 0xFFC58C63, 0xFF96613F, 0xFF69412A)
    val OUTFIT_HEX = listOf(0xFFE03848, 0xFF20AA62, 0xFFF0A818, 0xFF2B82FF, 0xFF8C46D6, 0xFF39324A)
    val HAIR_HEX = listOf(0xFF342219, 0xFF7D3E23, 0xFFD9B25F, 0xFFD5DAE3, 0xFF1A1922)

    val SKIN_COLORS = SKIN_HEX.map { Color(it) }
    val OUTFIT_COLORS = OUTFIT_HEX.map { Color(it) }
    val HAIR_COLORS = HAIR_HEX.map { Color(it) }

    val PROFILE_TITLES = listOf(
        "Royal Strategist",
        "Dice Master",
        "Six Machine",
        "Table Captain",
        "Ludo Legend",
        "Lucky Roller",
    )
}

private fun hexToRgba(argb: Long): FloatArray = floatArrayOf(
    ((argb shr 16) and 0xFF) / 255f,
    ((argb shr 8) and 0xFF) / 255f,
    (argb and 0xFF) / 255f,
    1f,
)
