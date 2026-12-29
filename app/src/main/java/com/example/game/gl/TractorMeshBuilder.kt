package com.example.game.gl

import com.example.game.data.BODY_PAINTS
import com.example.game.data.BumperStyle
import com.example.game.data.CanopyStyle
import com.example.game.data.CargoType
import com.example.game.data.RIM_PAINTS
import com.example.game.data.TROLLEY_PAINTS
import com.example.game.data.TractorCustomization
import com.example.game.data.TractorSpec

data class TractorMeshes(
    val body: GlMesh,
    val rearWheel: GlMesh,
    val frontWheel: GlMesh,
    val headlightLensesOn: GlMesh,
    val headlightLensesOff: GlMesh,
    val steeringWheel: GlMesh,
    val plowAttachment: GlMesh,
    val shadowQuad: GlMesh,
) {
    fun release() {
        body.release()
        rearWheel.release()
        frontWheel.release()
        headlightLensesOn.release()
        headlightLensesOff.release()
        steeringWheel.release()
        plowAttachment.release()
        shadowQuad.release()
    }
}

data class TrolleyMeshes(
    val chassis: GlMesh,
    val wheel: GlMesh,
    val shadowQuad: GlMesh,
    val cargoMeshes: Map<CargoType, GlMesh>,
) {
    fun release() {
        chassis.release()
        wheel.release()
        shadowQuad.release()
        cargoMeshes.values.forEach { it.release() }
    }
}

