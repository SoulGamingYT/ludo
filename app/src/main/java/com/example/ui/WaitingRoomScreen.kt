package com.example.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SmartToy
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.LudoMatch
import com.example.game3d.GameRules
import com.example.ui.theme.BurnishedGold
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.IvoryText
import com.example.ui.theme.MutedIvory
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.VelvetSurface
import com.example.ui.theme.WalnutSurfaceElevated
import com.example.ui.theme.ludoSeatColor
import com.example.ui.theme.ludoSeatName

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WaitingRoomScreen(
    match: LudoMatch?,
    currentUserId: String,
    isBusy: Boolean,
    onStartWithBots: () -> Unit,
    onLeave: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onLeave)
    val context = LocalContext.current
    val isHost = match?.hostUid == currentUserId
    val maxP = match?.maxPlayers?.toInt() ?: 4
    val activeSeats = when (maxP) {
        2 -> listOf(0, 2)
        3 -> listOf(0, 1, 2)
        else -> listOf(0, 1, 2, 3)
    }

    Box(modifier = modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0f to ObsidianBg.copy(alpha = 0.72f),
                        0.45f to ObsidianBg.copy(alpha = 0.45f),
                        1f to ObsidianBg.copy(alpha = 0.96f),
                    ),
                ),
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .widthIn(max = 560.dp)
                .align(Alignment.Center)
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(
                    onClick = onLeave,
                    modifier = Modifier.testTag("leave_waiting_room_button"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = stringResource(R.string.leave_match),
                        tint = IvoryText,
                    )
                }
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (match?.publicMatch == true) "Matchmaking Lobby" else "Private Room",
                    style = MaterialTheme.typography.headlineMedium,
                    color = ChampagneGold,
                )
            }

            Spacer(modifier = Modifier.weight(0.6f))

            Surface(
                shape = RoundedCornerShape(26.dp),
                color = VelvetSurface.copy(alpha = 0.93f),
                border = BorderStroke(1.dp, GlassBorder),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = "Room Code",
                        style = MaterialTheme.typography.labelLarge,
                        color = MutedIvory,
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = WalnutSurfaceElevated,
                        border = BorderStroke(1.dp, BurnishedGold.copy(alpha = 0.55f)),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(start = 22.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
                        ) {
                            Text(
                                text = match?.roomCode ?: "------",
                                style = MaterialTheme.typography.displayMedium.copy(letterSpacing = 5.sp),
                                color = ChampagneGold,
                            )
                            IconButton(
                                onClick = {
                                    val code = match?.roomCode.orEmpty()
                                    if (code.isNotBlank()) {
                                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                        cm.setPrimaryClip(ClipData.newPlainText("Room Code", code))
                                        Toast.makeText(context, "Copied $code", Toast.LENGTH_SHORT).show()
                                    }
                                },
                                modifier = Modifier.testTag("copy_room_code_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ContentCopy,
                                    contentDescription = "Copy room code",
                                    tint = BurnishedGold,
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    val roomRules = GameRules.decode(match?.rules)
                    val badges = buildList {
                        addAll(roomRules.summaryBadges())
                        val fee = match?.entryFee ?: 0L
                        if (fee > 0L) {
                            add("Stake: ${formatCoins(fee)}")
                            add("Pot: ${formatCoins(fee * maxP)} Coins")
                        }
                    }
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        badges.forEach { badge ->
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = BurnishedGold.copy(alpha = 0.14f),
                                border = BorderStroke(1.dp, BurnishedGold.copy(alpha = 0.45f)),
                            ) {
                                Text(
                                    text = badge,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ChampagneGold,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    // Live Seats Grid
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        for (seat in activeSeats) {
                            val uid = match?.seatUids?.getOrNull(seat).orEmpty()
                            val name = match?.seatNames?.getOrNull(seat).orEmpty()
                            val occupied = uid.isNotBlank()
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = WalnutSurfaceElevated,
                                border = BorderStroke(
                                    1.dp,
                                    if (occupied) ludoSeatColor(seat).copy(alpha = 0.8f) else GlassBorder,
                                ),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Surface(
                                        shape = CircleShape,
                                        color = if (occupied) ludoSeatColor(seat) else ludoSeatColor(seat).copy(alpha = 0.28f),
                                        modifier = Modifier.size(16.dp),
                                    ) {}
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Text(
                                        text = ludoSeatName(seat),
                                        style = MaterialTheme.typography.labelLarge,
                                        color = ludoSeatColor(seat),
                                        modifier = Modifier.width(74.dp),
                                    )
                                    Text(
                                        text = if (occupied) name else "Searching…",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = if (occupied) IvoryText else MutedIvory,
                                        fontWeight = if (occupied) FontWeight.SemiBold else FontWeight.Normal,
                                        modifier = Modifier.weight(1f),
                                    )
                                    if (!occupied) {
                                        CircularProgressIndicator(
                                            color = BurnishedGold.copy(alpha = 0.7f),
                                            strokeWidth = 2.dp,
                                            modifier = Modifier.size(16.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(20.dp))

                    val isStakedTable = (match?.entryFee ?: 0L) > 0L
                    if (isHost && !isStakedTable) {
                        val ready = (match?.memberUids?.size ?: 0) >= 2
                        Button(
                            onClick = onStartWithBots,
                            enabled = !isBusy,
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = BurnishedGold,
                                contentColor = ObsidianBg,
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(54.dp)
                                .testTag("start_waiting_match_button"),
                        ) {
                            Icon(
                                imageVector = if (ready) Icons.Rounded.PlayArrow else Icons.Rounded.SmartToy,
                                contentDescription = null,
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = stringResource(if (ready) R.string.start_now else R.string.fill_bots_start),
                                style = MaterialTheme.typography.titleMedium,
                            )
                        }
                    } else {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            CircularProgressIndicator(
                                color = BurnishedGold,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = stringResource(R.string.waiting_for_players),
                                style = MaterialTheme.typography.bodyLarge,
                                color = MutedIvory,
                            )
                        }
                    }
                }
            }
        }
    }
}
