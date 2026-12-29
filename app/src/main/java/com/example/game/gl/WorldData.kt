package com.example.game.gl

import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

enum class SurfaceType(val grip: Float, val drag: Float, val dustR: Float, val dustG: Float, val dustB: Float) {
    ASPHALT_ROAD(1.05f, 0.08f, 0.65f, 0.63f, 0.60f),
    DIRT_ROAD(0.92f, 0.14f, 0.72f, 0.56f, 0.36f),
    VILLAGE_PLAZA(1.0f, 0.10f, 0.74f, 0.64f, 0.48f),
    MUD_PIT(0.56f, 0.42f, 0.36f, 0.24f, 0.14f),
    FARM_FIELD(0.78f, 0.24f, 0.48f, 0.35f, 0.18f),
    SAND_QUARRY(0.70f, 0.28f, 0.85f, 0.74f, 0.50f),
    WATER_SHALLOW(0.48f, 0.50f, 0.58f, 0.70f, 0.78f),
    GRASS(0.86f, 0.17f, 0.55f, 0.50f, 0.30f),
}

data class WorldCollider(val x: Float, val z: Float, val radius: Float)

data class LandmarkZone(val name: String, val x: Float, val z: Float, val colorInt: Int)

object WorldData {
    const val HALF_SIZE = 105f
    const val FARM_MIN_X = -72f
    const val FARM_MAX_X = -30f
    const val FARM_MIN_Z = 20f
    const val FARM_MAX_Z = 64f
    const val FARM_GRID_N = 12

    val LANDMARKS = listOf(
        LandmarkZone("Panchayat Chowk", 0f, 0f, 0xFFFFB300.toInt()),
        LandmarkZone("Grain Mandi", 0f, -68f, 0xFF2ECC71.toInt()),
        LandmarkZone("Mustard Farm", -51f, 42f, 0xFFF1C40F.toInt()),
        LandmarkZone("Muddy Canal", 48f, 32f, 0xFF8D6E63.toInt()),
        LandmarkZone("Sand Quarry", 68f, -18f, 0xFFD9A640.toInt()),
        LandmarkZone("Brick Kiln", 12f, 68f, 0xFFD64531.toInt()),
    )

    val HOUSE_POSITIONS = listOf(
        // West village row
        Triple(-20f, -20f, 0f),
        Triple(-22f, -36f, 90f),
        Triple(-20f, -52f, 0f),
        Triple(-22f, 16f, 180f),
        // East village row
        Triple(22f, -18f, 180f),
        Triple(24f, -38f, 270f),
        Triple(22f, -54f, 180f),
        // South-East cluster
        Triple(54f, -44f, 120f),
        Triple(62f, -58f, 200f),
        // North-West farmhouse
        Triple(-54f, -20f, 45f),
        Triple(-62f, -36f, 180f),
        Triple(-36f, 70f, 0f),
    )

    val TREE_POSITIONS: List<Triple<Float, Float, Int>> = buildList {
        // Ring of lush neem/mango/palm trees lining roads & perimeter (kept clear of roads & farm grid!)
        val ringAngles = 26
        for (i in 0 until ringAngles) {
            val a = i * (360f / ringAngles)
            val rad = 82f + (i % 3) * 6f
            add(Triple(GlMath.cosDeg(a) * rad, GlMath.sinDeg(a) * rad, i % 3))
        }
        // Village square & road shade trees
        val fixed = listOf(
            Triple(-14f, -8f, 0), Triple(14f, -8f, 1), Triple(-14f, 10f, 2), Triple(14f, 26f, 0),
            Triple(-14f, 40f, 1), Triple(-14f, 56f, 0), Triple(24f, 16f, 2), Triple(36f, 12f, 0),
            Triple(34f, -16f, 1), Triple(38f, -30f, 0), Triple(44f, -54f, 2), Triple(-34f, -12f, 1),
            Triple(-38f, -44f, 0), Triple(-68f, -46f, 2), Triple(-74f, 6f, 0), Triple(-76f, 42f, 1),
            Triple(-26f, 76f, 0), Triple(36f, 66f, 2), Triple(66f, 52f, 1), Triple(72f, 24f, 0),
            Triple(78f, -38f, 2), Triple(-15f, -72f, 1), Triple(18f, -72f, 0), Triple(32f, -66f, 1),
        )
        addAll(fixed)
    }

    val COLLIDERS: List<WorldCollider> = buildList {
        // Temple
        add(WorldCollider(-14f, -30f, 4.6f))
        // Water tower
        add(WorldCollider(20f, 44f, 3.2f))
        // Village well
        add(WorldCollider(-9f, 2f, 1.8f))
        // Brick kiln chimney
        add(WorldCollider(26f, 74f, 3.8f))
        // Houses
        HOUSE_POSITIONS.forEach { (x, z, _) -> add(WorldCollider(x, z, 4.4f)) }
        // Trees (trunk collision)
        TREE_POSITIONS.forEach { (x, z, _) -> add(WorldCollider(x, z, 0.9f)) }
    }

