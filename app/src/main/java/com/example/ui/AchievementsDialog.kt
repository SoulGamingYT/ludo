package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MilitaryTech
import androidx.compose.material.icons.rounded.MonetizationOn
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Whatshot
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.AchievementCatalog
import com.example.data.AchievementCategory
import com.example.data.AchievementProgress
import com.example.data.UserProfile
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

private enum class AchievementFilter(val label: String) {
    ALL("All"),
    CLAIMABLE("Claimable"),
    CLAIMED("Completed"),
    LOCKED("In Progress"),
}

/** Luxury dark-walnut Achievements modal with live progress tracking and one-time Gold Coin rewards. */
@Composable
fun AchievementsDialog(
    profile: UserProfile?,
    claimingAchievementId: String?,
    statusMessage: String?,
    onClaim: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var filter by remember { mutableStateOf(AchievementFilter.ALL) }
    val allItems = remember(profile) { AchievementCatalog.evaluate(profile) }
    val unlockedCount = remember(allItems) { allItems.count { it.isUnlocked } }
    val claimableCount = remember(allItems) { allItems.count { it.canClaim } }
    val filtered = remember(allItems, filter) {
        when (filter) {
            AchievementFilter.ALL -> allItems.sortedByDescending { it.canClaim }
            AchievementFilter.CLAIMABLE -> allItems.filter { it.canClaim }
            AchievementFilter.CLAIMED -> allItems.filter { it.isClaimed }
            AchievementFilter.LOCKED -> allItems.filter { !it.isUnlocked }
        }
    }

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
                border = BorderStroke(1.5.dp, BurnishedGold.copy(alpha = 0.65f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 580.dp)
                    .height(660.dp),
            ) {
                Column(modifier = Modifier.fillMaxSize()) {
                    // Header
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 18.dp, end = 8.dp, top = 14.dp, bottom = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = BurnishedGold.copy(alpha = 0.16f),
                            border = BorderStroke(1.dp, ChampagneGold),
                            modifier = Modifier.size(42.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.MilitaryTech,
                                    contentDescription = "Achievements",
                                    tint = ChampagneGold,
                                    modifier = Modifier.size(24.dp),
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Royal Achievements",
                                style = MaterialTheme.typography.titleLarge,
                                color = ChampagneGold,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = "$unlockedCount/${allItems.size} unlocked" +
                                    if (claimableCount > 0) " · $claimableCount ready to claim" else "",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (claimableCount > 0) LudoEmerald else MutedIvory,
                            )
                        }
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.testTag("achievements_close_button"),
                        ) {
                            Icon(Icons.Rounded.Close, contentDescription = "Close", tint = IvoryText)
                        }
                    }

                    // Overall progress bar
                    LinearProgressIndicator(
                        progress = { if (allItems.isEmpty()) 0f else unlockedCount.toFloat() / allItems.size.toFloat() },
                        color = ChampagneGold,
                        trackColor = WalnutSurfaceHigh,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp)
                            .height(7.dp)
                            .clip(RoundedCornerShape(50)),
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    // Filter Chips
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        AchievementFilter.entries.forEach { item ->
                            val selected = filter == item
                            val badge = if (item == AchievementFilter.CLAIMABLE && claimableCount > 0) " ($claimableCount)" else ""
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = if (selected) BurnishedGold else WalnutSurfaceHigh,
                                border = BorderStroke(1.dp, if (selected) ChampagneGold else GlassBorder),
                                modifier = Modifier
                                    .height(48.dp)
                                    .clickable { filter = item }
                                    .testTag("achievements_filter_${item.name.lowercase()}"),
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier.padding(horizontal = 14.dp),
                                ) {
                                    Text(
                                        text = "${item.label}$badge",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (selected) ObsidianBg else IvoryText,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    )
                                }
                            }
                        }
                    }

                    if (!statusMessage.isNullOrBlank()) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = LudoEmerald.copy(alpha = 0.16f),
                            border = BorderStroke(1.dp, LudoEmerald.copy(alpha = 0.6f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 8.dp),
                        ) {
                            Text(
                                text = statusMessage,
                                style = MaterialTheme.typography.labelMedium,
                                color = LudoEmerald,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            )
                        }
                    }

                    if (filtered.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(24.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "Nothing in this filter yet. Keep playing online matches!",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MutedIvory,
                            )
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            items(filtered, key = { it.def.id }) { item ->
                                AchievementRow(
                                    item = item,
                                    isClaiming = claimingAchievementId == item.def.id,
                                    onClaim = { onClaim(item.def.id) },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AchievementRow(
    item: AchievementProgress,
    isClaiming: Boolean,
    onClaim: () -> Unit,
) {
    val icon = when (item.def.category) {
        AchievementCategory.MATCHES -> Icons.Rounded.EmojiEvents
        AchievementCategory.COMBAT -> Icons.Rounded.Whatshot
        AchievementCategory.FORTUNE -> Icons.Rounded.Star
        AchievementCategory.LOYALTY -> Icons.Rounded.AutoAwesome
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = when {
            item.canClaim -> BurnishedGold.copy(alpha = 0.14f)
            item.isClaimed -> LudoEmerald.copy(alpha = 0.10f)
            else -> WalnutSurfaceElevated
        },
        border = BorderStroke(
            width = if (item.canClaim) 1.5.dp else 1.dp,
            color = when {
                item.canClaim -> ChampagneGold
                item.isClaimed -> LudoEmerald.copy(alpha = 0.55f)
                else -> GlassBorder
            },
        ),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Surface(
                shape = CircleShape,
                color = when {
                    item.isClaimed -> LudoEmerald.copy(alpha = 0.2f)
                    item.isUnlocked -> BurnishedGold.copy(alpha = 0.22f)
                    else -> WalnutSurfaceHigh
                },
                border = BorderStroke(
                    1.dp,
                    when {
                        item.isClaimed -> LudoEmerald
                        item.isUnlocked -> ChampagneGold
                        else -> GlassBorder
                    },
                ),
                modifier = Modifier.size(44.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = if (item.isClaimed) Icons.Rounded.CheckCircle else if (item.isUnlocked) icon else Icons.Rounded.Lock,
                        contentDescription = item.def.title,
                        tint = when {
                            item.isClaimed -> LudoEmerald
                            item.isUnlocked -> ChampagneGold
                            else -> MutedIvory
                        },
                        modifier = Modifier.size(22.dp),
                    )
                }
            }

            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = item.def.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = IvoryText,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = item.def.description,
                    style = MaterialTheme.typography.labelSmall,
                    color = MutedIvory,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    LinearProgressIndicator(
                        progress = { item.fraction },
                        color = if (item.isClaimed) LudoEmerald else ChampagneGold,
                        trackColor = WalnutSurfaceHigh,
                        modifier = Modifier
                            .weight(1f)
                            .height(6.dp)
                            .clip(RoundedCornerShape(50)),
                    )
                    Text(
                        text = "${formatCoins(item.current)}/${formatCoins(item.def.target)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MutedIvory,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }

            // Reward / Claim button
            if (item.canClaim) {
                Button(
                    onClick = onClaim,
                    enabled = !isClaiming,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = BurnishedGold,
                        contentColor = ObsidianBg,
                    ),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("claim_achievement_${item.def.id}"),
                ) {
                    if (isClaiming) {
                        CircularProgressIndicator(strokeWidth = 2.dp, color = ObsidianBg, modifier = Modifier.size(16.dp))
                    } else {
                        Text(
                            text = "Claim\n+${formatCoins(item.def.rewardCoins)}",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            } else {
                Column(horizontalAlignment = Alignment.End) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        Icon(
                            imageVector = if (item.isClaimed) Icons.Rounded.CheckCircle else Icons.Rounded.MonetizationOn,
                            contentDescription = null,
                            tint = if (item.isClaimed) LudoEmerald else ChampagneGold,
                            modifier = Modifier.size(15.dp),
                        )
                        Text(
                            text = if (item.isClaimed) "Done" else "+${formatCoins(item.def.rewardCoins)}",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (item.isClaimed) LudoEmerald else ChampagneGold,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
        }
    }
}
