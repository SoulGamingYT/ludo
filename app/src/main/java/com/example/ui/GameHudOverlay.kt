package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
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
    legalMovesCount: Int,
    isDiceAnimating: Boolean,
    isPawnAnimating: Boolean,
    isMuted: Boolean,
    bannerMessage: String?,
    onRollDice: () -> Unit,
    onQuickMove: () -> Unit,
    onResetCamera: () -> Unit,
    onToggleMute: () -> Unit,
    onLeave: () -> Unit,
    onPlayAgain: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onLeave)
    val activeColor = ludoSeatColor(state.currentTurn)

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

                // Active Turn Pill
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
                                    isOnline && !roomCode.isNullOrBlank() -> {
                                        if (localSeat == state.currentTurn) "YOUR TURN · $roomCode" else "ONLINE · $roomCode"
                                    }
                                    state.seatTypes[state.currentTurn] == SeatType.BOT -> "THINKING…"
                                    else -> if (state.turnPhase == TurnPhase.ROLL) "ROLL DIE" else "MOVE PAWN"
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

            // Compact 4-player Home progress strip
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                for (seat in 0 until 4) {
                    if (state.seatTypes[seat] == SeatType.EMPTY) continue
                    val isActive = state.currentTurn == seat
                    val color = ludoSeatColor(seat)
                    val finished = state.finishedCount(seat)
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (isActive) ludoSeatSoftColor(seat).copy(alpha = 0.94f) else VelvetSurface.copy(alpha = 0.78f),
                        border = BorderStroke(if (isActive) 1.5.dp else 1.dp, if (isActive) color else GlassBorder),
                        modifier = Modifier.weight(1f),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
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
                            Text(
                                text = "$finished/4",
                                style = MaterialTheme.typography.labelSmall,
                                color = ChampagneGold,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }
            }

            // Animated event banner (sixes, captures, home!)
            AnimatedVisibility(
                visible = !bannerMessage.isNullOrBlank() && state.turnPhase != TurnPhase.FINISHED,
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
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 7.dp),
                        )
                    }
                }
            }
        }

        // Bottom Dice & Action Dock
        if (state.turnPhase != TurnPhase.FINISHED) {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = VelvetSurface.copy(alpha = 0.90f),
                border = BorderStroke(1.dp, if (canAct) activeColor.copy(alpha = 0.85f) else GlassBorder),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = 16.dp, vertical = 14.dp)
                    .widthIn(max = 520.dp)
                    .fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    // Tactile Dice Value Badge
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (state.lastDiceValue > 0) Color(0xFFF6EFE0) else WalnutSurfaceElevated,
                        border = BorderStroke(1.5.dp, BurnishedGold),
                        modifier = Modifier
                            .size(52.dp)
                            .clickable(enabled = canAct && state.turnPhase == TurnPhase.ROLL, onClick = onRollDice),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            if (state.lastDiceValue in 1..6) {
                                Text(
                                    text = state.lastDiceValue.toString(),
                                    style = MaterialTheme.typography.headlineMedium.copy(fontSize = 26.sp),
                                    color = if (state.lastDiceValue == 1 || state.lastDiceValue == 4) {
                                        Color(0xFFC62A36)
                                    } else {
                                        Color(0xFF201C24)
                                    },
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.Casino,
                                    contentDescription = "Die",
                                    tint = ChampagneGold,
                                    modifier = Modifier.size(26.dp),
                                )
                            }
                        }
                    }

                    // Primary Roll / Move prompt CTA
                    when {
                        canAct && state.turnPhase == TurnPhase.ROLL -> {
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
                                    text = stringResource(R.string.roll_dice),
                                    style = MaterialTheme.typography.titleMedium,
                                )
                            }
                        }

                        canAct && state.turnPhase == TurnPhase.MOVE -> {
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
                                    text = if (legalMovesCount == 1) "Tap to Move Pawn" else "Tap a Glowing Pawn",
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
                        Spacer(modifier = Modifier.height(24.dp))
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
