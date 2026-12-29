package com.example.game.gl

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

data class WorldMeshes(
    val terrain: GlMesh,
    val props: GlMesh,
    val skyDome: GlMesh,
    val targetBeacon: GlMesh,
    val tilledCellQuad: GlMesh,
    val showroomFloor: GlMesh,
) {
    fun release() {
        terrain.release()
        props.release()
        skyDome.release()
        targetBeacon.release()
        tilledCellQuad.release()
        showroomFloor.release()
    }
}

object VillageMeshBuilder {
    fun buildWorld(): WorldMeshes {
        return WorldMeshes(
            terrain = buildTerrain(),
            props = buildProps(),
            skyDome = buildSkyDome(),
            targetBeacon = buildTargetBeacon(),
            tilledCellQuad = buildTilledQuad(),
            showroomFloor = buildShowroomFloor(),
        )
    }

    private fun buildTerrain(): GlMesh {
        val grid = 96
        val min = -112f
        val max = 112f
        val step = (max - min) / grid
        val mb = MeshBuilder(grid * grid * 60)

        for (gz in 0 until grid) {
            val z0 = min + gz * step
            val z1 = z0 + step
            for (gx in 0 until grid) {
                val x0 = min + gx * step
                val x1 = x0 + step

                val y00 = WorldData.getTerrainHeight(x0, z0)
                val y10 = WorldData.getTerrainHeight(x1, z0)
                val y11 = WorldData.getTerrainHeight(x1, z1)
                val y01 = WorldData.getTerrainHeight(x0, z1)

                val cx = (x0 + x1) * 0.5f
                val cz = (z0 + z1) * 0.5f
                val surf = WorldData.getSurfaceType(cx, cz)
                val checker = ((gx + gz) and 1) == 0

                val (r, g, b) = colorForSurface(surf, cx, cz, checker)
                mb.addQuad(x0, y00, z0, x0, y01, z1, x1, y11, z1, x1, y10, z0, r, g, b)
            }
        }
        return mb.build()
    }

    private fun colorForSurface(surf: SurfaceType, x: Float, z: Float, checker: Boolean): Triple<Float, Float, Float> {
        val v = if (checker) 0.025f else -0.025f
        return when (surf) {
            SurfaceType.ASPHALT_ROAD -> {
                // Subtle center line dash on village main road
                if (abs(x) < 0.7f && ((z.toInt() and 7) < 4) && z > -60f && z < 72f) {
                    Triple(0.92f, 0.86f, 0.68f)
                } else {
                    Triple(0.24f + v * 0.4f, 0.25f + v * 0.4f, 0.26f + v * 0.4f)
                }
            }
            SurfaceType.DIRT_ROAD -> Triple(0.56f + v, 0.42f + v, 0.26f + v * 0.6f)
            SurfaceType.VILLAGE_PLAZA -> Triple(0.64f + v * 0.6f, 0.54f + v * 0.5f, 0.39f + v * 0.4f)
            SurfaceType.MUD_PIT -> Triple(0.32f + v * 0.5f, 0.22f + v * 0.4f, 0.13f + v * 0.3f)
            SurfaceType.WATER_SHALLOW -> Triple(0.26f, 0.42f, 0.46f)
            SurfaceType.SAND_QUARRY -> Triple(0.79f + v, 0.68f + v, 0.46f + v * 0.6f)
            SurfaceType.FARM_FIELD -> {
                // Alternating lush green wheat & golden yellow mustard crop rows!
                val stripe = ((x.toInt() / 4) and 1) == 0
                if (stripe) Triple(0.46f + v, 0.56f + v, 0.20f) else Triple(0.76f + v, 0.64f + v, 0.16f)
            }
            SurfaceType.GRASS -> {
                val edge = GlMath.smoothstep(70f, 108f, maxOf(abs(x), abs(z)))
                // Slightly warmer olive hills at edges
                val gr = 0.28f + v + edge * 0.10f
                val gg = 0.48f + v - edge * 0.04f
                val gb = 0.20f + v * 0.4f
                // Extra golden mustard patch north-east of village
                if (x in -68f..-28f && z in -56f..-28f) {
                    Triple(0.78f + v, 0.66f + v, 0.15f)
                } else {
                    Triple(gr, gg, gb)
                }
            }
        }
    }

