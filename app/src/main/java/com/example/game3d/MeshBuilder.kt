package com.example.game3d

import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/** Interleaved vertex buffer: position (3), normal (3), uv (2) = 8 floats / vertex. */
class GlMesh(vertices: FloatArray) {
    val vertexCount: Int = vertices.size / STRIDE_FLOATS
    val buffer: FloatBuffer = ByteBuffer
        .allocateDirect(vertices.size * 4)
        .order(ByteOrder.nativeOrder())
        .asFloatBuffer()
        .apply {
            put(vertices)
            position(0)
        }

    companion object {
        const val STRIDE_FLOATS = 8
        const val STRIDE_BYTES = STRIDE_FLOATS * 4
    }
}

object MeshBuilder {

    /**
     * Generates a smooth lathe-revolved 3D Ludo pawn (height ~1.55, base radius 0.42).
     * Returns two meshes: the lacquered body and the gleaming metallic brass collar ring!
     */
    fun buildPawnBodyMesh(segments: Int = 24): GlMesh {
        // (radius, y) profile from felt base up to spherical crown finial
        val profile = listOf(
            0.00f to 0.00f,
            0.39f to 0.00f,
            0.42f to 0.05f,
            0.40f to 0.14f,
            0.34f to 0.21f,
            0.32f to 0.28f,
            0.28f to 0.46f,
            0.23f to 0.68f,
            0.18f to 0.88f,
            0.22f to 0.96f,
            0.16f to 1.04f,
            0.25f to 1.15f,
            0.29f to 1.27f,
            0.26f to 1.40f,
            0.17f to 1.50f,
            0.07f to 1.56f,
            0.00f to 1.58f,
        )
        return buildLatheMesh(profile, segments)
    }

    fun buildPawnCollarMesh(segments: Int = 24): GlMesh {
        val profile = listOf(
            0.16f to 0.89f,
            0.24f to 0.93f,
            0.255f to 0.97f,
            0.23f to 1.01f,
            0.16f to 1.04f,
        )
        return buildLatheMesh(profile, segments)
    }

    private fun buildLatheMesh(profile: List<Pair<Float, Float>>, segments: Int): GlMesh {
        val data = ArrayList<Float>(profile.size * segments * 6 * 8)

        fun radialNormal(i: Int): Pair<Float, Float> {
            val prev = profile[(i - 1).coerceAtLeast(0)]
            val next = profile[(i + 1).coerceAtMost(profile.lastIndex)]
            val dr = next.first - prev.first
            val dy = next.second - prev.second
            var nr = dy
            var ny = -dr
            val len = sqrt(nr * nr + ny * ny)
            if (len > 1e-5f) {
                nr /= len; ny /= len
            } else {
                nr = 1f; ny = 0f
            }
            return nr to ny
        }

        val normals = profile.indices.map { radialNormal(it) }

        fun addVert(r: Float, y: Float, nr: Float, ny: Float, angle: Float, u: Float, v: Float) {
            val c = cos(angle)
            val s = sin(angle)
            data.add(r * c); data.add(y); data.add(r * s)
            data.add(nr * c); data.add(ny); data.add(nr * s)
            data.add(u); data.add(v)
        }

        for (i in 0 until profile.lastIndex) {
            val (r0, y0) = profile[i]
            val (r1, y1) = profile[i + 1]
            val (nr0, ny0) = normals[i]
            val (nr1, ny1) = normals[i + 1]
            val v0 = i.toFloat() / profile.lastIndex
            val v1 = (i + 1).toFloat() / profile.lastIndex
            for (s in 0 until segments) {
                val a0 = (s.toFloat() / segments * 2.0 * PI).toFloat()
                val a1 = ((s + 1).toFloat() / segments * 2.0 * PI).toFloat()
                val u0 = s.toFloat() / segments
                val u1 = (s + 1).toFloat() / segments
                // Outward-facing CCW triangles
                addVert(r0, y0, nr0, ny0, a0, u0, v0)
                addVert(r1, y1, nr1, ny1, a0, u0, v1)
                addVert(r1, y1, nr1, ny1, a1, u1, v1)

                addVert(r0, y0, nr0, ny0, a0, u0, v0)
                addVert(r1, y1, nr1, ny1, a1, u1, v1)
                addVert(r0, y0, nr0, ny0, a1, u1, v0)
            }
        }
        return GlMesh(data.toFloatArray())
    }

