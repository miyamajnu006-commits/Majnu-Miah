package com.example.engine

import android.opengl.GLES30
import com.example.model.VehicleType
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Interleaved vertex layout:
 * [px, py, pz, nx, ny, nz, r, g, b, materialFlag] (10 floats per vertex = 40 bytes)
 * materialFlag:
 *   0.0 = matte terrain / concrete
 *   1.0 = glossy metallic clearcoat car paint (Fresnel)
 *   2.0 = building facade (procedural lit windows at dusk/night)
 *   3.0 = emissive / unlit glow (headlights, neon, sun, taillights)
 *   4.0 = asphalt road surface (procedural aggregate grain + sheen)
 *   5.0 = animated ocean water (waves + shoreline surf foam)
 *   6.0 = atmospheric sky dome (gradient + sun disc + night stars)
 */
class GpuMesh(
    val vaoId: Int,
    val vboId: Int,
    val vertexCount: Int,
)

class VertexCollector(initialCapacityFloats: Int = 65536) {
    private var data = FloatArray(initialCapacityFloats)
    private var size = 0

    private fun ensureCapacity(extra: Int) {
        if (size + extra > data.size) {
            data = data.copyOf(maxOf(data.size * 2, size + extra))
        }
    }

    fun addVertex(
        x: Float, y: Float, z: Float,
        nx: Float, ny: Float, nz: Float,
        r: Float, g: Float, b: Float,
        mat: Float = 0f,
    ) {
        ensureCapacity(10)
        data[size++] = x
        data[size++] = y
        data[size++] = z
        data[size++] = nx
        data[size++] = ny
        data[size++] = nz
        data[size++] = r
        data[size++] = g
        data[size++] = b
        data[size++] = mat
    }

    fun addTri(
        x1: Float, y1: Float, z1: Float,
        x2: Float, y2: Float, z2: Float,
        x3: Float, y3: Float, z3: Float,
        r: Float, g: Float, b: Float,
        mat: Float = 0f,
    ) {
        val ux = x2 - x1
        val uy = y2 - y1
        val uz = z2 - z1
        val vx = x3 - x1
        val vy = y3 - y1
        val vz = z3 - z1
        var nx = uy * vz - uz * vy
        var ny = uz * vx - ux * vz
        var nz = ux * vy - uy * vx
        val len = sqrt(nx * nx + ny * ny + nz * nz).coerceAtLeast(1e-5f)
        nx /= len
        ny /= len
        nz /= len
        addVertex(x1, y1, z1, nx, ny, nz, r, g, b, mat)
        addVertex(x2, y2, z2, nx, ny, nz, r, g, b, mat)
        addVertex(x3, y3, z3, nx, ny, nz, r, g, b, mat)
    }

    fun addQuad(
        x1: Float, y1: Float, z1: Float,
        x2: Float, y2: Float, z2: Float,
        x3: Float, y3: Float, z3: Float,
        x4: Float, y4: Float, z4: Float,
        r: Float, g: Float, b: Float,
        mat: Float = 0f,
    ) {
        addTri(x1, y1, z1, x2, y2, z2, x3, y3, z3, r, g, b, mat)
        addTri(x1, y1, z1, x3, y3, z3, x4, y4, z4, r, g, b, mat)
    }

    fun addBox(
        cx: Float, cy: Float, cz: Float,
        sx: Float, sy: Float, sz: Float,
        r: Float, g: Float, b: Float,
        mat: Float = 0f,
        roofR: Float = r * 0.9f,
        roofG: Float = g * 0.9f,
        roofB: Float = b * 0.9f,
    ) {
        val hx = sx * 0.5f
        val hy = sy * 0.5f
        val hz = sz * 0.5f
        val x0 = cx - hx; val x1 = cx + hx
        val y0 = cy - hy; val y1 = cy + hy
        val z0 = cz - hz; val z1 = cz + hz

        // Top (+Y)
        addQuad(x0, y1, z1, x1, y1, z1, x1, y1, z0, x0, y1, z0, roofR, roofG, roofB, if (mat == 2f) 0f else mat)
        // Bottom (-Y)
        addQuad(x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1, r * 0.5f, g * 0.5f, b * 0.5f, 0f)
        // Front (+Z)
        addQuad(x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1, r, g, b, mat)
        // Back (-Z)
        addQuad(x1, y0, z0, x0, y0, z0, x0, y1, z0, x1, y1, z0, r, g, b, mat)
        // Right (+X)
        addQuad(x1, y0, z1, x1, y0, z0, x1, y1, z0, x1, y1, z1, r * 0.94f, g * 0.94f, b * 0.94f, mat)
        // Left (-X)
        addQuad(x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0, r * 0.94f, g * 0.94f, b * 0.94f, mat)
    }