    private fun buildProps(): GlMesh {
        val mb = MeshBuilder(32768)

        // 1. Indian Village Houses with terracotta roofs, verandas & wooden doors
        val wallColors = listOf(
            Triple(0.90f, 0.80f, 0.64f), // warm lime cream
            Triple(0.84f, 0.64f, 0.46f), // sandstone ochre
            Triple(0.76f, 0.84f, 0.82f), // rural pastel blue-mint
            Triple(0.88f, 0.74f, 0.70f), // pale terracotta pink
        )
        WorldData.HOUSE_POSITIONS.forEachIndexed { idx, (hx, hz, yaw) ->
            val y = WorldData.getTerrainHeight(hx, hz) - 0.15f
            val (wr, wg, wb) = wallColors[idx % wallColors.size]
            val sx = if (idx % 2 == 0) 6.2f else 5.4f
            val sz = if (idx % 2 == 0) 5.0f else 6.0f
            val h = 3.2f + (idx % 3) * 0.4f
            // Main plinth & walls
            mb.addBox(hx, y + 0.25f, hz, sx + 0.6f, 0.5f, sz + 0.6f, 0.50f, 0.44f, 0.36f)
            mb.addBox(hx, y + 0.5f + h * 0.5f, hz, sx, h, sz, wr, wg, wb)
            // Wooden door facing road
            val dx = if (hx < 0) sx * 0.51f else -sx * 0.51f
            mb.addBox(hx + dx, y + 1.5f, hz, 0.12f, 2.0f, 1.15f, 0.34f, 0.20f, 0.11f)
            // Window with blue shutter trim
            mb.addBox(hx + dx, y + 2.2f, hz + 1.5f, 0.12f, 0.85f, 0.85f, 0.18f, 0.38f, 0.54f)
            // Sloped red clay terracotta roof
            if (idx % 3 != 0) {
                mb.addGableRoof(hx, y + 0.5f + h, hz, sx + 0.8f, sz + 0.8f, 1.65f, 0.68f, 0.28f, 0.18f)
            } else {
                // Flat Punjab roof with parapet wall & solar/water tank
                mb.addBox(hx, y + 0.5f + h + 0.18f, hz, sx + 0.4f, 0.36f, sz + 0.4f, wr * 0.85f, wg * 0.85f, wb * 0.85f)
                mb.addCylinderY(hx + 1.2f, y + 0.86f + h, hz - 1.0f, 0.55f, 0.55f, 1.15f, 8, 0.15f, 0.16f, 0.18f)
            }
            // Add tiny yaw unused suppress
            if (yaw > 1000f) mb.addBox(hx, y, hz, 0.1f, 0.1f, 0.1f, 1f, 1f, 1f)
        }

        // 2. Iconic Village Temple (Shikhara spire with saffron flag)
        run {
            val tx = -14f; val tz = -30f; val ty = WorldData.getTerrainHeight(tx, tz)
            mb.addBox(tx, ty + 0.5f, tz, 8.2f, 1.0f, 8.2f, 0.82f, 0.72f, 0.58f)
            mb.addBox(tx, ty + 2.7f, tz, 6.0f, 3.4f, 6.0f, 0.94f, 0.78f, 0.56f)
            mb.addBox(tx, ty + 4.8f, tz, 4.8f, 1.4f, 4.8f, 0.92f, 0.68f, 0.36f)
            mb.addPyramid(tx, ty + 5.5f, tz, 4.6f, 6.2f, 0.90f, 0.54f, 0.24f)
            // Gold Kalash & Saffron flag pole
            mb.addCylinderY(tx, ty + 11.6f, tz, 0.08f, 0.06f, 2.2f, 6, 0.95f, 0.78f, 0.22f)
            mb.addBox(tx + 0.55f, ty + 13.1f, tz, 1.1f, 0.65f, 0.06f, 0.98f, 0.42f, 0.06f)
        }

        // 3. Elevated Concrete Village Water Tower
        run {
            val wx = 20f; val wz = 44f; val wy = WorldData.getTerrainHeight(wx, wz)
            for (sx in listOf(-1.6f, 1.6f)) {
                for (sz in listOf(-1.6f, 1.6f)) {
                    mb.addBox(wx + sx, wy + 5.2f, wz + sz, 0.55f, 10.4f, 0.55f, 0.72f, 0.72f, 0.70f)
                }
            }
            mb.addCylinderY(wx, wy + 10.2f, wz, 2.9f, 3.1f, 3.8f, 12, 0.80f, 0.84f, 0.88f)
            mb.addCylinderY(wx, wy + 14.0f, wz, 3.3f, 0.2f, 1.6f, 12, 0.26f, 0.48f, 0.74f)
        }

        // 4. Grain Mandi Archway Gate (South landmark)
        run {
            val gx = 0f; val gz = -60f; val gy = WorldData.getTerrainHeight(gx, gz)
            mb.addBox(gx - 6.8f, gy + 3.6f, gz, 1.4f, 7.2f, 1.4f, 0.92f, 0.80f, 0.52f)
            mb.addBox(gx + 6.8f, gy + 3.6f, gz, 1.4f, 7.2f, 1.4f, 0.92f, 0.80f, 0.52f)
            mb.addBox(gx, gy + 6.8f, gz, 15.6f, 1.6f, 1.6f, 0.18f, 0.56f, 0.28f)
            mb.addBox(gx, gy + 7.9f, gz, 12.2f, 0.7f, 1.2f, 0.96f, 0.72f, 0.14f)
            // Shed roofs behind Mandi gate
            mb.addBox(gx - 12f, gy + 2.4f, -72f, 8.0f, 0.3f, 12f, 0.62f, 0.66f, 0.70f)
            mb.addBox(gx + 12f, gy + 2.4f, -72f, 8.0f, 0.3f, 12f, 0.62f, 0.66f, 0.70f)
        }

        // 5. Brick Kiln Chimney (North Depot)
        run {
            val kx = 26f; val kz = 74f; val ky = WorldData.getTerrainHeight(kx, kz)
            mb.addCylinderY(kx, ky, kz, 2.8f, 1.0f, 14.5f, 10, 0.64f, 0.26f, 0.18f)
            // Stacked brick pallets nearby
            mb.addBox(kx - 7f, ky + 0.8f, kz - 4f, 2.8f, 1.6f, 2.2f, 0.76f, 0.30f, 0.20f)
            mb.addBox(kx - 11f, ky + 0.7f, kz - 4f, 2.6f, 1.4f, 2.2f, 0.70f, 0.28f, 0.18f)
        }

        // 6. Village Well at Panchayat Chowk
        run {
            val vx = -9f; val vz = 2f; val vy = WorldData.getTerrainHeight(vx, vz)
            mb.addCylinderY(vx, vy, vz, 1.7f, 1.7f, 1.0f, 12, 0.64f, 0.44f, 0.30f)
            mb.addCylinderY(vx, vy + 0.6f, vz, 1.25f, 1.25f, 0.45f, 10, 0.16f, 0.34f, 0.46f)
        }

        // 7. Sand Quarry mounds (East)
        run {
            val qx = 68f; val qz = -18f; val qy = WorldData.getTerrainHeight(qx, qz)
            mb.addPyramid(qx + 8f, qy, qz + 6f, 10f, 4.6f, 0.86f, 0.76f, 0.52f)
            mb.addPyramid(qx + 10f, qy, qz - 8f, 8f, 3.8f, 0.82f, 0.70f, 0.48f)
        }

        // 8. Roadside Electric Poles & Wooden Fences around Farm
        for (z in -50..60 step 22) {
            val py = WorldData.getTerrainHeight(6.2f, z.toFloat())
            mb.addBox(6.2f, py + 3.4f, z.toFloat(), 0.22f, 6.8f, 0.22f, 0.44f, 0.42f, 0.38f)
            mb.addBox(6.2f, py + 6.4f, z.toFloat(), 1.8f, 0.14f, 0.14f, 0.38f, 0.36f, 0.32f)
        }

        // Wooden farm fence posts (leaves front entry open along Z=20!)
        for (x in -72..-30 step 6) {
            val fy = WorldData.getTerrainHeight(x.toFloat(), WorldData.FARM_MAX_Z + 1.5f)
            mb.addBox(x.toFloat(), fy + 0.65f, WorldData.FARM_MAX_Z + 1.5f, 0.22f, 1.3f, 0.22f, 0.46f, 0.30f, 0.16f)
        }
        // Haystacks near farmhouse
        for ((hx, hz) in listOf(-32f to 16f, -66f to 14f, -38f to -18f)) {
            val hy = WorldData.getTerrainHeight(hx, hz)
            mb.addCylinderY(hx, hy, hz, 2.0f, 0.5f, 2.8f, 8, 0.86f, 0.70f, 0.26f)
        }

        // 9. Lush Neem, Mango & Palm Trees
        WorldData.TREE_POSITIONS.forEachIndexed { idx, (tx, tz, type) ->
            val ty = WorldData.getTerrainHeight(tx, tz) - 0.1f
            val scale = 0.85f + (idx % 4) * 0.14f
            when (type) {
                0 -> {
                    // Wide Neem / Banyan shade tree
                    mb.addCylinderY(tx, ty, tz, 0.52f * scale, 0.34f * scale, 4.2f * scale, 7, 0.38f, 0.26f, 0.16f)
                    mb.addCylinderY(tx, ty + 3.5f * scale, tz, 2.6f * scale, 1.8f * scale, 2.6f * scale, 8, 0.16f, 0.44f, 0.16f)
                    mb.addCylinderY(tx + 0.6f * scale, ty + 4.8f * scale, tz - 0.4f * scale, 1.8f * scale, 0.9f * scale, 2.0f * scale, 7, 0.22f, 0.52f, 0.18f)
                }
                1 -> {
                    // Mango / Peepal tree with golden-green crown
                    mb.addCylinderY(tx, ty, tz, 0.42f * scale, 0.28f * scale, 3.8f * scale, 7, 0.42f, 0.28f, 0.16f)
                    mb.addPyramid(tx, ty + 3.0f * scale, tz, 4.6f * scale, 4.0f * scale, 0.20f, 0.48f, 0.17f)
                    mb.addPyramid(tx, ty + 4.4f * scale, tz, 3.4f * scale, 3.0f * scale, 0.28f, 0.56f, 0.18f)
                }
                else -> {
                    // Tall coastal / rural Palm tree
                    mb.addCylinderY(tx, ty, tz, 0.32f * scale, 0.18f * scale, 8.2f * scale, 6, 0.48f, 0.38f, 0.26f)
                    for (f in 0 until 5) {
                        val ang = f * 72f * GlMath.DEG2RAD
                        val fx = tx + cos(ang) * 1.4f * scale
                        val fz = tz + sin(ang) * 1.4f * scale
                        mb.addBox(fx, ty + 8.1f * scale, fz, 1.8f * scale, 0.22f * scale, 0.6f * scale, 0.22f, 0.54f, 0.18f)
                    }
                }
            }
        }

        // 10. Village Market Stalls (colorful awnings at Panchayat Chowk!)
        val stallColors = listOf(
            Triple(0.92f, 0.32f, 0.16f),
            Triple(0.96f, 0.72f, 0.14f),
            Triple(0.18f, 0.58f, 0.80f),
        )
        listOf(-12f to -14f, 12f to -12f, 12f to 8f).forEachIndexed { i, (sx, sz) ->
            val sy = WorldData.getTerrainHeight(sx, sz)
            val (cr, cg, cb) = stallColors[i % stallColors.size]
            mb.addBox(sx, sy + 0.6f, sz, 3.4f, 1.2f, 1.6f, 0.56f, 0.38f, 0.22f)
            mb.addBox(sx - 1.5f, sy + 1.5f, sz, 0.14f, 3.0f, 0.14f, 0.34f, 0.24f, 0.16f)
            mb.addBox(sx + 1.5f, sy + 1.5f, sz, 0.14f, 3.0f, 0.14f, 0.34f, 0.24f, 0.16f)
            mb.addBox(sx, sy + 3.0f, sz, 3.8f, 0.22f, 2.2f, cr, cg, cb)
        }

        return mb.build()
    }

