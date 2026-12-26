package com.example.data

import android.graphics.Color

/** Complete visual specification for a 3D Ludo board + surrounding parlor atmosphere. */
data class BoardThemeSpec(
    val id: String,
    val name: String,
    val description: String,
    val priceCoins: Long,
    val parchmentHex: String,
    val parchmentAltHex: String,
    val tileLightHex: String,
    val tileDarkHex: String,
    val borderInkHex: String,
    val trimGoldHex: String,
    val yardInnerHex: String,
    val tableFeltHex: String,
    val carpetHex: String,
    val wallHex: String,
    val redHex: String = "#C62A36",
    val redLightHex: String = "#E84A56",
    val greenHex: String = "#1E9452",
    val greenLightHex: String = "#34BA6C",
    val yellowHex: String = "#DA9812",
    val yellowLightHex: String = "#F4BA30",
    val blueHex: String = "#246CE0",
    val blueLightHex: String = "#428EF8",
    val remoteAssetUrl: String = "",
    val version: Int = 1,
    val isRemote: Boolean = false,
) {
    val isFree: Boolean get() = priceCoins <= 0L
}

/** Complete visual specification for a 3D beveled die atlas (base, veining, pips, recessed rims). */
data class DiceThemeSpec(
    val id: String,
    val name: String,
    val description: String,
    val priceCoins: Long,
    val faceLightHex: String,
    val faceDarkHex: String,
    val veinHex: String,
    val edgeHex: String,
    val pipPrimaryHex: String,
    val pipPrimaryLightHex: String,
    val pipAccentHex: String,
    val pipAccentLightHex: String,
    val pipRimHex: String,
    val remoteAssetUrl: String = "",
    val version: Int = 1,
    val isRemote: Boolean = false,
) {
    val isFree: Boolean get() = priceCoins <= 0L
}

/** Optional remote avatar frame definition downloaded via JSON manifest. */
data class RemoteAvatarFrameSpec(
    val id: String,
    val name: String,
    val description: String,
    val priceCoins: Long,
    val primaryHex: String,
    val secondaryHex: String,
    val remoteAssetUrl: String = "",
    val version: Int = 1,
)

/** Built-in catalog of luxury board and dice themes merged seamlessly with remote manifest items. */
object ThemeCatalog {
    const val DEFAULT_BOARD_ID = "classic_royal"
    const val DEFAULT_DICE_ID = "ivory_marble"