    fun addCylinder(
        cx: Float, baseY: Float, cz: Float,
        radius: Float, height: Float, segments: Int,
        r: Float, g: Float, b: Float,
        mat: Float = 0f,
        axis: Int = 1, // 1 = Y up, 0 = X axis (wheels!)
    ) {
        for (i in 0 until segments) {
            val a0 = (2.0 * PI * i / segments).toFloat()
            val a1 = (2.0 * PI * (i + 1) / segments).toFloat()
            val c0 = cos(a0); val s0 = sin(a0)
            val c1 = cos(a1); val s1 = sin(a1)

            if (axis == 1) {
                val x0 = cx + c0 * radius; val z0 = cz + s0 * radius
                val x1 = cx + c1 * radius; val z1 = cz + s1 * radius
                val y0 = baseY; val y1 = baseY + height
                addQuad(x0, y0, z0, x1, y0, z1, x1, y1, z1, x0, y1, z0, r, g, b, mat)
                addTri(cx, y1, cz, x0, y1, z0, x1, y1, z1, r * 0.9f, g * 0.9f, b * 0.9f, 0f)
            } else {
                // Wheel cylinder centered around cx along X axis
                val xL = cx - height * 0.5f
                val xR = cx + height * 0.5f
                val y0 = baseY + c0 * radius; val z0 = cz + s0 * radius
                val y1 = baseY + c1 * radius; val z1 = cz + s1 * radius
                addQuad(xL, y0, z0, xR, y0, z0, xR, y1, z1, xL, y1, z1, r, g, b, mat)
                addTri(xR, baseY, cz, xR, y0, z0, xR, y1, z1, r * 1.25f, g * 1.25f, b * 1.25f, 1f)
                addTri(xL, baseY, cz, xL, y1, z1, xL, y0, z0, r * 1.25f, g * 1.25f, b * 1.25f, 1f)
            }
        }
    }

    fun addRampWedge(
        cx: Float, baseY: Float, cz: Float,
        halfW: Float, length: Float, height: Float,
        dirX: Float, dirZ: Float,
        r: Float, g: Float, b: Float,
        stripeR: Float, stripeG: Float, stripeB: Float,
    ) {
        val rightX = -dirZ
        val rightZ = dirX
        val hl = length * 0.5f

        val lx = cx - dirX * hl; val lz = cz - dirZ * hl
        val hx = cx + dirX * hl; val hz = cz + dirZ * hl

        val p0x = lx - rightX * halfW; val p0z = lz - rightZ * halfW
        val p1x = lx + rightX * halfW; val p1z = lz + rightZ * halfW
        val p2x = hx + rightX * halfW; val p2z = hz + rightZ * halfW
        val p3x = hx - rightX * halfW; val p3z = hz - rightZ * halfW
        val topY = baseY + height

        // Sloped top deck
        addQuad(p0x, baseY, p0z, p1x, baseY, p1z, p2x, topY, p2z, p3x, topY, p3z, r, g, b, 1f)
        // Racing chevron stripe near launch lip
        val sx0 = cx + dirX * (hl * 0.6f) - rightX * (halfW * 0.7f)
        val sz0 = cz + dirZ * (hl * 0.6f) - rightZ * (halfW * 0.7f)
        val sx1 = cx + dirX * (hl * 0.6f) + rightX * (halfW * 0.7f)
        val sz1 = cz + dirZ * (hl * 0.6f) + rightZ * (halfW * 0.7f)
        val sx2 = hx + rightX * (halfW * 0.7f)
        val sz2 = hz + rightZ * (halfW * 0.7f)
        val sx3 = hx - rightX * (halfW * 0.7f)
        val sz3 = hz - rightZ * (halfW * 0.7f)
        val sy0 = baseY + height * 0.8f + 0.04f
        val sy1 = topY + 0.04f
        addQuad(sx0, sy0, sz0, sx1, sy0, sz1, sx2, sy1, sz2, sx3, sy1, sz3, stripeR, stripeG, stripeB, 3f)

        // Back wall & side triangles
        addQuad(p3x, baseY, p3z, p2x, baseY, p2z, p2x, topY, p2z, p3x, topY, p3z, r * 0.7f, g * 0.7f, b * 0.7f, 0f)
        addTri(p1x, baseY, p1z, p2x, baseY, p2z, p2x, topY, p2z, r * 0.8f, g * 0.8f, b * 0.8f, 0f)
        addTri(p0x, baseY, p0z, p3x, topY, p3z, p3x, baseY, p3z, r * 0.8f, g * 0.8f, b * 0.8f, 0f)
    }

