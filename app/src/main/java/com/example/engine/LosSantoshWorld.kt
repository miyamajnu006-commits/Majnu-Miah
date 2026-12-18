package com.example.engine

import com.example.model.VehicleType
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

enum class BuildingStyle {
    GLASS_TOWER,
    CONCRETE_OFFICE,
    CYLINDER_SPIRE,
    BEACH_CABANA,
    WAREHOUSE,
    PIER_ATTRACTION,
}

data class CityBuilding(
    val id: Int,
    val cx: Float,
    val cz: Float,
    val halfW: Float,
    val halfD: Float,
    val height: Float,
    val baseY: Float,
    val r: Float,
    val g: Float,
    val b: Float,
    val accentR: Float,
    val accentG: Float,
    val accentB: Float,
    val style: BuildingStyle,
)

data class StuntRamp(
    val cx: Float,
    val cz: Float,
    val halfW: Float,
    val length: Float,
    val height: Float,
    val dirX: Float, // unit direction toward high end
    val dirZ: Float,
)

data class PalmTree(
    val x: Float,
    val y: Float,
    val z: Float,
    val scale: Float,
    val yaw: Float,
)

data class StreetLight(
    val x: Float,
    val y: Float,
    val z: Float,
    val yaw: Float,
)

data class WorldPickup(
    val id: Int,
    val x: Float,
    val y: Float,
    val z: Float,
    val isNitro: Boolean,
    var collectedAtMs: Long = 0L,
)

data class ParkedVehicle(
    val id: Int,
    val type: VehicleType,
    var x: Float,
    var y: Float,
    var z: Float,
    var headingDeg: Float,
    val colorHex: String,
)

data class GroundSample(
    val height: Float,
    val onRamp: Boolean,
    val slopePitchRad: Float,
    val onSand: Boolean,
    val inWater: Boolean,
)

object LosSantoshWorld {
    const val WORLD_MIN = -480f
    const val WORLD_MAX = 480f
    const val ROAD_HALF_WIDTH = 11f
    const val OCEAN_SHORE_X = -295f

    val nsRoads = floatArrayOf(-190f, -65f, 65f, 190f)
    val ewRoads = floatArrayOf(-190f, -65f, 65f, 190f, 310f)

    val buildings: List<CityBuilding>
    val ramps: List<StuntRamp>
    val palmTrees: List<PalmTree>
    val streetLights: List<StreetLight>
    val initialPickups: List<WorldPickup>
    val initialParkedVehicles: List<ParkedVehicle>

