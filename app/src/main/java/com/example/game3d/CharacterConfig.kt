package com.example.game3d

import androidx.compose.ui.graphics.Color
import kotlin.random.Random

/** Distinct character archetypes with different 3D silhouettes, proportions, and signature props. */
enum class CharacterStyle(val id: String, val label: String) {
    CLASSIC("classic", "Classic"),
    KNIGHT("knight", "Knight"),
    SAGE("sage", "Sage"),
    MONARCH("monarch", "Monarch"),
    ROGUE("rogue", "Rogue"),
    TITAN("titan", "Titan"),
    ;

    companion object {
        fun fromId(id: String?): CharacterStyle =
            entries.firstOrNull { it.id.equals(id?.trim(), ignoreCase = true) } ?: CLASSIC
    }
}

enum class CharacterHairStyle(val id: String, val label: String) {
    SHORT("short", "Short"),
    SPIKY("spiky", "Spiky"),
    PONYTAIL("ponytail", "Ponytail"),
    LONG("long", "Long"),
    MOHAWK("mohawk", "Mohawk"),
    BALD("bald", "Bald"),
    ;

    companion object {
        fun fromId(id: String?): CharacterHairStyle =
            entries.firstOrNull { it.id.equals(id?.trim(), ignoreCase = true) } ?: SHORT
    }
}

enum class CharacterAccessory(val id: String, val label: String) {
    NONE("none", "None"),
    CROWN("crown", "Crown"),
    HAT("hat", "Wizard Hat"),
    CAP("cap", "Cap"),
    HELMET("helmet", "Plume Helm"),
    HEADPHONES("headphones", "Headset"),
    HALO("halo", "Halo"),
    ;

    companion object {
        fun fromId(id: String?): CharacterAccessory =
            entries.firstOrNull { it.id.equals(id?.trim(), ignoreCase = true) } ?: NONE
    }
}

enum class CharacterFace(val id: String, val label: String) {
    SMILE("smile", "Smile"),
    FIERCE("fierce", "Fierce"),
    BEARD("beard", "Beard"),
    SHADES("shades", "Shades"),
    ;

    companion object {
        fun fromId(id: String?): CharacterFace =
            entries.firstOrNull { it.id.equals(id?.trim(), ignoreCase = true) } ?: SMILE
    }
}

