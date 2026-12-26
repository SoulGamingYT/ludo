package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MonetizationOn
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.Whatshot
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.EconomyConfig
import com.example.ui.theme.BurnishedGold
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.IvoryText
import com.example.ui.theme.LudoEmerald
import com.example.ui.theme.MutedIvory
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.WalnutSurfaceElevated
import com.example.ui.theme.WalnutSurfaceHigh
import java.text.NumberFormat
import java.util.Locale

fun formatCoins(amount: Long): String =
    NumberFormat.getNumberInstance(Locale.US).format(amount.coerceAtLeast(0L))

@Composable
fun WalletDialog(
    balance: Long,
    totalEarned: Long,
    economy: EconomyConfig,
    todayDailyReward: Long,
    canClaimDaily: Boolean,
    isClaiming: Boolean,
    statusMessage: String?,
    onClaimDaily: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = WalnutSurfaceElevated,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Rounded.MonetizationOn, contentDescription = null, tint = ChampagneGold)
                Text("Gold Coin Wallet", color = ChampagneGold, style = MaterialTheme.typography.titleLarge)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                // Hero Balance Card
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = WalnutSurfaceHigh,
                    border = BorderStroke(1.5.dp, BurnishedGold.copy(alpha = 0.6f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column {
                            Text("Current Balance", style = MaterialTheme.typography.labelMedium, color = MutedIvory)
                            Text(
                                text = formatCoins(balance),
                                style = MaterialTheme.typography.displaySmall,
                                color = ChampagneGold,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = "Lifetime earned: ${formatCoins(totalEarned)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MutedIvory,
                            )
                        }
                        Surface(
                            shape = CircleShape,
                            color = BurnishedGold.copy(alpha = 0.16f),
                            border = BorderStroke(1.dp, ChampagneGold),
                            modifier = Modifier.size(54.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    Icons.Rounded.MonetizationOn,
                                    contentDescription = "Gold Coins",
                                    tint = ChampagneGold,
                                    modifier = Modifier.size(30.dp),
                                )
                            }
                        }
                    }
                }

                // Daily Bonus Button
                Button(
                    onClick = onClaimDaily,
                    enabled = canClaimDaily && !isClaiming,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (canClaimDaily) BurnishedGold else WalnutSurfaceHigh,
                        contentColor = if (canClaimDaily) ObsidianBg else MutedIvory,
                        disabledContainerColor = WalnutSurfaceHigh,
                        disabledContentColor = MutedIvory,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("claim_daily_bonus_button"),
                ) {
                    if (isClaiming) {
                        CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(18.dp), color = ObsidianBg)
                    } else {
                        Icon(
                            imageVector = if (canClaimDaily) Icons.Rounded.CardGiftcard else Icons.Rounded.CheckCircle,
                            contentDescription = null,
                            tint = if (canClaimDaily) ObsidianBg else LudoEmerald,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (canClaimDaily) {
                                "Claim Daily Login (+${formatCoins(todayDailyReward)})"
                            } else {
                                "Daily Reward Claimed Today"
                            },
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }

                if (!statusMessage.isNullOrBlank()) {
                    Text(
                        text = statusMessage,
                        style = MaterialTheme.typography.labelMedium,
                        color = LudoEmerald,
                    )
                }

                // Live Economy Reward Rates
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = WalnutSurfaceHigh,
                    border = BorderStroke(1.dp, GlassBorder),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text("Match Rewards & Rules", style = MaterialTheme.typography.labelLarge, color = ChampagneGold)
                        RewardRateRow(Icons.Rounded.EmojiEvents, "Win Staked Match", "+${formatCoins(economy.winRewardCoins)} + Pot")
                        RewardRateRow(Icons.Rounded.Whatshot, "Per Capture (Staked Match)", "+${formatCoins(economy.captureRewardCoins)}")
                        RewardRateRow(Icons.Rounded.SportsEsports, "Finish Staked Match", "+${formatCoins(economy.participationRewardCoins)}")
                        HorizontalDivider(color = GlassBorder.copy(alpha = 0.6f))
                        Row(
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(Icons.Rounded.Lock, contentDescription = null, tint = MutedIvory, modifier = Modifier.size(14.dp).padding(top = 2.dp))
                            Text(
                                text = "Only staked public tables award Gold Coins. Free tables, private rooms, and CPU/local matches give no coin rewards.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MutedIvory,
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Done", color = ChampagneGold)
            }
        },
    )
}

@Composable
private fun RewardRateRow(icon: ImageVector, label: String, amount: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(icon, contentDescription = null, tint = ChampagneGold, modifier = Modifier.size(16.dp))
            Text(label, style = MaterialTheme.typography.bodySmall, color = MutedIvory)
        }
        Text(amount, style = MaterialTheme.typography.labelLarge, color = ChampagneGold, fontWeight = FontWeight.Bold)
    }
}
