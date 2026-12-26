package com.example

import com.example.content.RemoteContentValidator
import com.example.data.ThemeCatalog
import com.example.data.WeeklyLoginCalendar
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class RemoteContentAndThemeTest {

    @Test
    fun `manifest parser accepts valid themes, events, announcements, and daily rewards`() {
        val raw = """
            {
              "content_version": 2,
              "title": "Winter Velvet Drop",
              "description": "New board and dice skins plus boosted rewards.",
              "board_themes": [
                {
                  "id": "velvet_crimson",
                  "name": "Velvet Crimson",
                  "description": "Deep ruby felt board",
                  "price_coins": 6500,
                  "table_felt_hex": "#3A121C",
                  "asset_url": "https://firebasestorage.googleapis.com/v0/b/demo/o/board.png?alt=media"
                }
              ],
              "dice_themes": [
                {
                  "id": "rose_pearl",
                  "name": "Rose Pearl",
                  "price_coins": 3200,
                  "asset_url": "https://cdn.example.com/evil.dex"
                }
              ],
              "daily_rewards": [200, 250, 300, 400, 500, 750, 1500]
            }
        """.trimIndent()

        val manifest = RemoteContentValidator.parseManifest(raw).getOrThrow()
        assertEquals(2L, manifest.contentVersion)
        assertEquals(1, manifest.boardThemes.size)
        assertEquals("velvet_crimson", manifest.boardThemes.first().id)
        assertTrue(manifest.boardThemes.first().isRemote)
        assertTrue(manifest.boardThemes.first().remoteAssetUrl.startsWith("https://"))

        // Executable .dex URL must be stripped safely
        assertEquals(1, manifest.diceThemes.size)
        assertEquals("", manifest.diceThemes.first().remoteAssetUrl)

        assertEquals(listOf(200L, 250L, 300L, 400L, 500L, 750L, 1500L), manifest.dailyRewardCoins)
    }

    @Test
    fun `url validator blocks non-https and executable extensions`() {
        assertTrue(RemoteContentValidator.validateImageAssetUrl("http://example.com/board.png").isFailure)
        assertTrue(RemoteContentValidator.validateImageAssetUrl("https://example.com/patch.apk").isFailure)
        assertTrue(RemoteContentValidator.validateImageAssetUrl("https://example.com/plugin.dex").isFailure)
        assertTrue(RemoteContentValidator.validateImageAssetUrl("https://example.com/lib.so").isFailure)
        assertTrue(RemoteContentValidator.validateImageAssetUrl("https://example.com/script.js").isFailure)
        assertTrue(RemoteContentValidator.validateImageAssetUrl("https://example.com/board.webp").isSuccess)
        assertTrue(RemoteContentValidator.validateImageAssetUrl("https://firebasestorage.googleapis.com/v0/b/app/o/skin.png?alt=media").isSuccess)
    }

    @Test
    fun `magic byte validator accepts PNG, JPEG, WEBP and rejects arbitrary bytes`() {
        val png = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A, 0, 0, 0, 0)
        val jpg = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xE0.toByte(), 0, 0, 0, 0, 0, 0, 0, 0)
        val webp = byteArrayOf('R'.code.toByte(), 'I'.code.toByte(), 'F'.code.toByte(), 'F'.code.toByte(), 0, 0, 0, 0, 'W'.code.toByte(), 'E'.code.toByte(), 'B'.code.toByte(), 'P'.code.toByte())
        val zipApk = byteArrayOf('P'.code.toByte(), 'K'.code.toByte(), 0x03, 0x04, 0, 0, 0, 0, 0, 0, 0, 0)

        assertTrue(RemoteContentValidator.isValidImageMagic(png))
        assertTrue(RemoteContentValidator.isValidImageMagic(jpg))
        assertTrue(RemoteContentValidator.isValidImageMagic(webp))
        assertFalse(RemoteContentValidator.isValidImageMagic(zipApk))
    }

    @Test
    fun `theme catalog merges remote themes and falls back safely`() {
        val raw = """
            {
              "content_version": 3,
              "board_themes": [
                { "id": "azure_vault", "name": "Azure Vault", "price_coins": 9000 }
              ]
            }
        """.trimIndent()
        val manifest = RemoteContentValidator.parseManifest(raw).getOrThrow()
        val merged = ThemeCatalog.mergeBoards(manifest.boardThemes)
        assertTrue(merged.any { it.id == "classic_royal" })
        assertTrue(merged.any { it.id == "azure_vault" && it.isRemote })
        assertEquals("classic_royal", ThemeCatalog.findBoard("non_existent_id", manifest.boardThemes).id)
        assertEquals(0xFF112233.toInt(), ThemeCatalog.parseColorSafe("bad-hex", 0xFF112233.toInt()))
    }

    @Test
    fun `weekly daily rewards honor 7-item remote overrides only`() {
        val overrides = listOf(100L, 200L, 300L, 400L, 500L, 600L, 1500L)
        assertEquals(1500L, WeeklyLoginCalendar.rewardForDay(6, overrides))
        // Wrong length falls back safely to defaults
        assertEquals(1000L, WeeklyLoginCalendar.rewardForDay(6, listOf(500L)))
    }
}
