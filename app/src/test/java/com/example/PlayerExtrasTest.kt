package com.example

import com.example.data.AchievementCatalog
import com.example.data.AvatarFrame
import com.example.data.AvatarImageEncoder
import com.example.data.PresetAvatar
import com.example.data.UserProfile
import com.example.data.WeeklyLoginCalendar
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

class PlayerExtrasTest {

    private val utc: TimeZone = TimeZone.getTimeZone("UTC")

    private fun utcMillis(year: Int, monthOneBased: Int, day: Int): Long =
        Calendar.getInstance(utc).apply {
            clear()
            set(year, monthOneBased - 1, day, 12, 0, 0)
        }.timeInMillis

    @Test
    fun weeklyLoginCalendarMapsMondayToSundayAndRollsOverOnMonday() {
        val mon = utcMillis(2026, 12, 21) // Monday
        val wed = utcMillis(2026, 12, 23) // Wednesday
        val sun = utcMillis(2026, 12, 27) // Sunday
        val nextMon = utcMillis(2026, 12, 28) // Next Monday

        assertEquals(0, WeeklyLoginCalendar.dayIndexMonToSun(mon, utc))
        assertEquals(2, WeeklyLoginCalendar.dayIndexMonToSun(wed, utc))
        assertEquals(6, WeeklyLoginCalendar.dayIndexMonToSun(sun, utc))
        assertEquals(0, WeeklyLoginCalendar.dayIndexMonToSun(nextMon, utc))

        val week1 = WeeklyLoginCalendar.weekIdFor(mon, utc)
        assertEquals(20261221L, week1)
        assertEquals(week1, WeeklyLoginCalendar.weekIdFor(wed, utc))
        assertEquals(week1, WeeklyLoginCalendar.weekIdFor(sun, utc))
        assertEquals(20261228L, WeeklyLoginCalendar.weekIdFor(nextMon, utc))

        assertEquals(setOf(0, 2), WeeklyLoginCalendar.effectiveClaimedDays(week1, listOf(0L, 2L), week1))
        assertEquals(emptySet<Int>(), WeeklyLoginCalendar.effectiveClaimedDays(week1, listOf(0L, 2L, 6L), 20261228L))

        assertEquals(150L, WeeklyLoginCalendar.rewardForDay(0))
        assertEquals(1_000L, WeeklyLoginCalendar.rewardForDay(6))
    }

    @Test
    fun achievementsEvaluateUnlockClaimAndMakeoverProperly() {
        val profile = UserProfile(
            userId = "u1",
            wins = 3L,
            gamesPlayed = 10L,
            captures = 6L,
            rating = 1120L,
            totalCoinsEarned = 5200L,
            loginStreakDays = 3L,
            avatarId = PresetAvatar.ROYAL_MONARCH.id,
            avatarFrame = AvatarFrame.ROYAL_EMERALD.id,
            claimedAchievements = listOf("first_win"),
        )
        val evaluated = AchievementCatalog.evaluate(profile).associateBy { it.def.id }

        assertTrue(evaluated.getValue("first_win").isClaimed)
        assertFalse(evaluated.getValue("first_win").canClaim)
        assertTrue(evaluated.getValue("seasoned_player").canClaim)
        assertTrue(evaluated.getValue("sharp_shooter").canClaim)
        assertTrue(evaluated.getValue("elo_climber").canClaim)
        assertTrue(evaluated.getValue("royal_fortune").canClaim)
        assertTrue(evaluated.getValue("daily_devotee").canClaim)
        assertTrue(evaluated.getValue("style_icon").canClaim)
        assertFalse(evaluated.getValue("rising_star").isUnlocked)
        assertFalse(evaluated.getValue("weekly_monarch").isUnlocked)
    }

    @Test
    fun avatarFrameUnlockRulesAndSafeDecoderWork() {
        assertTrue(AvatarFrame.CLASSIC_GOLD.isUnlocked(0, 0, 0, 0))
        assertTrue(AvatarFrame.ROYAL_EMERALD.isUnlocked(0, 0, 0, 0))
        assertFalse(AvatarFrame.IMPERIAL_CROWN.isUnlocked(wins = 2, claimedAchievementsCount = 2, loginStreakDays = 0, totalCoinsEarned = 0))
        assertTrue(AvatarFrame.IMPERIAL_CROWN.isUnlocked(wins = 3, claimedAchievementsCount = 0, loginStreakDays = 0, totalCoinsEarned = 0))
        assertFalse(AvatarFrame.OBSIDIAN_DIAMOND.isUnlocked(wins = 10, claimedAchievementsCount = 5, loginStreakDays = 6, totalCoinsEarned = 4999))
        assertTrue(AvatarFrame.OBSIDIAN_DIAMOND.isUnlocked(wins = 0, claimedAchievementsCount = 0, loginStreakDays = 7, totalCoinsEarned = 0))
        assertTrue(AvatarFrame.OBSIDIAN_DIAMOND.isUnlocked(wins = 0, claimedAchievementsCount = 0, loginStreakDays = 0, totalCoinsEarned = 5000))

        assertEquals(PresetAvatar.INITIAL, PresetAvatar.fromId("unknown_id"))
        assertEquals(AvatarFrame.CLASSIC_GOLD, AvatarFrame.fromId("unknown_frame"))
        assertNull(AvatarImageEncoder.decodeDataUriBytes("https://evil.example/a.png"))
        assertNull(AvatarImageEncoder.decodeDataUriBytes("data:image/jpeg;base64," + "A".repeat(33_000)))
    }
}