/** Shared avatar look rendered identically across the 3D OpenGL scene and Compose preview. */
data class CharacterLook(
    val style: CharacterStyle = CharacterStyle.CLASSIC,
    val skinIndex: Int = 1,
    val outfitIndex: Int = 0,
    val hairIndex: Int = 0,
    val hairStyle: CharacterHairStyle = CharacterHairStyle.SHORT,
    val accessory: CharacterAccessory = CharacterAccessory.CROWN,
    val face: CharacterFace = CharacterFace.SMILE,
) {
    fun normalized(): CharacterLook = copy(
        skinIndex = skinIndex.coerceIn(0, CharacterPalettes.SKIN_HEX.lastIndex),
        outfitIndex = outfitIndex.coerceIn(0, CharacterPalettes.OUTFIT_HEX.lastIndex),
        hairIndex = hairIndex.coerceIn(0, CharacterPalettes.HAIR_HEX.lastIndex),
    )

    /** Compact ASCII encoding stored cleanly in Firestore (<= 64 chars). */
    fun encode(): String {
        val safe = normalized()
        return listOf(
            safe.style.id,
            safe.skinIndex,
            safe.outfitIndex,
            safe.hairIndex,
            safe.hairStyle.id,
            safe.accessory.id,
            safe.face.id,
        ).joinToString("|")
    }

    fun skinRgba(): FloatArray = hexToRgba(CharacterPalettes.SKIN_HEX[normalized().skinIndex])
    fun outfitRgba(): FloatArray = hexToRgba(CharacterPalettes.OUTFIT_HEX[normalized().outfitIndex])
    fun hairRgba(): FloatArray = hexToRgba(CharacterPalettes.HAIR_HEX[normalized().hairIndex])

    companion object {
        const val DEFAULT_ENCODED = "knight|1|0|0|spiky|crown|smile"

        /** Decodes both new 7-part strings and legacy 5-part strings seamlessly. */
        fun decode(raw: String?, fallbackSeat: Int = 0): CharacterLook {
            if (raw.isNullOrBlank()) return defaultForSeat(fallbackSeat)
            val parts = raw.split("|")
            return when {
                parts.size >= 7 -> CharacterLook(
                    style = CharacterStyle.fromId(parts[0]),
                    skinIndex = parts[1].toIntOrNull() ?: 1,
                    outfitIndex = parts[2].toIntOrNull() ?: fallbackSeat.coerceIn(0, 5),
                    hairIndex = parts[3].toIntOrNull() ?: 0,
                    hairStyle = CharacterHairStyle.fromId(parts[4]),
                    accessory = CharacterAccessory.fromId(parts[5]),
                    face = CharacterFace.fromId(parts[6]),
                ).normalized()

                parts.size >= 5 -> {
                    val legacyAcc = parts[4].trim().lowercase()
                    val mappedAcc = if (legacyAcc == "glasses") CharacterAccessory.NONE else CharacterAccessory.fromId(legacyAcc)
                    val mappedFace = if (legacyAcc == "glasses") CharacterFace.SHADES else CharacterFace.SMILE
                    CharacterLook(
                        style = CharacterStyle.fromId(parts[0]),
                        skinIndex = parts[1].toIntOrNull() ?: 1,
                        outfitIndex = parts[2].toIntOrNull() ?: fallbackSeat.coerceIn(0, 5),
                        hairIndex = parts[3].toIntOrNull() ?: 0,
                        hairStyle = CharacterHairStyle.SHORT,
                        accessory = mappedAcc,
                        face = mappedFace,
                    ).normalized()
                }

                else -> defaultForSeat(fallbackSeat)
            }
        }

        fun random(rng: Random = Random.Default): CharacterLook = CharacterLook(
            style = CharacterStyle.entries[rng.nextInt(CharacterStyle.entries.size)],
            skinIndex = rng.nextInt(CharacterPalettes.SKIN_HEX.size),
            outfitIndex = rng.nextInt(CharacterPalettes.OUTFIT_HEX.size),
            hairIndex = rng.nextInt(CharacterPalettes.HAIR_HEX.size),
            hairStyle = CharacterHairStyle.entries[rng.nextInt(CharacterHairStyle.entries.size)],
            accessory = CharacterAccessory.entries[rng.nextInt(CharacterAccessory.entries.size)],
            face = CharacterFace.entries[rng.nextInt(CharacterFace.entries.size)],
        )

        fun defaultForSeat(seat: Int): CharacterLook = when (seat.coerceIn(0, 3)) {
            0 -> CharacterLook(CharacterStyle.KNIGHT, 1, 0, 0, CharacterHairStyle.SPIKY, CharacterAccessory.CROWN, CharacterFace.SMILE)
            1 -> CharacterLook(CharacterStyle.SAGE, 2, 1, 3, CharacterHairStyle.LONG, CharacterAccessory.HAT, CharacterFace.BEARD)
            2 -> CharacterLook(CharacterStyle.MONARCH, 0, 2, 2, CharacterHairStyle.PONYTAIL, CharacterAccessory.HALO, CharacterFace.SMILE)
            else -> CharacterLook(CharacterStyle.ROGUE, 3, 3, 4, CharacterHairStyle.MOHAWK, CharacterAccessory.HEADPHONES, CharacterFace.SHADES)
        }

        fun defaultBotLook(seat: Int): CharacterLook = when (seat.coerceIn(0, 3)) {
            0 -> CharacterLook(CharacterStyle.TITAN, 2, 0, 4, CharacterHairStyle.MOHAWK, CharacterAccessory.HELMET, CharacterFace.FIERCE)
            1 -> CharacterLook(CharacterStyle.SAGE, 1, 1, 3, CharacterHairStyle.LONG, CharacterAccessory.HAT, CharacterFace.BEARD)
            2 -> CharacterLook(CharacterStyle.MONARCH, 3, 2, 1, CharacterHairStyle.PONYTAIL, CharacterAccessory.CROWN, CharacterFace.SMILE)
            else -> CharacterLook(CharacterStyle.ROGUE, 0, 3, 4, CharacterHairStyle.SPIKY, CharacterAccessory.HEADPHONES, CharacterFace.SHADES)
        }
    }
}

object CharacterPalettes {
    val SKIN_HEX = listOf(0xFFF3D4BE, 0xFFE2B492, 0xFFC58C63, 0xFF96613F, 0xFF69412A)
    val OUTFIT_HEX = listOf(0xFFE03848, 0xFF20AA62, 0xFFF0A818, 0xFF2B82FF, 0xFF8C46D6, 0xFF26A69A)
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
