package com.example.ui

import androidx.compose.animation.core.EaseInOutSine
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Face
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.UserProfile
import com.example.game3d.CharacterAccessory
import com.example.game3d.CharacterLook
import com.example.game3d.CharacterPalettes
import com.example.game3d.CharacterStyle
import com.example.ui.theme.BurnishedGold
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.ErrorCrimson
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.IvoryText
import com.example.ui.theme.MutedIvory
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.VelvetSurface
import com.example.ui.theme.WalnutSurfaceElevated
import com.example.ui.theme.WalnutSurfaceHigh

/** Modal sheet allowing players to customize both their profile card and seated 3D character. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ProfileCharacterSheet(
    initialName: String,
    initialTitle: String,
    initialBio: String,
    initialLook: CharacterLook,
    profileStats: UserProfile?,
    onSave: (name: String, title: String, bio: String, look: CharacterLook, onDone: (Result<Unit>) -> Unit) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Character, 1 = Profile

    var draftName by remember(initialName) { mutableStateOf(initialName) }
    var draftTitle by remember(initialTitle) { mutableStateOf(initialTitle.ifBlank { "Royal Strategist" }) }
    var draftBio by remember(initialBio) { mutableStateOf(initialBio) }
    var draftLook by remember(initialLook) { mutableStateOf(initialLook.normalized()) }

    var isSaving by remember { mutableStateOf(false) }
    var saveError by remember { mutableStateOf<String?>(null) }

    ModalBottomSheet(
        onDismissRequest = { if (!isSaving) onDismiss() },
        sheetState = sheetState,
        containerColor = VelvetSurface,
        contentColor = IvoryText,
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(top = 10.dp, bottom = 6.dp)
                    .size(width = 40.dp, height = 4.dp)
                    .clip(RoundedCornerShape(50))
                    .background(GlassBorder),
            )
        },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp),
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "Profile & Character",
                    style = MaterialTheme.typography.titleLarge,
                    color = ChampagneGold,
                )
                IconButton(
                    onClick = { if (!isSaving) onDismiss() },
                    modifier = Modifier.testTag("close_profile_sheet_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Close",
                        tint = MutedIvory,
                    )
                }
            }

            // Live Character Spotlight Card
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = WalnutSurfaceElevated,
                border = BorderStroke(1.dp, GlassBorder),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CharacterPreviewBadge(
                        look = draftLook,
                        modifier = Modifier.size(116.dp),
                    )
                    Spacer(modifier = Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = draftName.trim().ifBlank { "Player" },
                            style = MaterialTheme.typography.titleMedium,
                            color = IvoryText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = BurnishedGold.copy(alpha = 0.16f),
                            border = BorderStroke(1.dp, BurnishedGold.copy(alpha = 0.55f)),
                        ) {
                            Text(
                                text = draftTitle.ifBlank { "Royal Strategist" },
                                style = MaterialTheme.typography.labelMedium,
                                color = ChampagneGold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "${draftLook.style.label} · ${draftLook.accessory.label}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MutedIvory,
                        )
                        if (draftBio.isNotBlank()) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = draftBio,
                                style = MaterialTheme.typography.bodySmall,
                                color = IvoryText.copy(alpha = 0.8f),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Mode Tabs: Character | Profile
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                SheetTabButton(
                    label = "Character",
                    icon = Icons.Rounded.Face,
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    tag = "tab_character",
                    modifier = Modifier.weight(1f),
                )
                SheetTabButton(
                    label = "Profile",
                    icon = Icons.Rounded.Person,
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    tag = "tab_profile",
                    modifier = Modifier.weight(1f),
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Scrollable Customization Controls
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                if (selectedTab == 0) {
                    SectionLabel("Class / Outfit Style")
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        CharacterStyle.entries.forEach { style ->
                            SelectableChoiceChip(
                                label = style.label,
                                selected = draftLook.style == style,
                                onClick = { draftLook = draftLook.copy(style = style) },
                                tag = "style_${style.id}",
                            )
                        }
                    }

                    SectionLabel("Skin Tone")
                    ColorSwatchRow(
                        colors = CharacterPalettes.SKIN_COLORS,
                        selectedIndex = draftLook.skinIndex,
                        onSelect = { idx -> draftLook = draftLook.copy(skinIndex = idx) },
                        tagPrefix = "skin_swatch",
                        labelPrefix = "Skin tone",
                    )

                    SectionLabel("Outfit Color")
                    ColorSwatchRow(
                        colors = CharacterPalettes.OUTFIT_COLORS,
                        selectedIndex = draftLook.outfitIndex,
                        onSelect = { idx -> draftLook = draftLook.copy(outfitIndex = idx) },
                        tagPrefix = "outfit_swatch",
                        labelPrefix = "Outfit color",
                    )

                    SectionLabel("Hair Color")
                    ColorSwatchRow(
                        colors = CharacterPalettes.HAIR_COLORS,
                        selectedIndex = draftLook.hairIndex,
                        onSelect = { idx -> draftLook = draftLook.copy(hairIndex = idx) },
                        tagPrefix = "hair_swatch",
                        labelPrefix = "Hair color",
                    )

                    SectionLabel("Accessory")
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        CharacterAccessory.entries.forEach { acc ->
                            SelectableChoiceChip(
                                label = acc.label,
                                selected = draftLook.accessory == acc,
                                onClick = { draftLook = draftLook.copy(accessory = acc) },
                                tag = "acc_${acc.id}",
                            )
                        }
                    }
                } else {
                    OutlinedTextField(
                        value = draftName,
                        onValueChange = { if (it.length <= 24) draftName = it },
                        label = { Text("Display Name") },
                        singleLine = true,
                        supportingText = {
                            Text("${draftName.length}/24", color = MutedIvory)
                        },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = BurnishedGold,
                            unfocusedBorderColor = GlassBorder,
                            focusedTextColor = IvoryText,
                            unfocusedTextColor = IvoryText,
                            focusedLabelColor = ChampagneGold,
                            unfocusedLabelColor = MutedIvory,
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("profile_name_input"),
                    )

                    OutlinedTextField(
                        value = draftBio,
                        onValueChange = { if (it.length <= 80) draftBio = it },
                        label = { Text("Short Bio / Catchphrase") },
                        maxLines = 2,
                        supportingText = {
                            Text("${draftBio.length}/80", color = MutedIvory)
                        },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = BurnishedGold,
                            unfocusedBorderColor = GlassBorder,
                            focusedTextColor = IvoryText,
                            unfocusedTextColor = IvoryText,
                            focusedLabelColor = ChampagneGold,
                            unfocusedLabelColor = MutedIvory,
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("profile_bio_input"),
                    )

                    SectionLabel("Player Title")
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        CharacterPalettes.PROFILE_TITLES.forEachIndexed { idx, title ->
                            SelectableChoiceChip(
                                label = title,
                                selected = draftTitle == title,
                                onClick = { draftTitle = title },
                                tag = "title_chip_$idx",
                            )
                        }
                    }

                    SectionLabel("Career Stats")
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        StatMiniCard("ELO", "${profileStats?.rating ?: 1000L}", Modifier.weight(1f))
                        StatMiniCard("Wins", "${profileStats?.wins ?: 0L}", Modifier.weight(1f))
                        StatMiniCard("Games", "${profileStats?.gamesPlayed ?: 0L}", Modifier.weight(1f))
                        StatMiniCard("Captures", "${profileStats?.captures ?: 0L}", Modifier.weight(1f))
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))
            }

            if (saveError != null) {
                Text(
                    text = saveError.orEmpty(),
                    style = MaterialTheme.typography.bodySmall,
                    color = ErrorCrimson,
                    modifier = Modifier.padding(vertical = 4.dp),
                )
            }

            // Bottom Actions
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp, bottom = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedButton(
                    onClick = { if (!isSaving) onDismiss() },
                    border = BorderStroke(1.dp, GlassBorder),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(0.4f)
                        .height(50.dp)
                        .testTag("cancel_profile_button"),
                ) {
                    Text("Cancel", color = MutedIvory)
                }
                Button(
                    onClick = {
                        saveError = null
                        isSaving = true
                        onSave(
                            draftName,
                            draftTitle,
                            draftBio,
                            draftLook,
                        ) { result ->
                            isSaving = false
                            result.onSuccess {
                                onDismiss()
                            }.onFailure { err ->
                                saveError = err.message ?: "Could not save changes. Please retry."
                            }
                        }
                    },
                    enabled = !isSaving && draftName.trim().isNotEmpty(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = BurnishedGold,
                        contentColor = ObsidianBg,
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(0.6f)
                        .height(50.dp)
                        .testTag("save_profile_button"),
                ) {
                    if (isSaving) {
                        CircularProgressIndicator(
                            color = ObsidianBg,
                            strokeWidth = 2.5.dp,
                            modifier = Modifier.size(20.dp),
                        )
                    } else {
                        Icon(Icons.Rounded.Check, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Save Changes", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun SheetTabButton(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    tag: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (selected) BurnishedGold else WalnutSurfaceHigh,
        border = BorderStroke(1.dp, if (selected) ChampagneGold else GlassBorder),
        modifier = modifier
            .height(48.dp)
            .clickable(onClick = onClick)
            .testTag(tag),
    ) {
        Row(
            modifier = Modifier.fillMaxSize(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) ObsidianBg else IvoryText,
                modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = if (selected) ObsidianBg else IvoryText,
            )
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        color = ChampagneGold,
    )
}

@Composable
private fun SelectableChoiceChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    tag: String,
) {
    Surface(
        shape = RoundedCornerShape(50),
        color = if (selected) BurnishedGold.copy(alpha = 0.22f) else WalnutSurfaceHigh,
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) ChampagneGold else GlassBorder,
        ),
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
                color = if (selected) ChampagneGold else IvoryText,
            )
        }
    }
}

@Composable
private fun ColorSwatchRow(
    colors: List<Color>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    tagPrefix: String,
    labelPrefix: String,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        colors.forEachIndexed { idx, color ->
            val selected = idx == selectedIndex
            // Reserve full 48.dp x 48.dp touch target around the visual swatch circle
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .clickable { onSelect(idx) }
                    .testTag("${tagPrefix}_$idx"),
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(if (selected) 36.dp else 32.dp)
                        .clip(CircleShape)
                        .background(color)
                        .border(
                            width = if (selected) 2.5.dp else 1.dp,
                            color = if (selected) ChampagneGold else GlassBorder,
                            shape = CircleShape,
                        ),
                ) {
                    if (selected) {
                        val lum = 0.299f * color.red + 0.587f * color.green + 0.114f * color.blue
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = "$labelPrefix ${idx + 1} selected",
                            tint = if (lum > 0.55f) ObsidianBg else IvoryText,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StatMiniCard(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = WalnutSurfaceHigh,
        border = BorderStroke(1.dp, GlassBorder),
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier.padding(vertical = 8.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(value, style = MaterialTheme.typography.titleMedium, color = ChampagneGold, fontWeight = FontWeight.Bold)
            Text(label, style = MaterialTheme.typography.labelSmall, color = MutedIvory)
        }
    }
}

/** Crisp animated Compose Canvas character portrait preview matching the 3D seated avatar. */
@Composable
fun CharacterPreviewBadge(
    look: CharacterLook,
    modifier: Modifier = Modifier,
) {
    val safe = look.normalized()
    val skin = CharacterPalettes.SKIN_COLORS[safe.skinIndex]
    val outfit = CharacterPalettes.OUTFIT_COLORS[safe.outfitIndex]
    val hair = CharacterPalettes.HAIR_COLORS[safe.hairIndex]

    val transition = rememberInfiniteTransition(label = "char_preview_bob")
    val bob by transition.animateFloat(
        initialValue = -2.2f,
        targetValue = 2.2f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1400, easing = EaseInOutSine),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "bob",
    )

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .background(
                Brush.radialGradient(
                    colors = listOf(
                        outfit.copy(alpha = 0.28f),
                        WalnutSurfaceHigh,
                        ObsidianBg,
                    ),
                ),
            )
            .border(1.5.dp, BurnishedGold.copy(alpha = 0.7f), RoundedCornerShape(18.dp)),
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val cx = w * 0.5f
            val dy = bob

            // Stool cushion edge at bottom
            drawRoundRect(
                color = Color(0xFF4A3122),
                topLeft = Offset(cx - w * 0.33f, h * 0.85f),
                size = Size(w * 0.66f, h * 0.14f),
                cornerRadius = CornerRadius(12f, 12f),
            )
            drawRoundRect(
                color = outfit.copy(alpha = 0.85f),
                topLeft = Offset(cx - w * 0.29f, h * 0.81f),
                size = Size(w * 0.58f, h * 0.08f),
                cornerRadius = CornerRadius(10f, 10f),
            )

            // Arms
            drawRoundRect(
                color = outfit,
                topLeft = Offset(cx - w * 0.30f, h * 0.56f + dy),
                size = Size(w * 0.12f, h * 0.25f),
                cornerRadius = CornerRadius(14f, 14f),
            )
            drawRoundRect(
                color = outfit,
                topLeft = Offset(cx + w * 0.18f, h * 0.56f + dy),
                size = Size(w * 0.12f, h * 0.25f),
                cornerRadius = CornerRadius(14f, 14f),
            )
            // Hands
            drawCircle(skin, radius = w * 0.055f, center = Offset(cx - w * 0.24f, h * 0.80f + dy))
            drawCircle(skin, radius = w * 0.055f, center = Offset(cx + w * 0.24f, h * 0.80f + dy))

            // Torso (flared robe for SAGE)
            val torsoPath = Path().apply {
                if (safe.style == CharacterStyle.SAGE) {
                    moveTo(cx - w * 0.18f, h * 0.54f + dy)
                    lineTo(cx + w * 0.18f, h * 0.54f + dy)
                    lineTo(cx + w * 0.26f, h * 0.85f + dy)
                    lineTo(cx - w * 0.26f, h * 0.85f + dy)
                } else {
                    moveTo(cx - w * 0.20f, h * 0.54f + dy)
                    lineTo(cx + w * 0.20f, h * 0.54f + dy)
                    lineTo(cx + w * 0.18f, h * 0.84f + dy)
                    lineTo(cx - w * 0.18f, h * 0.84f + dy)
                }
                close()
            }
            drawPath(torsoPath, color = outfit)

            // Shoulder mantle for KNIGHT / SAGE
            if (safe.style == CharacterStyle.KNIGHT || safe.style == CharacterStyle.SAGE) {
                val mantleCol = if (safe.style == CharacterStyle.KNIGHT) BurnishedGold else ChampagneGold.copy(alpha = 0.72f)
                drawRoundRect(
                    color = mantleCol,
                    topLeft = Offset(cx - w * 0.25f, h * 0.51f + dy),
                    size = Size(w * 0.50f, h * 0.10f),
                    cornerRadius = CornerRadius(14f, 14f),
                )
            }

            // Chest emblem
            drawRoundRect(
                color = BurnishedGold,
                topLeft = Offset(cx - w * 0.055f, h * 0.64f + dy),
                size = Size(w * 0.11f, h * 0.09f),
                cornerRadius = CornerRadius(6f, 6f),
            )

            // Neck & Head
            drawRoundRect(
                color = skin,
                topLeft = Offset(cx - w * 0.06f, h * 0.47f + dy),
                size = Size(w * 0.12f, h * 0.08f),
            )
            val headCenter = Offset(cx, h * 0.36f + dy)
            val headR = w * 0.175f
            drawCircle(color = skin, radius = headR, center = headCenter)

            // Hair cap
            drawArc(
                color = hair,
                startAngle = 180f,
                sweepAngle = 180f,
                useCenter = true,
                topLeft = Offset(headCenter.x - headR * 1.07f, headCenter.y - headR * 1.07f),
                size = Size(headR * 2.14f, headR * 1.92f),
            )

            // Eyes & shine
            val eyeY = headCenter.y + headR * 0.08f
            val eyeDx = headR * 0.36f
            drawCircle(Color(0xFF191721), radius = headR * 0.14f, center = Offset(cx - eyeDx, eyeY))
            drawCircle(Color(0xFF191721), radius = headR * 0.14f, center = Offset(cx + eyeDx, eyeY))
            drawCircle(Color.White, radius = headR * 0.05f, center = Offset(cx - eyeDx + 2.5f, eyeY - 2.5f))
            drawCircle(Color.White, radius = headR * 0.05f, center = Offset(cx + eyeDx + 2.5f, eyeY - 2.5f))

            // Smile
            drawArc(
                color = Color(0xFF4A2E22).copy(alpha = 0.7f),
                startAngle = 20f,
                sweepAngle = 140f,
                useCenter = false,
                topLeft = Offset(cx - headR * 0.25f, headCenter.y + headR * 0.22f),
                size = Size(headR * 0.50f, headR * 0.28f),
                style = Stroke(width = 3.2f, cap = StrokeCap.Round),
            )

            // Accessory
            when (safe.accessory) {
                CharacterAccessory.CROWN -> {
                    val crownBaseY = headCenter.y - headR * 0.85f
                    val cw = headR * 1.32f
                    val crownPath = Path().apply {
                        moveTo(cx - cw * 0.5f, crownBaseY)
                        lineTo(cx - cw * 0.52f, crownBaseY - headR * 0.56f)
                        lineTo(cx - cw * 0.24f, crownBaseY - headR * 0.25f)
                        lineTo(cx, crownBaseY - headR * 0.66f)
                        lineTo(cx + cw * 0.24f, crownBaseY - headR * 0.25f)
                        lineTo(cx + cw * 0.52f, crownBaseY - headR * 0.56f)
                        lineTo(cx + cw * 0.5f, crownBaseY)
                        close()
                    }
                    drawPath(crownPath, color = BurnishedGold)
                }

                CharacterAccessory.HAT -> {
                    val brimY = headCenter.y - headR * 0.76f
                    drawRoundRect(
                        color = Color(0xFF2E2544),
                        topLeft = Offset(cx - headR * 1.45f, brimY),
                        size = Size(headR * 2.9f, headR * 0.18f),
                        cornerRadius = CornerRadius(12f, 12f),
                    )
                    val cone = Path().apply {
                        moveTo(cx - headR * 0.78f, brimY + 2f)
                        lineTo(cx, brimY - headR * 1.25f)
                        lineTo(cx + headR * 0.78f, brimY + 2f)
                        close()
                    }
                    drawPath(cone, color = Color(0xFF2E2544))
                    drawRect(
                        color = BurnishedGold,
                        topLeft = Offset(cx - headR * 0.70f, brimY - headR * 0.16f),
                        size = Size(headR * 1.40f, headR * 0.16f),
                    )
                }

                CharacterAccessory.CAP -> {
                    drawArc(
                        color = outfit,
                        startAngle = 180f,
                        sweepAngle = 180f,
                        useCenter = true,
                        topLeft = Offset(headCenter.x - headR * 1.12f, headCenter.y - headR * 1.18f),
                        size = Size(headR * 2.24f, headR * 1.35f),
                    )
                    drawRoundRect(
                        color = outfit,
                        topLeft = Offset(cx - headR * 0.2f, headCenter.y - headR * 0.58f),
                        size = Size(headR * 1.48f, headR * 0.16f),
                        cornerRadius = CornerRadius(10f, 10f),
                    )
                }

                CharacterAccessory.GLASSES -> {
                    val lensR = headR * 0.26f
                    drawCircle(
                        color = Color(0xAA1F2937),
                        radius = lensR,
                        center = Offset(cx - eyeDx, eyeY),
                    )
                    drawCircle(
                        color = Color(0xAA1F2937),
                        radius = lensR,
                        center = Offset(cx + eyeDx, eyeY),
                    )
                    drawCircle(
                        color = BurnishedGold,
                        radius = lensR,
                        center = Offset(cx - eyeDx, eyeY),
                        style = Stroke(width = 3f),
                    )
                    drawCircle(
                        color = BurnishedGold,
                        radius = lensR,
                        center = Offset(cx + eyeDx, eyeY),
                        style = Stroke(width = 3f),
                    )
                    drawLine(
                        color = BurnishedGold,
                        start = Offset(cx - eyeDx + lensR, eyeY),
                        end = Offset(cx + eyeDx - lensR, eyeY),
                        strokeWidth = 3f,
                    )
                }

                CharacterAccessory.NONE -> Unit
            }
        }
    }
}