    fun uploadToGpu(): GpuMesh {
        val vao = IntArray(1)
        val vbo = IntArray(1)
        GLES30.glGenVertexArrays(1, vao, 0)
        GLES30.glGenBuffers(1, vbo, 0)

        val buf: FloatBuffer = ByteBuffer.allocateDirect(size * 4)
            .order(ByteOrder.nativeOrder())
            .asFloatBuffer()
        buf.put(data, 0, size)
        buf.position(0)

        GLES30.glBindVertexArray(vao[0])
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, vbo[0])
        GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, size * 4, buf, GLES30.GL_STATIC_DRAW)

        val stride = 10 * 4
        // aPos (location = 0)
        GLES30.glEnableVertexAttribArray(0)
        GLES30.glVertexAttribPointer(0, 3, GLES30.GL_FLOAT, false, stride, 0)
        // aNormal (location = 1)
        GLES30.glEnableVertexAttribArray(1)
        GLES30.glVertexAttribPointer(1, 3, GLES30.GL_FLOAT, false, stride, 3 * 4)
        // aColor (location = 2)
        GLES30.glEnableVertexAttribArray(2)
        GLES30.glVertexAttribPointer(2, 3, GLES30.GL_FLOAT, false, stride, 6 * 4)
        // aMatFlag (location = 3)
        GLES30.glEnableVertexAttribArray(3)
        GLES30.glVertexAttribPointer(3, 1, GLES30.GL_FLOAT, false, stride, 9 * 4)

        GLES30.glBindVertexArray(0)
        return GpuMesh(vao[0], vbo[0], size / 10)
    }
}

