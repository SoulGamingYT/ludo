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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AddCircleOutline
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.MilitaryTech
import androidx.compose.material.icons.rounded.MonetizationOn
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.SmartToy
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Tune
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
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.R
import com.example.content.ContentSyncState
import com.example.content.RemoteContentConfig
import com.example.content.RemoteContentManifest
import com.example.data.AchievementCatalog
import com.example.data.BoardThemeSpec
import com.example.data.DiceThemeSpec
import com.example.data.EconomyConfig
import com.example.data.LeaderboardEntry
import com.example.data.LudoMatch
import com.example.data.ThemeCatalog
import com.example.data.UiState
import com.example.data.UserProfile
import com.example.data.WeeklyLoginCalendar
import com.example.game3d.CharacterLook
import com.example.game3d.GameMode
import com.example.game3d.GameRules
import com.example.ui.theme.BurnishedGold
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.IvoryText
import com.example.ui.theme.LudoEmerald
import com.example.ui.theme.LudoSapphire
import com.example.ui.theme.MutedIvory
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.VelvetSurface
import com.example.ui.theme.WalnutSurfaceElevated
import com.example.ui.theme.WalnutSurfaceHigh

@Composable
fun LobbyScreen(
    currentUserId: String,
    displayName: String,
    playerTitle: String,
    playerBio: String,
    characterLook: CharacterLook,
    avatarId: String,
    avatarFrame: String,
    customAvatarData: String,
    profileState: UiState<UserProfile?>,
    openLobbiesState: UiState<List<LudoMatch>>,
    leaderboardState: UiState<List<LeaderboardEntry>>,
    economyConfig: EconomyConfig,
    isAdmin: Boolean,
    adminUsersState: UiState<List<UserProfile>>,
    adminMatchesState: UiState<List<LudoMatch>>,
    canClaimDaily: Boolean,
    isClaimingDaily: Boolean,
    walletStatusMessage: String?,
    dailyRewardStatus: String?,
    claimingAchievementId: String?,
    achievementStatus: String?,
    preferredPlayerCount: Int,
    selectedEntryFee: Long,
    selectedRules: GameRules,
    isBusy: Boolean,
    errorMessage: String?,
    onSelectPlayerCount: (Int) -> Unit,
    onSelectEntryFee: (Long) -> Unit,
    onSetRules: (GameRules) -> Unit,
    onQuickMatch: () -> Unit,
    onCreatePrivateRoom: (GameRules, Long) -> Unit,
    onJoinByCode: (String) -> Unit,
    onStartLocalMatch: (humans: Int, total: Int, rules: GameRules) -> Unit,
    onSaveProfile: (
        name: String,
        title: String,
        bio: String,
        look: CharacterLook,
        avatarId: String,
        avatarFrame: String,
        customAvatarData: String,
        onDone: (Result<Unit>) -> Unit,
    ) -> Unit,
    onClaimDailyBonus: () -> Unit,
    onClearWalletStatus: () -> Unit,
    onClearDailyRewardStatus: () -> Unit,
    onClaimAchievement: (String) -> Unit,
    onClearAchievementStatus: () -> Unit,
    onAdminUpdateUser: (targetUid: String, coins: Long, rating: Long, title: String, onDone: (Result<Unit>) -> Unit) -> Unit,
    onAdminDeleteMatch: (matchId: String, onDone: (Result<Unit>) -> Unit) -> Unit,
    onAdminSaveEconomy: (EconomyConfig, onDone: (Result<Unit>) -> Unit) -> Unit,
    onDismissError: () -> Unit,
    onSignOut: () -> Unit,
    remoteContentConfig: RemoteContentConfig = RemoteContentConfig(),
    remoteManifest: RemoteContentManifest = RemoteContentManifest(),
    contentSyncState: ContentSyncState = ContentSyncState.Idle,
    equippedBoardTheme: String = ThemeCatalog.DEFAULT_BOARD_ID,
    equippedDiceTheme: String = ThemeCatalog.DEFAULT_DICE_ID,
    ownedBoardThemes: Set<String> = setOf(ThemeCatalog.DEFAULT_BOARD_ID),
    ownedDiceThemes: Set<String> = setOf(ThemeCatalog.DEFAULT_DICE_ID),
    purchasingThemeId: String? = null,
    themeStatusMessage: String? = null,
    onDownloadRemoteContent: () -> Unit = {},
    onDismissContentNotification: () -> Unit = {},
    onBuyOrEquipBoardTheme: (BoardThemeSpec) -> Unit = {},
    onBuyOrEquipDiceTheme: (DiceThemeSpec) -> Unit = {},
    onClearThemeStatus: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    var showJoinDialog by remember { mutableStateOf(false) }
    var showLocalDialog by remember { mutableStateOf(false) }
    var showProfileSheet by remember { mutableStateOf(false) }
    var showRulesDialog by remember { mutableStateOf(false) }
    var showHostRulesDialog by remember { mutableStateOf(false) }
    var showWalletDialog by remember { mutableStateOf(false) }
    var showAdminDialog by remember { mutableStateOf(false) }
    var showLeaderboardDialog by remember { mutableStateOf(false) }
    var showDailyRewardsDialog by remember { mutableStateOf(false) }
    var showAchievementsDialog by remember { mutableStateOf(false) }
    var showThemesShopDialog by remember { mutableStateOf(false) }

    val profile = (profileState as? UiState.Success)?.data
    val rating = profile?.rating ?: 1000L
    val wins = profile?.wins ?: 0L
    val coins = profile?.coins ?: 1000L
    val totalEarned = profile?.totalCoinsEarned ?: 0L
    val mergedBoards = remember(remoteManifest.boardThemes) {
        ThemeCatalog.mergeBoards(remoteManifest.boardThemes)
    }
    val mergedDice = remember(remoteManifest.diceThemes) {
        ThemeCatalog.mergeDice(remoteManifest.diceThemes)
    }
    val claimableAchievements = remember(profile) {
        AchievementCatalog.evaluate(profile).count { it.canClaim }
    }
    val todayRewardAmount = remember(remoteManifest.dailyRewardCoins) {
        WeeklyLoginCalendar.rewardForDay(
            WeeklyLoginCalendar.dayIndexMonToSun(),
            remoteManifest.dailyRewardCoins,
        )
    }

    Box(modifier = modifier.fillMaxSize()) {
        // Subtle gradient veil allowing live orbiting 3D board to shine right through the top half!
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0f to ObsidianBg.copy(alpha = 0.72f),
                        0.28f to ObsidianBg.copy(alpha = 0.14f),
                        0.50f to ObsidianBg.copy(alpha = 0.56f),
                        0.72f to ObsidianBg.copy(alpha = 0.90f),
                        1f to ObsidianBg.copy(alpha = 0.98f),
                    ),
                ),
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .widthIn(max = 600.dp)
                .align(Alignment.Center)
                .padding(horizontal = 16.dp),
        ) {
            // Compact Top Player Header
            Spacer(modifier = Modifier.height(8.dp))
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = VelvetSurface.copy(alpha = 0.84f),
                border = BorderStroke(1.dp, GlassBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { showProfileSheet = true }
                    .testTag("edit_profile_button"),
            ) {
                Row(
                    modifier = Modifier.padding(start = 12.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    FramedAvatar(
                        displayName = displayName,
                        characterLook = characterLook,
                        avatarId = avatarId,
                        avatarFrame = avatarFrame,
                        customAvatarData = customAvatarData,
                        size = 48.dp,
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = displayName,
                            style = MaterialTheme.typography.titleMedium,
                            color = IvoryText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Star,
                                contentDescription = null,
                                tint = ChampagneGold,
                                modifier = Modifier.size(13.dp),
                            )
                            Text(
                                text = "${playerTitle.ifBlank { "Player" }} · $rating ELO · $wins Wins",
                                style = MaterialTheme.typography.labelMedium,
                                color = MutedIvory,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    if (isAdmin) {
                        IconButton(
                            onClick = { showAdminDialog = true },
                            modifier = Modifier.testTag("open_admin_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AdminPanelSettings,
                                contentDescription = "Open Admin Console",
                                tint = ChampagneGold,
                            )
                        }
                    }
                    IconButton(
                        onClick = { showProfileSheet = true },
                        modifier = Modifier.testTag("edit_profile_icon_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Edit,
                            contentDescription = "Edit profile and character",
                            tint = ChampagneGold,
                        )
                    }
                    IconButton(
                        onClick = onSignOut,
                        modifier = Modifier.testTag("sign_out_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Logout,
                            contentDescription = stringResource(R.string.sign_out),
                            tint = MutedIvory,
                        )
                    }
                }
            }

            // Quick Action Pill Strip: Coins | Daily (Mon-Sun) | Achievements | Ranks
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = VelvetSurface.copy(alpha = 0.88f),
                    border = BorderStroke(1.dp, BurnishedGold.copy(alpha = 0.65f)),
                    modifier = Modifier
                        .height(48.dp)
                        .clickable {
                            onClearWalletStatus()
                            showWalletDialog = true
                        }
                        .testTag("open_wallet_button"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 13.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MonetizationOn,
                            contentDescription = "Gold Coins",
                            tint = ChampagneGold,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = formatCoins(coins),
                            style = MaterialTheme.typography.labelLarge,
                            color = ChampagneGold,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(50),
                    color = VelvetSurface.copy(alpha = 0.88f),
                    border = BorderStroke(1.dp, if (canClaimDaily) LudoEmerald else BurnishedGold.copy(alpha = 0.65f)),
                    modifier = Modifier
                        .height(48.dp)
                        .clickable {
                            onClearDailyRewardStatus()
                            showDailyRewardsDialog = true
                        }
                        .testTag("open_daily_rewards_button"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 13.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CalendarMonth,
                            contentDescription = "Daily Login Rewards",
                            tint = if (canClaimDaily) LudoEmerald else ChampagneGold,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = "Daily",
                            style = MaterialTheme.typography.labelLarge,
                            color = if (canClaimDaily) LudoEmerald else ChampagneGold,
                            fontWeight = FontWeight.Bold,
                        )
                        if (canClaimDaily) {
                            Surface(shape = CircleShape, color = LudoEmerald, modifier = Modifier.size(8.dp)) {}
                        }
                    }
                }
                Surface(
                    shape = RoundedCornerShape(50),
                    color = VelvetSurface.copy(alpha = 0.88f),
                    border = BorderStroke(1.dp, if (claimableAchievements > 0) LudoEmerald else BurnishedGold.copy(alpha = 0.65f)),
                    modifier = Modifier
                        .height(48.dp)
                        .clickable {
                            onClearAchievementStatus()
                            showAchievementsDialog = true
                        }
                        .testTag("open_achievements_button"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 13.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MilitaryTech,
                            contentDescription = "Achievements",
                            tint = ChampagneGold,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = "Goals",
                            style = MaterialTheme.typography.labelLarge,
                            color = ChampagneGold,
                            fontWeight = FontWeight.Bold,
                        )
                        if (claimableAchievements > 0) {
                            Surface(shape = CircleShape, color = LudoEmerald) {
                                Text(
                                    text = "$claimableAchievements",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ObsidianBg,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp),
                                )
                            }
                        }
                    }
                }
                Surface(
                    shape = RoundedCornerShape(50),
                    color = VelvetSurface.copy(alpha = 0.88f),
                    border = BorderStroke(1.dp, BurnishedGold.copy(alpha = 0.65f)),
                    modifier = Modifier
                        .height(48.dp)
                        .clickable { showLeaderboardDialog = true }
                        .testTag("open_leaderboard_button"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 13.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.EmojiEvents,
                            contentDescription = "Leaderboard",
                            tint = ChampagneGold,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = "Ranks",
                            style = MaterialTheme.typography.labelLarge,
                            color = ChampagneGold,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(50),
                    color = VelvetSurface.copy(alpha = 0.88f),
                    border = BorderStroke(1.dp, BurnishedGold.copy(alpha = 0.65f)),
                    modifier = Modifier
                        .height(48.dp)
                        .clickable {
                            onClearThemeStatus()
                            showThemesShopDialog = true
                        }
                        .testTag("open_themes_shop_button"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 13.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Palette,
                            contentDescription = "Themes Shop",
                            tint = ChampagneGold,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = "Shop",
                            style = MaterialTheme.typography.labelLarge,
                            color = ChampagneGold,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
            // Non-blocking remote content update notification, live event banner, and announcement
            if (contentSyncState !is ContentSyncState.Idle && contentSyncState !is ContentSyncState.Checking) {
                Spacer(modifier = Modifier.height(6.dp))
                ContentUpdateBanner(
                    syncState = contentSyncState,
                    onDownloadNow = onDownloadRemoteContent,
                    onDismiss = onDismissContentNotification,
                )
            }
            val activeEventTitle = if (remoteContentConfig.eventEnabled && remoteContentConfig.eventTitle.isNotBlank()) {
                remoteContentConfig.eventTitle
            } else {
                remoteManifest.eventBanners.firstOrNull()?.title.orEmpty()
            }
            val activeEventDesc = if (remoteContentConfig.eventEnabled && remoteContentConfig.eventTitle.isNotBlank()) {
                remoteContentConfig.eventDescription
            } else {
                remoteManifest.eventBanners.firstOrNull()?.description.orEmpty()
            }
            val activeEventImg = if (remoteContentConfig.eventEnabled && remoteContentConfig.eventTitle.isNotBlank()) {
                remoteContentConfig.eventImageUrl
            } else {
                remoteManifest.eventBanners.firstOrNull()?.imageUrl.orEmpty()
            }
            if (activeEventTitle.isNotBlank()) {
                Spacer(modifier = Modifier.height(6.dp))
                LiveEventBannerCard(
                    title = activeEventTitle,
                    description = activeEventDesc,
                    imageUrl = activeEventImg,
                )
            }
            val remoteAnnTitle = if (remoteContentConfig.announcementEnabled) remoteContentConfig.announcementTitle else ""
            val remoteAnnMsg = if (remoteContentConfig.announcementEnabled) remoteContentConfig.announcementMessage else ""
            val fallbackAnn = remoteManifest.announcements.firstOrNull()
            val showBannerText = economyConfig.maintenanceBanner.ifBlank {
                if (remoteAnnTitle.isNotBlank() || remoteAnnMsg.isNotBlank()) {
                    listOf(remoteAnnTitle, remoteAnnMsg).filter { it.isNotBlank() }.joinToString(" · ")
                } else {
                    fallbackAnn?.let { listOf(it.title, it.message).filter { s -> s.isNotBlank() }.joinToString(" · ") }.orEmpty()
                }
            }
            if (showBannerText.isNotBlank()) {
                Spacer(modifier = Modifier.height(6.dp))
                AnnouncementBannerCard(
                    title = "",
                    message = showBannerText,
                )
            }

            // Open showcase window letting the live 3D rotating Ludo board breathe!
            Column(
                modifier = Modifier
                    .weight(0.42f)
                    .fillMaxWidth(),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = stringResource(R.string.app_name),
                    style = MaterialTheme.typography.displayMedium,
                    color = ChampagneGold,
                )
                Text(
                    text = "v${BuildConfig.VERSION_NAME} · ${selectedRules.mode.label} · ${if (selectedRules.killRequiredForHome) "Kill for Home" else "No Kill"}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MutedIvory,
                )
            }

            // Primary Controls Panel
            Surface(
                shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp, bottomStart = 20.dp, bottomEnd = 20.dp),
                color = VelvetSurface.copy(alpha = 0.94f),
                border = BorderStroke(1.dp, GlassBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1.56f),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                ) {
                    // 2P / 3P / 4P Seat Mode Toggle
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = "Table Size",
                            style = MaterialTheme.typography.labelLarge,
                            color = MutedIvory,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            PlayerCountPill(
                                label = "2P",
                                selected = preferredPlayerCount == 2,
                                onClick = { onSelectPlayerCount(2) },
                                tag = "player_count_2",
                            )
                            PlayerCountPill(
                                label = "3P",
                                selected = preferredPlayerCount == 3,
                                onClick = { onSelectPlayerCount(3) },
                                tag = "player_count_3",
                            )
                            PlayerCountPill(
                                label = "4P",
                                selected = preferredPlayerCount == 4,
                                onClick = { onSelectPlayerCount(4) },
                                tag = "player_count_4",
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    // Game Mode Toggle (Classic / Quick) + Custom Rules Settings button
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        PlayerCountPill(
                            label = "Classic",
                            selected = selectedRules.mode == GameMode.CLASSIC,
                            onClick = {
                                onSetRules(
                                    GameRules.classicPreset().copy(
                                        safeStarsEnabled = selectedRules.safeStarsEnabled,
                                        threeSixesCancel = selectedRules.threeSixesCancel,
                                        openOnOneOrSix = selectedRules.openOnOneOrSix,
                                        stackSixRolls = selectedRules.stackSixRolls,
                                    ),
                                )
                            },
                            tag = "mode_classic_button",
                        )
                        PlayerCountPill(
                            label = "Quick",
                            selected = selectedRules.mode == GameMode.QUICK,
                            onClick = {
                                onSetRules(
                                    GameRules.quickPreset().copy(
                                        safeStarsEnabled = selectedRules.safeStarsEnabled,
                                        threeSixesCancel = selectedRules.threeSixesCancel,
                                        openOnOneOrSix = selectedRules.openOnOneOrSix,
                                        stackSixRolls = selectedRules.stackSixRolls,
                                    ),
                                )
                            },
                            tag = "mode_quick_button",
                        )
                        Spacer(modifier = Modifier.weight(1f))
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = WalnutSurfaceHigh,
                            border = BorderStroke(1.dp, BurnishedGold.copy(alpha = 0.6f)),
                            modifier = Modifier
                                .height(48.dp)
                                .clickable { showRulesDialog = true }
                                .testTag("open_rules_button"),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Tune,
                                    contentDescription = "Match Rules",
                                    tint = ChampagneGold,
                                    modifier = Modifier.size(16.dp),
                                )
                                Text("Rules", style = MaterialTheme.typography.labelLarge, color = ChampagneGold)
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    // Online Entry Stake selector (pooled reward pot across all players; NOT applied offline)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = "Online Stake",
                            style = MaterialTheme.typography.labelMedium,
                            color = MutedIvory,
                        )
                        Text(
                            text = if (selectedEntryFee > 0L) {
                                "Pot: ${formatCoins(selectedEntryFee * preferredPlayerCount)}"
                            } else {
                                "Free table"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = if (selectedEntryFee > 0L) ChampagneGold else MutedIvory,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        LudoMatch.ENTRY_FEE_OPTIONS.forEach { fee ->
                            PlayerCountPill(
                                label = if (fee == 0L) "Free" else formatCoins(fee),
                                selected = selectedEntryFee == fee,
                                onClick = { onSelectEntryFee(fee) },
                                tag = "lobby_stake_$fee",
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    // Hero Quick Match Button
                    Button(
                        onClick = onQuickMatch,
                        enabled = !isBusy,
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = BurnishedGold,
                            contentColor = ObsidianBg,
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .testTag("quick_match_button"),
                    ) {
                        if (isBusy) {
                            CircularProgressIndicator(
                                color = ObsidianBg,
                                strokeWidth = 2.5.dp,
                                modifier = Modifier.size(20.dp),
                            )
                        } else {
                            Icon(Icons.Rounded.Bolt, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            val stakeLabel = if (selectedEntryFee > 0L) " · ${formatCoins(selectedEntryFee)}" else ""
                            Text(
                                text = "${stringResource(R.string.quick_match)} · ${selectedRules.mode.label} · ${preferredPlayerCount}P$stakeLabel",
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    // Secondary actions row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        LobbyActionCard(
                            icon = Icons.Rounded.AddCircleOutline,
                            label = "Host",
                            accent = LudoEmerald,
                            onClick = { showHostRulesDialog = true },
                            modifier = Modifier.weight(1f).testTag("create_room_button"),
                        )
                        LobbyActionCard(
                            icon = Icons.Rounded.Key,
                            label = "Code",
                            accent = LudoSapphire,
                            onClick = { showJoinDialog = true },
                            modifier = Modifier.weight(1f).testTag("join_code_button"),
                        )
                        LobbyActionCard(
                            icon = Icons.Rounded.SmartToy,
                            label = "Local",
                            accent = ChampagneGold,
                            onClick = { showLocalDialog = true },
                            modifier = Modifier.weight(1f).testTag("local_match_button"),
                        )
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    // Live Open Tables List (Firestore real-time matchmaking)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Groups,
                            contentDescription = null,
                            tint = ChampagneGold,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = stringResource(R.string.online_lobbies),
                            style = MaterialTheme.typography.labelLarge,
                            color = IvoryText,
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    when (openLobbiesState) {
                        is UiState.Loading -> {
                            Box(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 18.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                CircularProgressIndicator(
                                    color = BurnishedGold,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(22.dp),
                                )
                            }
                        }

                        is UiState.Error -> {
                            Text(
                                text = openLobbiesState.message,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MutedIvory,
                                modifier = Modifier.padding(vertical = 8.dp),
                            )
                        }

                        is UiState.Success -> {
                            val lobbies = openLobbiesState.data
                            if (lobbies.isEmpty()) {
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = WalnutSurfaceElevated,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Text(
                                        text = stringResource(R.string.no_open_tables),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MutedIvory,
                                        modifier = Modifier.padding(14.dp),
                                    )
                                }
                            } else {
                                LazyColumn(
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                    contentPadding = PaddingValues(bottom = 6.dp),
                                    modifier = Modifier.fillMaxSize(),
                                ) {
                                    items(lobbies, key = { it.id }) { room ->
                                        OpenLobbyRow(
                                            match = room,
                                            onJoin = { onJoinByCode(room.id) },
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
        }
    }

    if (showJoinDialog) {
        JoinByCodeDialog(
            onDismiss = { showJoinDialog = false },
            onJoin = { code ->
                showJoinDialog = false
                onJoinByCode(code)
            },
        )
    }

    if (showLocalDialog) {
        LocalModeDialog(
            totalPlayers = preferredPlayerCount,
            rules = selectedRules,
            onEditRules = { showRulesDialog = true },
            onDismiss = { showLocalDialog = false },
            onSelect = { humans, total ->
                showLocalDialog = false
                onStartLocalMatch(humans, total, selectedRules)
            },
        )
    }

    if (showRulesDialog) {
        MatchRulesDialog(
            initialRules = selectedRules,
            title = "Match Rules & Settings",
            confirmLabel = "Save Rules",
            showEntryFee = false,
            onDismiss = { showRulesDialog = false },
            onConfirm = { newRules, _ ->
                onSetRules(newRules)
                showRulesDialog = false
            },
        )
    }

    if (showHostRulesDialog) {
        MatchRulesDialog(
            initialRules = selectedRules,
            title = "Create Private Room",
            confirmLabel = "Create Room",
            showEntryFee = false,
            initialEntryFee = 0L,
            playerCount = preferredPlayerCount,
            onDismiss = { showHostRulesDialog = false },
            onConfirm = { roomRules, _ ->
                showHostRulesDialog = false
                onCreatePrivateRoom(roomRules, 0L)
            },
        )
    }

    if (showLeaderboardDialog) {
        LeaderboardDialog(
            leaderboardState = leaderboardState,
            currentUserId = currentUserId,
            onDismiss = { showLeaderboardDialog = false },
        )
    }

    if (showWalletDialog) {
        WalletDialog(
            balance = coins,
            totalEarned = totalEarned,
            economy = economyConfig,
            todayDailyReward = todayRewardAmount,
            canClaimDaily = canClaimDaily,
            isClaiming = isClaimingDaily,
            statusMessage = walletStatusMessage,
            onClaimDaily = onClaimDailyBonus,
            onDismiss = { showWalletDialog = false },
        )
    }

    if (showDailyRewardsDialog) {
        DailyLoginRewardsDialog(
            profile = profile,
            canClaimToday = canClaimDaily,
            isClaiming = isClaimingDaily,
            statusMessage = dailyRewardStatus,
            onClaimToday = onClaimDailyBonus,
            onDismiss = { showDailyRewardsDialog = false },
            remoteDailyRewards = remoteManifest.dailyRewardCoins,
        )
    }

    if (showThemesShopDialog) {
        ThemesShopDialog(
            balance = coins,
            boards = mergedBoards,
            diceList = mergedDice,
            equippedBoardId = equippedBoardTheme,
            equippedDiceId = equippedDiceTheme,
            ownedBoardIds = ownedBoardThemes,
            ownedDiceIds = ownedDiceThemes,
            purchasingThemeId = purchasingThemeId,
            statusMessage = themeStatusMessage,
            onBuyOrEquipBoard = onBuyOrEquipBoardTheme,
            onBuyOrEquipDice = onBuyOrEquipDiceTheme,
            onDismiss = { showThemesShopDialog = false },
        )
    }

    if (showAchievementsDialog) {
        AchievementsDialog(
            profile = profile,
            claimingAchievementId = claimingAchievementId,
            statusMessage = achievementStatus,
            onClaim = onClaimAchievement,
            onDismiss = { showAchievementsDialog = false },
        )
    }

    if (showAdminDialog && isAdmin) {
        AdminPanelDialog(
            usersState = adminUsersState,
            matchesState = adminMatchesState,
            economy = economyConfig,
            onUpdateUser = onAdminUpdateUser,
            onDeleteMatch = onAdminDeleteMatch,
            onSaveEconomy = onAdminSaveEconomy,
            onDismiss = { showAdminDialog = false },
        )
    }

    if (showProfileSheet) {
        ProfileCharacterSheet(
            initialName = displayName,
            initialTitle = playerTitle,
            initialBio = playerBio,
            initialLook = characterLook,
            initialAvatarId = avatarId,
            initialAvatarFrame = avatarFrame,
            initialCustomAvatarData = customAvatarData,
            profileStats = profile,
            onSave = onSaveProfile,
            onDismiss = { showProfileSheet = false },
        )
    }

    if (errorMessage != null) {
        AlertDialog(
            onDismissRequest = onDismissError,
            containerColor = WalnutSurfaceElevated,
            title = { Text("Matchmaking Notice", color = ChampagneGold) },
            text = { Text(errorMessage, color = IvoryText) },
            confirmButton = {
                TextButton(onClick = onDismissError) {
                    Text("OK", color = BurnishedGold)
                }
            },
        )
    }
}

@Composable
private fun PlayerCountPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    tag: String,
) {
    Surface(
        shape = RoundedCornerShape(50),
        color = if (selected) BurnishedGold else WalnutSurfaceHigh,
        border = BorderStroke(1.dp, if (selected) ChampagneGold else GlassBorder),
        modifier = Modifier
            .height(48.dp)
            .clickable(onClick = onClick)
            .testTag(tag),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(horizontal = 14.dp),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = if (selected) ObsidianBg else IvoryText,
            )
        }
    }
}

@Composable
private fun LobbyActionCard(
    icon: ImageVector,
    label: String,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = WalnutSurfaceElevated,
        border = BorderStroke(1.dp, GlassBorder),
        modifier = modifier
            .height(64.dp)
            .clickable(onClick = onClick),
    ) {
        Column(
            modifier = Modifier.fillMaxSize().padding(horizontal = 6.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Icon(icon, contentDescription = label, tint = accent, modifier = Modifier.size(20.dp))
            Spacer(modifier = Modifier.height(4.dp))
            Text(label, style = MaterialTheme.typography.labelMedium, color = IvoryText)
        }
    }
}

@Composable
private fun OpenLobbyRow(
    match: LudoMatch,
    onJoin: () -> Unit,
) {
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
                    text = match.seatNames.firstOrNull().orEmpty().ifBlank { "Open Table" },
                    style = MaterialTheme.typography.titleMedium,
                    color = IvoryText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                val roomRules = GameRules.decode(match.rules)
                val feeTag = if (match.entryFee > 0L) {
                    " · ${formatCoins(match.entryFee)} (Pot ${formatCoins(match.entryFee * match.maxPlayers)})"
                } else {
                    " · Free"
                }
                Text(
                    text = "${match.roomCode} · ${roomRules.mode.label}$feeTag · ${match.memberUids.size}/${match.maxPlayers}P",
                    style = MaterialTheme.typography.labelMedium,
                    color = MutedIvory,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Button(
                onClick = onJoin,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = WalnutSurfaceHigh,
                    contentColor = ChampagneGold,
                ),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 0.dp),
                modifier = Modifier.height(48.dp),
            ) {
                Text("Join", style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@Composable
private fun JoinByCodeDialog(
    onDismiss: () -> Unit,
    onJoin: (String) -> Unit,
) {
    var code by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = WalnutSurfaceElevated,
        title = { Text("Join Private Room", color = ChampagneGold) },
        text = {
            OutlinedTextField(
                value = code,
                onValueChange = { if (it.length <= 6) code = it.uppercase() },
                label = { Text("6-Character Room Code") },
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = BurnishedGold,
                    unfocusedBorderColor = GlassBorder,
                    focusedTextColor = IvoryText,
                    unfocusedTextColor = IvoryText,
                ),
                modifier = Modifier.fillMaxWidth().testTag("room_code_input"),
            )
        },
        confirmButton = {
            Button(
                onClick = { onJoin(code) },
                enabled = code.trim().length >= 4,
                colors = ButtonDefaults.buttonColors(containerColor = BurnishedGold, contentColor = ObsidianBg),
                modifier = Modifier.testTag("confirm_join_room_button"),
            ) {
                Text("Join Table")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = MutedIvory) }
        },
    )
}

@Composable
private fun LocalModeDialog(
    totalPlayers: Int,
    rules: GameRules,
    onEditRules: () -> Unit,
    onDismiss: () -> Unit,
    onSelect: (humans: Int, total: Int) -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = WalnutSurfaceElevated,
        title = { Text("Local 3D Match", color = ChampagneGold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = WalnutSurfaceHigh,
                    border = BorderStroke(1.dp, BurnishedGold.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = onEditRules)
                        .testTag("local_edit_rules_button"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${rules.mode.label} · ${if (rules.killRequiredForHome) "Kill for Home" else "No Kill"}",
                                style = MaterialTheme.typography.labelLarge,
                                color = ChampagneGold,
                            )
                            Text(
                                text = "${if (rules.singlePawnWins) "1 Pawn Wins" else "4 Pawns Win"} · ${if (rules.stackSixRolls) "Stack 6s" else "Single Roll"}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MutedIvory,
                            )
                        }
                        Icon(Icons.Rounded.Tune, contentDescription = "Edit rules", tint = ChampagneGold)
                    }
                }
                Text(
                    text = "Offline matches are free (no Gold Coin stake).",
                    style = MaterialTheme.typography.labelSmall,
                    color = MutedIvory,
                )
                Button(
                    onClick = { onSelect(1, 4) },
                    colors = ButtonDefaults.buttonColors(containerColor = BurnishedGold, contentColor = ObsidianBg),
                    modifier = Modifier.fillMaxWidth().height(50.dp).testTag("local_vs_3_cpu_button"),
                ) {
                    Text("Solo vs 3 CPU (4P)")
                }
                OutlinedButton(
                    onClick = { onSelect(1, 3) },
                    border = BorderStroke(1.dp, BurnishedGold.copy(alpha = 0.6f)),
                    modifier = Modifier.fillMaxWidth().height(50.dp).testTag("local_vs_2_cpu_button"),
                ) {
                    Text("Solo vs 2 CPU (3P)", color = ChampagneGold)
                }
                OutlinedButton(
                    onClick = { onSelect(1, 2) },
                    border = BorderStroke(1.dp, GlassBorder),
                    modifier = Modifier.fillMaxWidth().height(50.dp).testTag("local_vs_1_cpu_button"),
                ) {
                    Text("Duel vs 1 CPU (2P)", color = IvoryText)
                }
                OutlinedButton(
                    onClick = { onSelect(totalPlayers, totalPlayers) },
                    border = BorderStroke(1.dp, GlassBorder),
                    modifier = Modifier.fillMaxWidth().height(50.dp).testTag("local_pass_play_button"),
                ) {
                    Text("Pass & Play (${totalPlayers}P)", color = IvoryText)
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Close", color = MutedIvory) }
        },
    )
}