    init {
        val bList = mutableListOf<CityBuilding>()
        var nextId = 1

        // Helper to check if a footprint overlaps roads, pier, or stunt runway
        fun isClearBlock(cx: Float, cz: Float, hw: Float, hd: Float): Boolean {
            if (cx - hw < -208f) return false
            if (cx + hw > 400f) return false
            if (cz - hd < -215f) return false
            if (cz + hd > 375f) return false
            // Keep LSIA stunt park & runway open
            if (cx in -170f..48f && cz in 208f..375f) return false
            // Keep spawn plaza clear around (0, 0) -> (-65..65, -65..65) center strip
            for (rx in nsRoads) {
                if (abs(cx - rx) < hw + ROAD_HALF_WIDTH + 3.5f) return false
            }
            for (rz in ewRoads) {
                if (abs(cz - rz) < hd + ROAD_HALF_WIDTH + 3.5f) return false
            }
            return true
        }

        // Iconic Maze Bank Cylindrical Spire at block (127.5, -127.5)
        bList += CityBuilding(
            id = nextId++,
            cx = 127.5f,
            cz = -127.5f,
            halfW = 24f,
            halfD = 24f,
            height = 112f,
            baseY = 0f,
            r = 0.22f,
            g = 0.27f,
            b = 0.35f,
            accentR = 0.96f,
            accentG = 0.65f,
            accentB = 0.14f,
            style = BuildingStyle.CYLINDER_SPIRE,
        )

        // Downtown & Midtown grid blocks
        val blockCentersX = floatArrayOf(-127.5f, 0f, 127.5f, 265f)
        val blockCentersZ = floatArrayOf(-127.5f, 0f, 127.5f, 250f)

        val towerPalettes = listOf(
            floatArrayOf(0.18f, 0.24f, 0.33f, 0.0f, 0.88f, 1.0f),
            floatArrayOf(0.28f, 0.25f, 0.23f, 0.98f, 0.66f, 0.18f),
            floatArrayOf(0.20f, 0.26f, 0.28f, 0.17f, 0.90f, 0.61f),
            floatArrayOf(0.32f, 0.22f, 0.26f, 1.0f, 0.31f, 0.32f),
            floatArrayOf(0.24f, 0.28f, 0.34f, 0.55f, 0.78f, 1.0f),
        )

        var seed = 42
        fun nextRand(): Float {
            seed = (seed * 1664525 + 1013904223) and 0x7fffffff
            return (seed % 10000) / 10000f
        }

        for (bx in blockCentersX) {
            for (bz in blockCentersZ) {
                // Skip Maze Bank block center (already added spire)
                if (abs(bx - 127.5f) < 5f && abs(bz - (-127.5f)) < 5f) continue
                // Skip Airport stunt runway
                if (bx < 50f && bz > 200f) continue

                // Subdivide each city block into 2x2 buildings with alleyways
                val subOffsets = arrayOf(-20f to -20f, 20f to -20f, -20f to 20f, 20f to 20f)
                for ((ox, oz) in subOffsets) {
                    val cx = bx + ox
                    val cz = bz + oz
                    val hw = 12f + nextRand() * 5f
                    val hd = 12f + nextRand() * 5f
                    if (!isClearBlock(cx, cz, hw, hd)) continue

                    val isDowntown = abs(bx) <= 135f && abs(bz) <= 135f
                    val isSouth = bz > 200f
                    val h = when {
                        isDowntown -> 32f + nextRand() * 52f
                        isSouth -> 10f + nextRand() * 14f
                        else -> 18f + nextRand() * 28f
                    }
                    val pal = towerPalettes[(nextRand() * towerPalettes.size).toInt().coerceIn(0, towerPalettes.lastIndex)]
                    val style = when {
                        isSouth -> BuildingStyle.WAREHOUSE
                        isDowntown && nextRand() > 0.35f -> BuildingStyle.GLASS_TOWER
                        else -> BuildingStyle.CONCRETE_OFFICE
                    }
                    bList += CityBuilding(
                        id = nextId++,
                        cx = cx,
                        cz = cz,
                        halfW = hw,
                        halfD = hd,
                        height = h,
                        baseY = 0f,
                        r = pal[0],
                        g = pal[1],
                        b = pal[2],
                        accentR = pal[3],
                        accentG = pal[4],
                        accentB = pal[5],
                        style = style,
                    )
                }
            }
        }

        // Beachfront cabanas along Vespucci boardwalk
        for (i in -3..3) {
            val zPos = i * 52f + 22f
            if (abs(zPos - (-65f)) < 22f) continue
            bList += CityBuilding(
                id = nextId++,
                cx = -232f,
                cz = zPos,
                halfW = 7f,
                halfD = 8f,
                height = 6.5f,
                baseY = terrainBaseHeight(-232f, zPos),
                r = 0.88f,
                g = 0.82f,
                b = 0.72f,
                accentR = 1.0f,
                accentG = 0.38f,
                accentB = 0.35f,
                style = BuildingStyle.BEACH_CABANA,
            )
        }

        // Pier End Pavilion at Del Perro Pier
        bList += CityBuilding(
            id = nextId++,
            cx = -382f,
            cz = -65f,
            halfW = 9f,
            halfD = 9f,
            height = 14f,
            baseY = 3.2f,
            r = 0.95f,
            g = 0.30f,
            b = 0.35f,
            accentR = 1.0f,
            accentG = 0.85f,
            accentB = 0.25f,
            style = BuildingStyle.PIER_ATTRACTION,
        )

        buildings = bList

        // Stunt Ramps across Los Santosh & LSIA Stunt Park
        ramps = listOf(
            // Airport Mega Launch Ramp North
            StuntRamp(cx = -65f, cz = 255f, halfW = 10f, length = 28f, height = 8.5f, dirX = 0f, dirZ = -1f),
            // Airport Twin Jump East
            StuntRamp(cx = -105f, cz = 310f, halfW = 9f, length = 24f, height = 7.5f, dirX = 1f, dirZ = 0f),
            // Airport Twin Jump West
            StuntRamp(cx = -25f, cz = 310f, halfW = 9f, length = 24f, height = 7.5f, dirX = -1f, dirZ = 0f),
            // Downtown Boulevard Jump
            StuntRamp(cx = 0f, cz = -65f, halfW = 7f, length = 18f, height = 4.8f, dirX = 1f, dirZ = 0f),
            // Pacific Coast Highway Pier Leap
            StuntRamp(cx = -210f, cz = 30f, halfW = 7.5f, length = 20f, height = 5.5f, dirX = -1f, dirZ = 0f),
            // Vinewood Overlook Ramp
            StuntRamp(cx = 65f, cz = -215f, halfW = 8f, length = 22f, height = 6.2f, dirX = 0f, dirZ = -1f),
        )

        // Palm Trees lining boulevards & Vespucci Beach
        val palms = mutableListOf<PalmTree>()
        for (z in -240..280 step 38) {
            if (abs(z - (-65)) < 16 || abs(z - 65) < 16 || abs(z - 190) < 16 || abs(z - (-190)) < 16) continue
            palms += PalmTree(-206f, terrainBaseHeight(-206f, z.toFloat()), z.toFloat(), 1.15f, (z * 17) % 360f)
            palms += PalmTree(-258f, terrainBaseHeight(-258f, z.toFloat()), z.toFloat(), 1.0f, (z * 31) % 360f)
        }
        for (x in -150..220 step 42) {
            if (abs(x - (-65)) < 16 || abs(x - 65) < 16 || abs(x - 190) < 16) continue
            palms += PalmTree(x.toFloat(), 0f, -79f, 1.05f, (x * 13) % 360f)
            palms += PalmTree(x.toFloat(), 0f, 79f, 1.05f, (x * 23) % 360f)
        }
        palmTrees = palms

        // Streetlights along main avenues
        val lights = mutableListOf<StreetLight>()
        for (rx in nsRoads) {
            for (z in -200..220 step 55) {
                if (abs(z - (-65)) < 14 || abs(z - 65) < 14 || abs(z - 190) < 14 || abs(z - (-190)) < 14) continue
                lights += StreetLight(rx + ROAD_HALF_WIDTH + 1.5f, terrainBaseHeight(rx + ROAD_HALF_WIDTH + 1.5f, z.toFloat()), z.toFloat(), 180f)
                lights += StreetLight(rx - ROAD_HALF_WIDTH - 1.5f, terrainBaseHeight(rx - ROAD_HALF_WIDTH - 1.5f, z.toFloat()), z.toFloat(), 0f)
            }
        }
        streetLights = lights

        // Collectible Cash & Nitro Pickups
        initialPickups = listOf(
            WorldPickup(1, 0f, 1.2f, -30f, isNitro = false),
            WorldPickup(2, -65f, 1.2f, 0f, isNitro = true),
            WorldPickup(3, 65f, 1.2f, -125f, isNitro = false),
            WorldPickup(4, 190f, 1.2f, 65f, isNitro = true),
            WorldPickup(5, -190f, 1.2f, -65f, isNitro = false),
            WorldPickup(6, -345f, 4.4f, -65f, isNitro = false),
            WorldPickup(7, -65f, 9.8f, 240f, isNitro = true),
            WorldPickup(8, -65f, 1.2f, 310f, isNitro = false),
            WorldPickup(9, 15f, terrainBaseHeight(15f, -295f) + 1.2f, -295f, isNitro = false),
            WorldPickup(10, 127f, 1.2f, -65f, isNitro = true),
            WorldPickup(11, -127f, 1.2f, 190f, isNitro = false),
            WorldPickup(12, 265f, 1.2f, 190f, isNitro = true),
        )

        initialParkedVehicles = listOf(
            ParkedVehicle(1, VehicleType.INFERNUS, -52f, 0.3f, -45f, 0f, "#F5A623"),
            ParkedVehicle(2, VehicleType.BANSHEE, 52f, 0.3f, 45f, 180f, "#FF4E50"),
            ParkedVehicle(3, VehicleType.SANDKING, -205f, terrainBaseHeight(-205f, -42f) + 0.3f, -42f, -90f, "#2CE59B"),
            ParkedVehicle(4, VehicleType.BUFFALO, -52f, 0.3f, 275f, 0f, "#00E5FF"),
            ParkedVehicle(5, VehicleType.LSPD, 78f, 0.3f, -110f, 90f, "#1E293B"),
        )
    }

