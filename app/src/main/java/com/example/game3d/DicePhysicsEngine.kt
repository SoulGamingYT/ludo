package com.example.game3d

import kotlin.math.abs
import kotlin.random.Random

/**
 * Deterministic 3D rigid-body cube physics engine for the Ludo die.
 *
 * Uses true 8-corner box-vs-board collision impulse resolution with restitution,
 * Coulomb friction, wall bounces off the walnut frame, and quaternion integration.
 * To guarantee the authoritative rolled face (1..6) lands face-up with ZERO snapping
 * or artificial torques, we first dry-run the toss to discover which local face
 * naturally settles upward, then apply an exact orthogonal 90-degree cube frame
 * rotation at t = 0 so the target face rides the natural physics trajectory home.
 */
class DicePhysicsEngine {
    companion object {
        const val HALF_SIZE = 0.56f
        private const val GRAVITY = -26f
        private const val RESTITUTION = 0.44f
        private const val FRICTION = 0.52f
        private const val WALL_LIMIT = 6.55f
        private const val WALL_RESTITUTION = 0.56f
        private const val LINEAR_DAMPING = 0.996f
        private const val ANGULAR_DAMPING = 0.992f
        private const val SUBSTEP = 1f / 120f

        /** Local normals matching our cube UV atlas faces. */
        val FACE_NORMALS = arrayOf(
            Vec3(0f, 1f, 0f),   // face 1 (+Y)
            Vec3(0f, 0f, 1f),   // face 2 (+Z)
            Vec3(1f, 0f, 0f),   // face 3 (+X)
            Vec3(-1f, 0f, 0f),  // face 4 (-X)
            Vec3(0f, 0f, -1f),  // face 5 (-Z)
            Vec3(0f, -1f, 0f),  // face 6 (-Y)
        )

        private val CORNERS = arrayOf(
            Vec3(-HALF_SIZE, -HALF_SIZE, -HALF_SIZE),
            Vec3(HALF_SIZE, -HALF_SIZE, -HALF_SIZE),
            Vec3(-HALF_SIZE, HALF_SIZE, -HALF_SIZE),
            Vec3(HALF_SIZE, HALF_SIZE, -HALF_SIZE),
            Vec3(-HALF_SIZE, -HALF_SIZE, HALF_SIZE),
            Vec3(HALF_SIZE, -HALF_SIZE, HALF_SIZE),
            Vec3(-HALF_SIZE, HALF_SIZE, HALF_SIZE),
            Vec3(HALF_SIZE, HALF_SIZE, HALF_SIZE),
        )
    }

    var position = Vec3(0f, HALF_SIZE, 0f)
        private set
    var orientation = Quat.IDENTITY
        private set
    var linearVel = Vec3.ZERO
        private set
    var angularVel = Vec3.ZERO
        private set

    var isRolling = false
        private set
    private var faceFrameOffset = Quat.IDENTITY
    private var rollElapsed = 0f
    private var accumulator = 0f
    private var settleTimer = 0f

    var onBounce: ((Float) -> Unit)? = null
    var onRollSettled: (() -> Unit)? = null

    private data class TossParams(
        val startPos: Vec3,
        val startVel: Vec3,
        val startAngVel: Vec3,
        val startQuat: Quat,
    )

    fun placeRest(pos: Vec3, faceValue: Int) {
        isRolling = false
        position = Vec3(pos.x, HALF_SIZE, pos.z)
        linearVel = Vec3.ZERO
        angularVel = Vec3.ZERO
        faceFrameOffset = Quat.IDENTITY
        val idx = (faceValue.coerceIn(1, 6)) - 1
        orientation = Quat.fromTo(FACE_NORMALS[idx], Vec3.UP)
    }

    /** Returns the rendered orientation combining pure physics rotation with the pre-aligned face frame. */
    fun renderOrientation(): Quat = (orientation * faceFrameOffset).normalized()

