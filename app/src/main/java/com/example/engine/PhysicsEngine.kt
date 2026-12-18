package com.example.engine

import com.example.model.VehicleType
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

data class InputControls(
    val throttle: Float = 0f,     // 0..1
    val brakeReverse: Float = 0f, // 0..1
    val steer: Float = 0f,        // -1 (left) .. 1 (right)
    val handbrake: Boolean = false,
    val nitro: Boolean = false,
    val walkX: Float = 0f,        // -1..1
    val walkY: Float = 0f,        // -1..1
    val sprint: Boolean = false,
    val jumpTrigger: Boolean = false,
)

data class TrafficCar(
    val id: Int,
    val type: VehicleType,
    val colorHex: String,
    var x: Float,
    var y: Float,
    var z: Float,
    var headingDeg: Float,
    var speed: Float,
    val isPolice: Boolean,
    var sirenActive: Boolean = false,
)

data class Particle(
    var x: Float,
    var y: Float,
    var z: Float,
    var vx: Float,
    var vy: Float,
    var vz: Float,
    var life: Float,
    var maxLife: Float,
    var size: Float,
    var r: Float,
    var g: Float,
    var b: Float,
)

data class PhysicsSnapshot(
    val x: Float,
    val y: Float,
    val z: Float,
    val vx: Float,
    val vy: Float,
    val vz: Float,
    val headingDeg: Float,
    val speedMs: Float,
    val wheelSteerDeg: Float,
    val wheelSpinDeg: Float,
    val chassisPitchDeg: Float,
    val chassisRollDeg: Float,
    val vehicleType: VehicleType,
    val vehicleColorHex: String,
    val health: Float,           // 0..1
    val armor: Float,            // 0..1
    val nitroCharge: Float,      // 0..1
    val isNitroActive: Boolean,
    val isDrifting: Boolean,
    val isAirborne: Boolean,
    val airTimeSec: Float,
    val cash: Long,
    val stuntScore: Long,
    val wantedStars: Int,
    val districtName: String,
    val nearbyVehicle: ParkedVehicle?,
    val stuntBanner: String?,
)