object MeshBuilder {
    fun buildStaticCityWorld(): GpuMesh {
        val vc = VertexCollector(260_000)

        // 1. Terrain Heightmap Grid (-520..520, step = 20)
        val minCoord = -520f
        val maxCoord = 520f
        val step = 20f
        var x = minCoord
        while (x < maxCoord) {
            var z = minCoord
            while (z < maxCoord) {
                val x1 = x + step
                val z1 = z + step
                val y00 = LosSantoshWorld.terrainBaseHeight(x, z)
                val y10 = LosSantoshWorld.terrainBaseHeight(x1, z)
                val y11 = LosSantoshWorld.terrainBaseHeight(x1, z1)
                val y01 = LosSantoshWorld.terrainBaseHeight(x, z1)

                val cx = x + step * 0.5f
                val cz = z + step * 0.5f
                val (r, g, b) = when {
                    cx < -290f -> Triple(0.18f, 0.34f, 0.45f) // Ocean seabed
                    cx < -215f -> Triple(0.84f, 0.75f, 0.54f) // Vespucci golden sand
                    cz < -220f -> Triple(0.24f, 0.36f, 0.21f) // Vinewood hillschaparral
                    cx in -165f..45f && cz > 215f -> Triple(0.22f, 0.24f, 0.27f) // LSIA Tarmac
                    else -> Triple(0.25f, 0.28f, 0.25f) // Urban ground / grass parks
                }
                vc.addQuad(x, y00, z, x1, y10, z, x1, y11, z1, x, y01, z1, r, g, b, 0f)
                z += step
            }
            x += step
        }

        // 2. City Asphalt Road Grid + Sidewalk Curbs + Dashed Lane Lines
        val roadY = 0.06f
        val markY = 0.09f
        val hw = LosSantoshWorld.ROAD_HALF_WIDTH
        for (rx in LosSantoshWorld.nsRoads) {
            vc.addQuad(rx - hw, roadY, -220f, rx + hw, roadY, -220f, rx + hw, roadY, 355f, rx - hw, roadY, 355f, 0.13f, 0.15f, 0.18f, 4f)
            // White edge stripes
            vc.addQuad(rx - hw + 0.5f, markY, -220f, rx - hw + 0.9f, markY, -220f, rx - hw + 0.9f, markY, 355f, rx - hw + 0.5f, markY, 355f, 0.85f, 0.87f, 0.9f, 0f)
            vc.addQuad(rx + hw - 0.9f, markY, -220f, rx + hw - 0.5f, markY, -220f, rx + hw - 0.5f, markY, 355f, rx + hw - 0.9f, markY, 355f, 0.85f, 0.87f, 0.9f, 0f)
            // Yellow center dashes
            var dz = -210f
            while (dz < 345f) {
                vc.addQuad(rx - 0.22f, markY, dz, rx + 0.22f, markY, dz, rx + 0.22f, markY, dz + 7f, rx - 0.22f, markY, dz + 7f, 0.96f, 0.72f, 0.15f, 0f)
                dz += 14f
            }
        }
        for (rz in LosSantoshWorld.ewRoads) {
            vc.addQuad(-205f, roadY + 0.01f, rz - hw, 330f, roadY + 0.01f, rz - hw, 330f, roadY + 0.01f, rz + hw, -205f, roadY + 0.01f, rz + hw, 0.13f, 0.15f, 0.18f, 4f)
            var dx = -195f
            while (dx < 320f) {
                vc.addQuad(dx, markY + 0.01f, rz - 0.22f, dx + 7f, markY + 0.01f, rz - 0.22f, dx + 7f, markY + 0.01f, rz + 0.22f, dx, markY + 0.01f, rz + 0.22f, 0.96f, 0.72f, 0.15f, 0f)
                dx += 14f
            }
        }

        // 3. Del Perro Pier Wooden Deck & Pilings
        vc.addBox(-300f, 3.0f, -65f, 190f, 0.5f, 16f, 0.52f, 0.36f, 0.22f, 0f, 0.58f, 0.41f, 0.26f)
        for (px in -385..-220 step 25) {
            vc.addCylinder(px.toFloat(), -3f, -71f, 0.55f, 6.2f, 6, 0.35f, 0.24f, 0.16f, 0f)
            vc.addCylinder(px.toFloat(), -3f, -59f, 0.55f, 6.2f, 6, 0.35f, 0.24f, 0.16f, 0f)
        }

        // 4. City Skyscrapers & Buildings
        for (b in LosSantoshWorld.buildings) {
            when (b.style) {
                BuildingStyle.CYLINDER_SPIRE -> {
                    // Iconic tiered Maze Bank Tower + helipad & golden crown
                    vc.addCylinder(b.cx, b.baseY, b.cz, b.halfW, b.height * 0.78f, 18, b.r, b.g, b.b, 2f)
                    vc.addCylinder(b.cx, b.baseY + b.height * 0.78f, b.cz, b.halfW * 0.76f, b.height * 0.22f, 18, b.r * 1.15f, b.g * 1.15f, b.b * 1.15f, 2f)
                    // Glowing golden crown ring
                    vc.addCylinder(b.cx, b.baseY + b.height - 1.2f, b.cz, b.halfW * 0.79f, 1.4f, 18, b.accentR, b.accentG, b.accentB, 3f)
                    // Helipad H on top
                    vc.addBox(b.cx, b.baseY + b.height + 0.15f, b.cz, 14f, 0.3f, 14f, 0.18f, 0.2f, 0.24f, 0f)
                    vc.addBox(b.cx - 3f, b.baseY + b.height + 0.35f, b.cz, 1.4f, 0.1f, 8f, 0.96f, 0.75f, 0.2f, 3f)
                    vc.addBox(b.cx + 3f, b.baseY + b.height + 0.35f, b.cz, 1.4f, 0.1f, 8f, 0.96f, 0.75f, 0.2f, 3f)
                    vc.addBox(b.cx, b.baseY + b.height + 0.35f, b.cz, 6f, 0.1f, 1.4f, 0.96f, 0.75f, 0.2f, 3f)
                }
                BuildingStyle.GLASS_TOWER -> {
                    val h1 = b.height * 0.72f
                    val h2 = b.height * 0.28f
                    vc.addBox(b.cx, b.baseY + h1 * 0.5f, b.cz, b.halfW * 2f, h1, b.halfD * 2f, b.r, b.g, b.b, 2f)
                    vc.addBox(b.cx, b.baseY + h1 + h2 * 0.5f, b.cz, b.halfW * 1.45f, h2, b.halfD * 1.45f, b.r * 1.15f, b.g * 1.15f, b.b * 1.15f, 2f)
                    vc.addBox(b.cx, b.baseY + b.height + 0.5f, b.cz, b.halfW * 1.48f, 0.9f, b.halfD * 1.48f, b.accentR, b.accentG, b.accentB, 3f)
                }
                BuildingStyle.PIER_ATTRACTION -> {
                    vc.addBox(b.cx, b.baseY + b.height * 0.5f, b.cz, b.halfW * 2f, b.height, b.halfD * 2f, b.r, b.g, b.b, 2f)
                    // Glowing Ferris Wheel ring above pier
                    val wheelCy = b.baseY + b.height + 10f
                    for (s in 0 until 12) {
                        val a = (2.0 * PI * s / 12).toFloat()
                        val wy = wheelCy + sin(a) * 9.5f
                        val wz = b.cz + cos(a) * 9.5f
                        vc.addBox(b.cx, wy, wz, 1.5f, 1.5f, 1.5f, 1.0f, 0.85f, 0.2f, 3f)
                    }
                }
                else -> {
                    vc.addBox(b.cx, b.baseY + b.height * 0.5f, b.cz, b.halfW * 2f, b.height, b.halfD * 2f, b.r, b.g, b.b, 2f)
                    vc.addBox(b.cx, b.baseY + b.height + 0.4f, b.cz, b.halfW * 1.8f, 0.8f, b.halfD * 1.8f, b.r * 0.7f, b.g * 0.7f, b.b * 0.7f, 0f)
                }
            }
        }

        // 5. Stunt Ramps
        for (ramp in LosSantoshWorld.ramps) {
            val base = LosSantoshWorld.terrainBaseHeight(ramp.cx, ramp.cz)
            vc.addRampWedge(
                ramp.cx, base, ramp.cz,
                ramp.halfW, ramp.length, ramp.height,
                ramp.dirX, ramp.dirZ,
                0.24f, 0.27f, 0.32f,
                0.98f, 0.65f, 0.14f,
            )
        }

        // 6. Vinewood / "SANTOSH" Giant Hilltop Letters at z = -345
        val signZ = -345f
        val letterOffsets = floatArrayOf(-54f, -36f, -18f, 0f, 18f, 36f, 54f)
        for ((idx, lx) in letterOffsets.withIndex()) {
            val ly = LosSantoshWorld.terrainBaseHeight(lx, signZ)
            // Support struts
            vc.addBox(lx - 3f, ly + 4f, signZ - 2f, 0.9f, 8f, 0.9f, 0.35f, 0.37f, 0.4f, 0f)
            vc.addBox(lx + 3f, ly + 4f, signZ - 2f, 0.9f, 8f, 0.9f, 0.35f, 0.37f, 0.4f, 0f)
            // White letter monolith slab
            vc.addBox(lx, ly + 9.5f, signZ, 11f, 13f, 2.2f, 0.96f, 0.96f, 0.98f, 3f)
            // Gold top accent strip
            vc.addBox(lx, ly + 16.4f, signZ, 11.4f, 1.0f, 2.4f, 0.96f, 0.65f, 0.14f, 3f)
        }

        // 7. Palm Trees
        for (p in LosSantoshWorld.palmTrees) {
            vc.addCylinder(p.x, p.y, p.z, 0.42f * p.scale, 9.5f * p.scale, 6, 0.44f, 0.31f, 0.20f, 0f)
            val topY = p.y + 9.3f * p.scale
            for (f in 0 until 6) {
                val angle = Math.toRadians((p.yaw + f * 60f).toDouble()).toFloat()
                val fx = p.x + cos(angle) * 2.5f * p.scale
                val fz = p.z + sin(angle) * 2.5f * p.scale
                vc.addBox(fx, topY - 0.3f, fz, 3.6f * p.scale, 0.35f, 1.4f * p.scale, 0.18f, 0.56f, 0.26f, 0f)
            }
        }

        // 8. Streetlights
        for (s in LosSantoshWorld.streetLights) {
            vc.addCylinder(s.x, s.y, s.z, 0.22f, 7.5f, 5, 0.32f, 0.35f, 0.4f, 0f)
            vc.addBox(s.x, s.y + 7.6f, s.z, 1.4f, 0.35f, 0.8f, 1.0f, 0.92f, 0.72f, 3f)
        }

        return vc.uploadToGpu()
    }

