package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.MonetizationOn
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.DailyRewardDay
import com.example.data.UserProfile
import com.example.data.WeeklyLoginCalendar
import com.example.ui.theme.BurnishedGold
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.IvoryText
import com.example.ui.theme.LudoEmerald
import com.example.ui.theme.MutedIvory
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.VelvetSurface
import com.example.ui.theme.WalnutSurfaceElevated
import com.example.ui.theme.WalnutSurfaceHigh

/** Dedicated 7-day Monday-to-Sunday daily login rewards modal with escalating Gold Coins and Sunday Jackpot. */
@Composable
fun DailyLoginRewardsDialog(
    profile: UserProfile?,
    canClaimToday: Boolean,
    isClaiming: Boolean,
    statusMessage: String?,
    onClaimToday: () -> Unit,
    onDismiss: () -> Unit,
    remoteDailyRewards: List<Long> = emptyList(),
) {
    val now = remember { System.currentTimeMillis() }
    val currentWeekId = remember(now) { WeeklyLoginCalendar.weekIdFor(now) }
    val todayIndex = remember(now) { WeeklyLoginCalendar.dayIndexMonToSun(now) }
    val effectiveDays = remember(remoteDailyRewards) { WeeklyLoginCalendar.daysWithOverrides(remoteDailyRewards) }
    val claimedDays = remember(profile?.weeklyRewardWeekId, profile?.weeklyClaimedDays, currentWeekId) {
        WeeklyLoginCalendar.effectiveClaimedDays(
            storedWeekId = profile?.weeklyRewardWeekId ?: 0L,
            storedClaimedDays = profile?.weeklyClaimedDays.orEmpty(),
            currentWeekId = currentWeekId,
        )
    }
    val streak = profile?.loginStreakDays ?: 0L
    val todayReward = effectiveDays.getOrNull(todayIndex)?.rewardCoins ?: WeeklyLoginCalendar.rewardForDay(todayIndex)
    val weekTotalClaimed = claimedDays.size

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(ObsidianBg.copy(alpha = 0.88f))
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(16.dp),
            contentAlignment = Alignment.Center,
        ) {
            Surface(
                shape = RoundedCornerShape(26.dp),
                color = VelvetSurface,
                border = BorderStroke(1.5.dp, BurnishedGold.copy(alpha = 0.72f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 560.dp),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    // Header
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = BurnishedGold.copy(alpha = 0.16f),
                            border = BorderStroke(1.dp, ChampagneGold),
                            modifier = Modifier.size(44.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.CalendarMonth,
                                    contentDescription = "Daily Login Rewards",
                                    tint = ChampagneGold,
                                    modifier = Modifier.size(24.dp),
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Daily Login Rewards",
                                style = MaterialTheme.typography.titleLarge,
                                color = ChampagneGold,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = "Monday to Sunday · $weekTotalClaimed/7 claimed this week",
                                style = MaterialTheme.typography.labelSmall,
                                color = MutedIvory,
                            )
                        }
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.testTag("daily_rewards_close_button"),
                        ) {
                            Icon(Icons.Rounded.Close, contentDescription = "Close", tint = IvoryText)
                        }
                    }

                    // Streak Banner
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = WalnutSurfaceElevated,
                        border = BorderStroke(1.dp, BurnishedGold.copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.LocalFireDepartment,
                                    contentDescription = "Login Streak",
                                    tint = if (streak > 0L) ChampagneGold else MutedIvory,
                                    modifier = Modifier.size(22.dp),
                                )
                                Column {
                                    Text(
                                        text = if (streak > 0L) "$streak-Day Login Streak" else "Start Your Streak Today",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = IvoryText,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    Text(
                                        text = "Resets every Monday · Sunday pays ${formatCoins(effectiveDays[6].rewardCoins)} Coins!",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MutedIvory,
                                    )
                                }
                            }
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = BurnishedGold.copy(alpha = 0.16f),
                                border = BorderStroke(1.dp, ChampagneGold.copy(alpha = 0.55f)),
                            ) {
                                Text(
                                    text = WeeklyLoginCalendar.DAYS[todayIndex].shortName,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = ChampagneGold,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                )
                            }
                        }
                    }

                    // Mon - Sat Grid (2 rows of 3)
                    val weekDays = effectiveDays.take(6)
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        weekDays.chunked(3).forEach { rowDays ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                rowDays.forEach { day ->
                                    DayRewardTile(
                                        day = day,
                                        isClaimed = day.dayIndex in claimedDays,
                                        isToday = day.dayIndex == todayIndex,
                                        isPast = day.dayIndex < todayIndex,
                                        canClaim = canClaimToday && day.dayIndex == todayIndex,
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                            }
                        }
                    }

                    // Sunday Jackpot Card
                    SundayJackpotCard(
                        day = effectiveDays[6],
                        isClaimed = 6 in claimedDays,
                        isToday = todayIndex == 6,
                        canClaim = canClaimToday && todayIndex == 6,
                    )

                    if (!statusMessage.isNullOrBlank()) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = LudoEmerald.copy(alpha = 0.16f),
                            border = BorderStroke(1.dp, LudoEmerald.copy(alpha = 0.6f)),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = statusMessage,
                                style = MaterialTheme.typography.labelMedium,
                                color = LudoEmerald,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                textAlign = TextAlign.Center,
                            )
                        }
                    }

                    // Claim Today CTA
                    Button(
                        onClick = onClaimToday,
                        enabled = canClaimToday && !isClaiming,
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (canClaimToday) BurnishedGold else WalnutSurfaceHigh,
                            contentColor = if (canClaimToday) ObsidianBg else MutedIvory,
                            disabledContainerColor = WalnutSurfaceHigh,
                            disabledContentColor = MutedIvory,
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .testTag("claim_daily_login_button"),
                    ) {
                        if (isClaiming) {
                            CircularProgressIndicator(
                                strokeWidth = 2.5.dp,
                                color = ObsidianBg,
                                modifier = Modifier.size(20.dp),
                            )
                        } else {
                            Icon(
                                imageVector = if (canClaimToday) Icons.Rounded.CardGiftcard else Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = if (canClaimToday) ObsidianBg else LudoEmerald,
                                modifier = Modifier.size(20.dp),
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (canClaimToday) {
                                    "Claim ${WeeklyLoginCalendar.DAYS[todayIndex].fullName} (+${formatCoins(todayReward)})"
                                } else {
                                    "Claimed Today · Back Tomorrow"
                                },
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DayRewardTile(
    day: DailyRewardDay,
    isClaimed: Boolean,
    isToday: Boolean,
    isPast: Boolean,
    canClaim: Boolean,
    modifier: Modifier = Modifier,
) {
    val bgColor = when {
        isClaimed -> LudoEmerald.copy(alpha = 0.14f)
        canClaim -> BurnishedGold.copy(alpha = 0.22f)
        isToday -> BurnishedGold.copy(alpha = 0.14f)
        isPast -> WalnutSurfaceElevated.copy(alpha = 0.55f)
        else -> WalnutSurfaceElevated
    }
    val borderColor = when {
        isClaimed -> LudoEmerald.copy(alpha = 0.72f)
        canClaim -> ChampagneGold
        isToday -> BurnishedGold.copy(alpha = 0.7f)
        else -> GlassBorder
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = bgColor,
        border = BorderStroke(if (canClaim) 2.dp else 1.dp, borderColor),
        modifier = modifier.height(106.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = if (isToday) "TODAY" else day.shortName,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = when {
                    isClaimed -> LudoEmerald
                    isToday -> ChampagneGold
                    isPast -> MutedIvory.copy(alpha = 0.6f)
                    else -> MutedIvory
                },
            )
            when {
                isClaimed -> Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = "${day.fullName} claimed",
                    tint = LudoEmerald,
                    modifier = Modifier.size(28.dp),
                )
                isPast -> Icon(
                    imageVector = Icons.Rounded.Schedule,
                    contentDescription = "${day.fullName} missed",
                    tint = MutedIvory.copy(alpha = 0.5f),
                    modifier = Modifier.size(26.dp),
                )
                else -> Icon(
                    imageVector = Icons.Rounded.MonetizationOn,
                    contentDescription = "${day.rewardCoins} Gold Coins",
                    tint = if (isToday) ChampagneGold else BurnishedGold.copy(alpha = 0.85f),
                    modifier = Modifier.size(28.dp),
                )
            }
            Text(
                text = "+${formatCoins(day.rewardCoins)}",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = when {
                    isClaimed -> LudoEmerald
                    isPast -> MutedIvory.copy(alpha = 0.6f)
                    else -> ChampagneGold
                },
            )
        }
    }
}

@Composable
private fun SundayJackpotCard(
    day: DailyRewardDay,
    isClaimed: Boolean,
    isToday: Boolean,
    canClaim: Boolean,
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = Color.Transparent,
        border = BorderStroke(
            width = if (canClaim || isToday) 2.dp else 1.5.dp,
            color = if (isClaimed) LudoEmerald else ChampagneGold,
        ),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.horizontalGradient(
                        if (isClaimed) {
                            listOf(LudoEmerald.copy(alpha = 0.24f), WalnutSurfaceHigh)
                        } else {
                            listOf(BurnishedGold.copy(alpha = 0.26f), WalnutSurfaceHigh, BurnishedGold.copy(alpha = 0.16f))
                        },
                    ),
                )
                .padding(horizontal = 16.dp, vertical = 14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Surface(
                        shape = CircleShape,
                        color = if (isClaimed) LudoEmerald.copy(alpha = 0.24f) else BurnishedGold.copy(alpha = 0.24f),
                        border = BorderStroke(1.dp, if (isClaimed) LudoEmerald else ChampagneGold),
                        modifier = Modifier.size(46.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (isClaimed) Icons.Rounded.CheckCircle else Icons.Rounded.WorkspacePremium,
                                contentDescription = "Sunday Jackpot",
                                tint = if (isClaimed) LudoEmerald else ChampagneGold,
                                modifier = Modifier.size(26.dp),
                            )
                        }
                    }
                    Column {
                        Text(
                            text = if (isToday) "SUNDAY JACKPOT · TODAY" else "SUNDAY JACKPOT",
                            style = MaterialTheme.typography.labelLarge,
                            color = if (isClaimed) LudoEmerald else ChampagneGold,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = if (isClaimed) "Weekly grand bonus collected!" else "Grand weekly login treasure",
                            style = MaterialTheme.typography.labelSmall,
                            color = MutedIvory,
                        )
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(Icons.Rounded.MonetizationOn, contentDescription = null, tint = ChampagneGold, modifier = Modifier.size(20.dp))
                    Text(
                        text = "+${formatCoins(day.rewardCoins)}",
                        style = MaterialTheme.typography.titleMedium,
                        color = ChampagneGold,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
    }
}
