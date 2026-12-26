package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Casino
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MonetizationOn
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.CoinRewardSummary
import com.example.game3d.LudoGameEngine
import com.example.game3d.LudoGameState
import com.example.game3d.SeatType
import com.example.game3d.TurnPhase
import com.example.ui.theme.BurnishedGold
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.IvoryText
import com.example.ui.theme.MutedIvory
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.VelvetSurface
import com.example.ui.theme.WalnutSurfaceElevated
import com.example.ui.theme.ludoSeatColor
import com.example.ui.theme.ludoSeatSoftColor

@Composable
fun GameHudOverlay(
    state: LudoGameState,
    isOnline: Boolean,
    roomCode: String?,
    localSeat: Int,
    canAct: Boolean,
    canRollNow: Boolean,
    selectedRollIndex: Int,
    legalMovesCount: Int,
    isDiceAnimating: Boolean,
    isPawnAnimating: Boolean,
    isMuted: Boolean,
    bannerMessage: String?,
    onSelectRollIndex: (Int) -> Unit,
    onRollDice: () -> Unit,
    onQuickMove: () -> Unit,
    onResetCamera: () -> Unit,
    onToggleMute: () -> Unit,
    onLeave: () -> Unit,
    onPlayAgain: () -> Unit,
    rewardSummary: CoinRewardSummary? = null,
    playerCoins: Long? = null,
    prizePot: Long = 0L,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onLeave)
    val activeColor = ludoSeatColor(state.currentTurn)
    val targetPawns = state.rules.pawnsToWin
    // Hide the newly rolled die value until the 3D physics animation completes!
    val visiblePendingRolls = if (isDiceAnimating && state.pendingRolls.isNotEmpty()) {
        state.pendingRolls.dropLast(1)
    } else {
        state.pendingRolls
    }
    val usableIndices = if (!isDiceAnimating && canAct && visiblePendingRolls.isNotEmpty()) {
        LudoGameEngine.usableRollIndices(state, state.currentTurn).toSet()
    } else {
        emptySet()
    }
    val infiniteTransition = rememberInfiniteTransition(label = "die_spin")
    val dieSpinAngle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 650, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "die_spin_angle",
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing),
    ) {
        // Top HUD bar
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 640.dp)
                .align(Alignment.TopCenter)
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Surface(
                    shape = CircleShape,
                    color = VelvetSurface.copy(alpha = 0.84f),
                    border = BorderStroke(1.dp, GlassBorder),
                ) {
                    IconButton(
                        onClick = onLeave,
                        modifier = Modifier.testTag("game_back_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.leave_match),
                            tint = IvoryText,
                        )
                    }
                }

                // Active Turn & Mode Pill
                Surface(
                    shape = RoundedCornerShape(50),
                    color = VelvetSurface.copy(alpha = 0.90f),
                    border = BorderStroke(1.5.dp, activeColor),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = activeColor,
                            modifier = Modifier.size(12.dp),
                        ) {}
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = state.seatNames[state.currentTurn],
                                style = MaterialTheme.typography.titleMedium,
                                color = IvoryText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = when {
                                    isDiceAnimating -> "${state.rules.mode.label.uppercase()} · ROLLING…"
                                    isPawnAnimating -> "${state.rules.mode.label.uppercase()} · MOVING…"
                                    isOnline && !roomCode.isNullOrBlank() -> {
                                        "${state.rules.mode.label.uppercase()} · $roomCode"
                                    }
                                    state.seatTypes[state.currentTurn] == SeatType.BOT -> {
                                        "${state.rules.mode.label.uppercase()} · THINKING…"
                                    }
                                    canRollNow && visiblePendingRolls.isNotEmpty() -> {
                                        "ROLL AGAIN OR MOVE"
                                    }
                                    canRollNow -> "${state.rules.mode.label.uppercase()} · ROLL DIE"
                                    else -> "${state.rules.mode.label.uppercase()} · PICK PAWN"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = if (canAct) ChampagneGold else MutedIvory,
                            )
                        }
                    }
                }

                // Audio & Reset Camera cluster
                Surface(
                    shape = RoundedCornerShape(50),
                    color = VelvetSurface.copy(alpha = 0.84f),
                    border = BorderStroke(1.dp, GlassBorder),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = onToggleMute,
                            modifier = Modifier.testTag("toggle_mute_button"),
                        ) {
                            Icon(
                                imageVector = if (isMuted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
                                contentDescription = stringResource(R.string.toggle_sound),
                                tint = if (isMuted) MutedIvory else ChampagneGold,
                            )
                        }
                        IconButton(
                            onClick = onResetCamera,
                            modifier = Modifier.testTag("reset_camera_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.MyLocation,
                                contentDescription = stringResource(R.string.reset_camera),
                                tint = IvoryText,
                            )
                        }
                    }
                }
            }

            // Compact 4-player Home progress + kill-lock strip
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                for (seat in 0 until 4) {
                    if (state.seatTypes[seat] == SeatType.EMPTY) continue
                    val isActive = state.currentTurn == seat
                    val color = ludoSeatColor(seat)
                    val finished = state.finishedCount(seat)
                    val needsKill = state.rules.killRequiredForHome && state.killsFor(seat) == 0
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (isActive) ludoSeatSoftColor(seat).copy(alpha = 0.94f) else VelvetSurface.copy(alpha = 0.78f),
                        border = BorderStroke(if (isActive) 1.5.dp else 1.dp, if (isActive) color else GlassBorder),
                        modifier = Modifier.weight(1f),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = Modifier.weight(1f),
                            ) {
                                Surface(shape = CircleShape, color = color, modifier = Modifier.size(8.dp)) {}
                                Text(
                                    text = state.seatNames[seat],
                                    style = MaterialTheme.typography.labelSmall,
                                    color = IvoryText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                if (needsKill) {
                                    Icon(
                                        imageVector = Icons.Rounded.Lock,
                                        contentDescription = "Kill required to enter Home",
                                        tint = MutedIvory,
                                        modifier = Modifier.size(11.dp),
                                    )
                                }
                                Text(
                                    text = "$finished/$targetPawns",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ChampagneGold,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    }
                }
            }

            // Compact VIP Gold Balance & Prize Pot strip
            if (playerCoins != null || prizePot > 0L) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (playerCoins != null) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = VelvetSurface.copy(alpha = 0.88f),
                            border = BorderStroke(1.dp, BurnishedGold.copy(alpha = 0.55f)),
                            modifier = Modifier.testTag("hud_coins_pill"),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.MonetizationOn,
                                    contentDescription = "Your Gold Coins",
                                    tint = ChampagneGold,
                                    modifier = Modifier.size(14.dp),
                                )
                                Text(
                                    text = formatCoins(playerCoins),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ChampagneGold,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    }
                    if (playerCoins != null && prizePot > 0L) {
                        Spacer(modifier = Modifier.width(8.dp))
                    }
                    if (prizePot > 0L) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = BurnishedGold.copy(alpha = 0.22f),
                            border = BorderStroke(1.dp, ChampagneGold),
                            modifier = Modifier.testTag("hud_prize_pot_pill"),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.EmojiEvents,
                                    contentDescription = "Prize Pot",
                                    tint = ChampagneGold,
                                    modifier = Modifier.size(14.dp),
                                )
                                Text(
                                    text = "POT ${formatCoins(prizePot)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ChampagneGold,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    }
                }
            }

            // Animated event banner (shown only after dice finishes rolling!)
            AnimatedVisibility(
                visible = !isDiceAnimating && !bannerMessage.isNullOrBlank() && state.turnPhase != TurnPhase.FINISHED,
                enter = fadeIn() + slideInVertically { -it / 2 },
                exit = fadeOut() + slideOutVertically { -it / 2 },
            ) {
                Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = WalnutSurfaceElevated.copy(alpha = 0.92f),
                        border = BorderStroke(1.dp, BurnishedGold.copy(alpha = 0.65f)),
                    ) {
                        Text(
                            text = bannerMessage.orEmpty(),
                            style = MaterialTheme.typography.labelLarge,
                            color = ChampagneGold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 7.dp),
                        )
                    }
                }
            }
        }

        // Bottom Dice Picker & Action Dock
        if (state.turnPhase != TurnPhase.FINISHED) {
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = 16.dp, vertical = 14.dp)
                    .widthIn(max = 520.dp)
                    .fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                // Banked Dice Chips (hides the latest value until the 3D physics animation settles!)
                if (visiblePendingRolls.isNotEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = VelvetSurface.copy(alpha = 0.92f),
                        border = BorderStroke(1.dp, BurnishedGold.copy(alpha = 0.55f)),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = "Dice:",
                                style = MaterialTheme.typography.labelMedium,
                                color = ChampagneGold,
                            )
                            visiblePendingRolls.forEachIndexed { idx, value ->
                                val isSelected = idx == selectedRollIndex.coerceIn(0, visiblePendingRolls.lastIndex)
                                val isUsable = !canAct || idx in usableIndices
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = when {
                                        isSelected -> Color(0xFFFFF6DC)
                                        isUsable -> Color(0xFFE6DEC9)
                                        else -> WalnutSurfaceElevated.copy(alpha = 0.6f)
                                    },
                                    border = BorderStroke(
                                        width = if (isSelected) 2.5.dp else 1.dp,
                                        color = if (isSelected) BurnishedGold else GlassBorder,
                                    ),
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clickable(enabled = canAct) { onSelectRollIndex(idx) }
                                        .testTag("banked_die_chip_$idx"),
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = value.toString(),
                                            style = MaterialTheme.typography.titleLarge,
                                            fontWeight = FontWeight.Bold,
                                            color = when {
                                                !isUsable -> MutedIvory
                                                value == 1 || value == 4 -> Color(0xFFC62A36)
                                                else -> Color(0xFF1F1B24)
                                            },
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Main Roll / Move Dock
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = VelvetSurface.copy(alpha = 0.90f),
                    border = BorderStroke(1.dp, if (canAct) activeColor.copy(alpha = 0.85f) else GlassBorder),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        val shownDie = if (isDiceAnimating) {
                            0
                        } else {
                            visiblePendingRolls.getOrNull(
                                selectedRollIndex.coerceIn(0, (visiblePendingRolls.size - 1).coerceAtLeast(0)),
                            ) ?: state.lastDiceValue
                        }

                        // Tactile Dice Value Badge (never reveals number mid-roll!)
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (!isDiceAnimating && shownDie > 0) Color(0xFFF6EFE0) else WalnutSurfaceElevated,
                            border = BorderStroke(1.5.dp, if (isDiceAnimating) ChampagneGold else BurnishedGold),
                            modifier = Modifier
                                .size(52.dp)
                                .clickable(enabled = canRollNow, onClick = onRollDice),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                if (!isDiceAnimating && shownDie in 1..6) {
                                    Text(
                                        text = shownDie.toString(),
                                        style = MaterialTheme.typography.headlineMedium.copy(fontSize = 26.sp),
                                        color = if (shownDie == 1 || shownDie == 4) {
                                            Color(0xFFC62A36)
                                        } else {
                                            Color(0xFF201C24)
                                        },
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Rounded.Casino,
                                        contentDescription = if (isDiceAnimating) "Rolling die" else "Die",
                                        tint = ChampagneGold,
                                        modifier = Modifier
                                            .size(26.dp)
                                            .rotate(if (isDiceAnimating) dieSpinAngle else 0f),
                                    )
                                }
                            }
                        }

                        when {
                            canRollNow -> {
                                Button(
                                    onClick = onRollDice,
                                    shape = RoundedCornerShape(16.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = BurnishedGold,
                                        contentColor = ObsidianBg,
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(52.dp)
                                        .testTag("roll_dice_button"),
                                ) {
                                    Icon(Icons.Rounded.Casino, contentDescription = null)
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = if (visiblePendingRolls.isNotEmpty()) "Roll Again" else stringResource(R.string.roll_dice),
                                        style = MaterialTheme.typography.titleMedium,
                                    )
                                }
                            }

                            canAct && (visiblePendingRolls.isNotEmpty() || state.turnPhase == TurnPhase.MOVE) -> {
                                Button(
                                    onClick = onQuickMove,
                                    enabled = legalMovesCount == 1,
                                    shape = RoundedCornerShape(16.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = activeColor,
                                        contentColor = IvoryText,
                                        disabledContainerColor = activeColor.copy(alpha = 0.25f),
                                        disabledContentColor = IvoryText,
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(52.dp)
                                        .testTag("move_hint_button"),
                                ) {
                                    Icon(Icons.Rounded.TouchApp, contentDescription = null)
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = if (legalMovesCount == 1) "Move with $shownDie" else "Tap Pawn ($shownDie)",
                                        style = MaterialTheme.typography.titleMedium,
                                    )
                                }
                            }

                            else -> {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = when {
                                            isDiceAnimating -> "Rolling die…"
                                            isPawnAnimating -> "Moving pawn…"
                                            else -> "Waiting for ${state.seatNames[state.currentTurn]}"
                                        },
                                        style = MaterialTheme.typography.titleMedium,
                                        color = IvoryText,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = "Drag board to orbit · Pinch to zoom",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MutedIvory,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Victory Celebration Overlay
        if (state.turnPhase == TurnPhase.FINISHED && state.winnerSeat >= 0) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(ObsidianBg.copy(alpha = 0.68f)),
                contentAlignment = Alignment.Center,
            ) {
                Surface(
                    shape = RoundedCornerShape(28.dp),
                    color = VelvetSurface,
                    border = BorderStroke(2.dp, BurnishedGold),
                    modifier = Modifier
                        .padding(24.dp)
                        .widthIn(max = 400.dp)
                        .fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = ludoSeatColor(state.winnerSeat).copy(alpha = 0.22f),
                            border = BorderStroke(2.dp, BurnishedGold),
                            modifier = Modifier.size(76.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.EmojiEvents,
                                    contentDescription = "Trophy",
                                    tint = ChampagneGold,
                                    modifier = Modifier.size(40.dp),
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            text = "Victory!",
                            style = MaterialTheme.typography.displayMedium,
                            color = ChampagneGold,
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "${state.seatNames[state.winnerSeat]} claims the crown",
                            style = MaterialTheme.typography.titleMedium,
                            color = IvoryText,
                        )
                        if (rewardSummary != null && rewardSummary.totalCoins > 0L) {
                            Spacer(modifier = Modifier.height(16.dp))
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = WalnutSurfaceElevated,
                                border = BorderStroke(1.2.dp, BurnishedGold.copy(alpha = 0.72f)),
                                modifier = Modifier.fillMaxWidth().testTag("victory_reward_card"),
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Text(
                                        text = rewardSummary.sourceLabel.uppercase(),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = ChampagneGold,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    VictoryRewardRow(
                                        label = if (rewardSummary.won) "Match Win Bonus" else "Match Finish Bonus",
                                        value = "+${formatCoins(rewardSummary.baseReward)}",
                                    )
                                    if (rewardSummary.captureBonus > 0L) {
                                        val capLabel = if (rewardSummary.capturesCount > 0) {
                                            "Captures (×${rewardSummary.capturesCount})"
                                        } else {
                                            "Capture Bonus"
                                        }
                                        VictoryRewardRow(
                                            label = capLabel,
                                            value = "+${formatCoins(rewardSummary.captureBonus)}",
                                        )
                                    }
                                    if (rewardSummary.prizePot > 0L) {
                                        VictoryRewardRow(
                                            label = "Staked Prize Pot",
                                            value = "+${formatCoins(rewardSummary.prizePot)}",
                                        )
                                    }
                                    HorizontalDivider(color = GlassBorder)
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.MonetizationOn,
                                                contentDescription = "Gold Coins earned",
                                                tint = ChampagneGold,
                                                modifier = Modifier.size(18.dp),
                                            )
                                            Text(
                                                text = "Total Earned",
                                                style = MaterialTheme.typography.labelLarge,
                                                color = IvoryText,
                                                fontWeight = FontWeight.Bold,
                                            )
                                        }
                                        Text(
                                            text = "+${formatCoins(rewardSummary.totalCoins)}",
                                            style = MaterialTheme.typography.titleMedium,
                                            color = ChampagneGold,
                                            fontWeight = FontWeight.Bold,
                                        )
                                    }
                                }
                            }
                        } else if (rewardSummary != null) {
                            Spacer(modifier = Modifier.height(14.dp))
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = WalnutSurfaceElevated,
                                border = BorderStroke(1.dp, GlassBorder),
                                modifier = Modifier.testTag("victory_no_reward_pill"),
                            ) {
                                Text(
                                    text = rewardSummary.sourceLabel,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MutedIvory,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(22.dp))
                        Button(
                            onClick = onPlayAgain,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = BurnishedGold,
                                contentColor = ObsidianBg,
                            ),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth().height(52.dp).testTag("play_again_button"),
                        ) {
                            Text(stringResource(R.string.play_again), style = MaterialTheme.typography.titleMedium)
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        OutlinedButton(
                            onClick = onLeave,
                            border = BorderStroke(1.dp, GlassBorder),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth().height(52.dp).testTag("back_to_lobby_button"),
                        ) {
                            Text(stringResource(R.string.back_to_lobby), color = IvoryText)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun VictoryRewardRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MutedIvory)
        Text(value, style = MaterialTheme.typography.labelLarge, color = IvoryText, fontWeight = FontWeight.SemiBold)
    }
}