    fun buildOceanPlane(): GpuMesh {
        val vc = VertexCollector(256)
        // Wide animated Pacific ocean west of Vespucci beach (material flag 5.0)
        vc.addQuad(-950f, -1.35f, -950f, -278f, -1.35f, -950f, -278f, -1.35f, 950f, -950f, -1.35f, 950f, 0.05f, 0.34f, 0.56f, 5f)
        return vc.uploadToGpu()
    }

    fun buildSkyDomeMesh(): GpuMesh {
        val vc = VertexCollector(8192)
        val radius = 680f
        val stacks = 10
        val slices = 24
        for (i in 0 until stacks) {
            val phi0 = (-0.12 + 1.12 * i / stacks) * (PI * 0.5)
            val phi1 = (-0.12 + 1.12 * (i + 1) / stacks) * (PI * 0.5)
            val y0 = sin(phi0).toFloat() * radius
            val r0 = cos(phi0).toFloat() * radius
            val y1 = sin(phi1).toFloat() * radius
            val r1 = cos(phi1).toFloat() * radius
            for (j in 0 until slices) {
                val theta0 = (2.0 * PI * j / slices).toFloat()
                val theta1 = (2.0 * PI * (j + 1) / slices).toFloat()
                val x00 = cos(theta0) * r0; val z00 = sin(theta0) * r0
                val x10 = cos(theta1) * r0; val z10 = sin(theta1) * r0
                val x11 = cos(theta1) * r1; val z11 = sin(theta1) * r1
                val x01 = cos(theta0) * r1; val z01 = sin(theta0) * r1
                vc.addQuad(x00, y0, z00, x01, y1, z01, x11, y1, z11, x10, y0, z10, 1f, 1f, 1f, 6f)
            }
        }
        return vc.uploadToGpu()
    }

