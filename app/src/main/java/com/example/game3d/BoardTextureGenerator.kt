package com.example.game3d

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import com.example.data.BoardThemeSpec
import com.example.data.DiceThemeSpec
import com.example.data.ThemeCatalog
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/** Generates crisp procedural textures for the 3D Ludo board, marble die, walnut frame, shadows, and selection rings. */
object BoardTextureGenerator {

    private val RED_BASE = Color.rgb(198, 42, 54)
    private val RED_LIGHT = Color.rgb(232, 74, 86)
    private val GREEN_BASE = Color.rgb(30, 148, 82)
    private val GREEN_LIGHT = Color.rgb(52, 186, 108)
    private val YELLOW_BASE = Color.rgb(218, 152, 18)
    private val YELLOW_LIGHT = Color.rgb(244, 186, 48)
    private val BLUE_BASE = Color.rgb(36, 108, 224)
    private val BLUE_LIGHT = Color.rgb(66, 142, 248)
    private val GOLD = Color.rgb(230, 184, 76)
    private val GOLD_BRIGHT = Color.rgb(250, 222, 134)
    private val PARCHMENT = Color.rgb(246, 239, 224)
    private val PARCHMENT_ALT = Color.rgb(236, 226, 206)
    private val INK_BORDER = Color.rgb(88, 66, 46)

    fun createBoardTexture(theme: BoardThemeSpec = ThemeCatalog.BUILT_IN_BOARDS.first()): Bitmap {
        val size = 1024
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val cell = size / 15f

        val redBase = ThemeCatalog.parseColorSafe(theme.redHex, RED_BASE)
        val redLight = ThemeCatalog.parseColorSafe(theme.redLightHex, RED_LIGHT)
        val greenBase = ThemeCatalog.parseColorSafe(theme.greenHex, GREEN_BASE)
        val greenLight = ThemeCatalog.parseColorSafe(theme.greenLightHex, GREEN_LIGHT)
        val yellowBase = ThemeCatalog.parseColorSafe(theme.yellowHex, YELLOW_BASE)
        val yellowLight = ThemeCatalog.parseColorSafe(theme.yellowLightHex, YELLOW_LIGHT)
        val blueBase = ThemeCatalog.parseColorSafe(theme.blueHex, BLUE_BASE)
        val blueLight = ThemeCatalog.parseColorSafe(theme.blueLightHex, BLUE_LIGHT)
        val trimGold = ThemeCatalog.parseColorSafe(theme.trimGoldHex, GOLD)
        val parchment = ThemeCatalog.parseColorSafe(theme.parchmentHex, PARCHMENT)
        val parchmentAlt = ThemeCatalog.parseColorSafe(theme.parchmentAltHex, PARCHMENT_ALT)
        val tileLight = ThemeCatalog.parseColorSafe(theme.tileLightHex, Color.rgb(252, 247, 236))
        val tileDark = ThemeCatalog.parseColorSafe(theme.tileDarkHex, Color.rgb(242, 233, 214))
        val borderInk = ThemeCatalog.parseColorSafe(theme.borderInkHex, INK_BORDER)
        val yardInner = ThemeCatalog.parseColorSafe(theme.yardInnerHex, Color.rgb(250, 245, 234))

        // Base parchment fill
        c.drawColor(parchment)

        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = borderInk
            strokeWidth = 2.2f
        }

        // Subtle linen checker shading on track background
        for (row in 0 until 15) {
            for (col in 0 until 15) {
                val rect = RectF(col * cell, row * cell, (col + 1) * cell, (row + 1) * cell)
                paint.style = Paint.Style.FILL
                paint.color = if ((row + col) % 2 == 0) parchment else parchmentAlt
                c.drawRect(rect, paint)
            }
        }

