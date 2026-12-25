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

    fun createBoardTexture(): Bitmap {
        val size = 1024
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val cell = size / 15f

        // Base parchment fill
        c.drawColor(PARCHMENT)

        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = INK_BORDER
            strokeWidth = 2.2f
        }

        // Subtle warm linen checker shading on track background
        for (row in 0 until 15) {
            for (col in 0 until 15) {
                val rect = RectF(col * cell, row * cell, (col + 1) * cell, (row + 1) * cell)
                paint.style = Paint.Style.FILL
                paint.color = if ((row + col) % 2 == 0) PARCHMENT else PARCHMENT_ALT
                c.drawRect(rect, paint)
            }
        }

        // Draw outer track cell tiles with slight bevel
        for (idx in LudoBoardGeometry.OUTER_TRACK.indices) {
            val g = LudoBoardGeometry.OUTER_TRACK[idx]
            val rect = RectF(g.col * cell + 2.5f, g.row * cell + 2.5f, (g.col + 1) * cell - 2.5f, (g.row + 1) * cell - 2.5f)
            val fillColor = when (idx) {
                0 -> RED_LIGHT
                13 -> GREEN_LIGHT
                26 -> YELLOW_LIGHT
                39 -> BLUE_LIGHT
                else -> if (idx % 2 == 0) Color.rgb(252, 247, 236) else Color.rgb(242, 233, 214)
            }
            paint.shader = null
            paint.style = Paint.Style.FILL
            paint.color = fillColor
            c.drawRoundRect(rect, 7f, 7f, paint)
            stroke.color = if (idx in LudoBoardGeometry.SAFE_TRACK_INDICES) GOLD else Color.argb(110, 88, 66, 46)
            stroke.strokeWidth = if (idx in LudoBoardGeometry.SAFE_TRACK_INDICES) 4f else 2f
            c.drawRoundRect(rect, 7f, 7f, stroke)

            if (idx in LudoBoardGeometry.SAFE_TRACK_INDICES) {
                val starColor = if (idx == 0 || idx == 13 || idx == 26 || idx == 39) Color.WHITE else GOLD
                drawStar(c, (g.col + 0.5f) * cell, (g.row + 0.5f) * cell, cell * 0.28f, cell * 0.12f, starColor)
            }
        }

        // Draw directional entry arrows on bridge squares
        drawArrow(c, 0.5f * cell, 7.5f * cell, cell * 0.24f, 0f, RED_BASE)
        drawArrow(c, 7.5f * cell, 0.5f * cell, cell * 0.24f, 90f, GREEN_BASE)
        drawArrow(c, 14.5f * cell, 7.5f * cell, cell * 0.24f, 180f, YELLOW_BASE)
        drawArrow(c, 7.5f * cell, 14.5f * cell, cell * 0.24f, 270f, BLUE_BASE)

        // Draw colored home stretches
        val stretchColors = listOf(RED_LIGHT, GREEN_LIGHT, YELLOW_LIGHT, BLUE_LIGHT)
        for (seat in 0 until 4) {
            for (g in LudoBoardGeometry.HOME_STRETCHES[seat]) {
                val rect = RectF(g.col * cell + 2.5f, g.row * cell + 2.5f, (g.col + 1) * cell - 2.5f, (g.row + 1) * cell - 2.5f)
                paint.style = Paint.Style.FILL
                paint.color = stretchColors[seat]
                c.drawRoundRect(rect, 7f, 7f, paint)
                stroke.color = Color.argb(140, 255, 248, 224)
                stroke.strokeWidth = 2.4f
                c.drawRoundRect(rect, 7f, 7f, stroke)
            }
        }

        // Draw 4 luxurious corner yards
        drawYard(c, 0f, 0f, cell, RED_BASE, RED_LIGHT, LudoBoardGeometry.YARD_PEDESTALS[0])
        drawYard(c, 9f * cell, 0f, cell, GREEN_BASE, GREEN_LIGHT, LudoBoardGeometry.YARD_PEDESTALS[1])
        drawYard(c, 9f * cell, 9f * cell, cell, YELLOW_BASE, YELLOW_LIGHT, LudoBoardGeometry.YARD_PEDESTALS[2])
        drawYard(c, 0f, 9f * cell, cell, BLUE_BASE, BLUE_LIGHT, LudoBoardGeometry.YARD_PEDESTALS[3])

        // Draw center 4-color crown home square (cols 6..9, rows 6..9)
        val cx = 7.5f * cell
        val cy = 7.5f * cell
        val x0 = 6f * cell
        val y0 = 6f * cell
        val x1 = 9f * cell
        val y1 = 9f * cell

        drawHomeTriangle(c, x0, y0, x0, y1, cx, cy, RED_BASE, RED_LIGHT)
        drawHomeTriangle(c, x0, y0, x1, y0, cx, cy, GREEN_BASE, GREEN_LIGHT)
        drawHomeTriangle(c, x1, y0, x1, y1, cx, cy, YELLOW_BASE, YELLOW_LIGHT)
        drawHomeTriangle(c, x0, y1, x1, y1, cx, cy, BLUE_BASE, BLUE_LIGHT)

        // Gold border around center square & center medallion
        stroke.color = GOLD
        stroke.strokeWidth = 5f
        c.drawRect(x0, y0, x1, y1, stroke)

        paint.style = Paint.Style.FILL
        paint.shader = RadialGradient(cx, cy, cell * 0.56f, GOLD_BRIGHT, Color.rgb(168, 120, 32), Shader.TileMode.CLAMP)
        c.drawCircle(cx, cy, cell * 0.44f, paint)
        paint.shader = null
        stroke.color = Color.rgb(74, 48, 12)
        stroke.strokeWidth = 3f
        c.drawCircle(cx, cy, cell * 0.44f, stroke)
        drawStar(c, cx, cy, cell * 0.28f, cell * 0.13f, Color.WHITE)

        // Crisp inlaid gold hairline border around whole playing surface
        stroke.color = GOLD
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
            color = GOLD
            strokeWidth = 4.5f
        }
        c.drawRoundRect(outer, 18f, 18f, stroke)

        // Recessed ivory inner diamond card
        val inset = cell * 0.72f
        val inner = RectF(left + inset, top + inset, left + yardSize - inset, top + yardSize - inset)
        p.color = Color.rgb(250, 245, 234)
        c.drawRoundRect(inner, 24f, 24f, p)
        stroke.color = Color.argb(140, 184, 140, 50)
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
            stroke.color = GOLD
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

    /** 3x2 texture atlas for die faces 1..6 (ivory marble with gold-rimmed recessed pips). */
    fun createDiceAtlasTexture(): Bitmap {
        val tile = 256
        val bmp = Bitmap.createBitmap(tile * 3, tile * 2, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        val rng = Random(7)

        for (face in 1..6) {
            val idx = face - 1
            val ox = (idx % 3) * tile
            val oy = (idx / 3) * tile
            val rect = RectF(ox.toFloat(), oy.toFloat(), (ox + tile).toFloat(), (oy + tile).toFloat())

            // Warm ivory base gradient
            p.shader = RadialGradient(
                ox + tile * 0.5f, oy + tile * 0.48f, tile * 0.75f,
                Color.rgb(255, 252, 244),
                Color.rgb(228, 217, 198),
                Shader.TileMode.CLAMP,
            )
            c.drawRect(rect, p)
            p.shader = null

            // Subtle marble veining
            p.style = Paint.Style.STROKE
            p.color = Color.argb(26, 150, 130, 102)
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
            p.color = Color.argb(120, 190, 168, 128)
            p.strokeWidth = 10f
            c.drawRoundRect(
                RectF(ox + 12f, oy + 12f, ox + tile - 12f, oy + tile - 12f),
                32f, 32f, p,
            )

            // Recessed pips
            val pipR = if (face == 1) tile * 0.125f else tile * 0.088f
            val pipColor = if (face == 1 || face == 4) RED_BASE else Color.rgb(32, 28, 36)
            val pipHighlight = if (face == 1 || face == 4) RED_LIGHT else Color.rgb(72, 66, 82)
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
                // Gold recessed rim
                p.style = Paint.Style.FILL
                p.color = GOLD
                c.drawCircle(px, py, pipR + 3.5f, p)
                // Inner pip bowl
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
