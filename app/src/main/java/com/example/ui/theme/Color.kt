package com.example.ui.theme

import androidx.compose.ui.graphics.Color

// Royal Walnut & Brass Tabletop Palette
val ObsidianBg = Color(0xFF0F0D14)
val VelvetSurface = Color(0xFF18151F)
val WalnutSurfaceElevated = Color(0xFF231F2B)
val WalnutSurfaceHigh = Color(0xFF2E2838)
val GlassBorder = Color(0x38E6B84C)
val HairlineDivider = Color(0x1FF7F3EA)

val BurnishedGold = Color(0xFFE6B84C)
val ChampagneGold = Color(0xFFF6DC8B)
val DeepBronze = Color(0xFF9C7220)
val IvoryText = Color(0xFFF7F3EA)
val MutedIvory = Color(0xFFB5ADA0)
val DimIvory = Color(0xFF7D756A)

// Jewel-tone Ludo player colors (synced with OpenGL 3D board & pawns)
val LudoRuby = Color(0xFFE53945)
val LudoRubySoft = Color(0xFF3E1920)
val LudoEmerald = Color(0xFF25B062)
val LudoEmeraldSoft = Color(0xFF153425)
val LudoAmber = Color(0xFFF2A918)
val LudoAmberSoft = Color(0xFF3D2C12)
val LudoSapphire = Color(0xFF2C82FF)
val LudoSapphireSoft = Color(0xFF162845)

val ErrorCrimson = Color(0xFFFF6B6B)
val SuccessJade = Color(0xFF4CE093)

fun ludoSeatColor(seat: Int): Color = when (seat) {
    0 -> LudoRuby
    1 -> LudoEmerald
    2 -> LudoAmber
    3 -> LudoSapphire
    else -> BurnishedGold
}

fun ludoSeatSoftColor(seat: Int): Color = when (seat) {
    0 -> LudoRubySoft
    1 -> LudoEmeraldSoft
    2 -> LudoAmberSoft
    3 -> LudoSapphireSoft
    else -> WalnutSurfaceElevated
}

fun ludoSeatName(seat: Int): String = when (seat) {
    0 -> "Ruby"
    1 -> "Emerald"
    2 -> "Amber"
    3 -> "Sapphire"
    else -> "Gold"
}
