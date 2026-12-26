package com.example.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.rounded.Casino
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Face
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PhotoLibrary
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.AvatarFrame
import com.example.data.AvatarImageEncoder
import com.example.data.PresetAvatar
import com.example.data.UserProfile
import com.example.game3d.CharacterAccessory
import com.example.game3d.CharacterFace
import com.example.game3d.CharacterHairStyle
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

/** Modal sheet allowing players to customize their profile and create truly distinct 3D characters. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ProfileCharacterSheet(
    initialName: String,
    initialTitle: String,
    initialBio: String,
    initialLook: CharacterLook,
    initialAvatarId: String,
    initialAvatarFrame: String,
    initialCustomAvatarData: String,
    profileStats: UserProfile?,
    onSave: (
        name: String,
        title: String,
        bio: String,
        look: CharacterLook,
        avatarId: String,
        avatarFrame: String,
        customAvatarData: String,
        onDone: (Result<Unit>) -> Unit,
    ) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Avatar, 1 = Character, 2 = Profile

    var draftName by remember(initialName) { mutableStateOf(initialName) }
    var draftTitle by remember(initialTitle) { mutableStateOf(initialTitle.ifBlank { "Royal Strategist" }) }
    var draftBio by remember(initialBio) { mutableStateOf(initialBio) }
    var draftLook by remember(initialLook) { mutableStateOf(initialLook.normalized()) }
    var draftAvatarId by remember(initialAvatarId) { mutableStateOf(PresetAvatar.fromId(initialAvatarId).id) }
    var draftAvatarFrame by remember(initialAvatarFrame) { mutableStateOf(AvatarFrame.fromId(initialAvatarFrame).id) }
    var draftCustomData by remember(initialCustomAvatarData) { mutableStateOf(initialCustomAvatarData) }
    var photoStatus by remember { mutableStateOf<String?>(null) }

    var isSaving by remember { mutableStateOf(false) }
    var saveError by remember { mutableStateOf<String?>(null) }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        photoStatus = null
        saveError = null
        AvatarImageEncoder.encodeFromUri(context, uri)
            .onSuccess { encoded ->
                draftCustomData = encoded
                draftAvatarId = PresetAvatar.CUSTOM.id
                photoStatus = "Photo ready! Tap Save Changes to apply."
            }
            .onFailure { err ->
                saveError = err.message ?: "Unable to load selected photo."
            }
    }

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

            // Live Character Spotlight Card with one-tap Randomizer
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = WalnutSurfaceElevated,
                border = BorderStroke(1.dp, GlassBorder),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (selectedTab == 0) {
                        FramedAvatar(
                            displayName = draftName.ifBlank { "Player" },
                            characterLook = draftLook,
                            avatarId = draftAvatarId,
                            avatarFrame = draftAvatarFrame,
                            customAvatarData = draftCustomData,
                            size = 104.dp,
                        )
                    } else {
                        CharacterPreviewBadge(
                            look = draftLook,
                            modifier = Modifier.size(124.dp),
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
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
                                style = MaterialTheme.typography.labelSmall,
                                color = ChampagneGold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = if (selectedTab == 0) {
                                "${PresetAvatar.fromId(draftAvatarId).label} · ${AvatarFrame.fromId(draftAvatarFrame).label}"
                            } else {
                                "${draftLook.style.label} · ${draftLook.hairStyle.label} · ${draftLook.accessory.label}"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MutedIvory,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        if (selectedTab == 0) {
                            OutlinedButton(
                                onClick = {
                                    photoPickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                                    )
                                },
                                border = BorderStroke(1.dp, BurnishedGold.copy(alpha = 0.7f)),
                                shape = RoundedCornerShape(50),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("upload_custom_avatar_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.PhotoLibrary,
                                    contentDescription = null,
                                    tint = ChampagneGold,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Upload Photo", color = ChampagneGold, style = MaterialTheme.typography.labelLarge)
                            }
                        } else {
                            OutlinedButton(
                                onClick = { draftLook = CharacterLook.random() },
                                border = BorderStroke(1.dp, BurnishedGold.copy(alpha = 0.7f)),
                                shape = RoundedCornerShape(50),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("randomize_character_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Casino,
                                    contentDescription = null,
                                    tint = ChampagneGold,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Randomize", color = ChampagneGold, style = MaterialTheme.typography.labelLarge)
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Mode Tabs: Avatar | Character | Profile
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                SheetTabButton(
                    label = "Avatar",
                    icon = Icons.Rounded.PhotoLibrary,
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    tag = "tab_avatar",
                    modifier = Modifier.weight(1f),
                )
                SheetTabButton(
                    label = "3D Look",
                    icon = Icons.Rounded.Face,
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    tag = "tab_character",
                    modifier = Modifier.weight(1f),
                )
                SheetTabButton(
                    label = "Profile",
                    icon = Icons.Rounded.Person,
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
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
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (selectedTab == 0) {
                    SectionLabel("Choose Avatar")
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        PresetAvatar.entries.forEach { preset ->
                            val isCustom = preset == PresetAvatar.CUSTOM
                            val available = !isCustom || draftCustomData.isNotBlank()
                            val selected = draftAvatarId == preset.id
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = if (selected) BurnishedGold.copy(alpha = 0.2f) else WalnutSurfaceHigh,
                                border = BorderStroke(
                                    width = if (selected) 2.dp else 1.dp,
                                    color = if (selected) ChampagneGold else GlassBorder,
                                ),
                                modifier = Modifier
                                    .width(86.dp)
                                    .clickable {
                                        if (isCustom && draftCustomData.isBlank()) {
                                            photoPickerLauncher.launch(
                                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                                            )
                                        } else {
                                            draftAvatarId = preset.id
                                        }
                                    }
                                    .testTag("avatar_option_${preset.id}"),
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 10.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    if (isCustom && !available) {
                                        Surface(
                                            shape = CircleShape,
                                            color = WalnutSurfaceElevated,
                                            border = BorderStroke(1.dp, BurnishedGold.copy(alpha = 0.6f)),
                                            modifier = Modifier.size(52.dp),
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Icon(Icons.Rounded.PhotoLibrary, contentDescription = "Upload photo", tint = ChampagneGold, modifier = Modifier.size(22.dp))
                                            }
                                        }
                                    } else {
                                        FramedAvatar(
                                            displayName = draftName.ifBlank { "P" },
                                            characterLook = draftLook,
                                            avatarId = preset.id,
                                            avatarFrame = draftAvatarFrame,
                                            customAvatarData = draftCustomData,
                                            size = 52.dp,
                                        )
                                    }
                                    Text(
                                        text = if (isCustom && !available) "Upload" else preset.label,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (selected) ChampagneGold else IvoryText,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }

                    if (!photoStatus.isNullOrBlank()) {
                        Text(
                            text = photoStatus.orEmpty(),
                            style = MaterialTheme.typography.labelSmall,
                            color = com.example.ui.theme.LudoEmerald,
                        )
                    }

                    if (draftCustomData.isNotBlank()) {
                        OutlinedButton(
                            onClick = {
                                draftCustomData = ""
                                if (draftAvatarId == PresetAvatar.CUSTOM.id) {
                                    draftAvatarId = PresetAvatar.INITIAL.id
                                }
                                photoStatus = "Custom photo removed."
                            },
                            border = BorderStroke(1.dp, GlassBorder),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("remove_custom_avatar_button"),
                        ) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = null, tint = MutedIvory, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Remove Custom Photo", color = MutedIvory, style = MaterialTheme.typography.labelLarge)
                        }
                    }

                    SectionLabel("VIP Avatar Frame")
                    val wins = profileStats?.wins ?: 0L
                    val claimedAch = profileStats?.claimedAchievements?.size ?: 0
                    val streak = profileStats?.loginStreakDays ?: 0L
                    val earned = profileStats?.totalCoinsEarned ?: 0L
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        AvatarFrame.entries.forEach { frame ->
                            val unlocked = frame.isUnlocked(wins, claimedAch, streak, earned)
                            val selected = draftAvatarFrame == frame.id
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = if (selected) BurnishedGold.copy(alpha = 0.2f) else WalnutSurfaceHigh,
                                border = BorderStroke(
                                    width = if (selected) 2.dp else 1.dp,
                                    color = if (selected) ChampagneGold else GlassBorder,
                                ),
                                modifier = Modifier
                                    .width(96.dp)
                                    .clickable(enabled = unlocked) {
                                        draftAvatarFrame = frame.id
                                    }
                                    .testTag("frame_option_${frame.id}"),
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 10.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(5.dp),
                                ) {
                                    Box(contentAlignment = Alignment.BottomEnd) {
                                        FramedAvatar(
                                            displayName = draftName.ifBlank { "P" },
                                            characterLook = draftLook,
                                            avatarId = draftAvatarId,
                                            avatarFrame = frame.id,
                                            customAvatarData = draftCustomData,
                                            size = 52.dp,
                                        )
                                        if (!unlocked) {
                                            Surface(
                                                shape = CircleShape,
                                                color = ObsidianBg,
                                                border = BorderStroke(1.dp, BurnishedGold.copy(alpha = 0.6f)),
                                                modifier = Modifier.size(20.dp),
                                            ) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    Icon(Icons.Rounded.Lock, contentDescription = "Locked", tint = ChampagneGold, modifier = Modifier.size(12.dp))
                                                }
                                            }
                                        }
                                    }
                                    Text(
                                        text = frame.label,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (selected) ChampagneGold else if (unlocked) IvoryText else MutedIvory,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    if (!unlocked) {
                                        Text(
                                            text = frame.unlockHint,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MutedIvory.copy(alpha = 0.72f),
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                            }
                        }
                    }
                } else if (selectedTab == 1) {
                    SectionLabel("Archetype & Prop")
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

                    SectionLabel("Hair Style")
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        CharacterHairStyle.entries.forEach { hs ->
                            SelectableChoiceChip(
                                label = hs.label,
                                selected = draftLook.hairStyle == hs,
                                onClick = { draftLook = draftLook.copy(hairStyle = hs) },
                                tag = "hairstyle_${hs.id}",
                            )
                        }
                    }

                    SectionLabel("Face / Expression")
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        CharacterFace.entries.forEach { face ->
                            SelectableChoiceChip(
                                label = face.label,
                                selected = draftLook.face == face,
                                onClick = { draftLook = draftLook.copy(face = face) },
                                tag = "face_${face.id}",
                            )
                        }
                    }

                    SectionLabel("Headgear & Accessory")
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
                } else {
                    OutlinedTextField(
                        value = draftName,
                        onValueChange = { if (it.length <= 24) draftName = it },
                        label = { Text("Display Name") },
                        singleLine = true,
                        supportingText = { Text("${draftName.length}/24", color = MutedIvory) },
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
                        supportingText = { Text("${draftBio.length}/80", color = MutedIvory) },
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
                            draftAvatarId,
                            draftAvatarFrame,
                            draftCustomData,
                        ) { result ->
                            isSaving = false
                            result.onSuccess { onDismiss() }
                                .onFailure { err ->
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

/** Rich animated Compose Canvas preview mirroring all 6 archetypes, props, hair styles, accessories & faces. */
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
                    colors = listOf(outfit.copy(alpha = 0.30f), WalnutSurfaceHigh, ObsidianBg),
                ),
            )
            .border(1.5.dp, BurnishedGold.copy(alpha = 0.72f), RoundedCornerShape(18.dp)),
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val cx = w * 0.5f
            val dy = bob

            // Cape / scarf behind body
            if (safe.style == CharacterStyle.KNIGHT || safe.style == CharacterStyle.MONARCH) {
                drawRoundRect(
                    color = if (safe.style == CharacterStyle.KNIGHT) outfit.copy(alpha = 0.7f) else Color(0xFF282236),
                    topLeft = Offset(cx - w * 0.28f, h * 0.54f + dy),
                    size = Size(w * 0.56f, h * 0.34f),
                    cornerRadius = CornerRadius(14f, 14f),
                )
            } else if (safe.style == CharacterStyle.ROGUE) {
                val scarf = Path().apply {
                    moveTo(cx + w * 0.14f, h * 0.52f + dy)
                    lineTo(cx + w * 0.40f, h * 0.64f + dy)
                    lineTo(cx + w * 0.32f, h * 0.78f + dy)
                    lineTo(cx + w * 0.10f, h * 0.60f + dy)
                    close()
                }
                drawPath(scarf, color = outfit.copy(alpha = 0.85f))
            }

            // Long hair back curtain
            val headCenter = Offset(cx, h * 0.37f + dy)
            val headR = w * 0.165f
            if (safe.hairStyle == CharacterHairStyle.LONG) {
                drawRoundRect(
                    color = hair,
                    topLeft = Offset(headCenter.x - headR * 1.15f, headCenter.y - headR * 0.2f),
                    size = Size(headR * 2.3f, headR * 1.8f),
                    cornerRadius = CornerRadius(14f, 14f),
                )
            } else if (safe.hairStyle == CharacterHairStyle.PONYTAIL) {
                drawCircle(hair, radius = headR * 0.50f, center = Offset(cx + headR * 1.05f, headCenter.y - headR * 0.12f))
                drawCircle(hair, radius = headR * 0.38f, center = Offset(cx + headR * 1.24f, headCenter.y + headR * 0.34f))
            }

            // Stool cushion edge at bottom
            drawRoundRect(
                color = Color(0xFF4A3122),
                topLeft = Offset(cx - w * 0.34f, h * 0.86f),
                size = Size(w * 0.68f, h * 0.13f),
                cornerRadius = CornerRadius(12f, 12f),
            )

            // Arms
            val armOffset = if (safe.style == CharacterStyle.TITAN) w * 0.34f else w * 0.28f
            val armW = if (safe.style == CharacterStyle.TITAN) w * 0.15f else w * 0.115f
            drawRoundRect(
                color = outfit,
                topLeft = Offset(cx - armOffset, h * 0.56f + dy),
                size = Size(armW, h * 0.25f),
                cornerRadius = CornerRadius(14f, 14f),
            )
            drawRoundRect(
                color = outfit,
                topLeft = Offset(cx + armOffset - armW, h * 0.56f + dy),
                size = Size(armW, h * 0.25f),
                cornerRadius = CornerRadius(14f, 14f),
            )
            drawCircle(skin, radius = if (safe.style == CharacterStyle.TITAN) w * 0.068f else w * 0.052f, center = Offset(cx - armOffset + armW * 0.5f, h * 0.80f + dy))
            drawCircle(skin, radius = if (safe.style == CharacterStyle.TITAN) w * 0.068f else w * 0.052f, center = Offset(cx + armOffset - armW * 0.5f, h * 0.80f + dy))

            // Torso shape by archetype
            val torsoHalf = when (safe.style) {
                CharacterStyle.TITAN -> w * 0.27f
                CharacterStyle.SAGE, CharacterStyle.MONARCH -> w * 0.21f
                else -> w * 0.19f
            }
            val bottomHalf = when (safe.style) {
                CharacterStyle.SAGE, CharacterStyle.MONARCH -> w * 0.28f
                CharacterStyle.TITAN -> w * 0.22f
                else -> w * 0.18f
            }
            val torsoPath = Path().apply {
                moveTo(cx - torsoHalf, h * 0.54f + dy)
                lineTo(cx + torsoHalf, h * 0.54f + dy)
                lineTo(cx + bottomHalf, h * 0.86f + dy)
                lineTo(cx - bottomHalf, h * 0.86f + dy)
                close()
            }
            drawPath(torsoPath, color = outfit)

            // Shoulder pauldrons / ruff / scarf collar
            when (safe.style) {
                CharacterStyle.KNIGHT -> {
                    drawCircle(BurnishedGold, radius = w * 0.085f, center = Offset(cx - w * 0.22f, h * 0.56f + dy))
                    drawCircle(BurnishedGold, radius = w * 0.085f, center = Offset(cx + w * 0.22f, h * 0.56f + dy))
                }
                CharacterStyle.TITAN -> {
                    drawCircle(Color(0xFF5A3B28), radius = w * 0.105f, center = Offset(cx - w * 0.28f, h * 0.56f + dy))
                    drawCircle(Color(0xFF5A3B28), radius = w * 0.105f, center = Offset(cx + w * 0.28f, h * 0.56f + dy))
                }
                CharacterStyle.SAGE, CharacterStyle.MONARCH -> {
                    drawRoundRect(
                        color = if (safe.style == CharacterStyle.MONARCH) BurnishedGold else ChampagneGold.copy(alpha = 0.72f),
                        topLeft = Offset(cx - w * 0.24f, h * 0.50f + dy),
                        size = Size(w * 0.48f, h * 0.09f),
                        cornerRadius = CornerRadius(14f, 14f),
                    )
                }
                CharacterStyle.ROGUE -> {
                    drawRoundRect(
                        color = outfit.copy(alpha = 0.95f),
                        topLeft = Offset(cx - w * 0.18f, h * 0.49f + dy),
                        size = Size(w * 0.36f, h * 0.08f),
                        cornerRadius = CornerRadius(14f, 14f),
                    )
                }
                CharacterStyle.CLASSIC -> Unit
            }

            // Chest emblem & props
            drawRoundRect(
                color = BurnishedGold,
                topLeft = Offset(cx - w * 0.055f, h * 0.64f + dy),
                size = Size(w * 0.11f, h * 0.085f),
                cornerRadius = CornerRadius(6f, 6f),
            )
            when (safe.style) {
                CharacterStyle.KNIGHT -> {
                    val shield = Path().apply {
                        moveTo(cx - w * 0.40f, h * 0.62f + dy)
                        lineTo(cx - w * 0.24f, h * 0.62f + dy)
                        lineTo(cx - w * 0.24f, h * 0.76f + dy)
                        lineTo(cx - w * 0.32f, h * 0.84f + dy)
                        lineTo(cx - w * 0.40f, h * 0.76f + dy)
                        close()
                    }
                    drawPath(shield, color = BurnishedGold)
                }
                CharacterStyle.SAGE -> {
                    drawLine(Color(0xFF6B4630), Offset(cx + w * 0.34f, h * 0.28f + dy), Offset(cx + w * 0.34f, h * 0.86f + dy), strokeWidth = 6f, cap = StrokeCap.Round)
                    drawCircle(Color(0xFF72E5FF), radius = w * 0.068f, center = Offset(cx + w * 0.34f, h * 0.26f + dy))
                }
                CharacterStyle.MONARCH -> {
                    drawLine(BurnishedGold, Offset(cx + w * 0.34f, h * 0.34f + dy), Offset(cx + w * 0.34f, h * 0.86f + dy), strokeWidth = 5f, cap = StrokeCap.Round)
                    drawCircle(outfit, radius = w * 0.056f, center = Offset(cx + w * 0.34f, h * 0.32f + dy))
                    drawCircle(BurnishedGold, radius = w * 0.056f, center = Offset(cx + w * 0.34f, h * 0.32f + dy), style = Stroke(width = 3f))
                }
                else -> Unit
            }

            // Neck & Head
            drawRoundRect(
                color = skin,
                topLeft = Offset(cx - w * 0.055f, h * 0.47f + dy),
                size = Size(w * 0.11f, h * 0.08f),
            )
            drawCircle(color = skin, radius = headR, center = headCenter)

            // Hair styles
            when (safe.hairStyle) {
                CharacterHairStyle.SHORT, CharacterHairStyle.PONYTAIL, CharacterHairStyle.LONG -> {
                    drawArc(
                        color = hair,
                        startAngle = 180f,
                        sweepAngle = 180f,
                        useCenter = true,
                        topLeft = Offset(headCenter.x - headR * 1.07f, headCenter.y - headR * 1.07f),
                        size = Size(headR * 2.14f, headR * 1.92f),
                    )
                }
                CharacterHairStyle.SPIKY -> {
                    drawArc(
                        color = hair,
                        startAngle = 180f,
                        sweepAngle = 180f,
                        useCenter = true,
                        topLeft = Offset(headCenter.x - headR * 1.05f, headCenter.y - headR * 1.05f),
                        size = Size(headR * 2.1f, headR * 1.75f),
                    )
                    val spikes = Path().apply {
                        moveTo(cx - headR * 0.85f, headCenter.y - headR * 0.55f)
                        lineTo(cx - headR * 0.95f, headCenter.y - headR * 1.30f)
                        lineTo(cx - headR * 0.32f, headCenter.y - headR * 0.95f)
                        lineTo(cx, headCenter.y - headR * 1.48f)
                        lineTo(cx + headR * 0.32f, headCenter.y - headR * 0.95f)
                        lineTo(cx + headR * 0.95f, headCenter.y - headR * 1.30f)
                        lineTo(cx + headR * 0.85f, headCenter.y - headR * 0.55f)
                        close()
                    }
                    drawPath(spikes, color = hair)
                }
                CharacterHairStyle.MOHAWK -> {
                    drawRoundRect(
                        color = hair,
                        topLeft = Offset(cx - headR * 0.22f, headCenter.y - headR * 1.42f),
                        size = Size(headR * 0.44f, headR * 0.65f),
                        cornerRadius = CornerRadius(10f, 10f),
                    )
                }
                CharacterHairStyle.BALD -> Unit
            }

            // Eyes & shine
            val eyeY = headCenter.y + headR * 0.08f
            val eyeDx = headR * 0.36f
            drawCircle(Color(0xFF191721), radius = headR * 0.13f, center = Offset(cx - eyeDx, eyeY))
            drawCircle(Color(0xFF191721), radius = headR * 0.13f, center = Offset(cx + eyeDx, eyeY))
            drawCircle(Color.White, radius = headR * 0.048f, center = Offset(cx - eyeDx + 2.5f, eyeY - 2.5f))
            drawCircle(Color.White, radius = headR * 0.048f, center = Offset(cx + eyeDx + 2.5f, eyeY - 2.5f))

            // Face customization
            when (safe.face) {
                CharacterFace.FIERCE -> {
                    drawLine(hair, Offset(cx - eyeDx - 7f, eyeY - 12f), Offset(cx - eyeDx + 6f, eyeY - 6f), strokeWidth = 4f, cap = StrokeCap.Round)
                    drawLine(hair, Offset(cx + eyeDx + 7f, eyeY - 12f), Offset(cx + eyeDx - 6f, eyeY - 6f), strokeWidth = 4f, cap = StrokeCap.Round)
                    drawLine(Color(0xFF4A2E22), Offset(cx - headR * 0.2f, headCenter.y + headR * 0.44f), Offset(cx + headR * 0.2f, headCenter.y + headR * 0.40f), strokeWidth = 3f, cap = StrokeCap.Round)
                }
                CharacterFace.BEARD -> {
                    val beard = Path().apply {
                        moveTo(cx - headR * 0.72f, headCenter.y + headR * 0.26f)
                        lineTo(cx + headR * 0.72f, headCenter.y + headR * 0.26f)
                        lineTo(cx, headCenter.y + headR * 1.24f)
                        close()
                    }
                    drawPath(beard, color = hair)
                }
                CharacterFace.SHADES -> {
                    val lensR = headR * 0.25f
                    drawCircle(Color(0xDD141821), radius = lensR, center = Offset(cx - eyeDx, eyeY))
                    drawCircle(Color(0xDD141821), radius = lensR, center = Offset(cx + eyeDx, eyeY))
                    drawCircle(BurnishedGold, radius = lensR, center = Offset(cx - eyeDx, eyeY), style = Stroke(width = 2.5f))
                    drawCircle(BurnishedGold, radius = lensR, center = Offset(cx + eyeDx, eyeY), style = Stroke(width = 2.5f))
                    drawLine(BurnishedGold, Offset(cx - eyeDx + lensR, eyeY), Offset(cx + eyeDx - lensR, eyeY), strokeWidth = 2.5f)
                }
                CharacterFace.SMILE -> {
                    drawArc(
                        color = Color(0xFF4A2E22).copy(alpha = 0.72f),
                        startAngle = 20f,
                        sweepAngle = 140f,
                        useCenter = false,
                        topLeft = Offset(cx - headR * 0.25f, headCenter.y + headR * 0.22f),
                        size = Size(headR * 0.50f, headR * 0.28f),
                        style = Stroke(width = 3f, cap = StrokeCap.Round),
                    )
                }
            }

            // Accessories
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
                CharacterAccessory.HELMET -> {
                    drawRoundRect(
                        color = BurnishedGold,
                        topLeft = Offset(cx - headR * 0.18f, headCenter.y - headR * 1.26f),
                        size = Size(headR * 0.36f, headR * 0.45f),
                        cornerRadius = CornerRadius(8f, 8f),
                    )
                    val plume = Path().apply {
                        moveTo(cx, headCenter.y - headR * 1.26f)
                        lineTo(cx + headR * 0.52f, headCenter.y - headR * 1.72f)
                        lineTo(cx + headR * 0.76f, headCenter.y - headR * 1.18f)
                        close()
                    }
                    drawPath(plume, color = Color(0xFFE53945))
                }
                CharacterAccessory.HEADPHONES -> {
                    drawArc(
                        color = BurnishedGold,
                        startAngle = 180f,
                        sweepAngle = 180f,
                        useCenter = false,
                        topLeft = Offset(headCenter.x - headR * 1.14f, headCenter.y - headR * 1.14f),
                        size = Size(headR * 2.28f, headR * 2.1f),
                        style = Stroke(width = 7f, cap = StrokeCap.Round),
                    )
                    drawRoundRect(color = outfit, topLeft = Offset(headCenter.x - headR * 1.28f, eyeY - headR * 0.28f), size = Size(headR * 0.32f, headR * 0.58f), cornerRadius = CornerRadius(10f, 10f))
                    drawRoundRect(color = outfit, topLeft = Offset(headCenter.x + headR * 0.96f, eyeY - headR * 0.28f), size = Size(headR * 0.32f, headR * 0.58f), cornerRadius = CornerRadius(10f, 10f))
                }
                CharacterAccessory.HALO -> {
                    drawOval(
                        color = ChampagneGold,
                        topLeft = Offset(cx - headR * 0.78f, headCenter.y - headR * 1.62f + bob * 0.6f),
                        size = Size(headR * 1.56f, headR * 0.36f),
                        style = Stroke(width = 5f),
                    )
                }
                CharacterAccessory.NONE -> Unit
            }
        }
    }
}