    /**
     * Generates a beveled 3D cube die mapped cleanly to our 3x2 face atlas.
     * Local face normals match DicePhysicsEngine.FACE_NORMALS identically:
     *   1 -> +Y, 2 -> +Z, 3 -> +X, 4 -> -X, 5 -> -Z, 6 -> -Y
     */
    fun buildBeveledDiceMesh(half: Float = DicePhysicsEngine.HALF_SIZE): GlMesh {
        val data = ArrayList<Float>(6 * 6 * 8 + 12 * 6 * 8)

        fun faceUvBounds(faceIndex: Int): FloatArray {
            val col = faceIndex % 3
            val row = faceIndex / 3
            val u0 = col / 3f + 0.008f
            val u1 = (col + 1) / 3f - 0.008f
            val v0 = row / 2f + 0.008f
            val v1 = (row + 1) / 2f - 0.008f
            return floatArrayOf(u0, v0, u1, v1)
        }

        fun pushTri(
            p0: Vec3, p1: Vec3, p2: Vec3,
            n0: Vec3, n1: Vec3, n2: Vec3,
            u0: Float, v0: Float, u1: Float, v1: Float, u2: Float, v2: Float,
        ) {
            data.add(p0.x); data.add(p0.y); data.add(p0.z); data.add(n0.x); data.add(n0.y); data.add(n0.z); data.add(u0); data.add(v0)
            data.add(p1.x); data.add(p1.y); data.add(p1.z); data.add(n1.x); data.add(n1.y); data.add(n1.z); data.add(u1); data.add(v1)
            data.add(p2.x); data.add(p2.y); data.add(p2.z); data.add(n2.x); data.add(n2.y); data.add(n2.z); data.add(u2); data.add(v2)
        }

        // Subdivide each cube face into 6x6 grid and gently spherify corners for rounded specular edges
        val sub = 6
        val bevelBlend = 0.22f
        val faces = listOf(
            Triple(Vec3(0f, 1f, 0f), Vec3(1f, 0f, 0f), Vec3(0f, 0f, 1f)),   // 1: +Y
            Triple(Vec3(0f, 0f, 1f), Vec3(1f, 0f, 0f), Vec3(0f, -1f, 0f)),  // 2: +Z
            Triple(Vec3(1f, 0f, 0f), Vec3(0f, 0f, -1f), Vec3(0f, -1f, 0f)), // 3: +X
            Triple(Vec3(-1f, 0f, 0f), Vec3(0f, 0f, 1f), Vec3(0f, -1f, 0f)), // 4: -X
            Triple(Vec3(0f, 0f, -1f), Vec3(-1f, 0f, 0f), Vec3(0f, -1f, 0f)),// 5: -Z
            Triple(Vec3(0f, -1f, 0f), Vec3(1f, 0f, 0f), Vec3(0f, 0f, -1f)), // 6: -Y
        )

        fun roundedPoint(base: Vec3): Pair<Vec3, Vec3> {
            val s = base.normalized()
            val edgeDist = maxOf(
                kotlin.math.abs(base.x),
                kotlin.math.abs(base.y),
                kotlin.math.abs(base.z),
            )
            val cornerFactor = ((base.length() - edgeDist) / (sqrt(3f) - 1f)).coerceIn(0f, 1f)
            val rounded = base * (1f - cornerFactor * bevelBlend) + s * (half * 1.18f * cornerFactor * bevelBlend)
            // Blend cube normal toward spherical normal on edges for soft specular highlights
            val n = (Vec3(
                if (kotlin.math.abs(base.x) >= half - 1e-3f) kotlin.math.sign(base.x) else 0f,
                if (kotlin.math.abs(base.y) >= half - 1e-3f) kotlin.math.sign(base.y) else 0f,
                if (kotlin.math.abs(base.z) >= half - 1e-3f) kotlin.math.sign(base.z) else 0f,
            ).normalized() * (1f - cornerFactor * 0.55f) + s * (cornerFactor * 0.55f)).normalized()
            return rounded to n
        }

        for ((faceIdx, basis) in faces.withIndex()) {
            val (normal, right, down) = basis
            val uv = faceUvBounds(faceIdx)
            for (r in 0 until sub) {
                for (col in 0 until sub) {
                    val fx0 = col.toFloat() / sub
                    val fx1 = (col + 1).toFloat() / sub
                    val fy0 = r.toFloat() / sub
                    val fy1 = (r + 1).toFloat() / sub

                    val p00b = (normal + right * (fx0 * 2f - 1f) + down * (fy0 * 2f - 1f)) * half
                    val p10b = (normal + right * (fx1 * 2f - 1f) + down * (fy0 * 2f - 1f)) * half
                    val p11b = (normal + right * (fx1 * 2f - 1f) + down * (fy1 * 2f - 1f)) * half
                    val p01b = (normal + right * (fx0 * 2f - 1f) + down * (fy1 * 2f - 1f)) * half

                    val (p00, n00) = roundedPoint(p00b)
                    val (p10, n10) = roundedPoint(p10b)
                    val (p11, n11) = roundedPoint(p11b)
                    val (p01, n01) = roundedPoint(p01b)

                    val u0 = uv[0] + fx0 * (uv[2] - uv[0])
                    val u1 = uv[0] + fx1 * (uv[2] - uv[0])
                    val v0 = uv[1] + fy0 * (uv[3] - uv[1])
                    val v1 = uv[1] + fy1 * (uv[3] - uv[1])

                    pushTri(p00, p01, p11, n00, n01, n11, u0, v0, u0, v1, u1, v1)
                    pushTri(p00, p11, p10, n00, n11, n10, u0, v0, u1, v1, u1, v0)
                }
            }
        }
        return GlMesh(data.toFloatArray())
    }

