package com.example.game.gl

import android.opengl.EGL14
import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import com.example.game.data.CameraAngle
import com.example.game.data.GraphicsQuality
import com.example.game.data.TractorCustomization
import com.example.game.data.TractorSpec
import com.example.game.physics.ControlInput
import com.example.game.physics.TractorSimulation
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

enum class RenderSceneMode {
    SHOWROOM,
    GAMEPLAY,
}

class TractorRenderer(
    val simulation: TractorSimulation,
    val controlInput: ControlInput,
) : GLSurfaceView.Renderer {

    @Volatile var sceneMode: RenderSceneMode = RenderSceneMode.SHOWROOM
    @Volatile var cameraAngle: CameraAngle = CameraAngle.CHASE_WIDE
    @Volatile var graphicsQuality: GraphicsQuality = GraphicsQuality.HIGH
    @Volatile var showroomYawOffset: Float = 32f
    @Volatile var showroomShowTrolley: Boolean = false
    @Volatile var showroomAutoRotate: Boolean = true

    @Volatile private var pendingSpec: TractorSpec? = null
    @Volatile private var pendingCustom: TractorCustomization? = null
    @Volatile private var meshDirty = true

    private var litShader: LitShaderProgram? = null
    private var skyShader: SkyShaderProgram? = null
    private var particleShader: ParticleShaderProgram? = null
    private var worldMeshes: WorldMeshes? = null
    private var tractorMeshes: TractorMeshes? = null
    private var trolleyMeshes: TrolleyMeshes? = null

    private val projMatrix = FloatArray(16)
    private val viewMatrix = FloatArray(16)
    private val vpMatrix = FloatArray(16)
    private val modelMatrix = FloatArray(16)
    private val wheelMatrix = FloatArray(16)
    private val mvpMatrix = FloatArray(16)

    // Smoothly interpolated camera position
    private var camX = 0f; private var camY = 5f; private var camZ = -12f
    private var lookX = 0f; private var lookY = 1.5f; private var lookZ = 0f
    private var lastFrameNs = 0L
    private var animClock = 0f

    // Rain & particle dynamic vertex buffers
    private val maxRainLines = 400
    private val rainData = FloatArray(maxRainLines * 2 * 7) // pos(3)+color(4)
    private val rainBuf: FloatBuffer = ByteBuffer.allocateDirect(rainData.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer()
    private val rainDropX = FloatArray(maxRainLines) { (Random.nextFloat() - 0.5f) * 34f }
    private val rainDropY = FloatArray(maxRainLines) { Random.nextFloat() * 18f }
    private val rainDropZ = FloatArray(maxRainLines) { (Random.nextFloat() - 0.5f) * 34f }

    private val partData = FloatArray(220 * 7)
    private val partBuf: FloatBuffer = ByteBuffer.allocateDirect(partData.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer()

    // Sky/lighting interpolated arrays
    private val sunDir = FloatArray(3)
    private val sunColor = FloatArray(3)
    private val ambientSky = FloatArray(3)
    private val ambientGround = FloatArray(3)
    private val fogColor = FloatArray(3)
    private val skyTop = FloatArray(3)
    private val skyHorizon = FloatArray(3)
    private val hlPos = FloatArray(3)
    private val hlDir = FloatArray(3)

    var onHudTick: (() -> Unit)? = null
    private var hudTickTimer = 0f

    fun requestTractorRebuild(spec: TractorSpec, custom: TractorCustomization) {
        pendingSpec = spec
        pendingCustom = custom
        meshDirty = true
    }

    @Volatile private var glThreadId: Long = -1L

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        glThreadId = Thread.currentThread().id
        // Drop any stale mesh/shader references from a previous EGL context without calling glDelete*
        tractorMeshes = null
        trolleyMeshes = null
        worldMeshes = null
        litShader = null
        skyShader = null
        particleShader = null

        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
        GLES20.glDepthFunc(GLES20.GL_LEQUAL)
        GLES20.glEnable(GLES20.GL_BLEND)
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
        GLES20.glClearColor(0.18f, 0.28f, 0.20f, 1f)

        litShader = LitShaderProgram()
        skyShader = SkyShaderProgram()
        particleShader = ParticleShaderProgram()
        worldMeshes = VillageMeshBuilder.buildWorld()
        meshDirty = true
        lastFrameNs = System.nanoTime()
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        GLES20.glViewport(0, 0, width, height)
        val aspect = width.toFloat() / maxOf(height, 1).toFloat()
        Matrix.perspectiveM(projMatrix, 0, 56f, aspect, 0.3f, 290f)
    }

    override fun onDrawFrame(gl: GL10?) {
        val now = System.nanoTime()
        val dt = ((now - lastFrameNs) / 1_000_000_000f).coerceIn(0.004f, 0.05f)
        lastFrameNs = now
        animClock += dt

        if (meshDirty) {
            val sp = pendingSpec ?: simulation.spec
            val cu = pendingCustom ?: TractorCustomization(sp.defaultBodyPaint, sp.defaultRimPaint)
            simulation.spec = sp
            tractorMeshes?.release()
            trolleyMeshes?.release()
            tractorMeshes = TractorMeshBuilder.buildTractor(sp, cu)
            trolleyMeshes = TractorMeshBuilder.buildTrolley(cu)
            meshDirty = false
        }

        if (sceneMode == RenderSceneMode.GAMEPLAY) {
            simulation.step(dt, controlInput)
            updateGameplayCamera(dt)
        } else {
            if (showroomAutoRotate) {
                showroomYawOffset = (showroomYawOffset + dt * 15f) % 360f
            }
            updateShowroomCamera(dt)
        }

        computeDayNightLighting()
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)

        Matrix.multiplyMM(vpMatrix, 0, projMatrix, 0, viewMatrix, 0)

        drawSkyDome()

        val ls = litShader ?: return
        val wm = worldMeshes ?: return
        GLES20.glUseProgram(ls.programId)
        GLES20.glUniform3f(ls.uSunDir, sunDir[0], sunDir[1], sunDir[2])
        GLES20.glUniform3f(ls.uSunColor, sunColor[0], sunColor[1], sunColor[2])
        GLES20.glUniform3f(ls.uAmbientSky, ambientSky[0], ambientSky[1], ambientSky[2])
        GLES20.glUniform3f(ls.uAmbientGround, ambientGround[0], ambientGround[1], ambientGround[2])
        GLES20.glUniform3f(ls.uFogColor, fogColor[0], fogColor[1], fogColor[2])
        val fogDens = (0.0055f + simulation.rainFactor * 0.007f) * (240f / graphicsQuality.drawDistance).coerceIn(0.85f, 1.6f)
        GLES20.glUniform1f(ls.uFogDensity, fogDens)
        GLES20.glUniform3f(ls.uCameraPos, camX, camY, camZ)
        GLES20.glUniform1f(ls.uWetness, simulation.rainFactor)

        // Headlight world beam setup
        val fx = GlMath.sinDeg(simulation.tractorYawDeg)
        val fz = GlMath.cosDeg(simulation.tractorYawDeg)
        if (sceneMode == RenderSceneMode.GAMEPLAY && simulation.headlightsOn) {
            hlPos[0] = simulation.tractorX + fx * 1.45f
            hlPos[1] = simulation.tractorY + 1.35f
            hlPos[2] = simulation.tractorZ + fz * 1.45f
            GlMath.normalize3(hlDir, fx, -0.18f, fz)
            GLES20.glUniform1f(ls.uHeadlightOn, 1f)
            GLES20.glUniform3f(ls.uHeadlightPos, hlPos[0], hlPos[1], hlPos[2])
            GLES20.glUniform3f(ls.uHeadlightDir, hlDir[0], hlDir[1], hlDir[2])
        } else {
            GLES20.glUniform1f(ls.uHeadlightOn, 0f)
        }

        if (sceneMode == RenderSceneMode.SHOWROOM) {
            // Showroom turntable floor + scenic background hills/village
            Matrix.setIdentityM(modelMatrix, 0)
            GLES20.glUniform1f(ls.uSpecPower, 0.08f)
            drawMesh(ls, wm.showroomFloor, modelMatrix)

            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, 0f, -0.15f, 0f)
            GLES20.glUniform1f(ls.uSpecPower, 0.0f)
            drawMesh(ls, wm.terrain, modelMatrix)
            drawMesh(ls, wm.props, modelMatrix)

            drawTractor(
                ls = ls,
                x = 0f, y = 0.04f, z = if (showroomShowTrolley) 2.2f else 0f,
                yaw = 0f, pitch = 0f, roll = 0f,
                wheelRotDeg = animClock * 40f,
                steerDeg = sin(animClock * 0.7f) * 10f,
                showPlow = false,
                plowDown = false,
                headlights = (simulation.timeOfDayHour >= 18f || simulation.timeOfDayHour < 6f),
            )
            if (showroomShowTrolley) {
                drawTrolley(
                    ls = ls,
                    x = 0f, y = 0.04f, z = 2.2f - (simulation.spec.wheelbase * 0.44f + 0.72f),
                    yaw = 0f, pitch = 0f, roll = 0f,
                    wheelRotDeg = 0f,
                    cargo = simulation.cargoType,
                )
            }
        } else {
            // Full village world
            Matrix.setIdentityM(modelMatrix, 0)
            GLES20.glUniform1f(ls.uSpecPower, 0.02f)
            drawMesh(ls, wm.terrain, modelMatrix)
            drawMesh(ls, wm.props, modelMatrix)

            // Draw tilled farm cells!
            drawTilledFarmCells(ls, wm.tilledCellQuad)

            // Target mission beacon
            if (simulation.hasTarget) {
                val tx = if (simulation.activeMission?.requiresHitchFirst == true && !simulation.trolleyAttached) {
                    simulation.trolleyX
                } else {
                    simulation.targetX
                }
                val tz = if (simulation.activeMission?.requiresHitchFirst == true && !simulation.trolleyAttached) {
                    simulation.trolleyZ
                } else {
                    simulation.targetZ
                }
                val ty = WorldData.getTerrainHeight(tx, tz)
                Matrix.setIdentityM(modelMatrix, 0)
                Matrix.translateM(modelMatrix, 0, tx, ty + sin(animClock * 3.0f) * 0.25f, tz)
                Matrix.rotateM(modelMatrix, 0, animClock * 55f, 0f, 1f, 0f)
                GLES20.glUniform1f(ls.uSpecPower, 0.5f)
                drawMesh(ls, wm.targetBeacon, modelMatrix)
            }

            // Draw player tractor
            val showPlow = simulation.mode == com.example.game.data.GameMode.FARMING
            drawTractor(
                ls = ls,
                x = simulation.tractorX,
                y = simulation.tractorY,
                z = simulation.tractorZ,
                yaw = simulation.tractorYawDeg,
                pitch = simulation.tractorPitchDeg + simulation.suspensionPitch,
                roll = simulation.tractorRollDeg,
                wheelRotDeg = simulation.wheelAngleRad * GlMath.RAD2DEG,
                steerDeg = simulation.steerVisualDeg,
                showPlow = showPlow,
                plowDown = simulation.plowLowered,
                headlights = simulation.headlightsOn,
            )

            // Draw trolley (attached or parked anywhere in village!)
            if (simulation.trolleyPresent) {
                drawTrolley(
                    ls = ls,
                    x = simulation.trolleyX,
                    y = simulation.trolleyY,
                    z = simulation.trolleyZ,
                    yaw = simulation.trolleyYawDeg,
                    pitch = simulation.trolleyPitchDeg,
                    roll = simulation.trolleyRollDeg,
                    wheelRotDeg = simulation.trolleyWheelAngleRad * GlMath.RAD2DEG,
                    cargo = simulation.cargoType,
                )
            }

            // Particles & monsoon rain!
            drawParticles()
            if (simulation.rainFactor > 0.08f) {
                drawRainStreaks(dt)
            }
        }

        hudTickTimer += dt
        if (hudTickTimer >= 0.06f) { // ~16Hz smooth HUD telemetry updates
            hudTickTimer = 0f
            onHudTick?.invoke()
        }
    }

    private fun drawSkyDome() {
        val ss = skyShader ?: return
        val wm = worldMeshes ?: return
        GLES20.glDepthMask(false)
        GLES20.glUseProgram(ss.programId)
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, camX, camY - 12f, camZ)
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
        GLES20.glUniformMatrix4fv(ss.uMvp, 1, false, mvpMatrix, 0)
        GLES20.glUniform3f(ss.uTopColor, skyTop[0], skyTop[1], skyTop[2])
        GLES20.glUniform3f(ss.uHorizonColor, skyHorizon[0], skyHorizon[1], skyHorizon[2])
        GLES20.glUniform3f(ss.uSunDir, sunDir[0], sunDir[1], sunDir[2])
        GLES20.glUniform3f(ss.uSunColor, sunColor[0], sunColor[1], sunColor[2])
        val nightAmt = if (simulation.timeOfDayHour >= 19.2f || simulation.timeOfDayHour <= 5.2f) 1f else 0f
        GLES20.glUniform1f(ss.uNightFactor, nightAmt)
        GLES20.glUniform1f(ss.uRainFactor, simulation.rainFactor)
        wm.skyDome.draw(ss.aPos, -1, -1)
        GLES20.glDepthMask(true)
    }

    private fun drawTractor(
        ls: LitShaderProgram,
        x: Float, y: Float, z: Float,
        yaw: Float, pitch: Float, roll: Float,
        wheelRotDeg: Float, steerDeg: Float,
        showPlow: Boolean, plowDown: Boolean,
        headlights: Boolean,
    ) {
        val tm = tractorMeshes ?: return
        val sp = simulation.spec

        // Subtle engine idle vibration on body chassis!
        val idleVib = sin(animClock * 36f) * 0.008f

        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, x, y + idleVib, z)
        Matrix.rotateM(modelMatrix, 0, yaw, 0f, 1f, 0f)
        Matrix.rotateM(modelMatrix, 0, pitch, 1f, 0f, 0f)
        Matrix.rotateM(modelMatrix, 0, roll, 0f, 0f, 1f)

        // Contact shadow under tractor
        GLES20.glUniform1f(ls.uSpecPower, 0f)
        drawMesh(ls, tm.shadowQuad, modelMatrix)

        // Main tractor body with glossy paint specular
        GLES20.glUniform1f(ls.uSpecPower, 0.34f)
        drawMesh(ls, tm.body, modelMatrix)

        // Glowing vs unlit headlight lenses
        GLES20.glUniform1f(ls.uSpecPower, if (headlights) 1.0f else 0.3f)
        drawMesh(ls, if (headlights) tm.headlightLensesOn else tm.headlightLensesOff, modelMatrix)

        // Rotating rear wheels
        val rearZ = -sp.wheelbase * 0.44f
        val frontZ = sp.wheelbase * 0.56f
        GLES20.glUniform1f(ls.uSpecPower, 0.14f)
        for (side in listOf(-1f, 1f)) {
            Matrix.setIdentityM(wheelMatrix, 0)
            Matrix.translateM(wheelMatrix, 0, side * 0.84f, sp.rearWheelRadius, rearZ)
            Matrix.rotateM(wheelMatrix, 0, wheelRotDeg, 1f, 0f, 0f)
            val tmp = FloatArray(16)
            Matrix.multiplyMM(tmp, 0, modelMatrix, 0, wheelMatrix, 0)
            drawMesh(ls, tm.rearWheel, tmp)
        }
        // Rotating & steering front wheels!
        for (side in listOf(-1f, 1f)) {
            Matrix.setIdentityM(wheelMatrix, 0)
            Matrix.translateM(wheelMatrix, 0, side * 0.72f, sp.frontWheelRadius, frontZ)
            Matrix.rotateM(wheelMatrix, 0, -steerDeg, 0f, 1f, 0f)
            Matrix.rotateM(wheelMatrix, 0, wheelRotDeg * (sp.rearWheelRadius / sp.frontWheelRadius), 1f, 0f, 0f)
            val tmp = FloatArray(16)
            Matrix.multiplyMM(tmp, 0, modelMatrix, 0, wheelMatrix, 0)
            drawMesh(ls, tm.frontWheel, tmp)
        }

        // Rotating steering wheel in driver cab
        Matrix.setIdentityM(wheelMatrix, 0)
        val dashZ = frontZ - sp.hoodLength * 0.96f - 0.36f
        Matrix.translateM(wheelMatrix, 0, 0f, sp.rearWheelRadius * 0.92f + 0.72f, dashZ)
        Matrix.rotateM(wheelMatrix, 0, -52f, 1f, 0f, 0f)
        Matrix.rotateM(wheelMatrix, 0, -steerDeg * 2.5f, 0f, 1f, 0f)
        val swWorld = FloatArray(16)
        Matrix.multiplyMM(swWorld, 0, modelMatrix, 0, wheelMatrix, 0)
        drawMesh(ls, tm.steeringWheel, swWorld)

        // Optional rear cultivator plow
        if (showPlow) {
            Matrix.setIdentityM(wheelMatrix, 0)
            val plowY = if (plowDown) 0.02f else 0.56f
            Matrix.translateM(wheelMatrix, 0, 0f, plowY, rearZ - 1.05f)
            val pwWorld = FloatArray(16)
            Matrix.multiplyMM(pwWorld, 0, modelMatrix, 0, wheelMatrix, 0)
            GLES20.glUniform1f(ls.uSpecPower, 0.25f)
            drawMesh(ls, tm.plowAttachment, pwWorld)
        }
    }

    private fun drawTrolley(
        ls: LitShaderProgram,
        x: Float, y: Float, z: Float,
        yaw: Float, pitch: Float, roll: Float,
        wheelRotDeg: Float,
        cargo: com.example.game.data.CargoType,
    ) {
        val trm = trolleyMeshes ?: return
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, x, y, z)
        Matrix.rotateM(modelMatrix, 0, yaw, 0f, 1f, 0f)
        Matrix.rotateM(modelMatrix, 0, pitch, 1f, 0f, 0f)
        Matrix.rotateM(modelMatrix, 0, roll, 0f, 0f, 1f)

        GLES20.glUniform1f(ls.uSpecPower, 0f)
        drawMesh(ls, trm.shadowQuad, modelMatrix)

        GLES20.glUniform1f(ls.uSpecPower, 0.22f)
        drawMesh(ls, trm.chassis, modelMatrix)

        if (cargo != com.example.game.data.CargoType.EMPTY) {
            trm.cargoMeshes[cargo]?.let {
                GLES20.glUniform1f(ls.uSpecPower, 0.05f)
                drawMesh(ls, it, modelMatrix)
            }
        }

        // Trolley rotating wheels
        GLES20.glUniform1f(ls.uSpecPower, 0.14f)
        for (side in listOf(-1f, 1f)) {
            Matrix.setIdentityM(wheelMatrix, 0)
            Matrix.translateM(wheelMatrix, 0, side * 1.08f, 0.52f, -3.50f)
            Matrix.rotateM(wheelMatrix, 0, wheelRotDeg, 1f, 0f, 0f)
            val tmp = FloatArray(16)
            Matrix.multiplyMM(tmp, 0, modelMatrix, 0, wheelMatrix, 0)
            drawMesh(ls, trm.wheel, tmp)
        }
    }

    private fun drawTilledFarmCells(ls: LitShaderProgram, quad: GlMesh) {
        val n = WorldData.FARM_GRID_N
        val cellW = (WorldData.FARM_MAX_X - WorldData.FARM_MIN_X) / n
        val cellH = (WorldData.FARM_MAX_Z - WorldData.FARM_MIN_Z) / n
        GLES20.glUniform1f(ls.uSpecPower, 0f)
        for (iz in 0 until n) {
            for (ix in 0 until n) {
                if (simulation.farmTilled[iz * n + ix]) {
                    val cx = WorldData.FARM_MIN_X + (ix + 0.5f) * cellW
                    val cz = WorldData.FARM_MIN_Z + (iz + 0.5f) * cellH
                    val cy = WorldData.getTerrainHeight(cx, cz)
                    Matrix.setIdentityM(modelMatrix, 0)
                    Matrix.translateM(modelMatrix, 0, cx, cy, cz)
                    drawMesh(ls, quad, modelMatrix)
                }
            }
        }
    }

    private fun drawMesh(ls: LitShaderProgram, mesh: GlMesh, model: FloatArray) {
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, model, 0)
        GLES20.glUniformMatrix4fv(ls.uMvp, 1, false, mvpMatrix, 0)
        GLES20.glUniformMatrix4fv(ls.uModel, 1, false, model, 0)
        mesh.draw(ls.aPos, ls.aNorm, ls.aColor)
    }

    private fun drawParticles() {
        val ps = particleShader ?: return
        val pool = simulation.particles
        var count = 0
        val limit = minOf(pool.size, graphicsQuality.maxParticles)
        for (i in 0 until limit) {
            if (!pool.active[i]) continue
            val t = (1f - pool.life[i] / pool.maxLife[i]).coerceIn(0f, 1f)
            val base = count * 7
            partData[base] = pool.x[i]
            partData[base + 1] = pool.y[i]
            partData[base + 2] = pool.z[i]
            partData[base + 3] = pool.r[i]
            partData[base + 4] = pool.g[i]
            partData[base + 5] = pool.b[i]
            partData[base + 6] = pool.a[i] * t
            count++
        }
        if (count == 0) return
        partBuf.clear()
        partBuf.put(partData, 0, count * 7)
        partBuf.position(0)

        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, 0)
        GLES20.glUseProgram(ps.programId)
        GLES20.glUniformMatrix4fv(ps.uMvp, 1, false, vpMatrix, 0)
        GLES20.glEnableVertexAttribArray(ps.aPos)
        GLES20.glEnableVertexAttribArray(ps.aColor)
        partBuf.position(0)
        GLES20.glVertexAttribPointer(ps.aPos, 3, GLES20.GL_FLOAT, false, 7 * 4, partBuf)
        partBuf.position(3)
        GLES20.glVertexAttribPointer(ps.aColor, 4, GLES20.GL_FLOAT, false, 7 * 4, partBuf)
        GLES20.glDrawArrays(GLES20.GL_POINTS, 0, count)
        GLES20.glDisableVertexAttribArray(ps.aPos)
        GLES20.glDisableVertexAttribArray(ps.aColor)
    }

    private fun drawRainStreaks(dt: Float) {
        val ps = particleShader ?: return
        val count = minOf(graphicsQuality.rainCount, maxRainLines)
        val rf = simulation.rainFactor
        for (i in 0 until count) {
            rainDropY[i] -= dt * 26f
            rainDropX[i] -= dt * 2.4f
            if (rainDropY[i] < -1.5f) {
                rainDropY[i] = 16f + Random.nextFloat() * 4f
                rainDropX[i] = (Random.nextFloat() - 0.5f) * 34f
                rainDropZ[i] = (Random.nextFloat() - 0.5f) * 34f
            }
            val wx = simulation.tractorX + rainDropX[i]
            val wy = simulation.tractorY + rainDropY[i]
            val wz = simulation.tractorZ + rainDropZ[i]
            val b = i * 14
            rainData[b] = wx; rainData[b + 1] = wy; rainData[b + 2] = wz
            rainData[b + 3] = 0.72f; rainData[b + 4] = 0.84f; rainData[b + 5] = 0.96f; rainData[b + 6] = 0.50f * rf
            rainData[b + 7] = wx + 0.14f; rainData[b + 8] = wy - 1.25f; rainData[b + 9] = wz
            rainData[b + 10] = 0.72f; rainData[b + 11] = 0.84f; rainData[b + 12] = 0.96f; rainData[b + 13] = 0.10f * rf
        }
        rainBuf.clear()
        rainBuf.put(rainData, 0, count * 14)
        rainBuf.position(0)

        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, 0)
        GLES20.glUseProgram(ps.programId)
        GLES20.glUniformMatrix4fv(ps.uMvp, 1, false, vpMatrix, 0)
        GLES20.glEnableVertexAttribArray(ps.aPos)
        GLES20.glEnableVertexAttribArray(ps.aColor)
        rainBuf.position(0)
        GLES20.glVertexAttribPointer(ps.aPos, 3, GLES20.GL_FLOAT, false, 7 * 4, rainBuf)
        rainBuf.position(3)
        GLES20.glVertexAttribPointer(ps.aColor, 4, GLES20.GL_FLOAT, false, 7 * 4, rainBuf)
        GLES20.glDrawArrays(GLES20.GL_LINES, 0, count * 2)
        GLES20.glDisableVertexAttribArray(ps.aPos)
        GLES20.glDisableVertexAttribArray(ps.aColor)
    }

    private fun updateShowroomCamera(dt: Float) {
        val dist = if (showroomShowTrolley) 10.6f else 6.6f
        val rad = showroomYawOffset * GlMath.DEG2RAD
        val targetCamX = sin(rad) * dist
        val targetCamZ = cos(rad) * dist
        val targetCamY = if (showroomShowTrolley) 3.4f else 2.2f
        val t = (dt * 6f).coerceIn(0f, 1f)
        camX = GlMath.lerp(camX, targetCamX, t)
        camY = GlMath.lerp(camY, targetCamY, t)
        camZ = GlMath.lerp(camZ, targetCamZ, t)
        lookX = 0f; lookY = 1.25f; lookZ = if (showroomShowTrolley) -0.8f else 0.1f
        Matrix.setLookAtM(viewMatrix, 0, camX, camY, camZ, lookX, lookY, lookZ, 0f, 1f, 0f)
    }

    private fun updateGameplayCamera(dt: Float) {
        val fx = GlMath.sinDeg(simulation.tractorYawDeg)
        val fz = GlMath.cosDeg(simulation.tractorYawDeg)
        val rx = fz
        val rz = -fx
        val tx = simulation.tractorX
        val ty = simulation.tractorY
        val tz = simulation.tractorZ

        var dX = 0f; var dY = 0f; var dZ = 0f
        var lX = tx; var lY = ty + 1.5f; var lZ = tz

        when (cameraAngle) {
            CameraAngle.CHASE_WIDE -> {
                val extra = if (simulation.trolleyAttached) 2.2f else 0f
                dX = tx - fx * (8.6f + extra)
                dZ = tz - fz * (8.6f + extra)
                dY = ty + 4.0f + extra * 0.35f
                lX = tx + fx * 3.0f; lZ = tz + fz * 3.0f; lY = ty + 1.3f
            }
            CameraAngle.CHASE_CLOSE -> {
                dX = tx - fx * 5.8f
                dZ = tz - fz * 5.8f
                dY = ty + 2.8f
                lX = tx + fx * 3.8f; lZ = tz + fz * 3.8f; lY = ty + 1.4f
            }
            CameraAngle.HOOD -> {
                dX = tx + fx * 0.2f
                dZ = tz + fz * 0.2f
                dY = ty + 2.28f
                lX = tx + fx * 14f; lZ = tz + fz * 14f; lY = ty + 1.35f
            }
            CameraAngle.SIDE -> {
                dX = tx + rx * 6.0f - fx * 1.4f
                dZ = tz + rz * 6.0f - fz * 1.4f
                dY = ty + 2.1f
                lX = tx + fx * 0.5f; lZ = tz + fz * 0.5f; lY = ty + 1.1f
            }
            CameraAngle.TOP_DOWN -> {
                dX = tx - fx * 2.5f
                dZ = tz - fz * 2.5f
                dY = ty + 21.0f
                lX = tx + fx * 1.2f; lZ = tz + fz * 1.2f; lY = ty
            }
        }

        // Prevent camera dipping below terrain
        val minTerrainY = WorldData.getTerrainHeight(dX, dZ) + 1.1f
        if (dY < minTerrainY) dY = minTerrainY

        val followRate = if (cameraAngle == CameraAngle.HOOD) 24f else 6.8f
        val t = (dt * followRate).coerceIn(0f, 1f)
        camX = GlMath.lerp(camX, dX, t)
        camY = GlMath.lerp(camY, dY, t)
        camZ = GlMath.lerp(camZ, dZ, t)
        lookX = GlMath.lerp(lookX, lX, (dt * 12f).coerceIn(0f, 1f))
        lookY = GlMath.lerp(lookY, lY, (dt * 12f).coerceIn(0f, 1f))
        lookZ = GlMath.lerp(lookZ, lZ, (dt * 12f).coerceIn(0f, 1f))
        Matrix.setLookAtM(viewMatrix, 0, camX, camY, camZ, lookX, lookY, lookZ, 0f, 1f, 0f)
    }

    private fun computeDayNightLighting() {
        val h = simulation.timeOfDayHour
        val rf = simulation.rainFactor
        val sunElev = sin(((h - 6f) / 12f) * Math.PI.toFloat())
        val isNight = sunElev < -0.05f
        val isSunset = abs(sunElev) < 0.28f && !isNight

        val sx = cos(((h - 6f) / 12f) * Math.PI.toFloat()) * 0.75f
        val sy = if (isNight) 0.48f else sunElev.coerceAtLeast(0.14f)
        GlMath.normalize3(sunDir, sx, sy, 0.42f)

        when {
            isNight -> {
                setRgb(sunColor, 0.34f, 0.42f, 0.62f)
                setRgb(ambientSky, 0.14f, 0.20f, 0.36f)
                setRgb(ambientGround, 0.08f, 0.09f, 0.12f)
                setRgb(skyTop, 0.04f, 0.06f, 0.16f)
                setRgb(skyHorizon, 0.10f, 0.14f, 0.26f)
            }
            isSunset -> {
                setRgb(sunColor, 1.00f, 0.62f, 0.32f)
                setRgb(ambientSky, 0.56f, 0.46f, 0.52f)
                setRgb(ambientGround, 0.30f, 0.22f, 0.16f)
                setRgb(skyTop, 0.26f, 0.32f, 0.58f)
                setRgb(skyHorizon, 0.96f, 0.56f, 0.32f)
            }
            else -> {
                setRgb(sunColor, 1.00f, 0.95f, 0.84f)
                setRgb(ambientSky, 0.58f, 0.72f, 0.90f)
                setRgb(ambientGround, 0.32f, 0.30f, 0.20f)
                setRgb(skyTop, 0.24f, 0.56f, 0.92f)
                setRgb(skyHorizon, 0.78f, 0.88f, 0.96f)
            }
        }

        // Monsoon rain overcast darkening
        if (rf > 0.01f) {
            mixRgb(sunColor, 0.36f, 0.40f, 0.46f, rf * 0.78f)
            mixRgb(ambientSky, 0.34f, 0.39f, 0.45f, rf * 0.65f)
            mixRgb(skyTop, 0.24f, 0.28f, 0.34f, rf * 0.82f)
            mixRgb(skyHorizon, 0.44f, 0.49f, 0.54f, rf * 0.82f)
        }
        setRgb(fogColor, skyHorizon[0], skyHorizon[1], skyHorizon[2])
    }

    private fun setRgb(arr: FloatArray, r: Float, g: Float, b: Float) {
        arr[0] = r; arr[1] = g; arr[2] = b
    }

    private fun mixRgb(arr: FloatArray, r: Float, g: Float, b: Float, t: Float) {
        arr[0] = GlMath.lerp(arr[0], r, t)
        arr[1] = GlMath.lerp(arr[1], g, t)
        arr[2] = GlMath.lerp(arr[2], b, t)
    }

    fun release() {
        val onGlThread = Thread.currentThread().id == glThreadId
        val hasContext = onGlThread && EGL14.eglGetCurrentContext() != EGL14.EGL_NO_CONTEXT
        if (hasContext) {
            tractorMeshes?.release()
            trolleyMeshes?.release()
            worldMeshes?.release()
            litShader?.release()
            skyShader?.release()
            particleShader?.release()
        }
        tractorMeshes = null
        trolleyMeshes = null
        worldMeshes = null
        litShader = null
        skyShader = null
        particleShader = null
        glThreadId = -1L
    }
}
