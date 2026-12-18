package com.example.engine

import android.graphics.Color
import android.opengl.GLES30
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import com.example.model.CameraMode
import com.example.model.PlayerState
import com.example.model.TimeOfDay
import com.example.model.VehicleType
import java.util.concurrent.ConcurrentHashMap
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

data class ProjectedNameTag(
    val uid: String,
    val displayName: String,
    val screenX: Float,
    val screenY: Float,
    val talking: Boolean,
    val distanceMeters: Int,
)

data class RemoteInterpolation(
    var x: Float,
    var y: Float,
    var z: Float,
    var headingDeg: Float,
    var targetX: Float,
    var targetY: Float,
    var targetZ: Float,
    var targetHeadingDeg: Float,
    var vx: Float,
    var vz: Float,
    var speed: Float,
    var vehicleType: VehicleType,
    var colorHex: String,
    var displayName: String,
    var talking: Boolean,
)

class CityRenderer(
    private val physicsEngine: PhysicsEngine,
    private val onHudTick: (PhysicsSnapshot, List<ProjectedNameTag>) -> Unit,
) : GLSurfaceView.Renderer {

    @Volatile
    var controls: InputControls = InputControls()

    @Volatile
    var timeOfDay: TimeOfDay = TimeOfDay.GOLDEN_HOUR

    @Volatile
    var cameraYawOffsetDeg: Float = 0f

    @Volatile
    var cameraPitchDeg: Float = 17f

    @Volatile
    var cameraMode: CameraMode = CameraMode.CHASE

    private val remotePlayers = ConcurrentHashMap<String, RemoteInterpolation>()

    fun updateRemotePlayers(players: List<PlayerState>, localUid: String) {
        val activeIds = HashSet<String>(players.size)
        for (p in players) {
            if (p.userId == localUid) continue
            activeIds.add(p.userId)
            val vType = VehicleType.fromRaw(p.vehicleType)
            val existing = remotePlayers[p.userId]
            if (existing == null) {
                remotePlayers[p.userId] = RemoteInterpolation(
                    x = p.x.toFloat(),
                    y = p.y.toFloat(),
                    z = p.z.toFloat(),
                    headingDeg = p.heading.toFloat(),
                    targetX = p.x.toFloat(),
                    targetY = p.y.toFloat(),
                    targetZ = p.z.toFloat(),
                    targetHeadingDeg = p.heading.toFloat(),
                    vx = p.vx.toFloat(),
                    vz = p.vz.toFloat(),
                    speed = p.speed.toFloat(),
                    vehicleType = vType,
                    colorHex = p.avatarColor,
                    displayName = p.displayName,
                    talking = p.talking,
                )
            } else {
                existing.targetX = p.x.toFloat()
                existing.targetY = p.y.toFloat()
                existing.targetZ = p.z.toFloat()
                existing.targetHeadingDeg = p.heading.toFloat()
                existing.vx = p.vx.toFloat()
                existing.vz = p.vz.toFloat()
                existing.speed = p.speed.toFloat()
                existing.vehicleType = vType
                existing.colorHex = p.avatarColor
                existing.displayName = p.displayName
                existing.talking = p.talking
            }
        }
        val iter = remotePlayers.keys.iterator()
        while (iter.hasNext()) {
            if (!activeIds.contains(iter.next())) iter.remove()
        }
    }

    private var program = 0
    private var uMvpLoc = 0
    private var uModelLoc = 0
    private var uSunDirLoc = 0
    private var uSunColorLoc = 0
    private var uSkyColorLoc = 0
    private var uFogColorLoc = 0
    private var uCamPosLoc = 0
    private var uNightFactorLoc = 0
    private var uTimeLoc = 0
    private var uTintLoc = 0

    private lateinit var cityMesh: GpuMesh
    private lateinit var oceanMesh: GpuMesh
    private lateinit var skyDomeMesh: GpuMesh
    private lateinit var blimpMesh: GpuMesh
    private lateinit var wheelMesh: GpuMesh
    private lateinit var whiteCubeMesh: GpuMesh
    private lateinit var shadowCubeMesh: GpuMesh
    private lateinit var cashCubeMesh: GpuMesh
    private lateinit var nitroCubeMesh: GpuMesh
    private lateinit var sirenRedMesh: GpuMesh
    private lateinit var sirenBlueMesh: GpuMesh
    private lateinit var footMesh: GpuMesh

    private val vehicleMeshes = HashMap<VehicleType, GpuMesh>()

    private val projMatrix = FloatArray(16)
    private val viewMatrix = FloatArray(16)
    private val vpMatrix = FloatArray(16)
    private val modelMatrix = FloatArray(16)
    private val mvpMatrix = FloatArray(16)
    private val tempVec4 = FloatArray(4)

    private var viewportWidth = 1
    private var viewportHeight = 1
    private var lastFrameNs = System.nanoTime()
    private var lastHudCallbackMs = 0L

    private var smoothCamYawDeg = 0f
    private var smoothCamX = -65f
    private var smoothCamY = 8f
    private var smoothCamZ = 30f

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES30.glEnable(GLES30.GL_DEPTH_TEST)
        GLES30.glEnable(GLES30.GL_CULL_FACE)
        GLES30.glCullFace(GLES30.GL_BACK)

        program = compileProgram(VERTEX_SHADER, FRAGMENT_SHADER)
        uMvpLoc = GLES30.glGetUniformLocation(program, "uMvp")
        uModelLoc = GLES30.glGetUniformLocation(program, "uModel")
        uSunDirLoc = GLES30.glGetUniformLocation(program, "uSunDir")
        uSunColorLoc = GLES30.glGetUniformLocation(program, "uSunColor")
        uSkyColorLoc = GLES30.glGetUniformLocation(program, "uSkyColor")
        uFogColorLoc = GLES30.glGetUniformLocation(program, "uFogColor")
        uCamPosLoc = GLES30.glGetUniformLocation(program, "uCamPos")
        uNightFactorLoc = GLES30.glGetUniformLocation(program, "uNightFactor")
        uTimeLoc = GLES30.glGetUniformLocation(program, "uTime")
        uTintLoc = GLES30.glGetUniformLocation(program, "uTint")

        cityMesh = MeshBuilder.buildStaticCityWorld()
        oceanMesh = MeshBuilder.buildOceanPlane()
        skyDomeMesh = MeshBuilder.buildSkyDomeMesh()
        blimpMesh = MeshBuilder.buildBlimpMesh()
        wheelMesh = MeshBuilder.buildWheelMesh()
        whiteCubeMesh = MeshBuilder.buildUnitCube(1f, 1f, 1f, 3f)
        shadowCubeMesh = MeshBuilder.buildUnitCube(0.05f, 0.06f, 0.08f, 0f)
        cashCubeMesh = MeshBuilder.buildUnitCube(0.17f, 0.90f, 0.56f, 3f)
        nitroCubeMesh = MeshBuilder.buildUnitCube(0.0f, 0.88f, 1.0f, 3f)
        sirenRedMesh = MeshBuilder.buildUnitCube(1.0f, 0.12f, 0.22f, 3f)
        sirenBlueMesh = MeshBuilder.buildUnitCube(0.15f, 0.55f, 1.0f, 3f)
        footMesh = MeshBuilder.buildCharacterMesh(0.95f, 0.65f, 0.18f)

        // Neutral bright metallic-base vehicle meshes tinted per instance via uTint!
        for (v in VehicleType.entries) {
            if (v == VehicleType.FOOT) continue
            val baseC = if (v == VehicleType.LSPD) 0.25f else 0.94f
            vehicleMeshes[v] = MeshBuilder.buildVehicleBodyMesh(v, baseC, baseC, baseC)
        }
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        viewportWidth = width.coerceAtLeast(1)
        viewportHeight = height.coerceAtLeast(1)
        GLES30.glViewport(0, 0, viewportWidth, viewportHeight)
    }

    override fun onDrawFrame(gl: GL10?) {
        val nowNs = System.nanoTime()
        val dt = ((nowNs - lastFrameNs) / 1_000_000_000.0f).coerceIn(0.001f, 0.05f)
        lastFrameNs = nowNs
        val nowMs = System.currentTimeMillis()
        val timeSec = (nowMs % 1_000_000L) / 1000.0f

        // Smooth camera chase yaw
        val targetFollowYaw = if (physicsEngine.vehicleType == VehicleType.FOOT) {
            cameraYawOffsetDeg
        } else {
            physicsEngine.headingDeg + cameraYawOffsetDeg
        }
        smoothCamYawDeg = PhysicsEngine.lerpAngleDeg(smoothCamYawDeg, targetFollowYaw, (dt * 6.5f).coerceAtMost(1f))

        // Step physics
        val snap = physicsEngine.step(dt, controls, smoothCamYawDeg, nowMs)

        // Interpolate remote players smoothly
        for (rp in remotePlayers.values) {
            rp.x += (rp.targetX - rp.x) * (dt * 8f).coerceAtMost(1f) + rp.vx * dt * 0.25f
            rp.y += (rp.targetY - rp.y) * (dt * 8f).coerceAtMost(1f)
            rp.z += (rp.targetZ - rp.z) * (dt * 8f).coerceAtMost(1f) + rp.vz * dt * 0.25f
            rp.headingDeg = PhysicsEngine.lerpAngleDeg(rp.headingDeg, rp.targetHeadingDeg, (dt * 8f).coerceAtMost(1f))
        }

        // Dynamic FOV kick with speed/nitro
        val speedNorm = (snap.speedMs / 70f).coerceIn(0f, 1f)
        val baseFov = when (cameraMode) {
            CameraMode.CLOSE -> 60f
            CameraMode.HOOD -> 66f
            CameraMode.CINEMATIC -> 50f
            CameraMode.CHASE -> 56f
        }
        val fov = baseFov + speedNorm * 14f + if (snap.isNitroActive) 6f else 0f
        val aspect = viewportWidth.toFloat() / viewportHeight.toFloat()
        Matrix.perspectiveM(projMatrix, 0, fov, aspect, 0.4f, 1100f)

        // GTA V Camera Modes
        val modeYawDeg = if (cameraMode == CameraMode.CINEMATIC) {
            smoothCamYawDeg + 35f + sin(timeSec * 0.45f) * 28f
        } else {
            smoothCamYawDeg
        }
        val camYawRad = Math.toRadians(modeYawDeg.toDouble()).toFloat()
        val desiredCamX: Float
        val desiredCamY: Float
        val desiredCamZ: Float
        val lookAtX: Float
        val lookAtY: Float
        val lookAtZ: Float

        if (cameraMode == CameraMode.HOOD && snap.vehicleType != VehicleType.FOOT) {
            val fwdX = -sin(Math.toRadians(snap.headingDeg.toDouble()).toFloat())
            val fwdZ = -cos(Math.toRadians(snap.headingDeg.toDouble()).toFloat())
            desiredCamX = snap.x + fwdX * (snap.vehicleType.bodyLength * 0.14f)
            desiredCamY = snap.y + snap.vehicleType.bodyHeight * 0.98f + 0.15f
            desiredCamZ = snap.z + fwdZ * (snap.vehicleType.bodyLength * 0.14f)
            lookAtX = desiredCamX + fwdX * 26f
            lookAtY = desiredCamY - 0.8f
            lookAtZ = desiredCamZ + fwdZ * 26f
            smoothCamX = desiredCamX
            smoothCamY = desiredCamY
            smoothCamZ = desiredCamZ
        } else {
            val pitchForMode = when (cameraMode) {
                CameraMode.CLOSE -> 11f
                CameraMode.CINEMATIC -> 13f
                else -> cameraPitchDeg
            }
            val camDist = when {
                snap.vehicleType == VehicleType.FOOT -> 6.2f
                cameraMode == CameraMode.CLOSE -> 6.8f + speedNorm * 1.8f
                cameraMode == CameraMode.CINEMATIC -> 13.5f + speedNorm * 3.0f
                else -> 9.8f + speedNorm * 2.8f
            }
            val camPitchRad = Math.toRadians(pitchForMode.toDouble()).toFloat()
            val horizDist = camDist * cos(camPitchRad)
            desiredCamX = snap.x - sin(camYawRad) * horizDist
            desiredCamZ = snap.z + cos(camYawRad) * horizDist
            desiredCamY = (snap.y + 2.1f + camDist * sin(camPitchRad))
                .coerceAtLeast(LosSantoshWorld.sampleGround(desiredCamX, desiredCamZ).height + 1.4f)

            smoothCamX += (desiredCamX - smoothCamX) * (dt * 12f).coerceAtMost(1f)
            smoothCamY += (desiredCamY - smoothCamY) * (dt * 10f).coerceAtMost(1f)
            smoothCamZ += (desiredCamZ - smoothCamZ) * (dt * 12f).coerceAtMost(1f)
            lookAtX = snap.x
            lookAtY = snap.y + 1.4f
            lookAtZ = snap.z
        }

        Matrix.setLookAtM(
            viewMatrix, 0,
            smoothCamX, smoothCamY, smoothCamZ,
            lookAtX, lookAtY, lookAtZ,
            0f, 1f, 0f
        )
        Matrix.multiplyMM(vpMatrix, 0, projMatrix, 0, viewMatrix, 0)

        // Atmosphere & Sky Color per TimeOfDay
        val (skyR, skyG, skyB, sunR, sunG, sunB, sunDirX, sunDirY, sunDirZ, nightFactor) = when (timeOfDay) {
            TimeOfDay.GOLDEN_HOUR -> Atmosphere(0.92f, 0.56f, 0.36f, 1.0f, 0.78f, 0.48f, -0.75f, 0.38f, -0.54f, 0.35f)
            TimeOfDay.NOON -> Atmosphere(0.42f, 0.72f, 0.96f, 1.0f, 0.98f, 0.92f, 0.42f, 0.85f, -0.32f, 0.0f)
            TimeOfDay.NEON_NIGHT -> Atmosphere(0.05f, 0.08f, 0.16f, 0.48f, 0.58f, 0.86f, -0.35f, 0.65f, 0.67f, 1.0f)
        }

        GLES30.glClearColor(skyR, skyG, skyB, 1f)
        GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT or GLES30.GL_DEPTH_BUFFER_BIT)

        GLES30.glUseProgram(program)
        GLES30.glUniform3f(uSunDirLoc, sunDirX, sunDirY, sunDirZ)
        GLES30.glUniform3f(uSunColorLoc, sunR, sunG, sunB)
        GLES30.glUniform3f(uSkyColorLoc, skyR, skyG, skyB)
        GLES30.glUniform3f(uFogColorLoc, skyR, skyG, skyB)
        GLES30.glUniform3f(uCamPosLoc, smoothCamX, smoothCamY, smoothCamZ)
        GLES30.glUniform1f(uNightFactorLoc, nightFactor)
        GLES30.glUniform1f(uTimeLoc, timeSec)

        // 0. Atmospheric Sky Dome (depth write disabled, double-sided)
        GLES30.glDepthMask(false)
        GLES30.glDisable(GLES30.GL_CULL_FACE)
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, smoothCamX, -40f, smoothCamZ)
        drawMesh(skyDomeMesh, 1f, 1f, 1f)
        GLES30.glEnable(GLES30.GL_CULL_FACE)
        GLES30.glDepthMask(true)

        // 1. Static City, Animated Ocean, and Cruising Majnu Air Blimp
        Matrix.setIdentityM(modelMatrix, 0)
        drawMesh(cityMesh, 1f, 1f, 1f)

        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, 0f, sin(timeSec * 1.4f) * 0.14f, 0f)
        drawMesh(oceanMesh, 1f, 1f, 1f)

        val blimpAngle = timeSec * 0.08f
        val blimpX = -50f + cos(blimpAngle) * 165f
        val blimpZ = -10f + sin(blimpAngle) * 145f
        val blimpY = 128f + sin(timeSec * 0.6f) * 3.5f
        val blimpYawDeg = Math.toDegrees(blimpAngle.toDouble()).toFloat()
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, blimpX, blimpY, blimpZ)
        Matrix.rotateM(modelMatrix, 0, -blimpYawDeg, 0f, 1f, 0f)
        drawMesh(blimpMesh, 1f, 1f, 1f)

        // 2. Local Player
        drawEntity(
            type = snap.vehicleType,
            colorHex = snap.vehicleColorHex,
            x = snap.x,
            y = snap.y,
            z = snap.z,
            headingDeg = snap.headingDeg,
            pitchDeg = snap.chassisPitchDeg,
            rollDeg = snap.chassisRollDeg,
            wheelSteerDeg = snap.wheelSteerDeg,
            wheelSpinDeg = snap.wheelSpinDeg,
            sirenActive = snap.vehicleType == VehicleType.LSPD && snap.wantedStars > 0,
            timeSec = timeSec,
        )

        // 3. Parked Vehicles
        for (pv in physicsEngine.parkedVehicles) {
            drawEntity(
                type = pv.type,
                colorHex = pv.colorHex,
                x = pv.x, y = pv.y, z = pv.z,
                headingDeg = pv.headingDeg,
                pitchDeg = 0f, rollDeg = 0f,
                wheelSteerDeg = 0f, wheelSpinDeg = 0f,
                sirenActive = false,
                timeSec = timeSec,
            )
        }

        // 4. AI Traffic & Police Cruisers
        for (car in physicsEngine.trafficCars) {
            drawEntity(
                type = car.type,
                colorHex = car.colorHex,
                x = car.x, y = car.y, z = car.z,
                headingDeg = car.headingDeg,
                pitchDeg = 0f, rollDeg = 0f,
                wheelSteerDeg = 0f, wheelSpinDeg = (timeSec * car.speed * 60f) % 360f,
                sirenActive = car.sirenActive,
                timeSec = timeSec,
            )
        }

        // 5. Remote Multiplayer Players + Screen-Space Nametag Projection
        val projectedTags = ArrayList<ProjectedNameTag>(remotePlayers.size)
        for ((uid, rp) in remotePlayers) {
            drawEntity(
                type = rp.vehicleType,
                colorHex = rp.colorHex,
                x = rp.x, y = rp.y, z = rp.z,
                headingDeg = rp.headingDeg,
                pitchDeg = 0f, rollDeg = 0f,
                wheelSteerDeg = 0f, wheelSpinDeg = (timeSec * rp.speed * 60f) % 360f,
                sirenActive = rp.vehicleType == VehicleType.LSPD,
                timeSec = timeSec,
            )

            // Project nametag position above player
            tempVec4[0] = rp.x
            tempVec4[1] = rp.y + 2.8f
            tempVec4[2] = rp.z
            tempVec4[3] = 1f
            val res = FloatArray(4)
            Matrix.multiplyMV(res, 0, vpMatrix, 0, tempVec4, 0)
            if (res[3] > 0.1f) {
                val ndcX = res[0] / res[3]
                val ndcY = res[1] / res[3]
                if (ndcX in -1.1f..1.1f && ndcY in -1.1f..1.1f) {
                    val sx = (ndcX * 0.5f + 0.5f) * viewportWidth
                    val sy = (1f - (ndcY * 0.5f + 0.5f)) * viewportHeight
                    val dx = rp.x - snap.x
                    val dz = rp.z - snap.z
                    projectedTags += ProjectedNameTag(
                        uid = uid,
                        displayName = rp.displayName,
                        screenX = sx,
                        screenY = sy,
                        talking = rp.talking,
                        distanceMeters = sqrt(dx * dx + dz * dz).toInt(),
                    )
                }
            }
        }

        // 6. Floating Cash & Nitro Pickups
        for (p in physicsEngine.pickups) {
            if (p.collectedAtMs > 0L) continue
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, p.x, p.y + sin(timeSec * 3f + p.id) * 0.35f, p.z)
            Matrix.rotateM(modelMatrix, 0, (timeSec * 90f + p.id * 40f) % 360f, 0f, 1f, 0f)
            Matrix.scaleM(modelMatrix, 0, 1.1f, 0.9f, 0.65f)
            drawMesh(if (p.isNitro) nitroCubeMesh else cashCubeMesh, 1f, 1f, 1f)
        }

        // 7. Tire Smoke & Nitro Particles
        for (pt in physicsEngine.particles) {
            val fade = 1f - (pt.life / pt.maxLife).coerceIn(0f, 1f)
            val s = pt.size * fade
            if (s <= 0.04f) continue
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, pt.x, pt.y, pt.z)
            Matrix.scaleM(modelMatrix, 0, s, s, s)
            drawMesh(whiteCubeMesh, pt.r, pt.g, pt.b)
        }

        if (nowMs - lastHudCallbackMs >= 48L) {
            lastHudCallbackMs = nowMs
            onHudTick(snap, projectedTags)
        }
    }

    private fun drawEntity(
        type: VehicleType,
        colorHex: String,
        x: Float, y: Float, z: Float,
        headingDeg: Float,
        pitchDeg: Float,
        rollDeg: Float,
        wheelSteerDeg: Float,
        wheelSpinDeg: Float,
        sirenActive: Boolean,
        timeSec: Float,
    ) {
        val (cr, cg, cb) = parseColorTriplet(colorHex)

        // Ground shadow blob
        val groundY = LosSantoshWorld.sampleGround(x, z).height + 0.09f
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, x, groundY, z)
        Matrix.rotateM(modelMatrix, 0, -headingDeg, 0f, 1f, 0f)
        Matrix.scaleM(modelMatrix, 0, type.bodyWidth * 1.05f, 0.05f, type.bodyLength * 1.05f)
        drawMesh(shadowCubeMesh, 1f, 1f, 1f)

        if (type == VehicleType.FOOT) {
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, x, y, z)
            Matrix.rotateM(modelMatrix, 0, -headingDeg, 0f, 1f, 0f)
            drawMesh(footMesh, cr, cg, cb)
            return
        }

        val bodyMesh = vehicleMeshes[type] ?: return
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, x, y, z)
        Matrix.rotateM(modelMatrix, 0, -headingDeg, 0f, 1f, 0f)
        Matrix.rotateM(modelMatrix, 0, pitchDeg, 1f, 0f, 0f)
        Matrix.rotateM(modelMatrix, 0, rollDeg, 0f, 0f, 1f)

        if (type == VehicleType.LSPD) {
            drawMesh(bodyMesh, 1f, 1f, 1f)
            if (sirenActive) {
                val flash = ((timeSec * 8f).toInt() % 2 == 0)
                Matrix.setIdentityM(modelMatrix, 0)
                Matrix.translateM(modelMatrix, 0, x, y, z)
                Matrix.rotateM(modelMatrix, 0, -headingDeg, 0f, 1f, 0f)
                Matrix.translateM(modelMatrix, 0, -0.35f, type.bodyHeight * 0.94f, 0.1f)
                Matrix.scaleM(modelMatrix, 0, 0.45f, 0.16f, 0.25f)
                drawMesh(if (flash) sirenRedMesh else sirenBlueMesh, 1f, 1f, 1f)

                Matrix.setIdentityM(modelMatrix, 0)
                Matrix.translateM(modelMatrix, 0, x, y, z)
                Matrix.rotateM(modelMatrix, 0, -headingDeg, 0f, 1f, 0f)
                Matrix.translateM(modelMatrix, 0, 0.35f, type.bodyHeight * 0.94f, 0.1f)
                Matrix.scaleM(modelMatrix, 0, 0.45f, 0.16f, 0.25f)
                drawMesh(if (flash) sirenBlueMesh else sirenRedMesh, 1f, 1f, 1f)
            }
        } else {
            drawMesh(bodyMesh, cr, cg, cb)
        }

        // 4 Wheels
        val wx = type.bodyWidth * 0.48f
        val wz = type.bodyLength * 0.31f
        val wy = 0.22f
        val wheelPositions = arrayOf(
            floatArrayOf(-wx, wy, -wz, wheelSteerDeg),
            floatArrayOf(wx, wy, -wz, wheelSteerDeg),
            floatArrayOf(-wx, wy, wz, 0f),
            floatArrayOf(wx, wy, wz, 0f),
        )
        for (wp in wheelPositions) {
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, x, y, z)
            Matrix.rotateM(modelMatrix, 0, -headingDeg, 0f, 1f, 0f)
            Matrix.translateM(modelMatrix, 0, wp[0], wp[1], wp[2])
            if (wp[3] != 0f) Matrix.rotateM(modelMatrix, 0, -wp[3], 0f, 1f, 0f)
            Matrix.rotateM(modelMatrix, 0, -wheelSpinDeg, 1f, 0f, 0f)
            drawMesh(wheelMesh, 1f, 1f, 1f)
        }
    }

    private fun drawMesh(mesh: GpuMesh, tintR: Float, tintG: Float, tintB: Float) {
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
        GLES30.glUniformMatrix4fv(uMvpLoc, 1, false, mvpMatrix, 0)
        GLES30.glUniformMatrix4fv(uModelLoc, 1, false, modelMatrix, 0)
        GLES30.glUniform3f(uTintLoc, tintR, tintG, tintB)
        GLES30.glBindVertexArray(mesh.vaoId)
        GLES30.glDrawArrays(GLES30.GL_TRIANGLES, 0, mesh.vertexCount)
        GLES30.glBindVertexArray(0)
    }

    private fun parseColorTriplet(hex: String): Triple<Float, Float, Float> {
        return try {
            val c = Color.parseColor(hex)
            Triple(Color.red(c) / 255f, Color.green(c) / 255f, Color.blue(c) / 255f)
        } catch (_: Exception) {
            Triple(0.96f, 0.65f, 0.14f)
        }
    }

    private fun compileProgram(vs: String, fs: String): Int {
        val vShader = compileShader(GLES30.GL_VERTEX_SHADER, vs)
        val fShader = compileShader(GLES30.GL_FRAGMENT_SHADER, fs)
        val prog = GLES30.glCreateProgram()
        GLES30.glAttachShader(prog, vShader)
        GLES30.glAttachShader(prog, fShader)
        GLES30.glLinkProgram(prog)
        return prog
    }

    private fun compileShader(type: Int, src: String): Int {
        val shader = GLES30.glCreateShader(type)
        GLES30.glShaderSource(shader, src)
        GLES30.glCompileShader(shader)
        return shader
    }

    private data class Atmosphere(
        val skyR: Float, val skyG: Float, val skyB: Float,
        val sunR: Float, val sunG: Float, val sunB: Float,
        val sunDirX: Float, val sunDirY: Float, val sunDirZ: Float,
        val nightFactor: Float,
    )

    companion object {
        private const val VERTEX_SHADER = """#version 300 es
            layout(location = 0) in vec3 aPos;
            layout(location = 1) in vec3 aNormal;
            layout(location = 2) in vec3 aColor;
            layout(location = 3) in float aMatFlag;

            uniform mat4 uMvp;
            uniform mat4 uModel;

            out vec3 vWorldPos;
            out vec3 vNormal;
            out vec3 vColor;
            out float vMatFlag;

            void main() {
                vec4 worldPos = uModel * vec4(aPos, 1.0);
                vWorldPos = worldPos.xyz;
                vNormal = normalize(mat3(uModel) * aNormal);
                vColor = aColor;
                vMatFlag = aMatFlag;
                gl_Position = uMvp * vec4(aPos, 1.0);
            }
        """

        private const val FRAGMENT_SHADER = """#version 300 es
            precision highp float;

            in vec3 vWorldPos;
            in vec3 vNormal;
            in vec3 vColor;
            in float vMatFlag;

            uniform vec3 uSunDir;
            uniform vec3 uSunColor;
            uniform vec3 uSkyColor;
            uniform vec3 uFogColor;
            uniform vec3 uCamPos;
            uniform float uNightFactor;
            uniform float uTime;
            uniform vec3 uTint;

            out vec4 fragColor;

            void main() {
                vec3 N = normalize(vNormal);
                vec3 L = normalize(uSunDir);
                vec3 V = normalize(uCamPos - vWorldPos);
                vec3 H = normalize(L + V);

                // Sky Dome (vMatFlag == 6.0): Sunset/Noon/Night gradient, sun halo & stars
                if (vMatFlag > 5.5) {
                    vec3 rayDir = normalize(vWorldPos - uCamPos);
                    float elev = clamp(rayDir.y, 0.0, 1.0);
                    vec3 zenith = mix(uSkyColor * 0.52, vec3(0.02, 0.03, 0.09), uNightFactor);
                    vec3 horizon = mix(uFogColor * 1.18, vec3(0.12, 0.16, 0.28), uNightFactor * 0.85);
                    vec3 skyCol = mix(horizon, zenith, pow(elev, 0.65));

                    float sunAmt = max(dot(rayDir, L), 0.0);
                    skyCol += uSunColor * pow(sunAmt, 12.0) * 0.38;
                    skyCol += uSunColor * smoothstep(0.994, 0.9992, sunAmt) * 1.35;

                    if (uNightFactor > 0.45 && elev > 0.08) {
                        vec3 starCell = floor(rayDir * 240.0);
                        float starSeed = fract(sin(dot(starCell, vec3(12.9898, 78.233, 37.719))) * 43758.5453);
                        float twinkle = 0.6 + 0.4 * sin(uTime * 3.0 + starSeed * 50.0);
                        skyCol += vec3(0.92, 0.96, 1.0) * step(0.994, starSeed) * twinkle * uNightFactor;
                    }
                    fragColor = vec4(skyCol, 1.0);
                    return;
                }

                vec3 baseColor = vColor * uTint;

                // Emissive material (headlights, neon crowns, stunt strips, pickups)
                if (vMatFlag > 2.5 && vMatFlag < 3.5) {
                    fragColor = vec4(baseColor * 1.18, 1.0);
                    return;
                }

                // Procedural Ocean Waves & Shoreline Surf Foam (vMatFlag == 5.0)
                if (vMatFlag > 4.5 && vMatFlag < 5.5) {
                    float w1 = sin(vWorldPos.x * 0.28 + uTime * 2.1 + vWorldPos.z * 0.09);
                    float w2 = cos(vWorldPos.z * 0.22 - uTime * 1.6 + vWorldPos.x * 0.11);
                    N = normalize(vec3((w1 - w2) * 0.18, 1.0, (w2 + w1) * 0.18));
                    float shoreDist = abs(vWorldPos.x - (-278.0));
                    float foamWave = sin(uTime * 2.6 + vWorldPos.z * 0.18) * 1.8;
                    float foamMask = 1.0 - smoothstep(1.2, 6.5 + foamWave, shoreDist);
                    float fresnel = pow(1.0 - max(dot(N, V), 0.0), 3.0);
                    float sunSpec = pow(max(dot(N, H), 0.0), 96.0) * 1.15;
                    vec3 waterCol = mix(baseColor, uSkyColor * 0.95, clamp(fresnel * 0.65, 0.0, 0.72));
                    waterCol += uSunColor * sunSpec;
                    waterCol = mix(waterCol, vec3(0.92, 0.96, 1.0), clamp(foamMask * 0.85, 0.0, 0.9));
                    float dist = length(uCamPos - vWorldPos);
                    float fogFactor = 1.0 - exp(-pow(dist * 0.0020, 2.0));
                    fragColor = vec4(mix(waterCol, uFogColor, clamp(fogFactor, 0.0, 0.92)), 1.0);
                    return;
                }

                // Procedural Asphalt Aggregate Micro-Grain & Sun Sheen (vMatFlag == 4.0)
                float asphaltSpec = 0.08;
                if (vMatFlag > 3.5 && vMatFlag < 4.5) {
                    float grain = fract(sin(dot(floor(vWorldPos.xz * 2.6), vec2(12.9898, 78.233))) * 43758.5453);
                    baseColor *= (0.86 + grain * 0.24);
                    asphaltSpec = 0.28;
                }

                // Hemisphere ambient + Lambert sun diffuse
                float hemi = N.y * 0.5 + 0.5;
                vec3 ambient = mix(vec3(0.14, 0.16, 0.22), uSkyColor * 0.56 + vec3(0.18), hemi);
                float diff = max(dot(N, L), 0.0);

                // Clearcoat Specular + Fresnel for vehicles (vMatFlag == 1.0)
                bool isGlossy = (vMatFlag > 0.5 && vMatFlag < 1.5);
                float specPower = isGlossy ? 64.0 : 18.0;
                float specStrength = isGlossy ? 0.88 : asphaltSpec;
                float spec = pow(max(dot(N, H), 0.0), specPower) * specStrength;

                vec3 lit = baseColor * (ambient + uSunColor * diff * 0.86) + uSunColor * spec;
                if (isGlossy) {
                    float fresnel = pow(1.0 - max(dot(N, V), 0.0), 4.0);
                    lit += (uSkyColor * 0.45 + uSunColor * 0.25) * fresnel;
                }

                // Procedural glowing skyscraper windows on building facades (vMatFlag == 2.0)
                if (vMatFlag > 1.5 && vMatFlag < 2.5 && abs(N.y) < 0.4) {
                    float wx = fract(vWorldPos.x * 0.28 + vWorldPos.z * 0.28);
                    float wy = fract(vWorldPos.y * 0.24);
                    float winMask = step(0.22, wx) * step(wx, 0.78) * step(0.28, wy) * step(wy, 0.76);
                    float seed = fract(sin(floor(vWorldPos.x * 0.28) * 12.9898 + floor(vWorldPos.y * 0.24) * 78.233 + floor(vWorldPos.z * 0.28) * 37.719) * 43758.5453);
                    float litChance = step(0.35, seed);
                    vec3 winGlow = mix(vec3(0.98, 0.78, 0.35), vec3(0.25, 0.88, 1.0), step(0.72, seed));
                    lit += winGlow * winMask * litChance * (0.18 + uNightFactor * 0.88);
                    float glassFresnel = pow(1.0 - max(dot(N, V), 0.0), 3.0);
                    lit += uSkyColor * glassFresnel * 0.16;
                }

                // Distance exponential fog
                float dist = length(uCamPos - vWorldPos);
                float fogFactor = 1.0 - exp(-pow(dist * 0.0020, 2.0));
                vec3 finalColor = mix(lit, uFogColor, clamp(fogFactor, 0.0, 0.92));

                fragColor = vec4(finalColor, 1.0);
            }
        """
    }
}