    private fun buildSkyDome(): GlMesh {
        val mb = MeshBuilder(4096)
        val rings = 10
        val segs = 20
        val rad = 220f
        for (r in 0 until rings) {
            val phi0 = (r.toFloat() / rings) * (PI * 0.55).toFloat()
            val phi1 = ((r + 1).toFloat() / rings) * (PI * 0.55).toFloat()
            for (s in 0 until segs) {
                val t0 = (s.toFloat() / segs) * (2.0 * PI).toFloat()
                val t1 = ((s + 1).toFloat() / segs) * (2.0 * PI).toFloat()
                val x00 = rad * cos(phi0) * cos(t0); val y00 = rad * sin(phi0); val z00 = rad * cos(phi0) * sin(t0)
                val x01 = rad * cos(phi0) * cos(t1); val y01 = rad * sin(phi0); val z01 = rad * cos(phi0) * sin(t1)
                val x11 = rad * cos(phi1) * cos(t1); val y11 = rad * sin(phi1); val z11 = rad * cos(phi1) * sin(t1)
                val x10 = rad * cos(phi1) * cos(t0); val y10 = rad * sin(phi1); val z10 = rad * cos(phi1) * sin(t0)
                mb.addVertex(x00, y00, z00, 0f, 1f, 0f, 1f, 1f, 1f)
                mb.addVertex(x01, y01, z01, 0f, 1f, 0f, 1f, 1f, 1f)
                mb.addVertex(x11, y11, z11, 0f, 1f, 0f, 1f, 1f, 1f)
                mb.addVertex(x00, y00, z00, 0f, 1f, 0f, 1f, 1f, 1f)
                mb.addVertex(x11, y11, z11, 0f, 1f, 0f, 1f, 1f, 1f)
                mb.addVertex(x10, y10, z10, 0f, 1f, 0f, 1f, 1f, 1f)
            }
        }
        return mb.build()
    }