object TractorMeshBuilder {
    fun buildTractor(spec: TractorSpec, custom: TractorCustomization): TractorMeshes {
        val bodyPaint = BODY_PAINTS.getOrElse(custom.bodyPaintIndex) { BODY_PAINTS[0] }
        val rimPaint = RIM_PAINTS.getOrElse(custom.rimPaintIndex) { RIM_PAINTS[0] }
        val br = bodyPaint.r; val bg = bodyPaint.g; val bb = bodyPaint.b
        val rr = rimPaint.r; val rg = rimPaint.g; val rb = rimPaint.b

        val m = MeshBuilder(8192)
        val wb = spec.wheelbase
        val rearZ = -wb * 0.44f
        val frontZ = wb * 0.56f
        val rRear = spec.rearWheelRadius
        val rFront = spec.frontWheelRadius
        val chassisY = rRear * 0.92f
        val hw = spec.hoodWidth
        val hl = spec.hoodLength
        val hh = spec.hoodHeight

        // Dark cast-iron engine block & lower transmission spine
        m.addBox(0f, chassisY - 0.14f, rearZ + wb * 0.48f, hw * 0.68f, 0.50f, wb * 0.92f, 0.14f, 0.15f, 0.16f)
        // Rear axle housing
        m.addBox(0f, rRear, rearZ, 1.56f, 0.24f, 0.26f, 0.16f, 0.17f, 0.19f)
        // Front axle beam (connects front steerable wheels)
        m.addBox(0f, rFront, frontZ, 1.38f, 0.14f, 0.16f, 0.18f, 0.19f, 0.21f)
        // Engine side cylinders & cooling fins detail
        m.addBox(hw * 0.36f, chassisY + 0.04f, 0.22f, 0.16f, 0.34f, 0.92f, 0.20f, 0.21f, 0.23f)
        m.addBox(-hw * 0.36f, chassisY + 0.04f, 0.22f, 0.16f, 0.34f, 0.92f, 0.20f, 0.21f, 0.23f)

        // Rear hydraulic 3-point hitch & tow hook bar
        m.addBox(0f, rRear - 0.18f, rearZ - 0.48f, 0.54f, 0.12f, 0.56f, 0.20f, 0.21f, 0.22f)
        m.addCylinderY(0f, rRear - 0.24f, rearZ - 0.72f, 0.07f, 0.07f, 0.26f, 10, 0.75f, 0.78f, 0.80f)
        // Rear hitch drawbar arms
        m.addBox(-0.34f, rRear - 0.12f, rearZ - 0.42f, 0.07f, 0.08f, 0.62f, 0.25f, 0.26f, 0.28f)
        m.addBox(0.34f, rRear - 0.12f, rearZ - 0.42f, 0.07f, 0.08f, 0.62f, 0.25f, 0.26f, 0.28f)

        // Sculpted main bonnet/hood
        val hoodCenterZ = frontZ - hl * 0.46f
        val hoodY = chassisY + 0.38f + hh * 0.25f
        m.addBox(0f, hoodY, hoodCenterZ, hw, hh, hl, br, bg, bb)
        // Upper crown strip
        val crownH = if (spec.angledHood) 0.11f else 0.08f
        val crownW = hw * (if (spec.angledHood) 0.80f else 0.90f)
        m.addBox(0f, hoodY + hh * 0.5f + crownH * 0.4f, hoodCenterZ - 0.04f, crownW, crownH, hl * 0.96f, br * 1.06f, bg * 1.06f, bb * 1.06f)

        // Classic Indian side accent stripe on hood
        m.addBox(hw * 0.51f, hoodY + 0.05f, hoodCenterZ, 0.03f, 0.11f, hl * 0.86f, rr, rg, rb)
        m.addBox(-hw * 0.51f, hoodY + 0.05f, hoodCenterZ, 0.03f, 0.11f, hl * 0.86f, rr, rg, rb)

        // Front grille & chrome emblem slats
        val grilleZ = hoodCenterZ + hl * 0.5f + 0.01f
        m.addBox(0f, hoodY - 0.02f, grilleZ, hw * 0.78f, hh * 0.76f, 0.06f, 0.10f, 0.10f, 0.11f)
        val slats = if (spec.doubleGrilleStyle) 5 else 4
        for (i in 0 until slats) {
            val sy = hoodY - hh * 0.30f + i * (hh * 0.62f / slats)
            m.addBox(0f, sy, grilleZ + 0.03f, hw * 0.72f, 0.035f, 0.04f, 0.82f, 0.84f, 0.86f)
        }
        // Center chrome nose badge
        m.addBox(0f, hoodY + hh * 0.32f, grilleZ + 0.035f, 0.18f, 0.10f, 0.04f, 0.94f, 0.76f, 0.24f)

        // Iconic round side headlight pods
        val hlY = hoodY - 0.04f
        val hlX = hw * 0.56f
        val hlZ = grilleZ - 0.16f
        m.addBox(hlX, hlY, hlZ, 0.16f, 0.16f, 0.16f, 0.18f, 0.19f, 0.21f)
        m.addBox(-hlX, hlY, hlZ, 0.16f, 0.16f, 0.16f, 0.18f, 0.19f, 0.21f)
        // Brackets
        m.addBox(hw * 0.44f, hlY, hlZ, 0.18f, 0.05f, 0.05f, 0.2f, 0.2f, 0.2f)
        m.addBox(-hw * 0.44f, hlY, hlZ, 0.18f, 0.05f, 0.05f, 0.2f, 0.2f, 0.2f)

        // Tall vertical exhaust stack (chrome option!)
        val exR = if (custom.chromeExhaust) 0.84f else 0.18f
        val exG = if (custom.chromeExhaust) 0.86f else 0.19f
        val exB = if (custom.chromeExhaust) 0.89f else 0.20f
        val exX = spec.exhaustSide * (hw * 0.52f)
        val exZ = hoodCenterZ + hl * 0.10f
        m.addCylinderY(exX, hoodY + hh * 0.28f, exZ, 0.065f, 0.065f, 0.95f, 10, exR, exG, exB)
        // Muffler bulge
        m.addCylinderY(exX, hoodY + hh * 0.42f, exZ, 0.095f, 0.095f, 0.38f, 10, exR * 0.95f, exG * 0.95f, exB * 0.95f)
        // Curved tip cap
        m.addBox(exX, hoodY + hh * 0.28f + 0.98f, exZ + 0.05f, 0.09f, 0.05f, 0.16f, exR, exG, exB)

        // Air filter canister on opposite side
        val afX = -spec.exhaustSide * (hw * 0.48f)
        m.addCylinderY(afX, hoodY + hh * 0.42f, hoodCenterZ + 0.12f, 0.08f, 0.09f, 0.28f, 10, 0.18f, 0.19f, 0.20f)
        m.addCylinderY(afX, hoodY + hh * 0.42f + 0.28f, hoodCenterZ + 0.12f, 0.11f, 0.08f, 0.09f, 10, 0.12f, 0.12f, 0.13f)

        // Rear sweeping mudguards / fenders (classic wide flat-top Indian fenders)
        val fndY = rRear + rRear * 0.82f + 0.10f
        val fndX = 0.82f
        for (side in listOf(-1f, 1f)) {
            val sx = side * fndX
            m.addBox(sx, fndY, rearZ, 0.42f, 0.08f, 1.04f, br, bg, bb)
            // Front angled skirt
            m.addBox(sx, fndY - 0.24f, rearZ + 0.56f, 0.42f, 0.52f, 0.09f, br * 0.92f, bg * 0.92f, bb * 0.92f)
            // Rear angled skirt
            m.addBox(sx, fndY - 0.24f, rearZ - 0.54f, 0.42f, 0.48f, 0.09f, br * 0.90f, bg * 0.90f, bb * 0.90f)
            // Inner guard wall
            m.addBox(sx - side * 0.18f, fndY - 0.26f, rearZ, 0.06f, 0.52f, 0.92f, br * 0.78f, bg * 0.78f, bb * 0.78f)
            // Tail lamp (red) + amber indicator
            m.addBox(sx, fndY + 0.07f, rearZ - 0.50f, 0.16f, 0.10f, 0.06f, 0.92f, 0.14f, 0.12f)
            m.addBox(sx + side * 0.10f, fndY + 0.07f, rearZ - 0.46f, 0.09f, 0.09f, 0.09f, 0.98f, 0.68f, 0.10f)
            // Footrest step
            m.addBox(side * 0.58f, chassisY - 0.26f, 0.02f, 0.28f, 0.05f, 0.68f, 0.19f, 0.20f, 0.22f)
        }

        // Dashboard cowl & operator seat
        val dashZ = hoodCenterZ - hl * 0.5f - 0.14f
        m.addBox(0f, hoodY - 0.02f, dashZ, hw * 0.86f, 0.64f, 0.34f, br * 0.88f, bg * 0.88f, bb * 0.88f)
        // Instrument panel dark face
        m.addBox(0f, hoodY + 0.12f, dashZ - 0.18f, hw * 0.68f, 0.24f, 0.04f, 0.10f, 0.11f, 0.12f)
        // Cushioned leather driver seat
        val seatY = chassisY + 0.48f
        m.addBox(0f, seatY, rearZ - 0.06f, 0.50f, 0.12f, 0.46f, 0.14f, 0.12f, 0.11f)
        m.addBox(0f, seatY + 0.26f, rearZ - 0.26f, 0.48f, 0.42f, 0.11f, 0.16f, 0.14f, 0.12f)

        // Driver figure (simple iconic Punjabi farmer silhouette in kurta + turban!)
        m.addBox(0f, seatY + 0.36f, rearZ - 0.02f, 0.36f, 0.44f, 0.22f, 0.94f, 0.92f, 0.86f) // white kurta torso
        m.addBox(0f, seatY + 0.68f, rearZ - 0.01f, 0.20f, 0.20f, 0.20f, 0.68f, 0.46f, 0.30f) // head
        m.addCylinderY(0f, seatY + 0.74f, rearZ - 0.01f, 0.16f, 0.14f, 0.14f, 10, 0.94f, 0.45f, 0.08f) // saffron pagri/turban
        // Arms holding steering wheel
        m.addBox(-0.20f, seatY + 0.48f, rearZ + 0.18f, 0.09f, 0.09f, 0.38f, 0.92f, 0.90f, 0.84f)
        m.addBox(0.20f, seatY + 0.48f, rearZ + 0.18f, 0.09f, 0.09f, 0.38f, 0.92f, 0.90f, 0.84f)

        // Customizable Front Bumper / Weights
        val bumpZ = frontZ + 0.42f
        when (custom.bumperStyle) {
            BumperStyle.STOCK -> {
                m.addBox(0f, rFront + 0.12f, bumpZ - 0.08f, hw * 0.92f, 0.18f, 0.14f, 0.20f, 0.21f, 0.22f)
            }
            BumperStyle.BULL_BAR -> {
                m.addBox(0f, rFront + 0.10f, bumpZ + 0.08f, hw * 1.18f, 0.14f, 0.14f, 0.82f, 0.84f, 0.87f)
                m.addBox(0f, rFront + 0.44f, bumpZ + 0.08f, hw * 1.10f, 0.10f, 0.10f, 0.82f, 0.84f, 0.87f)
                for (side in listOf(-1f, 0f, 1f)) {
                    m.addBox(side * hw * 0.46f, rFront + 0.28f, bumpZ + 0.08f, 0.08f, 0.46f, 0.08f, 0.82f, 0.84f, 0.87f)
                }
            }
            BumperStyle.HEAVY_WEIGHTS -> {
                m.addBox(0f, rFront + 0.12f, bumpZ + 0.12f, hw * 1.24f, 0.32f, 0.28f, 0.16f, 0.17f, 0.18f)
                for (i in -3..3) {
                    m.addBox(i * 0.15f, rFront + 0.14f, bumpZ + 0.24f, 0.09f, 0.34f, 0.18f, 0.90f, 0.68f, 0.15f)
                }
            }
        }

        // Customizable Canopy / Roof
        when (custom.canopyStyle) {
            CanopyStyle.NONE -> {}
            CanopyStyle.CLOTH_RED -> {
                addCanopyFrame(m, fndX, fndY, rearZ, roofH = 1.18f, rPost = 0.82f, gPost = 0.84f, bPost = 0.86f,
                    rRoof = 0.84f, gRoof = 0.16f, bRoof = 0.14f, trimR = 0.95f, trimG = 0.78f, trimB = 0.18f)
            }
            CanopyStyle.STEEL_ROPS -> {
                val p = 0.22f
                m.addBox(-0.66f, fndY + 0.56f, rearZ - 0.12f, 0.08f, 1.12f, 0.08f, p, p, p)
                m.addBox(0.66f, fndY + 0.56f, rearZ - 0.12f, 0.08f, 1.12f, 0.08f, p, p, p)
                m.addBox(0f, fndY + 1.12f, rearZ - 0.12f, 1.40f, 0.09f, 0.09f, 0.95f, 0.72f, 0.12f)
            }
            CanopyStyle.GOLD_DELUXE -> {
                addCanopyFrame(m, fndX, fndY, rearZ, roofH = 1.24f, rPost = 0.90f, gPost = 0.74f, bPost = 0.22f,
                    rRoof = br, gRoof = bg, bRoof = bb, trimR = 0.96f, trimG = 0.78f, trimB = 0.16f)
                // Top beacon bar
                m.addBox(0f, fndY + 1.32f, rearZ + 0.42f, 0.86f, 0.09f, 0.14f, 0.98f, 0.86f, 0.30f)
            }
        }

        // Rear wheel mesh (reused for left/right, scaled by side)
        val rw = MeshBuilder(2048)
        rw.addCylinderX(0f, 0f, 0f, rRear, 0.44f, 18, 0.12f, 0.12f, 0.13f, capColorR = 0.18f, capColorG = 0.18f, capColorB = 0.19f, withTread = true)
        rw.addCylinderX(0f, 0f, 0f, rRear * 0.62f, 0.46f, 14, rr, rg, rb, capColorR = rr, capColorG = rg, capColorB = rb)
        rw.addCylinderX(0f, 0f, 0f, rRear * 0.26f, 0.50f, 10, 0.22f, 0.23f, 0.25f, capColorR = 0.78f, capColorG = 0.80f, capColorB = 0.82f)

        // Front wheel mesh
        val fw = MeshBuilder(1600)
        fw.addCylinderX(0f, 0f, 0f, rFront, 0.24f, 14, 0.13f, 0.13f, 0.14f, capColorR = 0.18f, capColorG = 0.18f, capColorB = 0.19f, withTread = true)
        fw.addCylinderX(0f, 0f, 0f, rFront * 0.58f, 0.26f, 12, rr, rg, rb, capColorR = rr, capColorG = rg, capColorB = rb)
        fw.addCylinderX(0f, 0f, 0f, rFront * 0.22f, 0.30f, 8, 0.24f, 0.25f, 0.26f, capColorR = 0.80f, capColorG = 0.82f, capColorB = 0.84f)

        // Headlight glowing lenses (on vs off)
        val hlOn = MeshBuilder(512)
        hlOn.addBox(hlX, hlY, hlZ + 0.09f, 0.13f, 0.13f, 0.03f, 1.0f, 0.96f, 0.75f)
        hlOn.addBox(-hlX, hlY, hlZ + 0.09f, 0.13f, 0.13f, 0.03f, 1.0f, 0.96f, 0.75f)
        val hlOff = MeshBuilder(512)
        hlOff.addBox(hlX, hlY, hlZ + 0.09f, 0.13f, 0.13f, 0.03f, 0.78f, 0.82f, 0.86f)
        hlOff.addBox(-hlX, hlY, hlZ + 0.09f, 0.13f, 0.13f, 0.03f, 0.78f, 0.82f, 0.86f)

        // Steering wheel mesh (origin at wheel center, tilted when rendered)
        val sw = MeshBuilder(512)
        sw.addCylinderY(0f, -0.02f, 0f, 0.22f, 0.22f, 0.04f, 12, 0.12f, 0.12f, 0.13f)
        sw.addBox(0f, 0f, 0f, 0.42f, 0.03f, 0.04f, 0.15f, 0.15f, 0.16f)
        sw.addBox(0f, 0f, 0f, 0.04f, 0.03f, 0.42f, 0.15f, 0.15f, 0.16f)

        // Rear cultivator / plow attachment
        val pl = MeshBuilder(1600)
        pl.addBox(0f, 0.56f, 0f, 2.25f, 0.12f, 0.14f, 0.86f, 0.24f, 0.14f)
        pl.addBox(0f, 0.56f, -0.45f, 2.25f, 0.12f, 0.14f, 0.86f, 0.24f, 0.14f)
        pl.addBox(-0.65f, 0.56f, -0.22f, 0.10f, 0.10f, 0.52f, 0.82f, 0.22f, 0.12f)
        pl.addBox(0.65f, 0.56f, -0.22f, 0.10f, 0.10f, 0.52f, 0.82f, 0.22f, 0.12f)
        // A-frame top hitch mast
        pl.addBox(0f, 0.82f, 0.06f, 0.12f, 0.52f, 0.10f, 0.92f, 0.68f, 0.14f)
        // 5 curved steel tines digging into earth
        for (i in -2..2) {
            val tx = i * 0.48f
            val tz = if (i % 2 == 0) 0f else -0.45f
            pl.addBox(tx, 0.28f, tz, 0.08f, 0.52f, 0.09f, 0.26f, 0.28f, 0.30f)
            pl.addBox(tx, 0.06f, tz + 0.05f, 0.12f, 0.08f, 0.16f, 0.72f, 0.75f, 0.78f)
        }

        // Ground contact shadow quad
        val sh = MeshBuilder(128)
        sh.addQuad(-1.35f, 0.04f, -1.9f, 1.35f, 0.04f, -1.9f, 1.35f, 0.04f, 1.9f, -1.35f, 0.04f, 1.9f, 0f, 0f, 0f, 0.36f)

        return TractorMeshes(
            body = m.build(),
            rearWheel = rw.build(),
            frontWheel = fw.build(),
            headlightLensesOn = hlOn.build(),
            headlightLensesOff = hlOff.build(),
            steeringWheel = sw.build(),
            plowAttachment = pl.build(),
            shadowQuad = sh.build(),
        )
    }