    fun buildBlimpMesh(): GpuMesh {
        val vc = VertexCollector(4096)
        // Atomic / Majnu Air Dirigible cruising over Downtown Los Santosh
        val rings = 10
        val segs = 12
        val halfLen = 22f
        val maxRad = 5.6f
        for (i in 0 until rings) {
            val t0 = i.toFloat() / rings
            val t1 = (i + 1).toFloat() / rings
            val z0 = -halfLen + t0 * (halfLen * 2f)
            val z1 = -halfLen + t1 * (halfLen * 2f)
            val r0 = sin(t0 * PI).toFloat() * maxRad
            val r1 = sin(t1 * PI).toFloat() * maxRad
            val isStripe = (i == 4 || i == 5)
            val cr = if (isStripe) 0.96f else 0.14f
            val cg = if (isStripe) 0.65f else 0.22f
            val cb = if (isStripe) 0.14f else 0.34f
            val mat = if (isStripe) 3f else 1f
            for (j in 0 until segs) {
                val a0 = (2.0 * PI * j / segs).toFloat()
                val a1 = (2.0 * PI * (j + 1) / segs).toFloat()
                val x00 = cos(a0) * r0; val y00 = sin(a0) * r0
                val x10 = cos(a1) * r0; val y10 = sin(a1) * r0
                val x11 = cos(a1) * r1; val y11 = sin(a1) * r1
                val x01 = cos(a0) * r1; val y01 = sin(a0) * r1
                vc.addQuad(x00, y00, z0, x10, y10, z0, x11, y11, z1, x01, y01, z1, cr, cg, cb, mat)
            }
        }
        // Gondola cabin underneath
        vc.addBox(0f, -6.2f, -2f, 2.4f, 1.8f, 9f, 0.90f, 0.92f, 0.96f, 1f)
        // Side LED banner strips (cyan glow)
        vc.addBox(-maxRad - 0.15f, 0f, 0f, 0.25f, 1.1f, 16f, 0.0f, 0.90f, 1.0f, 3f)
        vc.addBox(maxRad + 0.15f, 0f, 0f, 0.25f, 1.1f, 16f, 0.0f, 0.90f, 1.0f, 3f)
        // Tail stabilizer fins
        vc.addBox(0f, 3.8f, halfLen * 0.72f, 0.3f, 4.4f, 5.2f, 0.96f, 0.65f, 0.14f, 1f)
        vc.addBox(0f, 0f, halfLen * 0.72f, 8.6f, 0.3f, 4.8f, 0.96f, 0.65f, 0.14f, 1f)
        return vc.uploadToGpu()
    }

