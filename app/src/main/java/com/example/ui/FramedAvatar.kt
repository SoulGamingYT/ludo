package com.example.ui

import android.graphics.BitmapFactory
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.data.AvatarFrame
import com.example.data.AvatarImageEncoder
import com.example.data.PresetAvatar
import com.example.game3d.CharacterLook
import com.example.game3d.CharacterPalettes
import com.example.ui.theme.BurnishedGold
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.IvoryText
import com.example.ui.theme.LudoEmerald
import com.example.ui.theme.LudoRuby
import com.example.ui.theme.LudoSapphire
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Reusable circular avatar supporting initial, stylized 3D character emblem,
 * bundled VIP portraits, and custom uploaded photo data URIs, wrapped in a
 * luxury Canvas-drawn avatar frame.
 */
@Composable
fun FramedAvatar(
    displayName: String,
    characterLook: CharacterLook,
    avatarId: String,
    avatarFrame: String,
    customAvatarData: String,
    size: Dp,
    modifier: Modifier = Modifier,
) {
    val frame = remember(avatarFrame) { AvatarFrame.fromId(avatarFrame) }
    val preset = remember(avatarId) { PresetAvatar.fromId(avatarId) }
    val customBitmap = remember(customAvatarData) {
        val bytes = AvatarImageEncoder.decodeDataUriBytes(customAvatarData) ?: return@remember null
        try {
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
        } catch (_: Exception) {
            null
        }
    }
    val look = remember(characterLook) { characterLook.normalized() }
    val outfitColor = CharacterPalettes.OUTFIT_COLORS[look.outfitIndex]
    val ringPad = when (frame) {
        AvatarFrame.NONE -> 1.5.dp
        AvatarFrame.IMPERIAL_CROWN, AvatarFrame.OBSIDIAN_DIAMOND -> (size * 0.11f).coerceAtLeast(3.5.dp)
        else -> (size * 0.085f).coerceAtLeast(2.5.dp)
    }

    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center,
    ) {
        // Inner clipped avatar image / emblem / initial
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(ringPad)
                .clip(CircleShape)
                .background(outfitColor),
            contentAlignment = Alignment.Center,
        ) {
            when {
                preset == PresetAvatar.CUSTOM && customBitmap != null -> {
                    Image(
                        bitmap = customBitmap,
                        contentDescription = "$displayName custom avatar",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                }

                preset.drawableRes != null -> {
                    val context = LocalContext.current
                    val resId = preset.drawableRes
                    if (LocalInspectionMode.current) {
                        Image(
                            painter = painterResource(id = resId),
                            contentDescription = "$displayName avatar",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    } else {
                        AsyncImage(
                            model = ImageRequest.Builder(context)
                                .data(resId)
                                .crossfade(true)
                                .build(),
                            contentDescription = "$displayName avatar",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }

                preset == PresetAvatar.CHARACTER -> {
                    MiniCharacterEmblem(
                        look = look,
                        modifier = Modifier.fillMaxSize(),
                    )
                }

                else -> {
                    Text(
                        text = displayName.firstOrNull()?.uppercase() ?: "P",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontSize = (size.value * 0.36f).coerceIn(12f, 36f).sp,
                            fontWeight = FontWeight.Bold,
                        ),
                        color = IvoryText,
                    )
                }
            }
        }

        // Outer luxury VIP frame overlay
        AvatarFrameOverlay(
            frame = frame,
            modifier = Modifier.fillMaxSize(),
        )
    }
}

@Composable
private fun MiniCharacterEmblem(
    look: CharacterLook,
    modifier: Modifier = Modifier,
) {
    val skin = CharacterPalettes.SKIN_COLORS[look.skinIndex]
    val hair = CharacterPalettes.HAIR_COLORS[look.hairIndex]
    val outfit = CharacterPalettes.OUTFIT_COLORS[look.outfitIndex]
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val cx = w / 2f
        drawRect(
            brush = Brush.verticalGradient(
                listOf(outfit.copy(alpha = 0.7f), outfit.copy(alpha = 0.96f)),
            ),
        )
        // Shoulders
        drawCircle(
            color = outfit,
            radius = w * 0.36f,
            center = Offset(cx, h * 0.96f),
        )
        // Head
        drawCircle(
            color = skin,
            radius = w * 0.25f,
            center = Offset(cx, h * 0.45f),
        )
        // Hair arc
        drawCircle(
            color = hair,
            radius = w * 0.26f,
            center = Offset(cx, h * 0.33f),
        )
        drawCircle(
            color = skin,
            radius = w * 0.22f,
            center = Offset(cx, h * 0.47f),
        )
        // Eyes
        drawCircle(color = Color(0xFF1F1612), radius = w * 0.032f, center = Offset(cx - w * 0.085f, h * 0.45f))
        drawCircle(color = Color(0xFF1F1612), radius = w * 0.032f, center = Offset(cx + w * 0.085f, h * 0.45f))
        // Subtle smile
        drawArc(
            color = Color(0xFF4A251B),
            startAngle = 15f,
            sweepAngle = 150f,
            useCenter = false,
            topLeft = Offset(cx - w * 0.08f, h * 0.49f),
            size = androidx.compose.ui.geometry.Size(w * 0.16f, h * 0.10f),
            style = Stroke(width = (w * 0.024f).coerceAtLeast(1.4f), cap = StrokeCap.Round),
        )
    }
}