    private fun addCanopyFrame(
        m: MeshBuilder,
        fndX: Float, fndY: Float, rearZ: Float, roofH: Float,
        rPost: Float, gPost: Float, bPost: Float,
        rRoof: Float, gRoof: Float, bRoof: Float,
        trimR: Float, trimG: Float, trimB: Float,
    ) {
        val postX = fndX - 0.10f
        for (sx in listOf(-postX, postX)) {
            m.addBox(sx, fndY + roofH * 0.5f, rearZ + 0.38f, 0.06f, roofH, 0.06f, rPost, gPost, bPost)
            m.addBox(sx, fndY + roofH * 0.5f, rearZ - 0.38f, 0.06f, roofH, 0.06f, rPost, gPost, bPost)
        }
        m.addBox(0f, fndY + roofH + 0.05f, rearZ + 0.02f, 1.72f, 0.11f, 1.62f, rRoof, gRoof, bRoof)
        // Gold valance trim around roof edge
        m.addBox(0f, fndY + roofH, rearZ + 0.84f, 1.74f, 0.08f, 0.04f, trimR, trimG, trimB)
        m.addBox(0f, fndY + roofH, rearZ - 0.80f, 1.74f, 0.08f, 0.04f, trimR, trimG, trimB)
    }

    /**
     * Builds articulated Indian farm trolley with origin at hitch tongue (Z=0, bed extends to -Z).
     */
    fun buildTrolley(custom: TractorCustomization): TrolleyMeshes {
        val tPaint = TROLLEY_PAINTS.getOrElse(custom.trolleyPaintIndex) { TROLLEY_PAINTS[0] }
        val tr = tPaint.r; val tg = tPaint.g; val tb = tPaint.b

        val m = MeshBuilder(4096)
        // Drawbar tongue connecting hitch (0, 0.56, 0) to trolley bed (Z = -1.65)
        m.addBox(0f, 0.56f, -0.78f, 0.14f, 0.10f, 1.68f, 0.16f, 0.17f, 0.19f)
        m.addBox(-0.26f, 0.56f, -1.28f, 0.09f, 0.09f, 0.92f, 0.18f, 0.19f, 0.21f)
        m.addBox(0.26f, 0.56f, -1.28f, 0.09f, 0.09f, 0.92f, 0.18f, 0.19f, 0.21f)
        // Coupling ring
        m.addCylinderY(0f, 0.51f, 0f, 0.12f, 0.12f, 0.08f, 10, 0.82f, 0.72f, 0.24f)

        // Steel frame floor (bed spans Z from -1.55 to -5.15, width 2.15m)
        val bedZ = -3.35f
        val bedLen = 3.60f
        val bedW = 2.14f
        m.addBox(0f, 0.72f, bedZ, bedW, 0.16f, bedLen, 0.20f, 0.21f, 0.22f)
        // Sideboards with classic Indian painted panels & rib posts
        val wallH = 0.82f
        val wallY = 0.80f + wallH * 0.5f
        m.addBox(-bedW * 0.5f + 0.05f, wallY, bedZ, 0.10f, wallH, bedLen, tr, tg, tb)
        m.addBox(bedW * 0.5f - 0.05f, wallY, bedZ, 0.10f, wallH, bedLen, tr, tg, tb)
        m.addBox(0f, wallY, bedZ + bedLen * 0.5f - 0.05f, bedW, wallH, 0.10f, tr * 0.94f, tg * 0.94f, tb * 0.94f)
        // Hinged tailgate
        m.addBox(0f, wallY, bedZ - bedLen * 0.5f + 0.05f, bedW, wallH, 0.10f, tr * 0.90f, tg * 0.90f, tb * 0.90f)
        // Painted golden stripe + vertical structural ribs
        m.addBox(-bedW * 0.5f - 0.01f, wallY, bedZ, 0.02f, 0.12f, bedLen * 0.96f, 0.96f, 0.76f, 0.18f)
        m.addBox(bedW * 0.5f + 0.01f, wallY, bedZ, 0.02f, 0.12f, bedLen * 0.96f, 0.96f, 0.76f, 0.18f)
        m.addBox(0f, wallY, bedZ - bedLen * 0.5f - 0.01f, bedW * 0.90f, 0.12f, 0.02f, 0.96f, 0.76f, 0.18f)
        for (k in 0..3) {
            val rz = bedZ - bedLen * 0.45f + k * (bedLen * 0.30f)
            m.addBox(-bedW * 0.5f - 0.02f, wallY, rz, 0.05f, wallH + 0.06f, 0.08f, 0.18f, 0.19f, 0.20f)
            m.addBox(bedW * 0.5f + 0.02f, wallY, rz, 0.05f, wallH + 0.06f, 0.08f, 0.18f, 0.19f, 0.20f)
        }
        // Reflective rear warning lamps
        m.addBox(-0.82f, 0.62f, bedZ - bedLen * 0.5f - 0.03f, 0.20f, 0.11f, 0.05f, 0.95f, 0.15f, 0.12f)
        m.addBox(0.82f, 0.62f, bedZ - bedLen * 0.5f - 0.03f, 0.20f, 0.11f, 0.05f, 0.95f, 0.15f, 0.12f)
        // Under-axle
        m.addBox(0f, 0.52f, bedZ - 0.15f, 1.92f, 0.16f, 0.18f, 0.15f, 0.16f, 0.18f)

        // Trolley wheel
        val tw = MeshBuilder(1200)
        tw.addCylinderX(0f, 0f, 0f, 0.52f, 0.30f, 14, 0.12f, 0.12f, 0.13f, capColorR = 0.2f, capColorG = 0.2f, capColorB = 0.2f, withTread = true)
        tw.addCylinderX(0f, 0f, 0f, 0.28f, 0.32f, 10, 0.88f, 0.68f, 0.18f, capColorR = 0.88f, capColorG = 0.68f, capColorB = 0.18f)

        // Contact shadow
        val sh = MeshBuilder(128)
        sh.addQuad(-1.3f, 0.04f, bedZ - 2.0f, 1.3f, 0.04f, bedZ - 2.0f, 1.3f, 0.04f, bedZ + 2.0f, -1.3f, 0.04f, bedZ + 2.0f, 0f, 0f, 0f, 0.34f)

        // Dynamic cargo meshes
        val cargoMap = mutableMapOf<CargoType, GlMesh>()
        for (c in CargoType.entries) {
            if (c == CargoType.EMPTY) continue
            val cm = MeshBuilder(2048)
            buildCargoGeometry(cm, c, bedZ)
            cargoMap[c] = cm.build()
        }

        return TrolleyMeshes(m.build(), tw.build(), sh.build(), cargoMap)
    }