    val BUILT_IN_BOARDS: List<BoardThemeSpec> = listOf(
        BoardThemeSpec(
            id = "classic_royal",
            name = "Classic Royal",
            description = "Warm ivory parchment, burgundy parlor walls, and emerald baize table.",
            priceCoins = 0L,
            parchmentHex = "#F6EFE0",
            parchmentAltHex = "#ECE2CE",
            tileLightHex = "#FCF7EC",
            tileDarkHex = "#F2E9D6",
            borderInkHex = "#58422E",
            trimGoldHex = "#E6B84C",
            yardInnerHex = "#FAF5EA",
            tableFeltHex = "#1C4A38",
            carpetHex = "#144736",
            wallHex = "#3D1C21",
        ),
        BoardThemeSpec(
            id = "midnight_casino",
            name = "Midnight Casino",
            description = "Sleek charcoal slate board, velvet midnight carpet, and champagne gold lines.",
            priceCoins = 2_500L,
            parchmentHex = "#1D2430",
            parchmentAltHex = "#171D27",
            tileLightHex = "#2A3444",
            tileDarkHex = "#222A38",
            borderInkHex = "#4B5A73",
            trimGoldHex = "#F2C96B",
            yardInnerHex = "#161B24",
            tableFeltHex = "#0E2D38",
            carpetHex = "#0B1E2E",
            wallHex = "#141926",
            redHex = "#D62848",
            redLightHex = "#F04A67",
            greenHex = "#14A86B",
            greenLightHex = "#2CD18C",
            yellowHex = "#E39B14",
            yellowLightHex = "#FFBE3D",
            blueHex = "#1D7CF2",
            blueLightHex = "#4DA0FF",
        ),
        BoardThemeSpec(
            id = "marble_palace",
            name = "Marble Palace",
            description = "Polished alabaster stone, cool silver inlays, and imperial sapphire room.",
            priceCoins = 5_000L,
            parchmentHex = "#EEF1F5",
            parchmentAltHex = "#E0E6EE",
            tileLightHex = "#FFFFFF",
            tileDarkHex = "#E8EDF4",
            borderInkHex = "#717D8E",
            trimGoldHex = "#C8A44D",
            yardInnerHex = "#F8FAFC",
            tableFeltHex = "#263850",
            carpetHex = "#1B2A40",
            wallHex = "#253042",
            redHex = "#B32B45",
            redLightHex = "#D94865",
            greenHex = "#1C7A68",
            greenLightHex = "#32A08B",
            yellowHex = "#C99220",
            yellowLightHex = "#EBB642",
            blueHex = "#2559B8",
            blueLightHex = "#447CE0",
        ),
        BoardThemeSpec(
            id = "emerald_mansion",
            name = "Emerald Mansion",
            description = "High-stakes emerald felt playing surface with antique brass trim.",
            priceCoins = 8_000L,
            parchmentHex = "#164A36",
            parchmentAltHex = "#113B2B",
            tileLightHex = "#206148",
            tileDarkHex = "#194F3A",
            borderInkHex = "#0C291E",
            trimGoldHex = "#E8BD5A",
            yardInnerHex = "#F3EBDC",
            tableFeltHex = "#0E3626",
            carpetHex = "#103022",
            wallHex = "#1F2B24",
            redHex = "#C7323F",
            redLightHex = "#E5535F",
            greenHex = "#2EA363",
            greenLightHex = "#4FC784",
            yellowHex = "#DB9D1A",
            yellowLightHex = "#F7BE3B",
            blueHex = "#2A72D9",
            blueLightHex = "#5196F5",
        ),
        BoardThemeSpec(
            id = "obsidian_vip",
            name = "Obsidian VIP",
            description = "Ultra-rare matte black lacquer with glowing champagne gold filigree.",
            priceCoins = 15_000L,
            parchmentHex = "#121014",
            parchmentAltHex = "#19151C",
            tileLightHex = "#241F29",
            tileDarkHex = "#1B1720",
            borderInkHex = "#524432",
            trimGoldHex = "#FFD873",
            yardInnerHex = "#0E0C10",
            tableFeltHex = "#1C141A",
            carpetHex = "#170F16",
            wallHex = "#1C1219",
            redHex = "#E0264C",
            redLightHex = "#FF4B6E",
            greenHex = "#18B878",
            greenLightHex = "#3DE09B",
            yellowHex = "#F2B01E",
            yellowLightHex = "#FFD259",
            blueHex = "#2F80FF",
            blueLightHex = "#61A0FF",
        ),
    )