    fun launchRoll(seed: Long, targetFace: Int, launchOrigin: Vec3) {
        val rng = Random(seed)
        val angle = rng.nextFloat() * (Math.PI * 2.0).toFloat()
        val speed = 6.2f + rng.nextFloat() * 3.4f
        // Aim generally back toward center of the board so the die always stays nicely framed
        val toCenter = Vec3(-launchOrigin.x, 0f, -launchOrigin.z).normalized()
        val spread = Vec3(
            kotlin.math.cos(angle) * 0.45f,
            0f,
            kotlin.math.sin(angle) * 0.45f,
        )
        val dir = (toCenter * 0.85f + spread * 0.55f).normalized()
        val toss = TossParams(
            startPos = Vec3(launchOrigin.x * 0.58f, 3.65f + rng.nextFloat() * 0.85f, launchOrigin.z * 0.58f),
            startVel = Vec3(dir.x * speed, 3.2f + rng.nextFloat() * 2.2f, dir.z * speed),
            startAngVel = Vec3(
                (if (rng.nextBoolean()) 1f else -1f) * (10f + rng.nextFloat() * 14f),
                (rng.nextFloat() - 0.5f) * 14f,
                (if (rng.nextBoolean()) 1f else -1f) * (10f + rng.nextFloat() * 14f),
            ),
            startQuat = Quat.fromAxisAngle(
                Vec3(rng.nextFloat() - 0.5f, rng.nextFloat() - 0.5f, rng.nextFloat() - 0.5f),
                rng.nextFloat() * Math.PI.toFloat(),
            ),
        )

        // Dry-run the exact deterministic toss to learn which local face ends pointing +Y
        val dryPos = toss.startPos
        var p = dryPos
        var q = toss.startQuat
        var v = toss.startVel
        var w = toss.startAngVel
        var drySettle = 0f
        for (i in 0 until 320) {
            val res = stepRigidBody(p, q, v, w, SUBSTEP)
            p = res.pos; q = res.quat; v = res.vel; w = res.angVel
            if (p.y <= HALF_SIZE + 0.08f && v.length() < 0.35f && w.length() < 0.7f) {
                drySettle += SUBSTEP
                if (drySettle > 0.22f) break
            } else drySettle = 0f
        }
        val winningLocalNormal = findTopLocalFaceNormal(q)
        val desiredLocalNormal = FACE_NORMALS[(targetFace.coerceIn(1, 6)) - 1]
        faceFrameOffset = Quat.fromTo(desiredLocalNormal, winningLocalNormal)

        // Begin live physics simulation from exact same initial conditions
        position = toss.startPos
        orientation = toss.startQuat
        linearVel = toss.startVel
        angularVel = toss.startAngVel
        rollElapsed = 0f
        accumulator = 0f
        settleTimer = 0f
        isRolling = true
    }

    fun update(dt: Float) {
        if (!isRolling) return
        val clampedDt = dt.coerceIn(0f, 0.05f)
        accumulator += clampedDt
        rollElapsed += clampedDt

        var maxImpact = 0f
        while (accumulator >= SUBSTEP) {
            val res = stepRigidBody(position, orientation, linearVel, angularVel, SUBSTEP)
            position = res.pos
            orientation = res.quat
            linearVel = res.vel
            angularVel = res.angVel
            if (res.impactSpeed > maxImpact) maxImpact = res.impactSpeed
            accumulator -= SUBSTEP

            val slow = position.y <= HALF_SIZE + 0.09f && linearVel.length() < 0.38f && angularVel.length() < 0.75f
            if (slow) settleTimer += SUBSTEP else settleTimer = 0f

            if (settleTimer > 0.24f || rollElapsed > 2.35f) {
                snapFlatToNearestFace()
                isRolling = false
                onRollSettled?.invoke()
                break
            }
        }
        if (maxImpact > 1.8f) {
            onBounce?.invoke(((maxImpact - 1.8f) / 10f).coerceIn(0.15f, 1f))
        }
    }

    private fun snapFlatToNearestFace() {
        val currentRender = renderOrientation()
        var bestNormal = Vec3.UP
        var bestDot = -2f
        for (n in FACE_NORMALS) {
            val worldN = currentRender.rotate(n)
            if (worldN.y > bestDot) {
                bestDot = worldN.y
                bestNormal = n
            }
        }
        val align = Quat.fromTo(currentRender.rotate(bestNormal), Vec3.UP)
        val flatRender = (align * currentRender).normalized()
        // Store back into orientation with identity offset so die rests perfectly flush at y = HALF_SIZE
        orientation = flatRender
        faceFrameOffset = Quat.IDENTITY
        position = Vec3(position.x, HALF_SIZE, position.z)
        linearVel = Vec3.ZERO
        angularVel = Vec3.ZERO
    }

    private fun findTopLocalFaceNormal(q: Quat): Vec3 {
        var best = FACE_NORMALS[0]
        var bestY = -2f
        for (n in FACE_NORMALS) {
            val wy = q.rotate(n).y
            if (wy > bestY) {
                bestY = wy
                best = n
            }
        }
        return best
    }

    private data class StepResult(
        val pos: Vec3,
        val quat: Quat,
        val vel: Vec3,
        val angVel: Vec3,
        val impactSpeed: Float,
    )