    private fun buildTargetBeacon(): GlMesh {
        val mb = MeshBuilder(1024)
        // Glowing outer ring
        val segs = 24
        val inner = 4.2f; val outer = 5.0f
        for (i in 0 until segs) {
            val a0 = i * (2f * PI.toFloat() / segs)
            val a1 = (i + 1) * (2f * PI.toFloat() / segs)
            mb.addQuad(
                cos(a0) * inner, 0.14f, sin(a0) * inner,
                cos(a0) * outer, 0.14f, sin(a0) * outer,
                cos(a1) * outer, 0.14f, sin(a1) * outer,
                cos(a1) * inner, 0.14f, sin(a1) * inner,
                1.0f, 0.78f, 0.10f, 0.85f,
            )
        }
        // Floating glowing chevron marker above ring
        mb.addPyramid(0f, 4.2f, 0f, 1.8f, 2.2f, 1.0f, 0.78f, 0.10f, 0.90f)
        return mb.build()
    }

    private fun MeshBuilder.addPyramid(
        cx: Float, yBase: Float, cz: Float,
        baseSize: Float, height: Float,
        r: Float, g: Float, b: Float, a: Float,
    ) {
        val h = baseSize * 0.5f
        val yTop = yBase - height
        addTri(cx - h, yBase, cz + h, cx + h, yBase, cz + h, cx, yTop, cz, r, g, b, a)
        addTri(cx + h, yBase, cz + h, cx + h, yBase, cz - h, cx, yTop, cz, r * 0.9f, g * 0.9f, b * 0.9f, a)
        addTri(cx + h, yBase, cz - h, cx - h, yBase, cz - h, cx, yTop, cz, r * 0.85f, g * 0.85f, b * 0.85f, a)
        addTri(cx - h, yBase, cz - h, cx - h, yBase, cz + h, cx, yTop, cz, r * 0.92f, g * 0.92f, b * 0.92f, a)
    }