    fun terrainBaseHeight(x: Float, z: Float): Float {
        // Del Perro Pier deck at z in [-73, -57], x in [-395, -205]
        if (z in -73f..-57f && x in -395f..-205f) {
            return 3.2f
        }
        // Vinewood Hills northern elevation (z < -215)
        if (z < -215f && x > -240f) {
            val hillT = ((-215f - z) / 165f).coerceIn(0f, 1f)
            val smooth = hillT * hillT * (3f - 2f * hillT)
            val undulation = sin(x * 0.018f) * 2.5f * smooth
            return (smooth * 24f + undulation).coerceAtLeast(0f)
        }
        // Vespucci Beach slope down toward the ocean (x < -215)
        if (x < -215f) {
            val beachT = ((-215f - x) / 90f).coerceIn(0f, 1.3f)
            return (-beachT * 1.8f).coerceAtLeast(-2.2f)
        }
        return 0f
    }

    fun sampleGround(x: Float, z: Float): GroundSample {
        var h = terrainBaseHeight(x, z)
        var onRamp = false
        var pitchRad = 0f

        for (ramp in ramps) {
            // Project (x - cx, z - cz) onto ramp local axes
            val dx = x - ramp.cx
            val dz = z - ramp.cz
            val forward = dx * ramp.dirX + dz * ramp.dirZ
            val side = abs(-dx * ramp.dirZ + dz * ramp.dirX)
            val halfLen = ramp.length * 0.5f
            if (side <= ramp.halfW && forward in -halfLen..halfLen) {
                val t = (forward + halfLen) / ramp.length
                val rampY = terrainBaseHeight(ramp.cx, ramp.cz) + t * ramp.height
                if (rampY > h) {
                    h = rampY
                    onRamp = true
                    pitchRad = kotlin.math.atan2(ramp.height, ramp.length)
                }
            }
        }

        val onPier = z in -73f..-57f && x in -395f..-205f
        val inWater = !onPier && x < OCEAN_SHORE_X
        val onSand = !onPier && !inWater && x < -215f
        return GroundSample(
            height = h,
            onRamp = onRamp,
            slopePitchRad = pitchRad,
            onSand = onSand,
            inWater = inWater,
        )
    }

