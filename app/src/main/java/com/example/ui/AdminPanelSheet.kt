package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.MonetizationOn
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.AdminConfig
import com.example.data.EconomyConfig
import com.example.data.LudoMatch
import com.example.data.UiState
import com.example.data.UserProfile
import com.example.game3d.GameRules
import com.example.ui.theme.BurnishedGold
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.ErrorCrimson
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.IvoryText
import com.example.ui.theme.LudoEmerald
import com.example.ui.theme.MutedIvory
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.VelvetSurface
import com.example.ui.theme.WalnutSurfaceElevated
import com.example.ui.theme.WalnutSurfaceHigh

@Composable
fun AdminPanelDialog(
    usersState: UiState<List<UserProfile>>,
    matchesState: UiState<List<LudoMatch>>,
    economy: EconomyConfig,
    onUpdateUser: (targetUid: String, coins: Long, rating: Long, title: String, onDone: (Result<Unit>) -> Unit) -> Unit,
    onDeleteMatch: (matchId: String, onDone: (Result<Unit>) -> Unit) -> Unit,
    onSaveEconomy: (EconomyConfig, onDone: (Result<Unit>) -> Unit) -> Unit,
    onDismiss: () -> Unit,
) {
    var activeTab by remember { mutableIntStateOf(0) }
    var feedback by remember { mutableStateOf<String?>(null) }
    var editingUser by remember { mutableStateOf<UserProfile?>(null) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(ObsidianBg.copy(alpha = 0.96f))
                .windowInsetsPadding(WindowInsets.safeDrawing),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 680.dp)
                    .padding(horizontal = 16.dp, vertical = 10.dp),
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.AdminPanelSettings, contentDescription = null, tint = ChampagneGold, modifier = Modifier.size(28.dp))
                        Column {
                            Text("Admin Console", style = MaterialTheme.typography.headlineSmall, color = ChampagneGold)
                            Text(AdminConfig.ADMIN_EMAIL, style = MaterialTheme.typography.labelSmall, color = MutedIvory)
                        }
                    }
                    IconButton(onClick = onDismiss, modifier = Modifier.testTag("admin_close_button")) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close Admin Console", tint = IvoryText)
                    }
                }

                if (!feedback.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = LudoEmerald.copy(alpha = 0.16f),
                        border = BorderStroke(1.dp, LudoEmerald.copy(alpha = 0.6f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = feedback.orEmpty(),
                            style = MaterialTheme.typography.labelMedium,
                            color = LudoEmerald,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                TabRow(
                    selectedTabIndex = activeTab,
                    containerColor = VelvetSurface,
                    contentColor = ChampagneGold,
                    indicator = { positions ->
                        if (activeTab in positions.indices) {
                            TabRowDefaults.SecondaryIndicator(
                                modifier = Modifier.tabIndicatorOffset(positions[activeTab]),
                                color = BurnishedGold,
                            )
                        }
                    },
                ) {
                    Tab(selected = activeTab == 0, onClick = { activeTab = 0 }, text = { Text("Players") })
                    Tab(selected = activeTab == 1, onClick = { activeTab = 1 }, text = { Text("Tables") })
                    Tab(selected = activeTab == 2, onClick = { activeTab = 2 }, text = { Text("Economy") })
                }

                Spacer(modifier = Modifier.height(10.dp))

                when (activeTab) {
                    0 -> AdminPlayersTab(
                        usersState = usersState,
                        onEditUser = { editingUser = it },
                        onQuickGrant = { user, delta ->
                            onUpdateUser(user.id.ifBlank { user.userId }, (user.coins + delta).coerceAtLeast(0L), user.rating, user.title) { res ->
                                feedback = if (res.isSuccess) {
                                    "Updated ${user.displayName} (${if (delta >= 0) "+" else ""}${formatCoins(delta)} coins)."
                                } else {
                                    res.exceptionOrNull()?.message ?: "Update failed."
                                }
                            }
                        },
                    )
                    1 -> AdminTablesTab(
                        matchesState = matchesState,
                        onDeleteMatch = { match ->
                            onDeleteMatch(match.id) { res ->
                                feedback = if (res.isSuccess) {
                                    "Deleted room ${match.roomCode}."
                                } else {
                                    res.exceptionOrNull()?.message ?: "Could not delete room."
                                }
                            }
                        },
                    )
                    2 -> AdminEconomyTab(
                        economy = economy,
                        onSave = { updated ->
                            onSaveEconomy(updated) { res ->
                                feedback = if (res.isSuccess) {
                                    "Economy settings saved live!"
                                } else {
                                    res.exceptionOrNull()?.message ?: "Save failed."
                                }
                            }
                        },
                    )
                }
            }
        }
    }

    val target = editingUser
    if (target != null) {
        AdminEditPlayerDialog(
            user = target,
            onDismiss = { editingUser = null },
            onSave = { coins, rating, title ->
                val uid = target.id.ifBlank { target.userId }
                onUpdateUser(uid, coins, rating, title) { res ->
                    feedback = if (res.isSuccess) {
                        "Saved ${target.displayName}: ${formatCoins(coins)} coins · $rating ELO"
                    } else {
                        res.exceptionOrNull()?.message ?: "Update failed."
                    }
                    editingUser = null
                }
            },
        )
    }
}

