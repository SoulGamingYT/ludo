package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.LudoMatch
import com.example.game3d.GameMode
import com.example.game3d.GameRules
import com.example.ui.theme.BurnishedGold
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.IvoryText
import com.example.ui.theme.MutedIvory
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.WalnutSurfaceElevated
import com.example.ui.theme.WalnutSurfaceHigh

/** Modal dialog for configuring Ludo mode (Classic/Quick), optional coin entry stake, and room rules. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MatchRulesDialog(
    initialRules: GameRules,
    title: String = "Match Rules & Settings",
    confirmLabel: String = "Apply Rules",
    showEntryFee: Boolean = false,
    initialEntryFee: Long = 0L,
    playerCount: Int = 4,
    onDismiss: () -> Unit,
    onConfirm: (GameRules, Long) -> Unit,
) {
    var draft by remember(initialRules) { mutableStateOf(initialRules) }
    var draftFee by remember(initialEntryFee) { mutableLongStateOf(initialEntryFee) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = WalnutSurfaceElevated,
        title = {
            Text(text = title, color = ChampagneGold, style = MaterialTheme.typography.titleLarge)
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = "Preset Mode",
                    style = MaterialTheme.typography.labelLarge,
                    color = ChampagneGold,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    GameMode.entries.forEach { mode ->
                        val selected = draft.mode == mode
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (selected) BurnishedGold else WalnutSurfaceHigh,
                            border = BorderStroke(1.dp, if (selected) ChampagneGold else GlassBorder),
                            modifier = Modifier
                                .weight(1f)
                                .height(54.dp)
                                .clickable {
                                    draft = if (mode == GameMode.CLASSIC) {
                                        GameRules.classicPreset().copy(
                                            safeStarsEnabled = draft.safeStarsEnabled,
                                            threeSixesCancel = draft.threeSixesCancel,
                                            openOnOneOrSix = draft.openOnOneOrSix,
                                            stackSixRolls = draft.stackSixRolls,
                                        )
                                    } else {
                                        GameRules.quickPreset().copy(
                                            safeStarsEnabled = draft.safeStarsEnabled,
                                            threeSixesCancel = draft.threeSixesCancel,
                                            openOnOneOrSix = draft.openOnOneOrSix,
                                            stackSixRolls = draft.stackSixRolls,
                                        )
                                    }
                                }
                                .testTag("rules_mode_${mode.id}"),
                        ) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 8.dp)) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(
                                        text = mode.label,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (selected) ObsidianBg else IvoryText,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    Text(
                                        text = if (mode == GameMode.CLASSIC) "Kill · 4 Pawns" else "No Kill · 1 Pawn",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (selected) ObsidianBg.copy(alpha = 0.8f) else MutedIvory,
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))

                RuleToggleRow(
                    label = "Kill Required for Home",
                    subtitle = "Must capture a pawn first, else loop track again",
                    checked = draft.killRequiredForHome,
                    onCheckedChange = { draft = draft.copy(killRequiredForHome = it) },
                    tag = "rule_kill_required",
                )
                RuleToggleRow(
                    label = "Single Pawn Home Wins",
                    subtitle = "First player to finish 1 pawn wins immediately",
                    checked = draft.singlePawnWins,
                    onCheckedChange = { draft = draft.copy(singlePawnWins = it) },
                    tag = "rule_single_pawn_wins",
                )
                RuleToggleRow(
                    label = "Stack Rolls on 6",
                    subtitle = "Roll again & choose whether to move 6 or next value",
                    checked = draft.stackSixRolls,
                    onCheckedChange = { draft = draft.copy(stackSixRolls = it) },
                    tag = "rule_stack_sixes",
                )
                RuleToggleRow(
                    label = "Safe Star Tiles",
                    subtitle = "Protect pawns standing on star & start tiles",
                    checked = draft.safeStarsEnabled,
                    onCheckedChange = { draft = draft.copy(safeStarsEnabled = it) },
                    tag = "rule_safe_stars",
                )
                RuleToggleRow(
                    label = "Open Yard on 1 or 6",
                    subtitle = "Leave home yard with either 1 or 6",
                    checked = draft.openOnOneOrSix,
                    onCheckedChange = { draft = draft.copy(openOnOneOrSix = it) },
                    tag = "rule_open_one_or_six",
                )
                RuleToggleRow(
                    label = "Three 6s Cancel Turn",
                    subtitle = "Forfeit stacked rolls on 3 sixes in a row",
                    checked = draft.threeSixesCancel,
                    onCheckedChange = { draft = draft.copy(threeSixesCancel = it) },
                    tag = "rule_three_sixes",
                )

                if (showEntryFee) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Table Entry Stake (Gold Coins)",
                        style = MaterialTheme.typography.labelLarge,
                        color = ChampagneGold,
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        LudoMatch.ENTRY_FEE_OPTIONS.forEach { fee ->
                            val selected = draftFee == fee
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = if (selected) BurnishedGold else WalnutSurfaceHigh,
                                border = BorderStroke(1.dp, if (selected) ChampagneGold else GlassBorder),
                                modifier = Modifier
                                    .height(48.dp)
                                    .clickable { draftFee = fee }
                                    .testTag("entry_fee_$fee"),
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier.padding(horizontal = 14.dp),
                                ) {
                                    Text(
                                        text = if (fee == 0L) "Free" else formatCoins(fee),
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (selected) ObsidianBg else IvoryText,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    )
                                }
                            }
                        }
                    }
                    if (draftFee > 0L) {
                        Text(
                            text = "Winner Pot: ${formatCoins(draftFee * playerCount)} Gold Coins (${playerCount}P pool)",
                            style = MaterialTheme.typography.labelMedium,
                            color = ChampagneGold,
                        )
                    } else {
                        Text(
                            text = "Free friendly table · standard match rewards",
                            style = MaterialTheme.typography.labelSmall,
                            color = MutedIvory,
                        )
                    }
                } else {
                    Text(
                        text = "Entry stakes apply only to online matches — offline play is free.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MutedIvory,
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(draft, draftFee) },
                colors = ButtonDefaults.buttonColors(containerColor = BurnishedGold, contentColor = ObsidianBg),
                modifier = Modifier.testTag("confirm_rules_button"),
            ) {
                Text(confirmLabel)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = MutedIvory)
            }
        },
    )
}

@Composable
private fun RuleToggleRow(
    label: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    tag: String,
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = WalnutSurfaceHigh,
        border = BorderStroke(1.dp, if (checked) BurnishedGold.copy(alpha = 0.45f) else GlassBorder),
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .testTag(tag),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(label, style = MaterialTheme.typography.labelLarge, color = IvoryText)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MutedIvory)
            }
            Switch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = ObsidianBg,
                    checkedTrackColor = BurnishedGold,
                    uncheckedThumbColor = MutedIvory,
                    uncheckedTrackColor = WalnutSurfaceElevated,
                ),
            )
        }
    }
}