    private fun buildTilledQuad(): GlMesh {
        val mb = MeshBuilder(256)
        // Rich dark furrowed plowed earth patch
        mb.addQuad(-1.75f, 0.08f, -1.85f, -1.75f, 0.08f, 1.85f, 1.75f, 0.08f, 1.85f, 1.75f, 0.08f, -1.85f, 0.28f, 0.18f, 0.10f)
        mb.addBox(-0.85f, 0.12f, 0f, 0.34f, 0.08f, 3.6f, 0.22f, 0.14f, 0.08f)
        mb.addBox(0f, 0.12f, 0f, 0.34f, 0.08f, 3.6f, 0.22f, 0.14f, 0.08f)
        mb.addBox(0.85f, 0.12f, 0f, 0.34f, 0.08f, 3.6f, 0.22f, 0.14f, 0.08f)
        return mb.build()
    }

    private fun buildShowroomFloor(): GlMesh {
        val mb = MeshBuilder(1024)
        mb.addCylinderY(0f, -0.18f, 0f, 6.2f, 6.2f, 0.20f, 28, 0.36f, 0.32f, 0.26f)
        mb.addCylinderY(0f, 0.02f, 0f, 5.4f, 5.4f, 0.03f, 28, 0.44f, 0.39f, 0.32f)
        return mb.build()
    }
}
