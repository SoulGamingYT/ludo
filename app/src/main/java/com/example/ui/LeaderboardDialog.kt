package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.MonetizationOn
import androidx.compose.material.icons.rounded.MilitaryTech
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.LeaderboardEntry
import com.example.data.UiState
import com.example.game3d.CharacterLook
import com.example.game3d.CharacterPalettes
import com.example.ui.theme.BurnishedGold
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.IvoryText
import com.example.ui.theme.MutedIvory
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.VelvetSurface
import com.example.ui.theme.WalnutSurfaceElevated
import com.example.ui.theme.WalnutSurfaceHigh

private enum class LeaderboardMetric(val label: String) {
    COINS("Coins"),
    WINS("Wins"),
    ELO("ELO"),
    KILLS("Kills"),
}

/** Luxury dark-walnut & gold leaderboard modal backed by email-free public /leaderboard docs. */
@Composable
fun LeaderboardDialog(
    leaderboardState: UiState<List<LeaderboardEntry>>,
    currentUserId: String,
    onDismiss: () -> Unit,
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    val metric = LeaderboardMetric.entries[selectedTab]

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(ObsidianBg.copy(alpha = 0.86f))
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
                    .height(640.dp),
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
                            modifier = Modifier.size(40.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.EmojiEvents,
                                    contentDescription = "Leaderboard Trophy",
                                    tint = ChampagneGold,
                                    modifier = Modifier.size(22.dp),
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Royal Leaderboard",
                                style = MaterialTheme.typography.titleLarge,
                                color = ChampagneGold,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = "Top players across Gold Coins, Wins, ELO & Kills",
                                style = MaterialTheme.typography.labelSmall,
                                color = MutedIvory,
                            )
                        }
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.testTag("leaderboard_close_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Close Leaderboard",
                                tint = IvoryText,
                            )
                        }
                    }

                    // Metric Tabs
                    TabRow(
                        selectedTabIndex = selectedTab,
                        containerColor = WalnutSurfaceElevated,
                        contentColor = ChampagneGold,
                        indicator = { tabPositions ->
                            TabRowDefaults.SecondaryIndicator(
                                modifier = Modifier.tabIndicatorOffset(tabPositions[selectedTab]),
                                color = ChampagneGold,
                            )
                        },
                    ) {
                        LeaderboardMetric.entries.forEachIndexed { index, item ->
                            Tab(
                                selected = selectedTab == index,
                                onClick = { selectedTab = index },
                                modifier = Modifier.testTag("leaderboard_tab_${item.label.lowercase()}"),
                                text = {
                                    Text(
                                        text = item.label,
                                        color = if (selectedTab == index) ChampagneGold else MutedIvory,
                                        fontWeight = if (selectedTab == index) FontWeight.Bold else FontWeight.Medium,
                                        maxLines = 1,
                                    )
                                },
                            )
                        }
                    }

                    // Ranked List
                    when (leaderboardState) {
                        is UiState.Loading -> {
                            Box(
                                modifier = Modifier.fillMaxSize(),
                                contentAlignment = Alignment.Center,
                            ) {
                                CircularProgressIndicator(color = BurnishedGold, strokeWidth = 2.5.dp)
                            }
                        }

                        is UiState.Error -> {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(24.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = leaderboardState.message,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MutedIvory,
                                )
                            }
                        }

                        is UiState.Success -> {
                            val sorted = remember(leaderboardState.data, metric) {
                                when (metric) {
                                    LeaderboardMetric.COINS -> leaderboardState.data.sortedWith(
                                        compareByDescending<LeaderboardEntry> { it.coins }.thenByDescending { it.wins },
                                    )
                                    LeaderboardMetric.WINS -> leaderboardState.data.sortedWith(
                                        compareByDescending<LeaderboardEntry> { it.wins }.thenByDescending { it.rating },
                                    )
                                    LeaderboardMetric.ELO -> leaderboardState.data.sortedWith(
                                        compareByDescending<LeaderboardEntry> { it.rating }.thenByDescending { it.wins },
                                    )
                                    LeaderboardMetric.KILLS -> leaderboardState.data.sortedWith(
                                        compareByDescending<LeaderboardEntry> { it.captures }.thenByDescending { it.wins },
                                    )
                                }
                            }

                            if (sorted.isEmpty()) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(24.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = "No ranked players yet. Play a match to claim the #1 throne!",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MutedIvory,
                                    )
                                }
                            } else {
                                LazyColumn(
                                    modifier = Modifier.fillMaxSize(),
                                    contentPadding = PaddingValues(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    itemsIndexed(sorted, key = { _, entry -> entry.userId.ifBlank { entry.id } }) { index, entry ->
                                        LeaderboardRow(
                                            rank = index + 1,
                                            entry = entry,
                                            metric = metric,
                                            isCurrentUser = entry.userId == currentUserId,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LeaderboardRow(
    rank: Int,
    entry: LeaderboardEntry,
    metric: LeaderboardMetric,
    isCurrentUser: Boolean,
) {
    val rankColor = when (rank) {
        1 -> Color(0xFFFFD54F) // Gold
        2 -> Color(0xFFD7DEE8) // Silver
        3 -> Color(0xFFD99A6C) // Bronze
        else -> WalnutSurfaceHigh
    }
    val look = remember(entry.characterLook) { CharacterLook.decode(entry.characterLook, fallbackSeat = 0) }
    val avatarColor = CharacterPalettes.OUTFIT_COLORS[look.normalized().outfitIndex]
    val winRate = if (entry.gamesPlayed > 0L) {
        ((entry.wins * 100L) / entry.gamesPlayed).coerceIn(0L, 100L)
    } else {
        0L
    }

    val metricValue = when (metric) {
        LeaderboardMetric.COINS -> formatCoins(entry.coins)
        LeaderboardMetric.WINS -> "${entry.wins}"
        LeaderboardMetric.ELO -> "${entry.rating}"
        LeaderboardMetric.KILLS -> "${entry.captures}"
    }
    val metricIcon = when (metric) {
        LeaderboardMetric.COINS -> Icons.Rounded.MonetizationOn
        LeaderboardMetric.WINS -> Icons.Rounded.EmojiEvents
        LeaderboardMetric.ELO -> Icons.Rounded.Star
        LeaderboardMetric.KILLS -> Icons.Rounded.MilitaryTech
    }
    val metricLabel = when (metric) {
        LeaderboardMetric.COINS -> "coins"
        LeaderboardMetric.WINS -> "wins"
        LeaderboardMetric.ELO -> "ELO"
        LeaderboardMetric.KILLS -> "kills"
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (isCurrentUser) BurnishedGold.copy(alpha = 0.14f) else WalnutSurfaceElevated,
        border = BorderStroke(
            width = if (isCurrentUser || rank == 1) 1.5.dp else 1.dp,
            color = when {
                isCurrentUser -> ChampagneGold
                rank == 1 -> Color(0xFFFFD54F).copy(alpha = 0.7f)
                else -> GlassBorder
            },
        ),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Rank Badge
            Surface(
                shape = CircleShape,
                color = rankColor,
                modifier = Modifier.size(32.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = "$rank",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = if (rank in 1..3) ObsidianBg else IvoryText,
                    )
                }
            }
            Spacer(modifier = Modifier.width(10.dp))

            // Character Avatar
            Surface(
                shape = CircleShape,
                color = avatarColor,
                border = BorderStroke(1.dp, if (isCurrentUser) ChampagneGold else GlassBorder),
                modifier = Modifier.size(40.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = entry.displayName.firstOrNull()?.uppercase() ?: "P",
                        style = MaterialTheme.typography.titleMedium,
                        color = IvoryText,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
            Spacer(modifier = Modifier.width(10.dp))

            // Name & Sub-stats
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = entry.displayName.ifBlank { "Player" },
                        style = MaterialTheme.typography.titleSmall,
                        color = IvoryText,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (isCurrentUser) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = BurnishedGold,
                        ) {
                            Text(
                                text = "YOU",
                                style = MaterialTheme.typography.labelSmall,
                                color = ObsidianBg,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp),
                            )
                        }
                    }
                }
                Text(
                    text = "${entry.title.ifBlank { "Royal Strategist" }} · ${entry.wins}/${entry.gamesPlayed} W (${winRate}%)",
                    style = MaterialTheme.typography.labelSmall,
                    color = MutedIvory,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(modifier = Modifier.width(8.dp))

            // Metric Highlight
            Column(horizontalAlignment = Alignment.End) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(
                        imageVector = metricIcon,
                        contentDescription = null,
                        tint = ChampagneGold,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = metricValue,
                        style = MaterialTheme.typography.titleMedium,
                        color = ChampagneGold,
                        fontWeight = FontWeight.Bold,
                    )
                }
                Text(
                    text = metricLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = MutedIvory,
                )
            }
        }
    }
}