@Composable
private fun AdminPlayersTab(
    usersState: UiState<List<UserProfile>>,
    onEditUser: (UserProfile) -> Unit,
    onQuickGrant: (UserProfile, Long) -> Unit,
) {
    var query by remember { mutableStateOf("") }
    Column(modifier = Modifier.fillMaxSize()) {
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = MutedIvory) },
            placeholder = { Text("Search name or email…", color = MutedIvory) },
            singleLine = true,
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = BurnishedGold,
                unfocusedBorderColor = GlassBorder,
                focusedTextColor = IvoryText,
                unfocusedTextColor = IvoryText,
            ),
            modifier = Modifier.fillMaxWidth().testTag("admin_player_search"),
        )
        Spacer(modifier = Modifier.height(10.dp))

        when (usersState) {
            is UiState.Loading -> Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = BurnishedGold)
            }
            is UiState.Error -> Text(usersState.message, color = ErrorCrimson)
            is UiState.Success -> {
                val filtered = usersState.data.filter {
                    val q = query.trim()
                    q.isEmpty() || it.displayName.contains(q, ignoreCase = true) || it.email.contains(q, ignoreCase = true)
                }
                Text(
                    text = "${filtered.size} player(s) · Total Coins: ${formatCoins(filtered.sumOf { it.coins })}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MutedIvory,
                )
                Spacer(modifier = Modifier.height(6.dp))
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(bottom = 16.dp),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    items(filtered, key = { it.id.ifBlank { it.userId } }) { user ->
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = WalnutSurfaceElevated,
                            border = BorderStroke(1.dp, GlassBorder),
                            modifier = Modifier.fillMaxWidth().clickable { onEditUser(user) },
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = user.displayName,
                                            style = MaterialTheme.typography.titleMedium,
                                            color = IvoryText,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = user.email.ifBlank { user.userId.take(12) },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MutedIvory,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = "${user.title} · ${user.rating} ELO · ${user.wins}W/${user.gamesPlayed}G",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MutedIvory,
                                        )
                                    }
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Icon(Icons.Rounded.MonetizationOn, contentDescription = null, tint = ChampagneGold, modifier = Modifier.size(18.dp))
                                        Text(
                                            text = formatCoins(user.coins),
                                            style = MaterialTheme.typography.titleMedium,
                                            color = ChampagneGold,
                                            fontWeight = FontWeight.Bold,
                                        )
                                    }
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    QuickCoinChip("+500") { onQuickGrant(user, 500L) }
                                    QuickCoinChip("+5K") { onQuickGrant(user, 5000L) }
                                    QuickCoinChip("-500", isNeg = true) { onQuickGrant(user, -500L) }
                                    Spacer(modifier = Modifier.weight(1f))
                                    TextButton(onClick = { onEditUser(user) }) {
                                        Text("Edit", color = ChampagneGold)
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
private fun QuickCoinChip(label: String, isNeg: Boolean = false, onClick: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(50),
        color = if (isNeg) ErrorCrimson.copy(alpha = 0.16f) else BurnishedGold.copy(alpha = 0.16f),
        border = BorderStroke(1.dp, if (isNeg) ErrorCrimson.copy(alpha = 0.5f) else BurnishedGold.copy(alpha = 0.5f)),
        modifier = Modifier.height(48.dp).clickable(onClick = onClick),
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 12.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = if (isNeg) ErrorCrimson else ChampagneGold,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

@Composable
private fun AdminTablesTab(
    matchesState: UiState<List<LudoMatch>>,
    onDeleteMatch: (LudoMatch) -> Unit,
) {
    when (matchesState) {
        is UiState.Loading -> Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(color = BurnishedGold)
        }
        is UiState.Error -> Text(matchesState.message, color = ErrorCrimson)
        is UiState.Success -> {
            val matches = matchesState.data
            if (matches.isEmpty()) {
                Text("No active or recent tables.", color = MutedIvory, modifier = Modifier.padding(16.dp))
                return
            }
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(bottom = 16.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                items(matches, key = { it.id }) { room ->
                    val rules = GameRules.decode(room.rules)
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = WalnutSurfaceElevated,
                        border = BorderStroke(1.dp, GlassBorder),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${room.roomCode} · ${room.status.uppercase()}",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = ChampagneGold,
                                )
                                Text(
                                    text = "${rules.mode.label} · ${room.memberUids.size}/${room.maxPlayers} · Fee: ${if (room.entryFee > 0) formatCoins(room.entryFee) else "Free"}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MutedIvory,
                                )
                                Text(
                                    text = "Host: ${room.seatNames.firstOrNull().orEmpty()}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = IvoryText,
                                )
                            }
                            IconButton(onClick = { onDeleteMatch(room) }) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete room", tint = ErrorCrimson)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AdminEconomyTab(
    economy: EconomyConfig,
    onSave: (EconomyConfig) -> Unit,
) {
    var startingCoins by remember(economy) { mutableStateOf(economy.startingCoins.toString()) }
    var dailyBonus by remember(economy) { mutableStateOf(economy.dailyBonusCoins.toString()) }
    var winReward by remember(economy) { mutableStateOf(economy.winRewardCoins.toString()) }
    var captureReward by remember(economy) { mutableStateOf(economy.captureRewardCoins.toString()) }
    var participation by remember(economy) { mutableStateOf(economy.participationRewardCoins.toString()) }
    var banner by remember(economy) { mutableStateOf(economy.maintenanceBanner) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        EconomyNumberField("Starting Coins (max 5,000)", startingCoins) { startingCoins = it }
        EconomyNumberField("Daily Login Bonus", dailyBonus) { dailyBonus = it }
        EconomyNumberField("Match Win Reward", winReward) { winReward = it }
        EconomyNumberField("Pawn Capture Bonus", captureReward) { captureReward = it }
        EconomyNumberField("Match Finish Reward", participation) { participation = it }

        OutlinedTextField(
            value = banner,
            onValueChange = { if (it.length <= 120) banner = it },
            label = { Text("Global Lobby Announcement Banner (optional)") },
            singleLine = false,
            maxLines = 2,
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = BurnishedGold,
                unfocusedBorderColor = GlassBorder,
                focusedTextColor = IvoryText,
                unfocusedTextColor = IvoryText,
            ),
            modifier = Modifier.fillMaxWidth().testTag("admin_banner_input"),
        )

        Spacer(modifier = Modifier.height(6.dp))

        Button(
            onClick = {
                onSave(
                    EconomyConfig(
                        startingCoins = (startingCoins.toLongOrNull() ?: economy.startingCoins).coerceIn(0L, 5000L),
                        dailyBonusCoins = (dailyBonus.toLongOrNull() ?: economy.dailyBonusCoins).coerceIn(0L, 50000L),
                        winRewardCoins = (winReward.toLongOrNull() ?: economy.winRewardCoins).coerceIn(0L, 50000L),
                        captureRewardCoins = (captureReward.toLongOrNull() ?: economy.captureRewardCoins).coerceIn(0L, 10000L),
                        participationRewardCoins = (participation.toLongOrNull() ?: economy.participationRewardCoins).coerceIn(0L, 10000L),
                        maintenanceBanner = banner.trim().take(120),
                    ),
                )
            },
            colors = ButtonDefaults.buttonColors(containerColor = BurnishedGold, contentColor = ObsidianBg),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth().height(52.dp).testTag("admin_save_economy_button"),
        ) {
            Text("Save Live Economy Settings", fontWeight = FontWeight.Bold)
        }
        Spacer(modifier = Modifier.height(16.dp))
    }
}

@Composable
private fun EconomyNumberField(label: String, value: String, onValueChange: (String) -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = { raw -> onValueChange(raw.filter { it.isDigit() }.take(8)) },
        label = { Text(label) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = BurnishedGold,
            unfocusedBorderColor = GlassBorder,
            focusedTextColor = IvoryText,
            unfocusedTextColor = IvoryText,
        ),
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun AdminEditPlayerDialog(
    user: UserProfile,
    onDismiss: () -> Unit,
    onSave: (coins: Long, rating: Long, title: String) -> Unit,
) {
    var coinsText by remember(user) { mutableStateOf(user.coins.toString()) }
    var ratingText by remember(user) { mutableStateOf(user.rating.toString()) }
    var titleText by remember(user) { mutableStateOf(user.title) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = WalnutSurfaceElevated,
        title = { Text("Manage ${user.displayName}", color = ChampagneGold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(user.email.ifBlank { user.userId }, style = MaterialTheme.typography.labelSmall, color = MutedIvory)
                EconomyNumberField("Gold Coins", coinsText) { coinsText = it }
                EconomyNumberField("ELO Rating (0-10000)", ratingText) { ratingText = it }
                OutlinedTextField(
                    value = titleText,
                    onValueChange = { if (it.length <= 32) titleText = it },
                    label = { Text("Player Title") },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = BurnishedGold,
                        unfocusedBorderColor = GlassBorder,
                        focusedTextColor = IvoryText,
                        unfocusedTextColor = IvoryText,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedButton(
                        onClick = {
                            val cur = coinsText.toLongOrNull() ?: 0L
                            coinsText = (cur + 10000L).toString()
                        },
                        modifier = Modifier.weight(1f),
                    ) { Text("+10K", color = ChampagneGold) }
                    OutlinedButton(
                        onClick = {
                            val cur = coinsText.toLongOrNull() ?: 0L
                            coinsText = (cur + 50000L).toString()
                        },
                        modifier = Modifier.weight(1f),
                    ) { Text("+50K", color = ChampagneGold) }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        (coinsText.toLongOrNull() ?: user.coins).coerceIn(0L, 100_000_000L),
                        (ratingText.toLongOrNull() ?: user.rating).coerceIn(0L, 10_000L),
                        titleText,
                    )
                },
                colors = ButtonDefaults.buttonColors(containerColor = BurnishedGold, contentColor = ObsidianBg),
            ) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = MutedIvory) }
        },
    )
}