@Composable
private fun AvatarFrameOverlay(
    frame: AvatarFrame,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val stroke = (size.minDimension * 0.072f).coerceAtLeast(2.2f)
        val radius = (size.minDimension - stroke) / 2f
        val center = Offset(size.width / 2f, size.height / 2f)

        when (frame) {
            AvatarFrame.NONE -> {
                drawCircle(
                    color = Color.White.copy(alpha = 0.28f),
                    radius = radius,
                    center = center,
                    style = Stroke(width = (stroke * 0.45f).coerceAtLeast(1.2f)),
                )
            }

            AvatarFrame.CLASSIC_GOLD -> {
                drawCircle(
                    brush = Brush.sweepGradient(
                        listOf(ChampagneGold, BurnishedGold, Color(0xFF9C6F1E), ChampagneGold),
                        center = center,
                    ),
                    radius = radius,
                    center = center,
                    style = Stroke(width = stroke),
                )
                drawCircle(
                    color = ChampagneGold.copy(alpha = 0.45f),
                    radius = radius - stroke * 0.65f,
                    center = center,
                    style = Stroke(width = 1f),
                )
            }

            AvatarFrame.ROYAL_EMERALD -> {
                drawCircle(
                    brush = Brush.linearGradient(
                        listOf(Color(0xFF6EF5B5), LudoEmerald, Color(0xFF0A4730), ChampagneGold),
                    ),
                    radius = radius,
                    center = center,
                    style = Stroke(width = stroke * 1.05f),
                )
                drawGemPoints(center, radius, stroke, Color(0xFF9BFFD0), count = 4, startDeg = -90.0)
            }

            AvatarFrame.RUBY_ELITE -> {
                drawCircle(
                    brush = Brush.linearGradient(
                        listOf(Color(0xFFFF8F9B), LudoRuby, Color(0xFF5D0E1B), ChampagneGold),
                    ),
                    radius = radius,
                    center = center,
                    style = Stroke(width = stroke * 1.05f),
                )
                drawGemPoints(center, radius, stroke, Color(0xFFFFC1C7), count = 4, startDeg = -45.0)
            }

            AvatarFrame.SAPPHIRE_FROST -> {
                drawCircle(
                    brush = Brush.sweepGradient(
                        listOf(Color(0xFFBCE6FF), LudoSapphire, Color(0xFF0C2A5A), Color(0xFF9BD9FF), Color(0xFFBCE6FF)),
                        center = center,
                    ),
                    radius = radius,
                    center = center,
                    style = Stroke(width = stroke * 1.05f),
                )
                drawGemPoints(center, radius, stroke, Color(0xFFD9F3FF), count = 4, startDeg = -90.0)
            }

            AvatarFrame.IMPERIAL_CROWN -> {
                drawCircle(
                    brush = Brush.sweepGradient(
                        listOf(ChampagneGold, Color(0xFFFFF3C4), BurnishedGold, Color(0xFFB7791F), ChampagneGold),
                        center = center,
                    ),
                    radius = radius,
                    center = center,
                    style = Stroke(width = stroke * 1.15f),
                )
                drawCircle(
                    color = Color(0xFFFFDF8E).copy(alpha = 0.65f),
                    radius = radius - stroke * 0.72f,
                    center = center,
                    style = Stroke(width = 1.4f),
                )
                drawGemPoints(center, radius, stroke * 0.9f, LudoRuby, count = 4, startDeg = 0.0)
                // Top miniature crown jewel emblem
                val crownW = size.minDimension * 0.34f
                val crownH = size.minDimension * 0.16f
                val baseY = stroke * 0.75f + crownH * 0.15f
                val path = Path().apply {
                    moveTo(center.x - crownW * 0.5f, baseY)
                    lineTo(center.x - crownW * 0.42f, baseY - crownH * 0.75f)
                    lineTo(center.x - crownW * 0.18f, baseY - crownH * 0.32f)
                    lineTo(center.x, baseY - crownH)
                    lineTo(center.x + crownW * 0.18f, baseY - crownH * 0.32f)
                    lineTo(center.x + crownW * 0.42f, baseY - crownH * 0.75f)
                    lineTo(center.x + crownW * 0.5f, baseY)
                    close()
                }
                drawPath(path = path, color = ChampagneGold)
                drawPath(path = path, color = Color(0xFF6B4708), style = Stroke(width = 1.1f))
                drawCircle(color = LudoRuby, radius = (crownH * 0.22f).coerceAtLeast(1.8f), center = Offset(center.x, baseY - crownH * 0.36f))
            }

            AvatarFrame.OBSIDIAN_DIAMOND -> {
                drawCircle(
                    brush = Brush.sweepGradient(
                        listOf(Color(0xFF1D1A2B), Color(0xFF8BE9FD), Color(0xFFF6E05E), Color(0xFF1D1A2B), Color(0xFF9F7AEA), Color(0xFF1D1A2B)),
                        center = center,
                    ),
                    radius = radius,
                    center = center,
                    style = Stroke(width = stroke * 1.18f),
                )
                drawCircle(
                    color = Color(0xFFC4F1FF).copy(alpha = 0.75f),
                    radius = radius - stroke * 0.76f,
                    center = center,
                    style = Stroke(width = 1.4f),
                )
                drawGemPoints(center, radius, stroke, Color(0xFFE0FAFF), count = 6, startDeg = -90.0)
            }
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawGemPoints(
    center: Offset,
    radius: Float,
    stroke: Float,
    gemColor: Color,
    count: Int,
    startDeg: Double,
) {
    val gemR = (stroke * 0.44f).coerceAtLeast(1.8f)
    for (i in 0 until count) {
        val rad = (startDeg + i * (360.0 / count)) * PI / 180.0
        val pt = Offset(
            x = center.x + (cos(rad) * radius).toFloat(),
            y = center.y + (sin(rad) * radius).toFloat(),
        )
        drawCircle(color = Color(0xFF1E140B), radius = gemR + 1f, center = pt)
        drawCircle(color = gemColor, radius = gemR, center = pt)
    }
}