    val BUILT_IN_DICE: List<DiceThemeSpec> = listOf(
        DiceThemeSpec(
            id = "ivory_marble",
            name = "Ivory Marble",
            description = "Classic cream marble cube with deep espresso & ruby gold-rimmed pips.",
            priceCoins = 0L,
            faceLightHex = "#FFFCF4",
            faceDarkHex = "#E4D9C6",
            veinHex = "#968266",
            edgeHex = "#BEA880",
            pipPrimaryHex = "#201C24",
            pipPrimaryLightHex = "#484252",
            pipAccentHex = "#C62A36",
            pipAccentLightHex = "#E84A56",
            pipRimHex = "#E6B84C",
        ),
        DiceThemeSpec(
            id = "obsidian_gold",
            name = "Obsidian Gold",
            description = "Jet-black polished onyx cube inlaid with gleaming 24K gold pips.",
            priceCoins = 1_500L,
            faceLightHex = "#2B2832",
            faceDarkHex = "#110F16",
            veinHex = "#544A39",
            edgeHex = "#C79C3C",
            pipPrimaryHex = "#E8B948",
            pipPrimaryLightHex = "#FFE38C",
            pipAccentHex = "#FFD966",
            pipAccentLightHex = "#FFF2BF",
            pipRimHex = "#9C6E19",
        ),
        DiceThemeSpec(
            id = "ruby_crystal",
            name = "Ruby Crystal",
            description = "Velvet crimson gemstone cube with ivory pearl and gold pips.",
            priceCoins = 3_000L,
            faceLightHex = "#C4233B",
            faceDarkHex = "#6E0F1F",
            veinHex = "#F07184",
            edgeHex = "#F0C562",
            pipPrimaryHex = "#FFF7E6",
            pipPrimaryLightHex = "#FFFFFF",
            pipAccentHex = "#FFE082",
            pipAccentLightHex = "#FFF6D1",
            pipRimHex = "#D9A83B",
        ),
        DiceThemeSpec(
            id = "emerald_jade",
            name = "Emerald Jade",
            description = "Hand-carved parlor jade stone with bright champagne brass pips.",
            priceCoins = 4_500L,
            faceLightHex = "#249962",
            faceDarkHex = "#0D4A2E",
            veinHex = "#64D99B",
            edgeHex = "#E0B85A",
            pipPrimaryHex = "#FFF4D1",
            pipPrimaryLightHex = "#FFFFFF",
            pipAccentHex = "#FFD54F",
            pipAccentLightHex = "#FFF0A8",
            pipRimHex = "#BA8E2C",
        ),
        DiceThemeSpec(
            id = "sapphire_royal",
            name = "Sapphire Royal",
            description = "Midnight sapphire enamel with frosted ice-silver and gold accents.",
            priceCoins = 7_500L,
            faceLightHex = "#2E75E6",
            faceDarkHex = "#0E2B66",
            veinHex = "#80B8FF",
            edgeHex = "#D9E8FF",
            pipPrimaryHex = "#F4F9FF",
            pipPrimaryLightHex = "#FFFFFF",
            pipAccentHex = "#FFE17D",
            pipAccentLightHex = "#FFF4C2",
            pipRimHex = "#A3C2F0",
        ),
        DiceThemeSpec(
            id = "solid_gold",
            name = "24K Bullion",
            description = "Heavy gilded VIP bullion die with deep ruby and onyx pips.",
            priceCoins = 12_000L,
            faceLightHex = "#FFE58F",
            faceDarkHex = "#B8811C",
            veinHex = "#FFF5C4",
            edgeHex = "#8C5D0E",
            pipPrimaryHex = "#211612",
            pipPrimaryLightHex = "#4A342B",
            pipAccentHex = "#B81D32",
            pipAccentLightHex = "#EB445A",
            pipRimHex = "#FFF3C4",
        ),
    )

    fun mergeBoards(remote: List<BoardThemeSpec>): List<BoardThemeSpec> {
        val byId = LinkedHashMap<String, BoardThemeSpec>()
        BUILT_IN_BOARDS.forEach { byId[it.id] = it }
        remote.forEach { byId[it.id] = it }
        return byId.values.toList()
    }

    fun mergeDice(remote: List<DiceThemeSpec>): List<DiceThemeSpec> {
        val byId = LinkedHashMap<String, DiceThemeSpec>()
        BUILT_IN_DICE.forEach { byId[it.id] = it }
        remote.forEach { byId[it.id] = it }
        return byId.values.toList()
    }

    fun findBoard(id: String?, remote: List<BoardThemeSpec> = emptyList()): BoardThemeSpec {
        val key = id?.trim()?.lowercase().orEmpty()
        return remote.firstOrNull { it.id == key }
            ?: BUILT_IN_BOARDS.firstOrNull { it.id == key }
            ?: BUILT_IN_BOARDS.first()
    }

    fun findDice(id: String?, remote: List<DiceThemeSpec> = emptyList()): DiceThemeSpec {
        val key = id?.trim()?.lowercase().orEmpty()
        return remote.firstOrNull { it.id == key }
            ?: BUILT_IN_DICE.firstOrNull { it.id == key }
            ?: BUILT_IN_DICE.first()
    }

    fun parseColorSafe(hex: String?, fallback: Int): Int {
        val clean = hex?.trim().orEmpty()
        if (clean.isEmpty()) return fallback
        return try {
            val normalized = if (clean.startsWith("#")) clean else "#$clean"
            Color.parseColor(normalized)
        } catch (_: Exception) {
            fallback
        }
    }

    fun parseColorFloatRgba(hex: String?, fallback: FloatArray): FloatArray {
        val clean = hex?.trim().orEmpty()
        if (clean.isEmpty()) return fallback
        return try {
            val c = Color.parseColor(if (clean.startsWith("#")) clean else "#$clean")
            floatArrayOf(
                Color.red(c) / 255f,
                Color.green(c) / 255f,
                Color.blue(c) / 255f,
                1f,
            )
        } catch (_: Exception) {
            fallback
        }
    }
}