    private fun buildCargoGeometry(cm: MeshBuilder, type: CargoType, bedZ: Float) {
        when (type) {
            CargoType.WHEAT -> {
                // Stacked golden burlap wheat sacks
                for (row in 0..2) {
                    for (ix in -1..1) {
                        for (iz in -2..2) {
                            val wobble = ((row + ix + iz) % 2) * 0.03f
                            cm.addBox(
                                ix * 0.60f, 1.05f + row * 0.30f, bedZ + iz * 0.62f + wobble,
                                0.56f, 0.28f, 0.58f,
                                0.86f - row * 0.04f, 0.70f - row * 0.03f, 0.30f,
                            )
                        }
                    }
                }
            }
            CargoType.SUGARCANE -> {
                // Bundled tall green sugarcane stalks protruding upward & slightly back
                for (i in -3..3) {
                    val shade = if (i % 2 == 0) 1f else 0.86f
                    cm.addBox(i * 0.26f, 1.48f, bedZ - 0.15f, 0.22f, 0.72f, 3.65f, 0.38f * shade, 0.66f * shade, 0.22f * shade)
                    cm.addBox(i * 0.26f, 1.98f, bedZ - 0.22f, 0.18f, 0.36f, 3.45f, 0.48f * shade, 0.72f * shade, 0.28f * shade)
                }
            }
            CargoType.SAND -> {
                // Mounded river sand heap
                cm.addBox(0f, 1.18f, bedZ, 1.92f, 0.74f, 3.36f, 0.82f, 0.72f, 0.52f)
                cm.addGableRoof(0f, 1.54f, bedZ, 1.90f, 3.30f, 0.68f, 0.86f, 0.76f, 0.56f)
            }
            CargoType.BRICKS -> {
                // Neat pallet stacks of terracotta red clay bricks
                for (iz in -1..1) {
                    for (ix in -1..1) {
                        val h = if (ix == 0 && iz == 0) 1.05f else 0.88f
                        cm.addBox(ix * 0.62f, 0.82f + h * 0.5f, bedZ + iz * 1.04f, 0.56f, h, 0.94f, 0.74f, 0.28f, 0.20f)
                    }
                }
            }
            CargoType.HAY -> {
                // Warm golden hay bales piled high
                for (ix in listOf(-0.48f, 0.48f)) {
                    for (iz in listOf(-1.05f, 0f, 1.05f)) {
                        cm.addBox(ix, 1.24f, bedZ + iz, 0.90f, 0.82f, 0.98f, 0.88f, 0.68f, 0.24f)
                    }
                }
                cm.addBox(0f, 1.96f, bedZ - 0.1f, 1.62f, 0.68f, 2.40f, 0.92f, 0.74f, 0.30f)
            }
            CargoType.EMPTY -> {}
        }
    }
}