    fun buildVehicleBodyMesh(type: VehicleType, r: Float, g: Float, b: Float): GpuMesh {
        val vc = VertexCollector(6144)
        val l = type.bodyLength
        val w = type.bodyWidth
        val h = type.bodyHeight

        // Main lower body chassis (metallic clearcoat mat = 1.0)
        vc.addBox(0f, h * 0.34f, 0f, w, h * 0.40f, l, r, g, b, 1f, r * 1.10f, g * 1.10f, b * 1.10f)
        // Front aerodynamic splitter / bumper lip
        vc.addBox(0f, h * 0.16f, -l * 0.48f, w * 0.98f, h * 0.12f, 0.24f, 0.08f, 0.09f, 0.12f, 1f)
        // Cabin / tinted glasshouse
        val cabinLen = if (type == VehicleType.SANDKING) l * 0.44f else l * 0.50f
        val cabinZ = if (type == VehicleType.INFERNUS) 0.08f else 0.18f
        vc.addBox(0f, h * 0.70f, cabinZ, w * 0.84f, h * 0.34f, cabinLen, 0.08f, 0.12f, 0.18f, 1f, r, g, b)

        // Side wing mirrors
        vc.addBox(-w * 0.54f, h * 0.58f, cabinZ - cabinLen * 0.22f, 0.20f, 0.11f, 0.14f, r * 0.95f, g * 0.95f, b * 0.95f, 1f)
        vc.addBox(w * 0.54f, h * 0.58f, cabinZ - cabinLen * 0.22f, 0.20f, 0.11f, 0.14f, r * 0.95f, g * 0.95f, b * 0.95f, 1f)

        // Dual rear exhaust tips
        vc.addBox(-w * 0.28f, h * 0.17f, l * 0.51f, 0.16f, 0.12f, 0.12f, 0.75f, 0.78f, 0.84f, 1f)
        vc.addBox(w * 0.28f, h * 0.17f, l * 0.51f, 0.16f, 0.12f, 0.12f, 0.75f, 0.78f, 0.84f, 1f)

        // LSPD white doors & roof panel
        if (type == VehicleType.LSPD) {
            vc.addBox(0f, h * 0.35f, 0f, w + 0.04f, h * 0.34f, l * 0.42f, 0.94f, 0.96f, 0.98f, 1f)
        }

        // Racing spoiler on Banshee & Infernus
        if (type == VehicleType.BANSHEE || type == VehicleType.INFERNUS) {
            vc.addBox(0f, h * 0.68f, l * 0.44f, w * 0.98f, 0.08f, 0.38f, r * 0.85f, g * 0.85f, b * 0.85f, 1f)
            vc.addBox(-w * 0.36f, h * 0.58f, l * 0.44f, 0.08f, 0.18f, 0.22f, 0.1f, 0.1f, 0.12f, 0f)
            vc.addBox(w * 0.36f, h * 0.58f, l * 0.44f, 0.08f, 0.18f, 0.22f, 0.1f, 0.1f, 0.12f, 0f)
        }

        // Front headlights (-Z is forward!)
        vc.addBox(-w * 0.34f, h * 0.36f, -l * 0.5f - 0.02f, 0.38f, 0.15f, 0.06f, 1.0f, 0.96f, 0.82f, 3f)
        vc.addBox(w * 0.34f, h * 0.36f, -l * 0.5f - 0.02f, 0.38f, 0.15f, 0.06f, 1.0f, 0.96f, 0.82f, 3f)

        // Rear taillights (+Z is rear)
        vc.addBox(-w * 0.34f, h * 0.38f, l * 0.5f + 0.02f, 0.44f, 0.14f, 0.06f, 1.0f, 0.12f, 0.16f, 3f)
        vc.addBox(w * 0.34f, h * 0.38f, l * 0.5f + 0.02f, 0.44f, 0.14f, 0.06f, 1.0f, 0.12f, 0.16f, 3f)

        return vc.uploadToGpu()
    }

