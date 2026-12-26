package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material.icons.rounded.Casino
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MonetizationOn
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.BoardThemeSpec
import com.example.data.DiceThemeSpec
import com.example.data.ThemeCatalog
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

/** Luxury board & dice theme boutique supporting built-in and remote-manifest themes bought with Gold Coins. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ThemesShopDialog(
    balance: Long,
    boards: List<BoardThemeSpec>,
    diceList: List<DiceThemeSpec>,
    equippedBoardId: String,
    equippedDiceId: String,
    ownedBoardIds: Set<String>,
    ownedDiceIds: Set<String>,
    purchasingThemeId: String?,
    statusMessage: String?,
    onBuyOrEquipBoard: (BoardThemeSpec) -> Unit,
    onBuyOrEquipDice: (DiceThemeSpec) -> Unit,
    onDismiss: () -> Unit,
) {
    var selectedTab by remember { mutableIntStateOf(0) }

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
                    .widthIn(max = 560.dp)
                    .fillMaxHeight(0.88f),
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
                            modifier = Modifier.size(44.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.Palette,
                                    contentDescription = "Themes Boutique",
                                    tint = ChampagneGold,
                                    modifier = Modifier.size(22.dp),
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Board & Dice Themes",
                                style = MaterialTheme.typography.titleLarge,
                                color = ChampagneGold,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = "Apply live to your 3D parlor table",
                                style = MaterialTheme.typography.labelSmall,
                                color = MutedIvory,
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = WalnutSurfaceHigh,
                            border = BorderStroke(1.dp, BurnishedGold.copy(alpha = 0.65f)),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.MonetizationOn,
                                    contentDescription = "Gold Coins",
                                    tint = ChampagneGold,
                                    modifier = Modifier.size(16.dp),
                                )
                                Text(
                                    text = formatCoins(balance),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = ChampagneGold,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.testTag("themes_shop_close_button"),
                        ) {
                            Icon(Icons.Rounded.Close, contentDescription = "Close", tint = IvoryText)
                        }
                    }

                    if (!statusMessage.isNullOrBlank()) {
                        val isError = statusMessage.contains("need", ignoreCase = true) ||
                            statusMessage.contains("could not", ignoreCase = true) ||
                            statusMessage.contains("insufficient", ignoreCase = true)
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (isError) BurnishedGold.copy(alpha = 0.16f) else LudoEmerald.copy(alpha = 0.16f),
                            border = BorderStroke(1.dp, if (isError) ChampagneGold else LudoEmerald),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 4.dp),
                        ) {
                            Text(
                                text = statusMessage,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (isError) ChampagneGold else LudoEmerald,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            )
                        }
                    }

                    PrimaryTabRow(
                        selectedTabIndex = selectedTab,
                        containerColor = VelvetSurface,
                        contentColor = ChampagneGold,
                    ) {
                        Tab(
                            selected = selectedTab == 0,
                            onClick = { selectedTab = 0 },
                            modifier = Modifier.testTag("themes_tab_boards"),
                            text = {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Icon(Icons.Rounded.GridView, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Text("Boards (${boards.size})")
                                }
                            },
                        )
                        Tab(
                            selected = selectedTab == 1,
                            onClick = { selectedTab = 1 },
                            modifier = Modifier.testTag("themes_tab_dice"),
                            text = {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Icon(Icons.Rounded.Casino, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Text("Dice (${diceList.size})")
                                }
                            },
                        )
                    }

                    LazyColumn(
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        if (selectedTab == 0) {
                            items(boards, key = { "board_${it.id}" }) { theme ->
                                val owned = theme.isFree || theme.id in ownedBoardIds
                                val equipped = theme.id == equippedBoardId
                                BoardThemeCard(
                                    theme = theme,
                                    balance = balance,
                                    owned = owned,
                                    equipped = equipped,
                                    busy = purchasingThemeId == "board_${theme.id}",
                                    onAction = { onBuyOrEquipBoard(theme) },
                                )
                            }
                        } else {
                            items(diceList, key = { "dice_${it.id}" }) { theme ->
                                val owned = theme.isFree || theme.id in ownedDiceIds
                                val equipped = theme.id == equippedDiceId
                                DiceThemeCard(
                                    theme = theme,
                                    balance = balance,
                                    owned = owned,
                                    equipped = equipped,
                                    busy = purchasingThemeId == "dice_${theme.id}",
                                    onAction = { onBuyOrEquipDice(theme) },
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
private fun BoardThemeCard(
    theme: BoardThemeSpec,
    balance: Long,
    owned: Boolean,
    equipped: Boolean,
    busy: Boolean,
    onAction: () -> Unit,
) {
    val canAfford = owned || balance >= theme.priceCoins
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = WalnutSurfaceElevated,
        border = BorderStroke(
            width = if (equipped) 2.dp else 1.dp,
            color = if (equipped) ChampagneGold else GlassBorder,
        ),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            MiniBoardSwatch(theme = theme, modifier = Modifier.size(64.dp))
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = theme.name,
                        style = MaterialTheme.typography.titleSmall,
                        color = IvoryText,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (theme.isRemote) {
                        RemoteBadge()
                    }
                }
                Text(
                    text = theme.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MutedIvory,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ThemeStatusLabel(owned = owned, equipped = equipped, priceCoins = theme.priceCoins)
                    ThemeActionButton(
                        owned = owned,
                        equipped = equipped,
                        priceCoins = theme.priceCoins,
                        canAfford = canAfford,
                        busy = busy,
                        tag = "board_theme_btn_${theme.id}",
                        onClick = onAction,
                    )
                }
            }
        }
    }
}

@Composable
private fun DiceThemeCard(
    theme: DiceThemeSpec,
    balance: Long,
    owned: Boolean,
    equipped: Boolean,
    busy: Boolean,
    onAction: () -> Unit,
) {
    val canAfford = owned || balance >= theme.priceCoins
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = WalnutSurfaceElevated,
        border = BorderStroke(
            width = if (equipped) 2.dp else 1.dp,
            color = if (equipped) ChampagneGold else GlassBorder,
        ),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            MiniDiceSwatch(theme = theme, modifier = Modifier.size(64.dp))
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = theme.name,
                        style = MaterialTheme.typography.titleSmall,
                        color = IvoryText,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (theme.isRemote) {
                        RemoteBadge()
                    }
                }
                Text(
                    text = theme.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MutedIvory,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ThemeStatusLabel(owned = owned, equipped = equipped, priceCoins = theme.priceCoins)
                    ThemeActionButton(
                        owned = owned,
                        equipped = equipped,
                        priceCoins = theme.priceCoins,
                        canAfford = canAfford,
                        busy = busy,
                        tag = "dice_theme_btn_${theme.id}",
                        onClick = onAction,
                    )
                }
            }
        }
    }
}

@Composable
private fun RemoteBadge() {
    Surface(
        shape = RoundedCornerShape(50),
        color = LudoEmerald.copy(alpha = 0.2f),
        border = BorderStroke(1.dp, LudoEmerald.copy(alpha = 0.7f)),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Icon(Icons.Rounded.CloudDownload, contentDescription = null, tint = LudoEmerald, modifier = Modifier.size(11.dp))
            Text("NEW", style = MaterialTheme.typography.labelSmall, color = LudoEmerald, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun ThemeStatusLabel(owned: Boolean, equipped: Boolean, priceCoins: Long) {
    val (label, color) = when {
        equipped -> "ACTIVE" to LudoEmerald
        owned -> "UNLOCKED" to ChampagneGold
        else -> "${formatCoins(priceCoins)} Coins" to MutedIvory
    }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Icon(
            imageVector = when {
                equipped -> Icons.Rounded.CheckCircle
                owned -> Icons.Rounded.Palette
                else -> Icons.Rounded.Lock
            },
            contentDescription = null,
            tint = color,
            modifier = Modifier.size(14.dp),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = color,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

@Composable
private fun ThemeActionButton(
    owned: Boolean,
    equipped: Boolean,
    priceCoins: Long,
    canAfford: Boolean,
    busy: Boolean,
    tag: String,
    onClick: () -> Unit,
) {
    Button(
        onClick = onClick,
        enabled = !equipped && !busy,
        shape = RoundedCornerShape(12.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = when {
                equipped -> WalnutSurfaceHigh
                owned -> ChampagneGold
                canAfford -> BurnishedGold
                else -> WalnutSurfaceHigh
            },
            contentColor = when {
                equipped -> LudoEmerald
                owned -> ObsidianBg
                canAfford -> ObsidianBg
                else -> MutedIvory
            },
            disabledContainerColor = WalnutSurfaceHigh,
            disabledContentColor = LudoEmerald,
        ),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
        modifier = Modifier
            .height(48.dp)
            .testTag(tag),
    ) {
        if (busy) {
            CircularProgressIndicator(strokeWidth = 2.dp, color = ObsidianBg, modifier = Modifier.size(18.dp))
        } else {
            Text(
                text = when {
                    equipped -> "Equipped"
                    owned -> "Equip"
                    else -> "Buy · ${formatCoins(priceCoins)}"
                },
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

@Composable
private fun MiniBoardSwatch(theme: BoardThemeSpec, modifier: Modifier = Modifier) {
    val bg = remember(theme.tableFeltHex) { Color(ThemeCatalog.parseColorSafe(theme.tableFeltHex, 0xFF1C4A38.toInt())) }
    val surface = remember(theme.parchmentHex) { Color(ThemeCatalog.parseColorSafe(theme.parchmentHex, 0xFFF6EFE0.toInt())) }
    val gold = remember(theme.trimGoldHex) { Color(ThemeCatalog.parseColorSafe(theme.trimGoldHex, 0xFFE6B84C.toInt())) }
    val red = remember(theme.redHex) { Color(ThemeCatalog.parseColorSafe(theme.redHex, 0xFFC62A36.toInt())) }
    val green = remember(theme.greenHex) { Color(ThemeCatalog.parseColorSafe(theme.greenHex, 0xFF1E9452.toInt())) }
    val yellow = remember(theme.yellowHex) { Color(ThemeCatalog.parseColorSafe(theme.yellowHex, 0xFFDA9812.toInt())) }
    val blue = remember(theme.blueHex) { Color(ThemeCatalog.parseColorSafe(theme.blueHex, 0xFF246CE0.toInt())) }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = bg,
        border = BorderStroke(1.5.dp, gold),
        modifier = modifier,
    ) {
        Canvas(modifier = Modifier.fillMaxSize().padding(6.dp)) {
            val w = size.width
            val h = size.height
            drawRoundRect(surface, cornerRadius = CornerRadius(6f, 6f))
            val yard = w * 0.36f
            drawRoundRect(red, Offset.Zero, Size(yard, yard), CornerRadius(5f, 5f))
            drawRoundRect(green, Offset(w - yard, 0f), Size(yard, yard), CornerRadius(5f, 5f))
            drawRoundRect(blue, Offset(0f, h - yard), Size(yard, yard), CornerRadius(5f, 5f))
            drawRoundRect(yellow, Offset(w - yard, h - yard), Size(yard, yard), CornerRadius(5f, 5f))
            drawCircle(gold, radius = w * 0.14f, center = Offset(w / 2f, h / 2f))
            drawRoundRect(gold, cornerRadius = CornerRadius(6f, 6f), style = Stroke(width = 2.5f))
        }
    }
}

@Composable
private fun MiniDiceSwatch(theme: DiceThemeSpec, modifier: Modifier = Modifier) {
    val light = remember(theme.faceLightHex) { Color(ThemeCatalog.parseColorSafe(theme.faceLightHex, 0xFFFFFCF4.toInt())) }
    val dark = remember(theme.faceDarkHex) { Color(ThemeCatalog.parseColorSafe(theme.faceDarkHex, 0xFFE4D9C6.toInt())) }
    val edge = remember(theme.edgeHex) { Color(ThemeCatalog.parseColorSafe(theme.edgeHex, 0xFFBEA880.toInt())) }
    val pip = remember(theme.pipPrimaryHex) { Color(ThemeCatalog.parseColorSafe(theme.pipPrimaryHex, 0xFF201C24.toInt())) }
    val pipAccent = remember(theme.pipAccentHex) { Color(ThemeCatalog.parseColorSafe(theme.pipAccentHex, 0xFFC62A36.toInt())) }
    val rim = remember(theme.pipRimHex) { Color(ThemeCatalog.parseColorSafe(theme.pipRimHex, 0xFFE6B84C.toInt())) }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = dark,
        border = BorderStroke(1.5.dp, edge),
        modifier = modifier,
    ) {
        Canvas(modifier = Modifier.fillMaxSize().padding(6.dp)) {
            val w = size.width
            val h = size.height
            drawRoundRect(light, cornerRadius = CornerRadius(12f, 12f))
            drawRoundRect(edge, cornerRadius = CornerRadius(12f, 12f), style = Stroke(width = 3f))
            val r = w * 0.095f
            val pts = listOf(
                Offset(w * 0.28f, h * 0.28f) to pip,
                Offset(w * 0.72f, h * 0.28f) to pip,
                Offset(w * 0.50f, h * 0.50f) to pipAccent,
                Offset(w * 0.28f, h * 0.72f) to pip,
                Offset(w * 0.72f, h * 0.72f) to pip,
            )
            pts.forEach { (center, col) ->
                drawCircle(rim, radius = r + 2f, center = center)
                drawCircle(col, radius = r, center = center)
            }
        }
    }
}