        // Draw outer track cell tiles with slight bevel
        for (idx in LudoBoardGeometry.OUTER_TRACK.indices) {
            val g = LudoBoardGeometry.OUTER_TRACK[idx]
            val rect = RectF(g.col * cell + 2.5f, g.row * cell + 2.5f, (g.col + 1) * cell - 2.5f, (g.row + 1) * cell - 2.5f)
            val fillColor = when (idx) {
                0 -> redLight
                13 -> greenLight
                26 -> yellowLight
                39 -> blueLight
                else -> if (idx % 2 == 0) tileLight else tileDark
            }
            paint.shader = null
            paint.style = Paint.Style.FILL
            paint.color = fillColor
            c.drawRoundRect(rect, 7f, 7f, paint)
            stroke.color = if (idx in LudoBoardGeometry.SAFE_TRACK_INDICES) trimGold else Color.argb(120, Color.red(borderInk), Color.green(borderInk), Color.blue(borderInk))
            stroke.strokeWidth = if (idx in LudoBoardGeometry.SAFE_TRACK_INDICES) 4f else 2f
            c.drawRoundRect(rect, 7f, 7f, stroke)

            if (idx in LudoBoardGeometry.SAFE_TRACK_INDICES) {
                val starColor = if (idx == 0 || idx == 13 || idx == 26 || idx == 39) Color.WHITE else trimGold
                drawStar(c, (g.col + 0.5f) * cell, (g.row + 0.5f) * cell, cell * 0.28f, cell * 0.12f, starColor)
            }
        }

        // Draw directional entry arrows on bridge squares
        drawArrow(c, 0.5f * cell, 7.5f * cell, cell * 0.24f, 0f, redBase)
        drawArrow(c, 7.5f * cell, 0.5f * cell, cell * 0.24f, 90f, greenBase)
        drawArrow(c, 14.5f * cell, 7.5f * cell, cell * 0.24f, 180f, yellowBase)
        drawArrow(c, 7.5f * cell, 14.5f * cell, cell * 0.24f, 270f, blueBase)

        // Draw colored home stretches
        val stretchColors = listOf(redLight, greenLight, yellowLight, blueLight)
        for (seat in 0 until 4) {
            for (g in LudoBoardGeometry.HOME_STRETCHES[seat]) {
                val rect = RectF(g.col * cell + 2.5f, g.row * cell + 2.5f, (g.col + 1) * cell - 2.5f, (g.row + 1) * cell - 2.5f)
                paint.style = Paint.Style.FILL
                paint.color = stretchColors[seat]
                c.drawRoundRect(rect, 7f, 7f, paint)
                stroke.color = Color.argb(145, 255, 248, 224)
                stroke.strokeWidth = 2.4f
                c.drawRoundRect(rect, 7f, 7f, stroke)
            }
        }

        // Draw 4 luxurious corner yards
        drawYard(c, 0f, 0f, cell, redBase, redLight, trimGold, yardInner, LudoBoardGeometry.YARD_PEDESTALS[0])
        drawYard(c, 9f * cell, 0f, cell, greenBase, greenLight, trimGold, yardInner, LudoBoardGeometry.YARD_PEDESTALS[1])
        drawYard(c, 9f * cell, 9f * cell, cell, yellowBase, yellowLight, trimGold, yardInner, LudoBoardGeometry.YARD_PEDESTALS[2])
        drawYard(c, 0f, 9f * cell, cell, blueBase, blueLight, trimGold, yardInner, LudoBoardGeometry.YARD_PEDESTALS[3])

        // Draw center 4-color crown home square (cols 6..9, rows 6..9)
        val cx = 7.5f * cell
        val cy = 7.5f * cell
        val x0 = 6f * cell
        val y0 = 6f * cell
        val x1 = 9f * cell
        val y1 = 9f * cell

        drawHomeTriangle(c, x0, y0, x0, y1, cx, cy, redBase, redLight)
        drawHomeTriangle(c, x0, y0, x1, y0, cx, cy, greenBase, greenLight)
        drawHomeTriangle(c, x1, y0, x1, y1, cx, cy, yellowBase, yellowLight)
        drawHomeTriangle(c, x0, y1, x1, y1, cx, cy, blueBase, blueLight)