    fun buildWheelMesh(): GpuMesh {
        val vc = VertexCollector(1024)
        vc.addCylinder(0f, 0f, 0f, 0.38f, 0.28f, 12, 0.12f, 0.13f, 0.15f, 0f, axis = 0)
        vc.addCylinder(0f, 0f, 0f, 0.22f, 0.30f, 8, 0.72f, 0.76f, 0.82f, 1f, axis = 0)
        return vc.uploadToGpu()
    }

    fun buildCharacterMesh(r: Float, g: Float, b: Float): GpuMesh {
        val vc = VertexCollector(2048)
        // Legs
        vc.addBox(-0.16f, 0.45f, 0f, 0.22f, 0.9f, 0.24f, 0.14f, 0.18f, 0.26f, 0f)
        vc.addBox(0.16f, 0.45f, 0f, 0.22f, 0.9f, 0.24f, 0.14f, 0.18f, 0.26f, 0f)
        // Jacket torso
        vc.addBox(0f, 1.18f, 0f, 0.58f, 0.68f, 0.32f, r, g, b, 1f)
        // Arms
        vc.addBox(-0.40f, 1.14f, 0f, 0.18f, 0.58f, 0.20f, r * 0.85f, g * 0.85f, b * 0.85f, 0f)
        vc.addBox(0.40f, 1.14f, 0f, 0.18f, 0.58f, 0.20f, r * 0.85f, g * 0.85f, b * 0.85f, 0f)
        // Head
        vc.addBox(0f, 1.72f, 0f, 0.34f, 0.36f, 0.34f, 0.88f, 0.68f, 0.54f, 0f)
        return vc.uploadToGpu()
    }

    fun buildUnitCube(r: Float, g: Float, b: Float, mat: Float): GpuMesh {
        val vc = VertexCollector(512)
        vc.addBox(0f, 0f, 0f, 1f, 1f, 1f, r, g, b, mat)
        return vc.uploadToGpu()
    }
}