    /**
     * Exact continuous terrain height shared by rendering & wheel physics.
     */
    fun getTerrainHeight(x: Float, z: Float): Float {
        // Gentle valley hills near edges
        val edgeDist = maxOf(abs(x), abs(z))
        val rim = GlMath.smoothstep(78f, 118f, edgeDist) * 14f

        // Smooth rolling countryside undulations outside flat village/roads
        val hillWave = (sin(x * 0.045f) * cos(z * 0.04f) * 1.15f +
            sin(x * 0.09f + 1.2f) * sin(z * 0.08f) * 0.45f)

        // Flatten main roads, village plaza, mandi, farm plot, quarry yard
        val onMainNS = abs(x) < 10.5f && z > -78f && z < 78f
        val onMainEW = abs(z) < 9.5f && x > -80f && x < 80f
        val inPlaza = GlMath.dist2D(x, z, 0f, 0f) < 17f
        val inFarm = x in (FARM_MIN_X - 4f)..(FARM_MAX_X + 4f) && z in (FARM_MIN_Z - 4f)..(FARM_MAX_Z + 4f)
        val inMandi = abs(x) < 18f && z in -78f..-56f
        val inQuarry = GlMath.dist2D(x, z, 68f, -18f) < 18f

        var flatten = 1f
        if (onMainNS || onMainEW || inPlaza || inMandi || inQuarry) flatten = 0.08f
        else if (inFarm) flatten = 0.14f

        // Shallow muddy dip along East Canal Road (fun suspension articulation!)
        val mudDip1 = GlMath.dist2D(x, z, 48f, 22f)
        val dipH1 = if (mudDip1 < 13f) -GlMath.smoothstep(13f, 2f, mudDip1) * 0.52f else 0f
        val mudDip2 = GlMath.dist2D(x, z, 46f, -4f)
        val dipH2 = if (mudDip2 < 10f) -GlMath.smoothstep(10f, 2f, mudDip2) * 0.45f else 0f

        // Gentle hill bump near North-West brick kiln approach
        val bump1 = GlMath.dist2D(x, z, 12f, 44f)
        val bumpH = if (bump1 < 18f) GlMath.smoothstep(18f, 3f, bump1) * 0.85f else 0f

        return rim + hillWave * flatten + dipH1 + dipH2 + bumpH
    }

    fun getTerrainNormal(x: Float, z: Float, out: FloatArray) {
        val e = 0.6f
        val hL = getTerrainHeight(x - e, z)
        val hR = getTerrainHeight(x + e, z)
        val hD = getTerrainHeight(x, z - e)
        val hU = getTerrainHeight(x, z + e)
        GlMath.normalize3(out, hL - hR, 2f * e, hD - hU)
    }

    fun getSurfaceType(x: Float, z: Float): SurfaceType {
        // Mud pits & canal ruts
        if (GlMath.dist2D(x, z, 48f, 22f) < 10.5f) {
            return if (GlMath.dist2D(x, z, 48f, 22f) < 4.5f) SurfaceType.WATER_SHALLOW else SurfaceType.MUD_PIT
        }
        if (GlMath.dist2D(x, z, 46f, -4f) < 8.5f) return SurfaceType.MUD_PIT
        if (GlMath.dist2D(x, z, 28f, 36f) < 8.5f) return SurfaceType.MUD_PIT

        // Village square & Mandi
        if (GlMath.dist2D(x, z, 0f, 0f) < 11.5f) return SurfaceType.VILLAGE_PLAZA
        if (abs(x) < 15f && z in -76f..-59f) return SurfaceType.ASPHALT_ROAD

        // Main North-South Village Highway (Asphalt)
        if (abs(x) < 4.8f && z in -74f..76f) return SurfaceType.ASPHALT_ROAD
        // Main East-West Road (Dirt/Gravel with paved center near village)
        if (abs(z) < 4.4f && x in -72f..76f) {
            return if (abs(x) < 26f) SurfaceType.ASPHALT_ROAD else SurfaceType.DIRT_ROAD
        }
        // Farm access track
        if (abs(z - 22f) < 3.4f && x in -55f..52f) return SurfaceType.DIRT_ROAD
        // East canal muddy loop
        if (abs(x - 48f) < 3.8f && z in -20f..48f) return SurfaceType.DIRT_ROAD
        // North kiln dirt spur
        if (abs(z - 66f) < 3.8f && x in -10f..26f) return SurfaceType.DIRT_ROAD

        // Sand Quarry
        if (GlMath.dist2D(x, z, 68f, -18f) < 16f) return SurfaceType.SAND_QUARRY

        // Interactive Mustard/Wheat Farm Plot
        if (x in FARM_MIN_X..FARM_MAX_X && z in FARM_MIN_Z..FARM_MAX_Z) return SurfaceType.FARM_FIELD

        return SurfaceType.GRASS
    }

    fun isInsideFarmPlot(x: Float, z: Float): Boolean =
        x in FARM_MIN_X..FARM_MAX_X && z in FARM_MIN_Z..FARM_MAX_Z
}
