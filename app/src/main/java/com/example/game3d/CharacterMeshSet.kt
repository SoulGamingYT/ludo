package com.example.game3d

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/** Procedural 3D mesh collection for distinct stylized archetypes seated beside the Ludo table. */
class CharacterMeshSet {
    val stoolSeat: GlMesh = MeshBuilder.buildCylinderMesh(radius = 0.82f, height = 0.24f, segments = 20)
    val stoolCushion: GlMesh = MeshBuilder.buildCylinderMesh(radius = 0.74f, height = 0.14f, segments = 20)
    val stoolLeg: GlMesh = MeshBuilder.buildCylinderMesh(radius = 0.08f, height = 0.56f, segments = 10)

    // Archetype torsos
    val torsoClassic: GlMesh = MeshBuilder.buildLatheMesh(
        listOf(
            0.00f to 0.00f, 0.52f to 0.00f, 0.58f to 0.18f, 0.56f to 0.62f,
            0.62f to 0.96f, 0.50f to 1.18f, 0.22f to 1.28f, 0.00f to 1.30f,
        ),
        segments = 20,
    )
    val torsoRobe: GlMesh = MeshBuilder.buildLatheMesh(
        listOf(
            0.00f to 0.00f, 0.74f to 0.00f, 0.66f to 0.30f, 0.58f to 0.76f,
            0.63f to 1.04f, 0.48f to 1.24f, 0.22f to 1.32f, 0.00f to 1.34f,
        ),
        segments = 20,
    )
    val torsoTitan: GlMesh = MeshBuilder.buildLatheMesh(
        listOf(
            0.00f to 0.00f, 0.60f to 0.00f, 0.68f to 0.22f, 0.72f to 0.65f,
            0.84f to 1.02f, 0.66f to 1.26f, 0.28f to 1.36f, 0.00f to 1.38f,
        ),
        segments = 20,
    )
    val shoulderMantle: GlMesh = MeshBuilder.buildLatheMesh(
        listOf(0.46f to 0.92f, 0.74f to 0.98f, 0.68f to 1.14f, 0.34f to 1.26f, 0.22f to 1.28f),
        segments = 20,
    )
    val pauldron: GlMesh = MeshBuilder.buildSphereMesh(radius = 0.28f, latSteps = 10, lonSteps = 12)
    val chestBadge: GlMesh = MeshBuilder.buildBoxMesh(0.26f, 0.26f, 0.08f, 1f)
    val belt: GlMesh = MeshBuilder.buildCylinderMesh(radius = 0.60f, height = 0.14f, segments = 18)
    val cape: GlMesh = MeshBuilder.buildBoxMesh(0.92f, 1.16f, 0.12f, 1f)
    val scarfTail: GlMesh = MeshBuilder.buildBoxMesh(0.26f, 0.86f, 0.10f, 1f)
    val scarfCollar: GlMesh = MeshBuilder.buildCylinderMesh(radius = 0.42f, height = 0.20f, segments = 18)
    val royalRuff: GlMesh = MeshBuilder.buildCylinderMesh(radius = 0.56f, height = 0.14f, segments = 18)

    // Props (makes Knight, Sage, Monarch unmistakable at a glance!)
    val shield: GlMesh = MeshBuilder.buildCylinderMesh(radius = 0.44f, height = 0.10f, segments = 6)
    val staffPole: GlMesh = MeshBuilder.buildCylinderMesh(radius = 0.06f, height = 2.15f, segments = 10)
    val staffOrb: GlMesh = MeshBuilder.buildSphereMesh(radius = 0.22f, latSteps = 10, lonSteps = 14)

    // Limbs & head
    val legThigh: GlMesh = MeshBuilder.buildBoxMesh(0.32f, 0.28f, 0.72f, 1f)
    val legShin: GlMesh = MeshBuilder.buildBoxMesh(0.26f, 0.62f, 0.26f, 1f)
    val shoe: GlMesh = MeshBuilder.buildBoxMesh(0.30f, 0.18f, 0.44f, 1f)
    val arm: GlMesh = MeshBuilder.buildCylinderMesh(radius = 0.145f, height = 0.76f, segments = 12)
    val hand: GlMesh = MeshBuilder.buildSphereMesh(radius = 0.155f, latSteps = 10, lonSteps = 14)
    val head: GlMesh = MeshBuilder.buildSphereMesh(radius = 0.56f, latSteps = 16, lonSteps = 22)
    val eye: GlMesh = MeshBuilder.buildSphereMesh(radius = 0.075f, latSteps = 8, lonSteps = 10)
    val eyeShine: GlMesh = MeshBuilder.buildSphereMesh(radius = 0.028f, latSteps = 6, lonSteps = 8)
    val brow: GlMesh = MeshBuilder.buildBoxMesh(0.20f, 0.055f, 0.06f, 1f)
    val beard: GlMesh = MeshBuilder.buildConeMesh(radius = 0.34f, height = 0.58f, segments = 12)
    val neck: GlMesh = MeshBuilder.buildCylinderMesh(radius = 0.20f, height = 0.22f, segments = 12)