    /** Horizontal quad centered at origin lying at y = 0, facing +Y. */
    fun buildPlaneQuad(halfX: Float, halfZ: Float, uvScale: Float = 1f): GlMesh {
        val verts = floatArrayOf(
            -halfX, 0f, -halfZ, 0f, 1f, 0f, 0f, 0f,
            -halfX, 0f, halfZ,  0f, 1f, 0f, 0f, uvScale,
            halfX,  0f, halfZ,  0f, 1f, 0f, uvScale, uvScale,

            -halfX, 0f, -halfZ, 0f, 1f, 0f, 0f, 0f,
            halfX,  0f, halfZ,  0f, 1f, 0f, uvScale, uvScale,
            halfX,  0f, -halfZ, 0f, 1f, 0f, uvScale, 0f,
        )
        return GlMesh(verts)
    }

    /** Unit box mesh centered at origin, used for walnut board frame rails, plinth, and particles. */
    fun buildBoxMesh(sx: Float, sy: Float, sz: Float, uvScale: Float = 1f): GlMesh {
        val hx = sx / 2f; val hy = sy / 2f; val hz = sz / 2f
        val d = ArrayList<Float>(36 * 8)

        fun face(
            p0: Vec3, p1: Vec3, p2: Vec3, p3: Vec3,
            n: Vec3,
        ) {
            fun add(p: Vec3, u: Float, v: Float) {
                d.add(p.x); d.add(p.y); d.add(p.z); d.add(n.x); d.add(n.y); d.add(n.z); d.add(u); d.add(v)
            }
            add(p0, 0f, 0f); add(p1, 0f, uvScale); add(p2, uvScale, uvScale)
            add(p0, 0f, 0f); add(p2, uvScale, uvScale); add(p3, uvScale, 0f)
        }

        // Top (+Y)
        face(Vec3(-hx, hy, -hz), Vec3(-hx, hy, hz), Vec3(hx, hy, hz), Vec3(hx, hy, -hz), Vec3(0f, 1f, 0f))
        // Bottom (-Y)
        face(Vec3(-hx, -hy, hz), Vec3(-hx, -hy, -hz), Vec3(hx, -hy, -hz), Vec3(hx, -hy, hz), Vec3(0f, -1f, 0f))
        // Front (+Z)
        face(Vec3(-hx, hy, hz), Vec3(-hx, -hy, hz), Vec3(hx, -hy, hz), Vec3(hx, hy, hz), Vec3(0f, 0f, 1f))
        // Back (-Z)
        face(Vec3(hx, hy, -hz), Vec3(hx, -hy, -hz), Vec3(-hx, -hy, -hz), Vec3(-hx, hy, -hz), Vec3(0f, 0f, -1f))
        // Right (+X)
        face(Vec3(hx, hy, hz), Vec3(hx, -hy, hz), Vec3(hx, -hy, -hz), Vec3(hx, hy, -hz), Vec3(1f, 0f, 0f))
        // Left (-X)
        face(Vec3(-hx, hy, -hz), Vec3(-hx, -hy, -hz), Vec3(-hx, -hy, hz), Vec3(-hx, hy, hz), Vec3(-1f, 0f, 0f))

        return GlMesh(d.toFloatArray())
    }
}