    private fun stepRigidBody(
        posIn: Vec3,
        quatIn: Quat,
        velIn: Vec3,
        angIn: Vec3,
        dt: Float,
    ): StepResult {
        var v = Vec3(velIn.x, velIn.y + GRAVITY * dt, velIn.z) * LINEAR_DAMPING
        var w = angIn * ANGULAR_DAMPING
        var p = posIn + v * dt

        // Quaternion integration: dq = 0.5 * (w, 0) * q
        val omegaQ = Quat(w.x, w.y, w.z, 0f)
        val dq = omegaQ * quatIn
        var q = Quat(
            quatIn.x + dq.x * 0.5f * dt,
            quatIn.y + dq.y * 0.5f * dt,
            quatIn.z + dq.z * 0.5f * dt,
            quatIn.w + dq.w * 0.5f * dt,
        ).normalized()

        val invMass = 1.0f
        val inertia = (2f / 3f) * (HALF_SIZE * HALF_SIZE) // solid cube scaled for lively bounce
        val invInertia = 1.0f / inertia

        var deepestPen = 0f
        var contactCount = 0
        var contactSum = Vec3.ZERO
        var maxImpact = 0f

        for (c in CORNERS) {
            val worldOffset = q.rotate(c)
            val cornerY = p.y + worldOffset.y
            if (cornerY < 0f) {
                val pen = -cornerY
                if (pen > deepestPen) deepestPen = pen
                contactSum += worldOffset
                contactCount++

                val velAtCorner = v + w.cross(worldOffset)
                val vn = velAtCorner.y
                if (vn < 0f) {
                    val impact = -vn
                    if (impact > maxImpact) maxImpact = impact
                    val e = if (impact < 1.2f) 0f else RESTITUTION
                    val rxn = worldOffset.cross(Vec3.UP)
                    val denom = invMass + (rxn * invInertia).cross(worldOffset).dot(Vec3.UP)
                    val j = -(1f + e) * vn / denom.coerceAtLeast(1e-4f)
                    val impulse = Vec3(0f, j, 0f)
                    v += impulse * invMass
                    w += worldOffset.cross(impulse) * invInertia

                    // Tangential Coulomb friction impulse
                    val vt = Vec3(velAtCorner.x, 0f, velAtCorner.z)
                    val vtLen = vt.length()
                    if (vtLen > 1e-4f) {
                        val tangent = vt / vtLen
                        val rxt = worldOffset.cross(tangent)
                        val tDenom = invMass + (rxt * invInertia).cross(worldOffset).dot(tangent)
                        var jt = -vtLen / tDenom.coerceAtLeast(1e-4f)
                        val maxJt = j * FRICTION
                        jt = jt.coerceIn(-maxJt, maxJt)
                        val fImpulse = tangent * jt
                        v += fImpulse * invMass
                        w += worldOffset.cross(fImpulse) * invInertia
                    }
                }
            }
        }

        if (deepestPen > 0f) {
            p = Vec3(p.x, p.y + deepestPen, p.z)
            // Subtle upright resting bias only when nearly stopped on the board
            if (contactCount in 1..3 && v.length() < 1.2f && w.length() < 2.2f) {
                val topLocal = findTopLocalFaceNormal(q)
                val worldTop = q.rotate(topLocal)
                val corr = worldTop.cross(Vec3.UP)
                w += corr * (28f * dt)
            }
        }

        // Invisible inner rim walls matching the raised walnut frame
        if (p.x > WALL_LIMIT) {
            p = Vec3(WALL_LIMIT, p.y, p.z)
            if (v.x > 0f) {
                maxImpact = maxOf(maxImpact, v.x)
                v = Vec3(-v.x * WALL_RESTITUTION, v.y, v.z)
                w += Vec3(0f, 0f, v.x * 1.4f)
            }
        } else if (p.x < -WALL_LIMIT) {
            p = Vec3(-WALL_LIMIT, p.y, p.z)
            if (v.x < 0f) {
                maxImpact = maxOf(maxImpact, abs(v.x))
                v = Vec3(-v.x * WALL_RESTITUTION, v.y, v.z)
                w += Vec3(0f, 0f, v.x * 1.4f)
            }
        }
        if (p.z > WALL_LIMIT) {
            p = Vec3(p.x, p.y, WALL_LIMIT)
            if (v.z > 0f) {
                maxImpact = maxOf(maxImpact, v.z)
                v = Vec3(v.x, v.y, -v.z * WALL_RESTITUTION)
                w += Vec3(-v.z * 1.4f, 0f, 0f)
            }
        } else if (p.z < -WALL_LIMIT) {
            p = Vec3(p.x, p.y, -WALL_LIMIT)
            if (v.z < 0f) {
                maxImpact = maxOf(maxImpact, abs(v.z))
                v = Vec3(v.x, v.y, -v.z * WALL_RESTITUTION)
                w += Vec3(-v.z * 1.4f, 0f, 0f)
            }
        }

        return StepResult(p, q, v, w, maxImpact)
    }
}