    // Hair styles
    val hairCap: GlMesh = MeshBuilder.buildHemisphereMesh(radius = 0.595f, latSteps = 10, lonSteps = 22, dropBack = true)
    val hairSpike: GlMesh = MeshBuilder.buildConeMesh(radius = 0.16f, height = 0.46f, segments = 8)
    val hairPonytail: GlMesh = MeshBuilder.buildSphereMesh(radius = 0.24f, latSteps = 10, lonSteps = 12)
    val hairSideCurtain: GlMesh = MeshBuilder.buildBoxMesh(0.22f, 0.88f, 0.32f, 1f)
    val hairMohawkFin: GlMesh = MeshBuilder.buildBoxMesh(0.16f, 0.38f, 0.82f, 1f)

    // Accessories
    val crownBand: GlMesh = MeshBuilder.buildCylinderMesh(radius = 0.44f, height = 0.24f, segments = 18)
    val crownSpike: GlMesh = MeshBuilder.buildConeMesh(radius = 0.11f, height = 0.34f, segments = 8)
    val wizardBrim: GlMesh = MeshBuilder.buildCylinderMesh(radius = 0.88f, height = 0.07f, segments = 24)
    val wizardCone: GlMesh = MeshBuilder.buildConeMesh(radius = 0.48f, height = 1.12f, segments = 20)
    val wizardBand: GlMesh = MeshBuilder.buildCylinderMesh(radius = 0.49f, height = 0.12f, segments = 20)
    val capDome: GlMesh = MeshBuilder.buildHemisphereMesh(radius = 0.61f, latSteps = 10, lonSteps = 20, dropBack = false)
    val capBrim: GlMesh = MeshBuilder.buildBoxMesh(0.76f, 0.06f, 0.52f, 1f)
    val helmetRidge: GlMesh = MeshBuilder.buildBoxMesh(0.16f, 0.28f, 0.86f, 1f)
    val helmetPlume: GlMesh = MeshBuilder.buildConeMesh(radius = 0.18f, height = 0.52f, segments = 10)
    val headphoneBand: GlMesh = MeshBuilder.buildCylinderMesh(radius = 0.62f, height = 0.10f, segments = 20)
    val headphoneCup: GlMesh = MeshBuilder.buildCylinderMesh(radius = 0.24f, height = 0.18f, segments = 14)
    val haloRing: GlMesh = MeshBuilder.buildTorusMesh(majorRadius = 0.48f, minorRadius = 0.055f, majorSteps = 22, minorSteps = 10)
    val glassesLens: GlMesh = MeshBuilder.buildCylinderMesh(radius = 0.145f, height = 0.06f, segments = 14)
    val glassesBridge: GlMesh = MeshBuilder.buildBoxMesh(0.18f, 0.045f, 0.05f, 1f)
}