    fun isOnRoad(x: Float, z: Float): Boolean {
        for (rx in nsRoads) {
            if (abs(x - rx) <= ROAD_HALF_WIDTH && z in -220f..350f) return true
        }
        for (rz in ewRoads) {
            if (abs(z - rz) <= ROAD_HALF_WIDTH && x in -205f..330f) return true
        }
        // Airport tarmac
        if (x in -155f..35f && z in 220f..360f) return true
        return false
    }

    fun getDistrictName(x: Float, z: Float): String = when {
        z in -78f..-52f && x < -215f -> "Del Perro Pier"
        x < -215f -> "Vespucci Beach"
        z < -220f -> "Vinewood Hills"
        x in -175f..45f && z > 205f -> "LSIA Stunt Park"
        z > 205f -> "Grove Street"
        x in 55f..195f && z in -195f..-55f -> "Maze Bank Plaza"
        else -> "Downtown Los Santosh"
    }

    fun findNearbyBuildingCollision(x: Float, y: Float, z: Float, radius: Float): CityBuilding? {
        for (b in buildings) {
            if (y > b.baseY + b.height) continue
            if (b.style == BuildingStyle.CYLINDER_SPIRE) {
                val dx = x - b.cx
                val dz = z - b.cz
                if (sqrt(dx * dx + dz * dz) < b.halfW + radius) return b
            } else {
                if (abs(x - b.cx) < b.halfW + radius && abs(z - b.cz) < b.halfD + radius) {
                    return b
                }
            }
        }
        return null
    }
}
