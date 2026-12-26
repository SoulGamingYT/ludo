package com.example.game3d

import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * Upgraded deterministic 3D rigid-body cube physics engine for Ludo Premium.
 *
 * Improvements over a simple single-pass bounce:
 * - Multi-pass (2-iteration) 8-corner sequential impulse solver so edge landings
 *   rock and teeter authentically across corners before settling flat.
 * - Velocity-dependent restitution (crisp high-speed ivory clack, soft damped low-speed taps).
 * - Distinct airborne drag vs. board-contact rolling resistance so the die stops
 *   naturally instead of sliding endlessly.
 * - True corner-aware wall ricochet against the raised walnut frame with realistic spin english.
 * - Cooldown-gated bounce impact events so audio/haptics never buzz on multi-corner contacts.
 * - Varied wrist-flick throw styles (low skim, classic arc, high loft) deterministically seeded
 *   so every online client replays the exact same tumble, and an exact orthogonal cube-frame
 *   alignment guarantees the authoritative rolled face (1..6) ends pointing straight +Y.
 */
class DicePhysicsEngine {
    companion object {
        const val HALF_SIZE = 0.56f
        private const val GRAVITY = -29.5f
        private const val HIGH_RESTITUTION = 0.50f
        private const val MID_RESTITUTION = 0.28f
        private const val BOARD_FRICTION = 0.62f
        private const val WALL_LIMIT = 6.42f
        private const val WALL_RESTITUTION = 0.58f
        private const val WALL_FRICTION = 0.36f
        private const val AIR_LINEAR_DAMPING = 0.9985f
        private const val AIR_ANGULAR_DAMPING = 0.9965f
        private const val GROUND_LINEAR_DRAG = 0.980f
        private const val GROUND_ANGULAR_DRAG = 0.970f
        private const val SUBSTEP = 1f / 140f
        private const val SOLVER_ITERATIONS = 2
        private const val BOUNCE_SOUND_COOLDOWN = 0.045f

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
    private var bounceCooldown = 0f
    private var hasReportedFinalSettleClick = false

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
        bounceCooldown = 0f
        hasReportedFinalSettleClick = false
        val idx = (faceValue.coerceIn(1, 6)) - 1
        orientation = Quat.fromTo(FACE_NORMALS[idx], Vec3.UP)
    }

    /** Returns the rendered orientation combining pure physics rotation with the pre-aligned face frame. */
    fun renderOrientation(): Quat = (orientation * faceFrameOffset).normalized()

    fun launchRoll(seed: Long, targetFace: Int, launchOrigin: Vec3) {
        val rng = Random(seed)
        val style = rng.nextInt(3) // 0 = low skim, 1 = classic arc, 2 = high loft
        val originHorizontalLen = kotlin.math.sqrt(launchOrigin.x * launchOrigin.x + launchOrigin.z * launchOrigin.z)
        val toCenter = if (originHorizontalLen > 0.05f) {
            Vec3(-launchOrigin.x / originHorizontalLen, 0f, -launchOrigin.z / originHorizontalLen)
        } else {
            Vec3(0.6f, 0f, -0.8f).normalized()
        }

        val spreadAngle = (rng.nextFloat() - 0.5f) * 1.15f
        val cs = cos(spreadAngle)
        val sn = sin(spreadAngle)
        val dir = Vec3(
            toCenter.x * cs - toCenter.z * sn,
            0f,
            toCenter.x * sn + toCenter.z * cs,
        ).normalized()

        val (startHeight, speed, liftY, spinScale) = when (style) {
            0 -> floatArrayOf(2.9f + rng.nextFloat() * 0.45f, 8.6f + rng.nextFloat() * 2.8f, 2.2f + rng.nextFloat() * 1.4f, 1.18f)
            2 -> floatArrayOf(4.6f + rng.nextFloat() * 0.65f, 5.4f + rng.nextFloat() * 2.2f, 5.6f + rng.nextFloat() * 1.8f, 1.32f)
            else -> floatArrayOf(3.8f + rng.nextFloat() * 0.55f, 7.0f + rng.nextFloat() * 2.6f, 3.8f + rng.nextFloat() * 1.6f, 1.0f)
        }

        val startPos = Vec3(
            (launchOrigin.x * 0.62f).coerceIn(-4.8f, 4.8f),
            startHeight,
            (launchOrigin.z * 0.62f).coerceIn(-4.8f, 4.8f),
        )
        val startVel = Vec3(dir.x * speed, liftY, dir.z * speed)
        val startAngVel = Vec3(
            (if (rng.nextBoolean()) 1f else -1f) * (12f + rng.nextFloat() * 16f) * spinScale,
            (rng.nextFloat() - 0.5f) * 20f * spinScale,
            (if (rng.nextBoolean()) 1f else -1f) * (12f + rng.nextFloat() * 16f) * spinScale,
        )
        val startQuat = Quat.fromAxisAngle(
            Vec3(rng.nextFloat() - 0.5f, rng.nextFloat() - 0.5f, rng.nextFloat() - 0.5f),
            rng.nextFloat() * Math.PI.toFloat() * 2f,
        )

        val toss = TossParams(startPos, startVel, startAngVel, startQuat)

        // Dry-run the exact deterministic toss so the target face rides natural physics all the way to rest
        var p = toss.startPos
        var q = toss.startQuat
        var v = toss.startVel
        var w = toss.startAngVel
        var drySettle = 0f
        for (i in 0 until 320) {
            val res = stepRigidBody(p, q, v, w, SUBSTEP)
            p = res.pos; q = res.quat; v = res.vel; w = res.angVel
            if (p.y <= HALF_SIZE + 0.08f && v.length() < 0.34f && w.length() < 0.72f) {
                drySettle += SUBSTEP
                if (drySettle > 0.16f) break
            } else {
                drySettle = 0f
            }
        }
        val winningLocalNormal = findTopLocalFaceNormal(q)
        val desiredLocalNormal = FACE_NORMALS[(targetFace.coerceIn(1, 6)) - 1]
        faceFrameOffset = Quat.fromTo(desiredLocalNormal, winningLocalNormal)

        // Launch live simulation from identical initial conditions
        position = toss.startPos
        orientation = toss.startQuat
        linearVel = toss.startVel
        angularVel = toss.startAngVel
        rollElapsed = 0f
        accumulator = 0f
        settleTimer = 0f
        bounceCooldown = 0f
        hasReportedFinalSettleClick = false
        isRolling = true
    }