/** Extension mesh generators used for the seated 3D characters beside the board. */
fun MeshBuilder.buildLatheMesh(profile: List<Pair<Float, Float>>, segments: Int): GlMesh {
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

fun MeshBuilder.buildCylinderMesh(radius: Float, height: Float, segments: Int = 18): GlMesh {
    val half = height / 2f
    val profile = listOf(0f to -half, radius to -half, radius to half, 0f to half)
    return buildLatheMesh(profile, segments)
}

fun MeshBuilder.buildConeMesh(radius: Float, height: Float, segments: Int = 18): GlMesh {
    val profile = listOf(0f to 0f, radius to 0f, radius * 0.55f to height * 0.5f, 0.01f to height, 0f to height)
    return buildLatheMesh(profile, segments)
}

fun MeshBuilder.buildSphereMesh(radius: Float, latSteps: Int = 14, lonSteps: Int = 20): GlMesh {
    val profile = (0..latSteps).map { i ->
        val phi = -PI / 2.0 + (i.toDouble() / latSteps) * PI
        (cos(phi).toFloat() * radius) to (sin(phi).toFloat() * radius)
    }
    return buildLatheMesh(profile, lonSteps)
}

fun MeshBuilder.buildTorusMesh(
    majorRadius: Float,
    minorRadius: Float,
    majorSteps: Int = 22,
    minorSteps: Int = 10,
): GlMesh {
    val data = ArrayList<Float>(majorSteps * minorSteps * 6 * 8)

    fun pt(u: Float, v: Float): Pair<Vec3, Vec3> {
        val cu = cos(u); val su = sin(u)
        val cv = cos(v); val sv = sin(v)
        val rx = majorRadius + minorRadius * cv
        val pos = Vec3(rx * cu, minorRadius * sv, rx * su)
        val norm = Vec3(cv * cu, sv, cv * su).normalized()
        return pos to norm
    }

    fun addVert(p: Vec3, n: Vec3, u: Float, v: Float) {
        data.add(p.x); data.add(p.y); data.add(p.z)
        data.add(n.x); data.add(n.y); data.add(n.z)
        data.add(u); data.add(v)
    }

    for (i in 0 until majorSteps) {
        val u0 = (i.toFloat() / majorSteps * 2.0 * PI).toFloat()
        val u1 = ((i + 1).toFloat() / majorSteps * 2.0 * PI).toFloat()
        for (j in 0 until minorSteps) {
            val v0 = (j.toFloat() / minorSteps * 2.0 * PI).toFloat()
            val v1 = ((j + 1).toFloat() / minorSteps * 2.0 * PI).toFloat()
            val (p00, n00) = pt(u0, v0)
            val (p10, n10) = pt(u1, v0)
            val (p11, n11) = pt(u1, v1)
            val (p01, n01) = pt(u0, v1)
            addVert(p00, n00, 0f, 0f)
            addVert(p01, n01, 0f, 1f)
            addVert(p11, n11, 1f, 1f)
            addVert(p00, n00, 0f, 0f)
            addVert(p11, n11, 1f, 1f)
            addVert(p10, n10, 1f, 0f)
        }
    }
    return GlMesh(data.toFloatArray())
}

/** Upper dome hair/cap mesh oriented with open brim facing down (-Y) and fuller back along -Z. */
fun MeshBuilder.buildHemisphereMesh(
    radius: Float,
    latSteps: Int = 10,
    lonSteps: Int = 20,
    dropBack: Boolean = false,
): GlMesh {
    val data = ArrayList<Float>(latSteps * lonSteps * 6 * 8)

    fun pt(latFrac: Float, angle: Float): Pair<Vec3, Vec3> {
        val phi = (0.04f + latFrac * 0.96f) * (PI / 2.0)
        var y = sin(phi).toFloat() * radius
        val r = cos(phi).toFloat() * radius
        val c = cos(angle)
        val s = sin(angle)
        if (dropBack && latFrac < 0.35f && s < 0f) {
            y -= (-s) * (1f - latFrac / 0.35f) * radius * 0.55f
        }
        val pos = Vec3(r * c, y, r * s)
        val norm = pos.normalized()
        return pos to norm
    }

    fun addVert(p: Vec3, n: Vec3, u: Float, v: Float) {
        data.add(p.x); data.add(p.y); data.add(p.z)
        data.add(n.x); data.add(n.y); data.add(n.z)
        data.add(u); data.add(v)
    }

    for (i in 0 until latSteps) {
        val f0 = i.toFloat() / latSteps
        val f1 = (i + 1).toFloat() / latSteps
        for (s in 0 until lonSteps) {
            val a0 = (s.toFloat() / lonSteps * 2.0 * PI).toFloat()
            val a1 = ((s + 1).toFloat() / lonSteps * 2.0 * PI).toFloat()
            val (p00, n00) = pt(f0, a0)
            val (p10, n10) = pt(f1, a0)
            val (p11, n11) = pt(f1, a1)
            val (p01, n01) = pt(f0, a1)
            val u0 = s.toFloat() / lonSteps
            val u1 = (s + 1).toFloat() / lonSteps
            // Outward CCW winding
            addVert(p00, n00, u0, f0)
            addVert(p10, n10, u0, f1)
            addVert(p11, n11, u1, f1)
            addVert(p00, n00, u0, f0)
            addVert(p11, n11, u1, f1)
            addVert(p01, n01, u1, f0)
        }
    }
    return GlMesh(data.toFloatArray())
}