        // Gold border around center square & center medallion
        stroke.color = trimGold
        stroke.strokeWidth = 5f
        c.drawRect(x0, y0, x1, y1, stroke)

        paint.style = Paint.Style.FILL
        paint.shader = RadialGradient(cx, cy, cell * 0.56f, trimGold, Color.rgb(154, 110, 28), Shader.TileMode.CLAMP)
        c.drawCircle(cx, cy, cell * 0.44f, paint)
        paint.shader = null
        stroke.color = borderInk
        stroke.strokeWidth = 3f
        c.drawCircle(cx, cy, cell * 0.44f, stroke)
        drawStar(c, cx, cy, cell * 0.28f, cell * 0.13f, Color.WHITE)

        // Crisp inlaid gold hairline border around whole playing surface
        stroke.color = trimGold
        stroke.strokeWidth = 8f
        c.drawRect(4f, 4f, size - 4f, size - 4f, stroke)

        return bmp
    }

    private fun drawYard(
        c: Canvas,
        left: Float,
        top: Float,
        cell: Float,
        baseColor: Int,
        lightColor: Int,
        trimGold: Int,
        innerColor: Int,
        pedestals: List<LudoBoardGeometry.GridCell>,
    ) {
        val yardSize = 6f * cell
        val outer = RectF(left + 2f, top + 2f, left + yardSize - 2f, top + yardSize - 2f)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.shader = LinearGradient(left, top, left + yardSize, top + yardSize, lightColor, baseColor, Shader.TileMode.CLAMP)
        c.drawRoundRect(outer, 18f, 18f, p)
        p.shader = null

        val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = trimGold
            strokeWidth = 4.5f
        }
        c.drawRoundRect(outer, 18f, 18f, stroke)

        // Recessed inner diamond card
        val inset = cell * 0.72f
        val inner = RectF(left + inset, top + inset, left + yardSize - inset, top + yardSize - inset)
        p.color = innerColor
        c.drawRoundRect(inner, 24f, 24f, p)
        stroke.color = Color.argb(145, Color.red(trimGold), Color.green(trimGold), Color.blue(trimGold))
        stroke.strokeWidth = 3f
        c.drawRoundRect(inner, 24f, 24f, stroke)

        // 4 circular recessed pawn pedestals
        for (ped in pedestals) {
            val px = (ped.col + 0.5f) * cell
            val py = (ped.row + 0.5f) * cell
            val r = cell * 0.58f
            p.shader = RadialGradient(px, py, r, Color.WHITE, Color.rgb(225, 214, 194), Shader.TileMode.CLAMP)
            c.drawCircle(px, py, r, p)
            p.shader = null
            stroke.color = baseColor
            stroke.strokeWidth = 6f
            c.drawCircle(px, py, r - 3f, stroke)
            stroke.color = trimGold
            stroke.strokeWidth = 2f
            c.drawCircle(px, py, r + 4f, stroke)
        }
    }

    private fun drawHomeTriangle(
        c: Canvas,
        x1: Float, y1: Float,
        x2: Float, y2: Float,
        cx: Float, cy: Float,
        base: Int,
        light: Int,
    ) {
        val path = Path().apply {
            moveTo(x1, y1); lineTo(x2, y2); lineTo(cx, cy); close()
        }
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.shader = LinearGradient((x1 + x2) / 2f, (y1 + y2) / 2f, cx, cy, light, base, Shader.TileMode.CLAMP)
        c.drawPath(path, p)
        p.shader = null
        p.style = Paint.Style.STROKE
        p.color = Color.argb(190, 245, 224, 152)
        p.strokeWidth = 3f
        c.drawPath(path, p)
    }

    private fun drawStar(c: Canvas, cx: Float, cy: Float, outerR: Float, innerR: Float, color: Int) {
        val path = Path()
        val points = 8
        for (i in 0 until points * 2) {
            val r = if (i % 2 == 0) outerR else innerR
            val angle = (i * PI / points - PI / 2.0).toFloat()
            val x = cx + cos(angle) * r
            val y = cy + sin(angle) * r
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        path.close()
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            this.color = color
        }
        c.drawPath(path, p)
        p.style = Paint.Style.STROKE
        p.color = Color.argb(120, 74, 48, 12)
        p.strokeWidth = 2f
        c.drawPath(path, p)
    }

    private fun drawArrow(c: Canvas, cx: Float, cy: Float, size: Float, rotationDeg: Float, color: Int) {
        c.save()
        c.translate(cx, cy)
        c.rotate(rotationDeg)
        val path = Path().apply {
            moveTo(size, 0f)
            lineTo(-size * 0.7f, -size * 0.65f)
            lineTo(-size * 0.3f, 0f)
            lineTo(-size * 0.7f, size * 0.65f)
            close()
        }
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            this.color = color
        }
        c.drawPath(path, p)
        c.restore()
    }

    /** 3x2 texture atlas for die faces 1..6 driven by the active DiceThemeSpec. */
    fun createDiceAtlasTexture(theme: DiceThemeSpec = ThemeCatalog.BUILT_IN_DICE.first()): Bitmap {
        val tile = 256
        val bmp = Bitmap.createBitmap(tile * 3, tile * 2, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        val rng = Random(7)

        val faceLight = ThemeCatalog.parseColorSafe(theme.faceLightHex, Color.rgb(255, 252, 244))
        val faceDark = ThemeCatalog.parseColorSafe(theme.faceDarkHex, Color.rgb(228, 217, 198))
        val veinColor = ThemeCatalog.parseColorSafe(theme.veinHex, Color.rgb(150, 130, 102))
        val edgeColor = ThemeCatalog.parseColorSafe(theme.edgeHex, Color.rgb(190, 168, 128))
        val pipPrimary = ThemeCatalog.parseColorSafe(theme.pipPrimaryHex, Color.rgb(32, 28, 36))
        val pipPrimaryLight = ThemeCatalog.parseColorSafe(theme.pipPrimaryLightHex, Color.rgb(72, 66, 82))
        val pipAccent = ThemeCatalog.parseColorSafe(theme.pipAccentHex, RED_BASE)
        val pipAccentLight = ThemeCatalog.parseColorSafe(theme.pipAccentLightHex, RED_LIGHT)
        val pipRim = ThemeCatalog.parseColorSafe(theme.pipRimHex, GOLD)

        for (face in 1..6) {
            val idx = face - 1
            val ox = (idx % 3) * tile
            val oy = (idx / 3) * tile
            val rect = RectF(ox.toFloat(), oy.toFloat(), (ox + tile).toFloat(), (oy + tile).toFloat())

            // Base radial gradient
            p.shader = RadialGradient(
                ox + tile * 0.5f, oy + tile * 0.48f, tile * 0.75f,
                faceLight,
                faceDark,
                Shader.TileMode.CLAMP,
            )
            c.drawRect(rect, p)
            p.shader = null

            // Subtle veining
            p.style = Paint.Style.STROKE
            p.color = Color.argb(38, Color.red(veinColor), Color.green(veinColor), Color.blue(veinColor))
            p.strokeWidth = 3f
            repeat(5) {
                val path = Path()
                val startX = ox + rng.nextFloat() * tile
                val startY = oy + rng.nextFloat() * tile
                path.moveTo(startX, startY)
                path.quadTo(
                    ox + rng.nextFloat() * tile, oy + rng.nextFloat() * tile,
                    ox + rng.nextFloat() * tile, oy + rng.nextFloat() * tile,
                )
                c.drawPath(path, p)
            }

            // Soft beveled edge inset
            p.style = Paint.Style.STROKE
            p.color = Color.argb(145, Color.red(edgeColor), Color.green(edgeColor), Color.blue(edgeColor))
            p.strokeWidth = 10f
            c.drawRoundRect(
                RectF(ox + 12f, oy + 12f, ox + tile - 12f, oy + tile - 12f),
                32f, 32f, p,
            )

            // Recessed pips
            val pipR = if (face == 1) tile * 0.125f else tile * 0.088f
            val pipColor = if (face == 1 || face == 4) pipAccent else pipPrimary
            val pipHighlight = if (face == 1 || face == 4) pipAccentLight else pipPrimaryLight
            val lo = 0.28f; val mid = 0.50f; val hi = 0.72f
            val coords = when (face) {
                1 -> listOf(mid to mid)
                2 -> listOf(lo to lo, hi to hi)
                3 -> listOf(lo to lo, mid to mid, hi to hi)
                4 -> listOf(lo to lo, hi to lo, lo to hi, hi to hi)
                5 -> listOf(lo to lo, hi to lo, mid to mid, lo to hi, hi to hi)
                else -> listOf(lo to lo, hi to lo, lo to mid, hi to mid, lo to hi, hi to hi)
            }
            for ((u, v) in coords) {
                val px = ox + u * tile
                val py = oy + v * tile
                p.style = Paint.Style.FILL
                p.color = pipRim
                c.drawCircle(px, py, pipR + 3.5f, p)
                p.shader = RadialGradient(px - pipR * 0.25f, py - pipR * 0.25f, pipR * 1.1f, pipHighlight, pipColor, Shader.TileMode.CLAMP)
                c.drawCircle(px, py, pipR, p)
                p.shader = null
            }
        }
        return bmp
    }

    /** Rich dark walnut wood texture for board frame & surrounding table. */
    fun createWalnutTexture(): Bitmap {
        val size = 512
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.rgb(68, 42, 26))
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        val rng = Random(123)
        for (y in 0 until size step 2) {
            val wave = sin(y * 0.045).toFloat() * 14f + sin(y * 0.13).toFloat() * 6f
            val tone = (wave + rng.nextInt(-6, 7)).toInt()
            val r = (74 + tone).coerceIn(36, 118)
            val g = (45 + (tone * 0.6f).toInt()).coerceIn(22, 78)
            val b = (28 + (tone * 0.4f).toInt()).coerceIn(14, 52)
            p.color = Color.rgb(r, g, b)
            p.strokeWidth = 2.4f
            c.drawLine(0f, y.toFloat(), size.toFloat(), y.toFloat() + rng.nextFloat() * 4f - 2f, p)
        }
        return bmp
    }

    fun createContactShadowTexture(): Bitmap {
        val size = 128
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                size / 2f, size / 2f, size / 2f,
                intArrayOf(Color.argb(175, 10, 6, 14), Color.argb(90, 10, 6, 14), Color.argb(0, 10, 6, 14)),
                floatArrayOf(0f, 0.55f, 1f),
                Shader.TileMode.CLAMP,
            )
        }
        c.drawCircle(size / 2f, size / 2f, size / 2f, p)
        return bmp
    }

    fun createHaloRingTexture(): Bitmap {
        val size = 128
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                size / 2f, size / 2f, size / 2f,
                intArrayOf(
                    Color.argb(0, 255, 224, 120),
                    Color.argb(20, 255, 224, 120),
                    Color.argb(245, 255, 228, 130),
                    Color.argb(180, 230, 184, 76),
                    Color.argb(0, 230, 184, 76),
                ),
                floatArrayOf(0f, 0.55f, 0.72f, 0.85f, 1f),
                Shader.TileMode.CLAMP,
            )
        }
        c.drawCircle(size / 2f, size / 2f, size / 2f, p)
        return bmp
    }
}