    fun update(dt: Float) {
        if (!isRolling) return
        val clampedDt = dt.coerceIn(0f, 0.05f)
        accumulator += clampedDt
        rollElapsed += clampedDt
        if (bounceCooldown > 0f) bounceCooldown = (bounceCooldown - clampedDt).coerceAtLeast(0f)

        var maxImpact = 0f
        while (accumulator >= SUBSTEP) {
            val res = stepRigidBody(position, orientation, linearVel, angularVel, SUBSTEP)
            position = res.pos
            orientation = res.quat
            linearVel = res.vel
            angularVel = res.angVel
            if (res.impactSpeed > maxImpact) maxImpact = res.impactSpeed
            accumulator -= SUBSTEP

            val slow = position.y <= HALF_SIZE + 0.08f && linearVel.length() < 0.34f && angularVel.length() < 0.72f
            if (slow) settleTimer += SUBSTEP else settleTimer = 0f

            if (settleTimer > 0.16f || rollElapsed > 1.95f) {
                snapFlatToNearestFace()
                isRolling = false
                if (!hasReportedFinalSettleClick) {
                    hasReportedFinalSettleClick = true
                    onBounce?.invoke(0.18f)
                }
                onRollSettled?.invoke()
                break
            }
        }
        if (maxImpact > 1.35f && bounceCooldown <= 0f) {
            bounceCooldown = BOUNCE_SOUND_COOLDOWN
            onBounce?.invoke(((maxImpact - 1.2f) / 11f).coerceIn(0.14f, 1f))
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
        var v = Vec3(velIn.x, velIn.y + GRAVITY * dt, velIn.z) * AIR_LINEAR_DAMPING
        var w = angIn * AIR_ANGULAR_DAMPING
        var p = posIn + v * dt

        // Midpoint-style quaternion integration
        val omegaQ = Quat(w.x, w.y, w.z, 0f)
        val dq = omegaQ * quatIn
        var q = Quat(
            quatIn.x + dq.x * 0.5f * dt,
            quatIn.y + dq.y * 0.5f * dt,
            quatIn.z + dq.z * 0.5f * dt,
            quatIn.w + dq.w * 0.5f * dt,
        ).normalized()

        val invMass = 1.0f
        val inertia = (2f / 3f) * (HALF_SIZE * HALF_SIZE)
        val invInertia = 1.0f / inertia

        var deepestPen = 0f
        var contactCount = 0
        var maxImpact = 0f

        // Two sequential impulse iterations for crisp edge teeter-totter stability
        for (iter in 0 until SOLVER_ITERATIONS) {
            var iterContacts = 0
            for (c in CORNERS) {
                val worldOffset = q.rotate(c)
                val cornerY = p.y + worldOffset.y
                if (cornerY < 0f) {
                    if (iter == 0) {
                        val pen = -cornerY
                        if (pen > deepestPen) deepestPen = pen
                        contactCount++
                    }
                    iterContacts++

                    val velAtCorner = v + w.cross(worldOffset)
                    val vn = velAtCorner.y
                    if (vn < 0f) {
                        val impact = -vn
                        if (impact > maxImpact) maxImpact = impact
                        val e = when {
                            impact > 4.2f -> HIGH_RESTITUTION
                            impact > 1.3f -> MID_RESTITUTION
                            else -> 0f
                        }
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
                            val maxJt = j * BOARD_FRICTION
                            jt = jt.coerceIn(-maxJt, maxJt)
                            val fImpulse = tangent * jt
                            v += fImpulse * invMass
                            w += worldOffset.cross(fImpulse) * invInertia
                        }
                    }
                }
            }
            if (iterContacts == 0) break
        }

        if (deepestPen > 0f) {
            p = Vec3(p.x, p.y + deepestPen, p.z)
            // Surface rolling resistance when in contact with the velvet/wood board
            v = Vec3(v.x * GROUND_LINEAR_DRAG, v.y, v.z * GROUND_LINEAR_DRAG)
            w *= GROUND_ANGULAR_DRAG
            // Soft uprighting torque only when nearly settled so it clicks flush onto the winning face
            if (contactCount in 1..3 && v.length() < 1.35f && w.length() < 2.6f) {
                val topLocal = findTopLocalFaceNormal(q)
                val worldTop = q.rotate(topLocal)
                val corr = worldTop.cross(Vec3.UP)
                w += corr * (36f * dt)
            }
        }

        // Corner-aware walnut rim bounces with spin deflection
        var maxCornerX = p.x
        var minCornerX = p.x
        var maxCornerZ = p.z
        var minCornerZ = p.z
        var hitRightOffset = Vec3.ZERO
        var hitLeftOffset = Vec3.ZERO
        var hitFrontOffset = Vec3.ZERO
        var hitBackOffset = Vec3.ZERO

        for (c in CORNERS) {
            val wo = q.rotate(c)
            val cx = p.x + wo.x
            val cz = p.z + wo.z
            if (cx > maxCornerX) { maxCornerX = cx; hitRightOffset = wo }
            if (cx < minCornerX) { minCornerX = cx; hitLeftOffset = wo }
            if (cz > maxCornerZ) { maxCornerZ = cz; hitFrontOffset = wo }
            if (cz < minCornerZ) { minCornerZ = cz; hitBackOffset = wo }
        }

        if (maxCornerX > WALL_LIMIT) {
            p = Vec3(p.x - (maxCornerX - WALL_LIMIT), p.y, p.z)
            if (v.x > 0f) {
                maxImpact = maxOf(maxImpact, v.x)
                val j = -(1f + WALL_RESTITUTION) * v.x
                v = Vec3(v.x + j, v.y + abs(j) * 0.08f, v.z * (1f - WALL_FRICTION * 0.25f))
                w += hitRightOffset.cross(Vec3(j * 0.45f, 0f, -v.z * WALL_FRICTION)) * invInertia
            }
        } else if (minCornerX < -WALL_LIMIT) {
            p = Vec3(p.x + (-WALL_LIMIT - minCornerX), p.y, p.z)
            if (v.x < 0f) {
                maxImpact = maxOf(maxImpact, abs(v.x))
                val j = -(1f + WALL_RESTITUTION) * v.x
                v = Vec3(v.x + j, v.y + abs(j) * 0.08f, v.z * (1f - WALL_FRICTION * 0.25f))
                w += hitLeftOffset.cross(Vec3(j * 0.45f, 0f, -v.z * WALL_FRICTION)) * invInertia
            }
        }
        if (maxCornerZ > WALL_LIMIT) {
            p = Vec3(p.x, p.y, p.z - (maxCornerZ - WALL_LIMIT))
            if (v.z > 0f) {
                maxImpact = maxOf(maxImpact, v.z)
                val j = -(1f + WALL_RESTITUTION) * v.z
                v = Vec3(v.x * (1f - WALL_FRICTION * 0.25f), v.y + abs(j) * 0.08f, v.z + j)
                w += hitFrontOffset.cross(Vec3(-v.x * WALL_FRICTION, 0f, j * 0.45f)) * invInertia
            }
        } else if (minCornerZ < -WALL_LIMIT) {
            p = Vec3(p.x, p.y, p.z + (-WALL_LIMIT - minCornerZ))
            if (v.z < 0f) {
                maxImpact = maxOf(maxImpact, abs(v.z))
                val j = -(1f + WALL_RESTITUTION) * v.z
                v = Vec3(v.x * (1f - WALL_FRICTION * 0.25f), v.y + abs(j) * 0.08f, v.z + j)
                w += hitBackOffset.cross(Vec3(-v.x * WALL_FRICTION, 0f, j * 0.45f)) * invInertia
            }
        }

        return StepResult(p, q, v, w, maxImpact)
    }
}