class PhysicsEngine(
    initialCash: Long = 5000L,
    initialStuntScore: Long = 0L,
    initialVehicle: VehicleType = VehicleType.BANSHEE,
    initialColorHex: String = "#F5A623",
) {
    // Player transform & dynamics
    var x: Float = -65f
    var y: Float = 0.3f
    var z: Float = 15f
    var vx: Float = 0f
    var vy: Float = 0f
    var vz: Float = 0f
    var headingDeg: Float = 0f // 0 = -Z (North), +90 = +X (East)

    var vehicleType: VehicleType = initialVehicle
    var vehicleColorHex: String = initialColorHex

    // Suspension & visual motion
    var wheelSteerDeg: Float = 0f
    var wheelSpinDeg: Float = 0f
    var chassisPitchDeg: Float = 0f
    var chassisRollDeg: Float = 0f
    var health: Float = 1.0f
    var armor: Float = 1.0f
    var nitroCharge: Float = 1.0f
    var isNitroActive: Boolean = false
    var isDrifting: Boolean = false
    var isAirborne: Boolean = false
    var airTimeSec: Float = 0f
    private var lastStuntBanner: String? = null
    private var stuntBannerTimer: Float = 0f

    // Progression & Police Wanted
    var cash: Long = initialCash
    var stuntScore: Long = initialStuntScore
    var wantedStars: Int = 0
    private var wantedCooldownSec: Float = 0f
    private var speedHeatSec: Float = 0f

    // World dynamic entities
    val parkedVehicles: MutableList<ParkedVehicle> = LosSantoshWorld.initialParkedVehicles
        .map { it.copy() }
        .toMutableList()

    val pickups: MutableList<WorldPickup> = LosSantoshWorld.initialPickups
        .map { it.copy() }
        .toMutableList()

    val trafficCars: MutableList<TrafficCar> = createInitialTraffic()
    val particles: MutableList<Particle> = mutableListOf()

    private var lastSavedVehicle: VehicleType = if (initialVehicle == VehicleType.FOOT) VehicleType.BANSHEE else initialVehicle
    private var lastJumpConsumed = false

    private fun createInitialTraffic(): MutableList<TrafficCar> {
        val list = mutableListOf<TrafficCar>()
        val colors = listOf("#38BDF8", "#E2E8F0", "#FB7185", "#A78BFA", "#34D399", "#FBBF24")
        val types = listOf(VehicleType.BUFFALO, VehicleType.BANSHEE, VehicleType.SANDKING, VehicleType.INFERNUS)
        var id = 1
        // Civilian traffic on N-S and E-W avenues
        for ((idx, rx) in LosSantoshWorld.nsRoads.withIndex()) {
            val zOff = -150f + idx * 85f
            list += TrafficCar(
                id = id++,
                type = types[idx % types.size],
                colorHex = colors[idx % colors.size],
                x = rx + 4.5f,
                y = 0.3f,
                z = zOff,
                headingDeg = if (idx % 2 == 0) 0f else 180f,
                speed = 16f + (idx % 3) * 3f,
                isPolice = false,
            )
        }
        for ((idx, rz) in LosSantoshWorld.ewRoads.take(4).withIndex()) {
            val xOff = -140f + idx * 95f
            list += TrafficCar(
                id = id++,
                type = types[(idx + 1) % types.size],
                colorHex = colors[(idx + 2) % colors.size],
                x = xOff,
                y = 0.3f,
                z = rz + 4.5f,
                headingDeg = if (idx % 2 == 0) 90f else -90f,
                speed = 15f + (idx % 3) * 2.5f,
                isPolice = false,
            )
        }
        // 3 LSPD Patrol Cruisers
        list += TrafficCar(id++, VehicleType.LSPD, "#1E293B", 65f + 4.5f, 0.3f, -120f, 0f, 18f, isPolice = true)
        list += TrafficCar(id++, VehicleType.LSPD, "#1E293B", -65f - 4.5f, 0.3f, 110f, 180f, 18f, isPolice = true)
        list += TrafficCar(id++, VehicleType.LSPD, "#1E293B", 190f + 4.5f, 0.3f, 20f, 0f, 19f, isPolice = true)
        return list
    }

    fun step(dtRaw: Float, controls: InputControls, cameraYawDeg: Float, nowMs: Long): PhysicsSnapshot {
        val dt = dtRaw.coerceIn(0.001f, 0.05f)

        if (stuntBannerTimer > 0f) {
            stuntBannerTimer -= dt
            if (stuntBannerTimer <= 0f) lastStuntBanner = null
        }

        if (vehicleType == VehicleType.FOOT) {
            stepOnFoot(dt, controls, cameraYawDeg)
        } else {
            stepVehicle(dt, controls)
        }

        stepTrafficAndPolice(dt)
        stepPickups(nowMs)
        stepParticles(dt)

        val speedMs = sqrt(vx * vx + vz * vz)
        val nearby = findNearbyParkedVehicle()

        return PhysicsSnapshot(
            x = x,
            y = y,
            z = z,
            vx = vx,
            vy = vy,
            vz = vz,
            headingDeg = headingDeg,
            speedMs = speedMs,
            wheelSteerDeg = wheelSteerDeg,
            wheelSpinDeg = wheelSpinDeg,
            chassisPitchDeg = chassisPitchDeg,
            chassisRollDeg = chassisRollDeg,
            vehicleType = vehicleType,
            vehicleColorHex = vehicleColorHex,
            health = health,
            armor = armor,
            nitroCharge = nitroCharge,
            isNitroActive = isNitroActive,
            isDrifting = isDrifting,
            isAirborne = isAirborne,
            airTimeSec = airTimeSec,
            cash = cash,
            stuntScore = stuntScore,
            wantedStars = wantedStars,
            districtName = LosSantoshWorld.getDistrictName(x, z),
            nearbyVehicle = nearby,
            stuntBanner = lastStuntBanner,
        )
    }

    private fun stepOnFoot(dt: Float, controls: InputControls, cameraYawDeg: Float) {
        isNitroActive = false
        isDrifting = false
        wheelSteerDeg = 0f
        chassisPitchDeg = 0f
        chassisRollDeg = 0f

        val camRad = Math.toRadians(cameraYawDeg.toDouble()).toFloat()
        val fwdX = -sin(camRad)
        val fwdZ = -cos(camRad)
        val rightX = cos(camRad)
        val rightZ = -sin(camRad)

        val mag = sqrt(controls.walkX * controls.walkX + controls.walkY * controls.walkY).coerceAtMost(1f)
        val maxWalkSpeed = if (controls.sprint) 13.5f else 8.0f

        if (mag > 0.08f) {
            val moveX = rightX * controls.walkX + fwdX * controls.walkY
            val moveZ = rightZ * controls.walkX + fwdZ * controls.walkY
            val len = sqrt(moveX * moveX + moveZ * moveZ).coerceAtLeast(0.001f)
            val targetVx = (moveX / len) * maxWalkSpeed * mag
            val targetVz = (moveZ / len) * maxWalkSpeed * mag
            vx += (targetVx - vx) * min(1f, dt * 12f)
            vz += (targetVz - vz) * min(1f, dt * 12f)
            val targetYaw = Math.toDegrees(kotlin.math.atan2(moveX.toDouble(), (-moveZ).toDouble())).toFloat()
            headingDeg = lerpAngleDeg(headingDeg, targetYaw, min(1f, dt * 14f))
            wheelSpinDeg = (wheelSpinDeg + mag * dt * 720f) % 360f
        } else {
            vx *= max(0f, 1f - dt * 12f)
            vz *= max(0f, 1f - dt * 12f)
        }

        val ground = LosSantoshWorld.sampleGround(x, z)
        if (controls.jumpTrigger && !lastJumpConsumed && !isAirborne) {
            vy = 9.2f
            isAirborne = true
            lastJumpConsumed = true
        } else if (!controls.jumpTrigger) {
            lastJumpConsumed = false
        }

        vy -= 22f * dt
        x += vx * dt
        z += vz * dt
        y += vy * dt

        val postGround = LosSantoshWorld.sampleGround(x, z)
        val floorY = if (postGround.inWater) -1.2f else postGround.height
        if (y <= floorY) {
            y = floorY
            vy = 0f
            isAirborne = false
        } else {
            isAirborne = y > floorY + 0.35f
        }

        resolveCollisions(radius = 0.7f, bounciness = 0.1f)
        clampWorldBounds()
    }

    private fun stepVehicle(dt: Float, controls: InputControls) {
        val spec = vehicleType
        val headRad = Math.toRadians(headingDeg.toDouble()).toFloat()
        val fwdX = sin(headRad)
        val fwdZ = -cos(headRad)
        val rightX = cos(headRad)
        val rightZ = sin(headRad)

        val forwardSpeed = vx * fwdX + vz * fwdZ
        val lateralSpeed = vx * rightX + vz * rightZ
        val speedMag = sqrt(vx * vx + vz * vz)

        val groundBefore = LosSantoshWorld.sampleGround(x, z)
        val wasAirborne = isAirborne

        // Nitro boost management
        if (controls.nitro && nitroCharge > 0.04f && !groundBefore.inWater) {
            isNitroActive = true
            nitroCharge = (nitroCharge - dt * 0.28f).coerceAtLeast(0f)
        } else {
            isNitroActive = false
            nitroCharge = (nitroCharge + dt * 0.07f).coerceAtMost(1f)
        }

        val topSpeed = spec.maxSpeed * (if (isNitroActive) 1.38f else 1.0f) *
            (if (groundBefore.onSand && spec != VehicleType.SANDKING) 0.74f else 1.0f) *
            (if (groundBefore.inWater) 0.45f else 1.0f)

        val accelRate = spec.acceleration * (if (isNitroActive) 1.85f else 1.0f)

        var newForward = forwardSpeed
        var newLateral = lateralSpeed

        if (!isAirborne) {
            // Engine drive & braking/reverse
            if (controls.throttle > 0.02f) {
                if (newForward < topSpeed) {
                    newForward += controls.throttle * accelRate * dt
                }
            }
            if (controls.brakeReverse > 0.02f) {
                if (newForward > 1.5f) {
                    newForward -= controls.brakeReverse * accelRate * 1.65f * dt
                } else {
                    newForward -= controls.brakeReverse * accelRate * 0.65f * dt
                    newForward = newForward.coerceAtLeast(-spec.maxSpeed * 0.35f)
                }
            }

            // Aerodynamic drag + rolling friction
            val drag = if (controls.throttle < 0.05f && controls.brakeReverse < 0.05f) 0.95f else 0.25f
            newForward *= max(0f, 1f - drag * dt)

            // Steering with speed-sensitive curve & reverse inversion
            val targetWheelSteer = controls.steer * 34f
            wheelSteerDeg += (targetWheelSteer - wheelSteerDeg) * min(1f, dt * 12f)

            val steerAuthority = (abs(newForward) / 9f).coerceIn(0f, 1f)
            val directionSign = if (newForward >= -0.5f) 1f else -1f
            val driftBoost = if (controls.handbrake) 1.35f else 1.0f
            val yawRateDeg = controls.steer * spec.handling * 44f * steerAuthority * directionSign * driftBoost
            headingDeg = normalizeAngleDeg(headingDeg + yawRateDeg * dt)

            // Lateral tire grip (handbrake lowers rear grip for smooth drifting!)
            val gripFactor = if (controls.handbrake) 2.1f else spec.grip
            newLateral *= max(0f, 1f - gripFactor * dt)

            isDrifting = abs(newLateral) > 5.5f && speedMag > 12f
            if (isDrifting) {
                stuntScore += (dt * 65f).toLong()
                spawnTireSmoke()
            }
            if (isNitroActive) {
                spawnNitroFlame(fwdX, fwdZ)
            }

            // Weight transfer pitch & body roll
            val accelDiff = (newForward - forwardSpeed) / dt
            val targetPitch = (-accelDiff * 0.14f + (if (groundBefore.onRamp) Math.toDegrees(groundBefore.slopePitchRad.toDouble()).toFloat() else 0f))
                .coerceIn(-14f, 22f)
            val targetRoll = (-controls.steer * (speedMag / spec.maxSpeed) * 7.5f).coerceIn(-9f, 9f)
            chassisPitchDeg += (targetPitch - chassisPitchDeg) * min(1f, dt * 10f)
            chassisRollDeg += (targetRoll - chassisRollDeg) * min(1f, dt * 10f)
        } else {
            // Airborne pitch control & air-time counter
            airTimeSec += dt
            chassisPitchDeg = (chassisPitchDeg - vy * 0.35f * dt).coerceIn(-28f, 28f)
            chassisRollDeg *= max(0f, 1f - dt * 3f)
        }

        val updatedRad = Math.toRadians(headingDeg.toDouble()).toFloat()
        val uFwdX = sin(updatedRad)
        val uFwdZ = -cos(updatedRad)
        val uRightX = cos(updatedRad)
        val uRightZ = sin(updatedRad)

        vx = uFwdX * newForward + uRightX * newLateral
        vz = uFwdZ * newForward + uRightZ * newLateral

        wheelSpinDeg = (wheelSpinDeg + newForward * dt * 110f) % 360f

        // Gravity & vertical ramp launch
        val prevGroundH = groundBefore.height
        x += vx * dt
        z += vz * dt
        val groundAfter = LosSantoshWorld.sampleGround(x, z)

        if (!wasAirborne && groundBefore.onRamp && !groundAfter.onRamp && newForward > 16f) {
            // Launched off a stunt ramp!
            vy = newForward * sin(groundBefore.slopePitchRad) * 1.15f + 2.5f
            isAirborne = true
            airTimeSec = 0f
        }

        vy -= 22f * dt
        y += vy * dt

        val floorY = groundAfter.height + 0.25f
        if (y <= floorY) {
            if (wasAirborne && airTimeSec > 0.65f) {
                val bonusCash = (airTimeSec * 250f).toLong()
                val bonusPts = (airTimeSec * 400f).toLong()
                cash += bonusCash
                stuntScore += bonusPts
                lastStuntBanner = "STUNT JUMP! +$${bonusCash} (${String.format("%.1f", airTimeSec)}s)"
                stuntBannerTimer = 3.0f
            }
            y = floorY
            vy = 0f
            isAirborne = false
            airTimeSec = 0f
        } else {
            isAirborne = y > floorY + 0.55f
        }

        // High-speed / LSPD Wanted heat system
        if (speedMag > 46f) {
            speedHeatSec += dt
            if (speedHeatSec > 6.0f && wantedStars == 0) {
                wantedStars = 1
                lastStuntBanner = "WANTED: LSPD PURSUIT!"
                stuntBannerTimer = 2.8f
            }
        } else {
            speedHeatSec = max(0f, speedHeatSec - dt * 0.5f)
        }

        if (wantedStars > 0) {
            wantedCooldownSec += dt
            if (wantedCooldownSec > 16f && speedMag < 28f) {
                wantedStars = (wantedStars - 1).coerceAtLeast(0)
                wantedCooldownSec = 0f
                if (wantedStars == 0) {
                    cash += 500L
                    lastStuntBanner = "ESCAPED LSPD! +$500"
                    stuntBannerTimer = 2.5f
                }
            }
        }

        val hitBuilding = resolveCollisions(radius = spec.bodyWidth * 0.62f, bounciness = 0.35f)
        if (hitBuilding && speedMag > 26f) {
            chassisPitchDeg = -8f
            applyDamage(((speedMag - 24f) / 140f).coerceIn(0.05f, 0.32f))
        }
        if (health < 1.0f && speedMag < 8f) {
            health = (health + dt * 0.02f).coerceAtMost(1.0f)
        }
        clampWorldBounds()
    }

    private fun applyDamage(amount: Float) {
        if (armor > 0f) {
            val absorbed = min(armor, amount)
            armor = (armor - absorbed).coerceAtLeast(0f)
            val overflow = amount - absorbed
            if (overflow > 0f) health = (health - overflow).coerceAtLeast(0f)
        } else {
            health = (health - amount).coerceAtLeast(0f)
        }
        if (health <= 0f) {
            // GTA V Wasted -> Respawn at Pillbox Hill Medical Center
            val fee = min(cash, 500L)
            cash -= fee
            health = 1.0f
            armor = 0.5f
            wantedStars = 0
            x = -65f
            z = 15f
            y = 0.5f
            vx = 0f
            vz = 0f
            vy = 0f
            lastStuntBanner = "WASTED • RESPAWNED AT PILLBOX HILL (-$$fee)"
            stuntBannerTimer = 3.2f
        }
    }

    fun bribeLspd(): Boolean {
        if (wantedStars == 0) return false
        if (cash < 1000L) return false
        cash -= 1000L
        wantedStars = 0
        lastStuntBanner = "LESTER CLEARED WANTED LEVEL (-$1,000)"
        stuntBannerTimer = 2.8f
        return true
    }

    fun buyArmorAndRepair(): Boolean {
        if (cash < 400L) return false
        cash -= 400L
        health = 1.0f
        armor = 1.0f
        nitroCharge = 1.0f
        lastStuntBanner = "FULL ARMOR & NITRO EQUIPPED (-$400)"
        stuntBannerTimer = 2.5f
        return true
    }

    private fun resolveCollisions(radius: Float, bounciness: Float): Boolean {
        val hit = LosSantoshWorld.findNearbyBuildingCollision(x, y, z, radius) ?: return false
        if (hit.style == BuildingStyle.CYLINDER_SPIRE) {
            val dx = x - hit.cx
            val dz = z - hit.cz
            val dist = sqrt(dx * dx + dz * dz).coerceAtLeast(0.01f)
            val nx = dx / dist
            val nz = dz / dist
            val push = hit.halfW + radius - dist
            if (push > 0f) {
                x += nx * push
                z += nz * push
                val vn = vx * nx + vz * nz
                if (vn < 0f) {
                    vx -= (1f + bounciness) * vn * nx
                    vz -= (1f + bounciness) * vn * nz
                }
            }
        } else {
            val overlapX = (hit.halfW + radius) - abs(x - hit.cx)
            val overlapZ = (hit.halfD + radius) - abs(z - hit.cz)
            if (overlapX > 0f && overlapZ > 0f) {
                if (overlapX < overlapZ) {
                    val sign = if (x >= hit.cx) 1f else -1f
                    x += sign * overlapX
                    vx = -vx * bounciness
                    vz *= 0.75f
                } else {
                    val sign = if (z >= hit.cz) 1f else -1f
                    z += sign * overlapZ
                    vz = -vz * bounciness
                    vx *= 0.75f
                }
            }
        }
        return true
    }

    private fun clampWorldBounds() {
        if (x < LosSantoshWorld.WORLD_MIN) { x = LosSantoshWorld.WORLD_MIN; vx = abs(vx) * 0.3f }
        if (x > LosSantoshWorld.WORLD_MAX) { x = LosSantoshWorld.WORLD_MAX; vx = -abs(vx) * 0.3f }
        if (z < LosSantoshWorld.WORLD_MIN) { z = LosSantoshWorld.WORLD_MIN; vz = abs(vz) * 0.3f }
        if (z > LosSantoshWorld.WORLD_MAX) { z = LosSantoshWorld.WORLD_MAX; vz = -abs(vz) * 0.3f }
    }

    private fun stepTrafficAndPolice(dt: Float) {
        for (car in trafficCars) {
            if (car.isPolice && wantedStars > 0) {
                car.sirenActive = true
                val dx = x - car.x
                val dz = z - car.z
                val dist = sqrt(dx * dx + dz * dz).coerceAtLeast(0.1f)
                val targetAngle = Math.toDegrees(kotlin.math.atan2(dx.toDouble(), (-dz).toDouble())).toFloat()
                car.headingDeg = lerpAngleDeg(car.headingDeg, targetAngle, min(1f, dt * 3.5f))
                val chaseSpeed = (28f + wantedStars * 4f).coerceAtMost(46f)
                car.speed += (chaseSpeed - car.speed) * min(1f, dt * 3f)
                if (dist > 450f) {
                    // Reposition far police cruiser ahead of pursuit
                    car.x = (x + 120f).coerceIn(-200f, 300f)
                    car.z = (z + 120f).coerceIn(-200f, 300f)
                }
            } else {
                car.sirenActive = false
                car.speed += (16f - car.speed) * min(1f, dt * 2f)
            }

            val rad = Math.toRadians(car.headingDeg.toDouble()).toFloat()
            car.x += sin(rad) * car.speed * dt
            car.z += -cos(rad) * car.speed * dt
            car.y = LosSantoshWorld.sampleGround(car.x, car.z).height + 0.25f

            if (car.x < -210f || car.x > 330f || car.z < -220f || car.z > 350f) {
                car.headingDeg = normalizeAngleDeg(car.headingDeg + 180f)
                car.x = car.x.coerceIn(-208f, 328f)
                car.z = car.z.coerceIn(-218f, 348f)
            }

            // Player <-> Traffic collision
            val dx = x - car.x
            val dz = z - car.z
            val distSq = dx * dx + dz * dz
            if (distSq < 9.5f && abs(y - car.y) < 2.2f) {
                val dist = sqrt(distSq).coerceAtLeast(0.1f)
                val nx = dx / dist
                val nz = dz / dist
                x += nx * (3.1f - dist)
                z += nz * (3.1f - dist)
                vx = vx * 0.55f + nx * 12f
                vz = vz * 0.55f + nz * 12f
                if (car.isPolice && wantedStars < 3) {
                    wantedStars = (wantedStars + 1).coerceAtMost(5)
                    wantedCooldownSec = 0f
                    lastStuntBanner = "LSPD RAMMED! WANTED ★$wantedStars"
                    stuntBannerTimer = 2.6f
                }
            }
        }
    }

    private fun stepPickups(nowMs: Long) {
        for (p in pickups) {
            if (p.collectedAtMs > 0L && nowMs - p.collectedAtMs < 20_000L) continue
            if (p.collectedAtMs > 0L && nowMs - p.collectedAtMs >= 20_000L) {
                p.collectedAtMs = 0L
            }
            val dx = x - p.x
            val dy = y - p.y
            val dz = z - p.z
            if (dx * dx + dy * dy + dz * dz < 14f) {
                p.collectedAtMs = nowMs
                if (p.isNitro) {
                    nitroCharge = 1.0f
                    stuntScore += 150L
                    lastStuntBanner = "NITRO REFILLED! +150 PTS"
                } else {
                    cash += 500L
                    stuntScore += 100L
                    lastStuntBanner = "CASH STASH! +$500"
                }
                stuntBannerTimer = 2.2f
            }
        }
    }

    private fun stepParticles(dt: Float) {
        val iter = particles.iterator()
        while (iter.hasNext()) {
            val p = iter.next()
            p.life += dt
            if (p.life >= p.maxLife) {
                iter.remove()
            } else {
                p.x += p.vx * dt
                p.y += p.vy * dt
                p.z += p.vz * dt
                p.size += dt * 1.4f
            }
        }
    }

    private fun spawnTireSmoke() {
        if (particles.size > 80) return
        val rad = Math.toRadians(headingDeg.toDouble()).toFloat()
        val backX = x - sin(rad) * 1.8f
        val backZ = z + cos(rad) * 1.8f
        particles += Particle(
            x = backX + (Math.random().toFloat() - 0.5f) * 1.2f,
            y = y + 0.25f,
            z = backZ + (Math.random().toFloat() - 0.5f) * 1.2f,
            vx = (Math.random().toFloat() - 0.5f) * 2.5f,
            vy = 1.2f + Math.random().toFloat() * 1.4f,
            vz = (Math.random().toFloat() - 0.5f) * 2.5f,
            life = 0f,
            maxLife = 0.55f,
            size = 0.55f,
            r = 0.82f,
            g = 0.84f,
            b = 0.88f,
        )
    }

    private fun spawnNitroFlame(fwdX: Float, fwdZ: Float) {
        if (particles.size > 90) return
        val backX = x - fwdX * 2.2f
        val backZ = z - fwdZ * 2.2f
        particles += Particle(
            x = backX,
            y = y + 0.45f,
            z = backZ,
            vx = -fwdX * 14f + (Math.random().toFloat() - 0.5f) * 2f,
            vy = 0.5f,
            vz = -fwdZ * 14f + (Math.random().toFloat() - 0.5f) * 2f,
            life = 0f,
            maxLife = 0.22f,
            size = 0.45f,
            r = 0.0f,
            g = 0.85f,
            b = 1.0f,
        )
    }

    fun toggleEnterExitVehicle(): Boolean {
        if (vehicleType != VehicleType.FOOT) {
            // Park current vehicle right beside player and step out
            lastSavedVehicle = vehicleType
            parkedVehicles.add(
                0,
                ParkedVehicle(
                    id = (parkedVehicles.maxOfOrNull { it.id } ?: 10) + 1,
                    type = vehicleType,
                    x = x,
                    y = y,
                    z = z,
                    headingDeg = headingDeg,
                    colorHex = vehicleColorHex,
                )
            )
            if (parkedVehicles.size > 10) parkedVehicles.removeAt(parkedVehicles.lastIndex)

            val rightRad = Math.toRadians((headingDeg + 90f).toDouble()).toFloat()
            x += sin(rightRad) * 2.4f
            z -= cos(rightRad) * 2.4f
            vx = 0f
            vz = 0f
            vehicleType = VehicleType.FOOT
            return false
        } else {
            val nearby = findNearbyParkedVehicle()
            if (nearby != null) {
                parkedVehicles.remove(nearby)
                x = nearby.x
                y = nearby.y
                z = nearby.z
                headingDeg = nearby.headingDeg
                vehicleType = nearby.type
                vehicleColorHex = nearby.colorHex
                vx = 0f
                vz = 0f
                return true
            }
            return false
        }
    }

    fun spawnGarageVehicle(type: VehicleType, colorHex: String) {
        vehicleType = type
        if (type != VehicleType.FOOT) {
            lastSavedVehicle = type
            vehicleColorHex = colorHex
        }
        vx *= 0.25f
        vz *= 0.25f
        y = LosSantoshWorld.sampleGround(x, z).height + 0.35f
        lastStuntBanner = "DELIVERED: ${type.displayName.uppercase()}"
        stuntBannerTimer = 2.0f
    }

    private fun findNearbyParkedVehicle(): ParkedVehicle? {
        if (vehicleType != VehicleType.FOOT) return null
        var best: ParkedVehicle? = null
        var bestDistSq = 64f // 8m radius
        for (pv in parkedVehicles) {
            val dx = x - pv.x
            val dz = z - pv.z
            val d2 = dx * dx + dz * dz
            if (d2 < bestDistSq) {
                bestDistSq = d2
                best = pv
            }
        }
        return best
    }

    companion object {
        fun normalizeAngleDeg(deg: Float): Float {
            var a = deg % 360f
            if (a > 180f) a -= 360f
            if (a < -180f) a += 360f
            return a
        }

        fun lerpAngleDeg(from: Float, to: Float, t: Float): Float {
            val diff = normalizeAngleDeg(to - from)
            return normalizeAngleDeg(from + diff * t)
        }
    }
}
