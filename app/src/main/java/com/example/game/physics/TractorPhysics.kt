package com.example.game.physics

import com.example.game.data.CargoType
import com.example.game.data.GameMode
import com.example.game.data.MissionSpec
import com.example.game.data.TRACTOR_CATALOG
import com.example.game.data.TimePreset
import com.example.game.data.TractorSpec
import com.example.game.data.WeatherType
import com.example.game.gl.GlMath
import com.example.game.gl.SurfaceType
import com.example.game.gl.WorldData
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

data class ControlInput(
    @Volatile var steering: Float = 0f,     // -1 (left) to +1 (right)
    @Volatile var throttle: Float = 0f,     // 0..1
    @Volatile var brake: Float = 0f,        // 0..1
    @Volatile var hornPressed: Boolean = false,
)

enum class SessionPhase {
    ACTIVE,
    PAUSED,
    COMPLETED,
    FAILED,
}

data class HudSnapshot(
    val speedKmh: Int = 0,
    val rpmNormalized: Float = 0.2f,
    val gear: Int = 1, // -1 = R, 0 = N, 1..5
    val steeringDeg: Float = 0f,
    val trolleyAttached: Boolean = false,
    val canHitchTrolley: Boolean = false,
    val plowLowered: Boolean = false,
    val headlightsOn: Boolean = false,
    val timeOfDayHour: Float = 10f,
    val weatherRainFactor: Float = 0f,
    val surfaceName: String = "Asphalt Road",
    val targetDistanceM: Int = 0,
    val farmPercent: Float = 0f,
    val farmGoalPercent: Float = 0f,
    val timeRemainingSec: Int = 0,
    val phase: SessionPhase = SessionPhase.ACTIVE,
    val missionTitle: String = "",
    val missionHint: String = "",
    val cargoName: String = "",
    val earnedStars: Int = 0,
    val earnedCoins: Int = 0,
    val freeDriveBonusToast: String? = null,
    // World coordinates for mini-radar compass
    val tractorX: Float = 0f,
    val tractorZ: Float = 0f,
    val tractorYawDeg: Float = 0f,
    val trolleyX: Float = 0f,
    val trolleyZ: Float = 0f,
    val targetX: Float = 0f,
    val targetZ: Float = 0f,
    val hasTarget: Boolean = false,
    val isNight: Boolean = false,
    val isRaining: Boolean = false,
)

class ParticlePool(private val capacity: Int) {
    val active = BooleanArray(capacity)
    val x = FloatArray(capacity)
    val y = FloatArray(capacity)
    val z = FloatArray(capacity)
    val vx = FloatArray(capacity)
    val vy = FloatArray(capacity)
    val vz = FloatArray(capacity)
    val life = FloatArray(capacity)
    val maxLife = FloatArray(capacity)
    val r = FloatArray(capacity)
    val g = FloatArray(capacity)
    val b = FloatArray(capacity)
    val a = FloatArray(capacity)
    private var cursor = 0

    fun spawn(
        px: Float, py: Float, pz: Float,
        pvx: Float, pvy: Float, pvz: Float,
        duration: Float,
        cr: Float, cg: Float, cb: Float, ca: Float,
    ) {
        val i = cursor
        cursor = (cursor + 1) % capacity
        active[i] = true
        x[i] = px; y[i] = py; z[i] = pz
        vx[i] = pvx; vy[i] = pvy; vz[i] = pvz
        life[i] = 0f; maxLife[i] = duration
        r[i] = cr; g[i] = cg; b[i] = cb; a[i] = ca
    }

    fun update(dt: Float) {
        for (i in 0 until capacity) {
            if (!active[i]) continue
            life[i] += dt
            if (life[i] >= maxLife[i]) {
                active[i] = false
                continue
            }
            x[i] += vx[i] * dt
            y[i] += vy[i] * dt
            z[i] += vz[i] * dt
            vy[i] -= 1.8f * dt * (if (r[i] < 0.25f && g[i] < 0.25f) -0.9f else 1f) // smoke rises, dust falls
        }
    }

    fun clear() {
        active.fill(false)
    }

    val size: Int get() = capacity
}

class TractorSimulation {
    var spec: TractorSpec = TRACTOR_CATALOG[0]
    var mode: GameMode = GameMode.FREE_DRIVE
    var activeMission: MissionSpec? = null
    var phase: SessionPhase = SessionPhase.ACTIVE

    // Tractor physical state
    var tractorX = 0f
    var tractorY = 0f
    var tractorZ = 0f
    var tractorYawDeg = 180f // 0 = +Z, 180 = -Z
    var tractorPitchDeg = 0f
    var tractorRollDeg = 0f
    var suspensionPitch = 0f
    var speedMs = 0f
    var wheelAngleRad = 0f
    var steerVisualDeg = 0f
    var gear = 1 // -1 = R, 0 = N, 1..5
    var rpm = 0.20f
    var headlightsOn = false
    var plowLowered = false

    // Articulated trolley state
    var trolleyPresent = true
    var trolleyAttached = false
    var trolleyX = 12f
    var trolleyY = 0f
    var trolleyZ = 10f
    var trolleyYawDeg = 180f
    var trolleyPitchDeg = 0f
    var trolleyRollDeg = 0f
    var trolleyWheelAngleRad = 0f
    var cargoType: CargoType = CargoType.EMPTY

    // World environment state
    var timePreset: TimePreset = TimePreset.DYNAMIC
    var weatherPreset: WeatherType = WeatherType.CLEAR
    var timeOfDayHour = 10.5f
    var rainFactor = 0f
    private var weatherClock = 0f

    // Farming grid state (12x12)
    val farmTilled = BooleanArray(WorldData.FARM_GRID_N * WorldData.FARM_GRID_N)
    var farmTilledCount = 0
    val farmPercent: Float get() = (farmTilledCount.toFloat() / farmTilled.size) * 100f

    // Mission tracking
    var targetX = 0f
    var targetZ = -68f
    var targetRadius = 8.5f
    var hasTarget = false
    var timeRemaining = 120f
    var missionStartTime = 120f
    var earnedStars = 0
    var earnedCoins = 0
    var freeDriveCoinsAccum = 0f
    var currentSurface: SurfaceType = SurfaceType.ASPHALT_ROAD

    // Sound event flags consumed by audio thread
    @Volatile var pendingShiftSound = false
    @Volatile var pendingHitchSound = false
    @Volatile var pendingCompleteSound = false

    // Bonus toast message
    private var toastText: String? = null
    private var toastTimer = 0f
    private val discoveredLandmarks = mutableSetOf<String>()

    // Particles (exhaust smoke, dust, mud splash)
    val particles = ParticlePool(220)
    private var exhaustTimer = 0f
    private var dustTimer = 0f
    private val tmpNormal = FloatArray(3)
    private val tmpTrolleyNormal = FloatArray(3)

    // Callback fired once on mission completion or free-drive coin pickup
    var onMissionFinished: ((missionId: Int?, stars: Int, coins: Int, timeSec: Int) -> Unit)? = null
    var onBonusCoins: ((Int) -> Unit)? = null

    fun startSession(
        tractorSpec: TractorSpec,
        gameMode: GameMode,
        mission: MissionSpec?,
        initialTimePreset: TimePreset,
        initialWeather: WeatherType,
    ) {
        spec = tractorSpec
        mode = gameMode
        activeMission = mission
        phase = SessionPhase.ACTIVE
        timePreset = initialTimePreset
        weatherPreset = mission?.weather ?: initialWeather
        farmTilled.fill(false)
        farmTilledCount = 0
        particles.clear()
        discoveredLandmarks.clear()
        earnedStars = 0
        earnedCoins = 0
        freeDriveCoinsAccum = 0f
        toastText = null
        toastTimer = 0f
        speedMs = 0f
        gear = 1
        rpm = 0.22f
        steerVisualDeg = 0f
        suspensionPitch = 0f
        plowLowered = (gameMode == GameMode.FARMING)

        if (mission != null) {
            tractorX = mission.tractorStartX
            tractorZ = mission.tractorStartZ
            tractorYawDeg = mission.tractorStartYaw
            trolleyPresent = true
            trolleyAttached = mission.startTrolleyAttached
            cargoType = mission.cargo
            if (trolleyAttached) {
                syncAttachedTrolleyPosition(snapYaw = true)
            } else {
                trolleyX = mission.trolleyStartX
                trolleyZ = mission.trolleyStartZ
                trolleyYawDeg = tractorYawDeg
            }
            targetX = mission.targetX
            targetZ = mission.targetZ
            targetRadius = mission.targetRadius
            hasTarget = true
            timeRemaining = mission.timeLimitSec.toFloat()
            missionStartTime = timeRemaining
            timeOfDayHour = mission.startHour
            headlightsOn = timeOfDayHour >= 18.2f || timeOfDayHour < 6.0f
            rainFactor = when (mission.weather) {
                WeatherType.RAIN -> 1f
                WeatherType.CLOUDY -> 0.2f
                else -> 0f
            }
        } else {
            // Mode-specific sandbox setups
            timeOfDayHour = initialTimePreset.fixedHour ?: 10.5f
            headlightsOn = timeOfDayHour >= 18.2f || timeOfDayHour < 6.0f
            rainFactor = if (initialWeather == WeatherType.RAIN) 1f else if (initialWeather == WeatherType.CLOUDY) 0.15f else 0f
            when (gameMode) {
                GameMode.FREE_DRIVE -> {
                    tractorX = 0f; tractorZ = 8f; tractorYawDeg = 180f
                    trolleyPresent = true; trolleyAttached = false
                    trolleyX = 11f; trolleyZ = 8f; trolleyYawDeg = 180f
                    cargoType = CargoType.EMPTY
                    hasTarget = false
                }
                GameMode.FARMING -> {
                    tractorX = -46f; tractorZ = 22f; tractorYawDeg = 0f
                    trolleyPresent = true; trolleyAttached = false
                    trolleyX = -24f; trolleyZ = 28f; trolleyYawDeg = 0f
                    cargoType = CargoType.EMPTY
                    targetX = -51f; targetZ = 42f; targetRadius = 18f
                    hasTarget = true
                    timeRemaining = 240f; missionStartTime = 240f
                }
                GameMode.TROLLEY -> {
                    tractorX = 0f; tractorZ = 4f; tractorYawDeg = 90f
                    trolleyPresent = true; trolleyAttached = false
                    trolleyX = 13f; trolleyZ = 4f; trolleyYawDeg = 90f
                    cargoType = CargoType.EMPTY
                    targetX = -52f; targetZ = 22f; targetRadius = 9f
                    hasTarget = true
                    timeRemaining = 160f; missionStartTime = 160f
                }
                GameMode.CARGO -> {
                    tractorX = -46f; tractorZ = 22f; tractorYawDeg = 155f
                    trolleyPresent = true; trolleyAttached = true
                    cargoType = CargoType.WHEAT
                    syncAttachedTrolleyPosition(snapYaw = true)
                    targetX = 0f; targetZ = -68f; targetRadius = 9.5f
                    hasTarget = true
                    timeRemaining = 140f; missionStartTime = 140f
                }
                GameMode.MISSIONS -> {
                    tractorX = 0f; tractorZ = 0f; tractorYawDeg = 180f
                    trolleyPresent = true; trolleyAttached = false
                    hasTarget = false
                }
            }
        }
        updateHeightsAndNormals()
    }

    fun shiftGearUp() {
        val next = (gear + 1).coerceAtMost(5)
        if (next != gear) {
            gear = next
            pendingShiftSound = true
        }
    }

    fun shiftGearDown() {
        val next = (gear - 1).coerceAtLeast(-1)
        if (next != gear) {
            gear = next
            pendingShiftSound = true
        }
    }

    fun setGearDirect(newGear: Int) {
        val g = newGear.coerceIn(-1, 5)
        if (g != gear) {
            gear = g
            pendingShiftSound = true
        }
    }

    fun toggleHeadlights() {
        headlightsOn = !headlightsOn
    }

    fun togglePlow() {
        plowLowered = !plowLowered
        pendingHitchSound = true
    }

    fun cycleWeather() {
        weatherPreset = when (weatherPreset) {
            WeatherType.CLEAR -> WeatherType.CLOUDY
            WeatherType.CLOUDY -> WeatherType.RAIN
            WeatherType.RAIN -> WeatherType.CLEAR
            WeatherType.DYNAMIC -> WeatherType.RAIN
        }
    }

    fun cycleTimePreset() {
        timePreset = when (timePreset) {
            TimePreset.MORNING -> TimePreset.NOON
            TimePreset.NOON -> TimePreset.SUNSET
            TimePreset.SUNSET -> TimePreset.NIGHT
            TimePreset.NIGHT -> TimePreset.MORNING
            TimePreset.DYNAMIC -> TimePreset.SUNSET
        }
        timePreset.fixedHour?.let {
            timeOfDayHour = it
            headlightsOn = it >= 18.0f || it < 6.0f
        }
    }

    fun isInHitchRange(): Boolean {
        if (!trolleyPresent || trolleyAttached) return false
        val hx = getTractorHitchX()
        val hz = getTractorHitchZ()
        return GlMath.dist2D(hx, hz, trolleyX, trolleyZ) < 6.0f
    }

    fun toggleTrolleyHitch(): Boolean {
        if (!trolleyPresent) return false
        if (trolleyAttached) {
            trolleyAttached = false
            pendingHitchSound = true
            showToast("Trolley Detached")
            return true
        } else if (isInHitchRange()) {
            trolleyAttached = true
            syncAttachedTrolleyPosition(snapYaw = false)
            pendingHitchSound = true
            showToast("Trolley Attached!")
            return true
        }
        return false
    }

    private fun getTractorHitchX(): Float {
        val backOffset = -spec.wheelbase * 0.44f - 0.72f
        return tractorX + GlMath.sinDeg(tractorYawDeg) * backOffset
    }

    private fun getTractorHitchZ(): Float {
        val backOffset = -spec.wheelbase * 0.44f - 0.72f
        return tractorZ + GlMath.cosDeg(tractorYawDeg) * backOffset
    }

    private fun syncAttachedTrolleyPosition(snapYaw: Boolean) {
        trolleyX = getTractorHitchX()
        trolleyZ = getTractorHitchZ()
        if (snapYaw) trolleyYawDeg = tractorYawDeg
    }

    private fun showToast(msg: String) {
        toastText = msg
        toastTimer = 2.6f
    }

    fun step(dtRaw: Float, input: ControlInput) {
        val dt = dtRaw.coerceIn(0.001f, 0.05f)
        if (toastTimer > 0f) {
            toastTimer -= dt
            if (toastTimer <= 0f) toastText = null
        }

        // Day/night & weather progression
        if (phase != SessionPhase.PAUSED) {
            if (timePreset == TimePreset.DYNAMIC) {
                timeOfDayHour = (timeOfDayHour + dt * 0.065f) % 24f
            } else {
                timePreset.fixedHour?.let { timeOfDayHour = it }
            }
            weatherClock += dt
            val targetRain = when (weatherPreset) {
                WeatherType.CLEAR -> 0f
                WeatherType.CLOUDY -> 0.12f
                WeatherType.RAIN -> 1.0f
                WeatherType.DYNAMIC -> {
                    val wave = sin(weatherClock * 0.045f)
                    GlMath.smoothstep(0.25f, 0.75f, wave)
                }
            }
            rainFactor = GlMath.lerp(rainFactor, targetRain, dt * 0.8f)
        }

        if (phase != SessionPhase.ACTIVE) {
            rpm = GlMath.lerp(rpm, 0.18f, dt * 2f)
            particles.update(dt)
            return
        }

        // Compute surface, mass & slope
        currentSurface = WorldData.getSurfaceType(tractorX, tractorZ)
        val rainSlip = rainFactor * (if (currentSurface == SurfaceType.ASPHALT_ROAD) 0.10f else 0.28f)
        val effectiveGrip = (currentSurface.grip - rainSlip).coerceAtLeast(0.35f) * spec.mudGrip
        val surfaceDrag = currentSurface.drag + rainFactor * 0.06f

        val cargoMass = if (trolleyAttached) cargoType.massKg else 0f
        val tractorMass = 2150f + (if (trolleyAttached) 650f else 0f)
        val totalMassFactor = 2150f / (tractorMass + cargoMass * 0.55f)

        // Gear speed ceiling & torque multiplier
        val maxMs = spec.maxSpeedKmh / 3.6f
        val (gearMaxSpeed, gearTorque) = when (gear) {
            -1 -> (-maxMs * 0.34f) to (1.55f * spec.torqueFactor)
            0 -> 0f to 0f
            1 -> (maxMs * 0.26f) to (1.95f * spec.torqueFactor)
            2 -> (maxMs * 0.44f) to (1.50f * spec.torqueFactor)
            3 -> (maxMs * 0.64f) to (1.15f * spec.torqueFactor)
            4 -> (maxMs * 0.84f) to (0.90f * spec.torqueFactor)
            else -> maxMs to (0.72f * spec.torqueFactor)
        }

        val forwardX = GlMath.sinDeg(tractorYawDeg)
        val forwardZ = GlMath.cosDeg(tractorYawDeg)
        val hAhead = WorldData.getTerrainHeight(tractorX + forwardX * 1.4f, tractorZ + forwardZ * 1.4f)
        val hBehind = WorldData.getTerrainHeight(tractorX - forwardX * 1.4f, tractorZ - forwardZ * 1.4f)
        val slopeSin = GlMath.clamp((hAhead - hBehind) / 2.8f, -0.45f, 0.45f)

        // Driving forces
        val throttle = input.throttle.coerceIn(0f, 1f)
        val brake = input.brake.coerceIn(0f, 1f)
        var accel = 0f

        if (gear > 0 && throttle > 0.01f) {
            val speedRatio = (speedMs / gearMaxSpeed.coerceAtLeast(0.5f)).coerceIn(0f, 1.3f)
            val pull = (1.12f - speedRatio * 0.82f).coerceAtLeast(0f)
            accel += throttle * 5.8f * gearTorque * totalMassFactor * effectiveGrip.coerceAtMost(1.1f) * pull
        } else if (gear == -1 && throttle > 0.01f) {
            val speedRatio = (speedMs / gearMaxSpeed.coerceAtMost(-0.5f)).coerceIn(0f, 1.3f)
            val pull = (1.05f - speedRatio * 0.80f).coerceAtLeast(0f)
            accel -= throttle * 4.5f * gearTorque * totalMassFactor * effectiveGrip.coerceAtMost(1.05f) * pull
        }

        // Slope gravity component
        accel -= slopeSin * 9.2f
        // Plow drag when lowered inside field
        if (plowLowered) {
            accel -= (if (WorldData.isInsideFarmPlot(tractorX, tractorZ)) 2.1f else 1.2f) * speedMs.coerceIn(-2f, 2f) * 0.45f
        }
        // Rolling resistance & mud drag
        accel -= speedMs * (surfaceDrag * 2.1f + 0.14f)

        // Brake pedal
        if (brake > 0.01f) {
            val brakeDecel = brake * 10.5f * spec.brakeStrength
            if (abs(speedMs) <= brakeDecel * dt) {
                speedMs = 0f
                accel = 0f
            } else {
                accel += if (speedMs > 0f) -brakeDecel else brakeDecel
            }
        }

        speedMs += accel * dt
        // Gentle speed clamps
        if (gear > 0 && speedMs > maxMs) speedMs = GlMath.lerp(speedMs, maxMs, dt * 3f)
        if (gear == -1 && speedMs < -maxMs * 0.38f) speedMs = -maxMs * 0.38f
        if (abs(speedMs) < 0.08f && throttle < 0.05f && abs(slopeSin) < 0.06f) speedMs = 0f

        // Suspension pitch reaction (nose lifts slightly on throttle, dips on brake)
        val targetSuspPitch = GlMath.clamp(-accel * 0.45f, -3.5f, 3.5f)
        suspensionPitch = GlMath.lerp(suspensionPitch, targetSuspPitch, dt * 6f)

        // Engine RPM simulation
        val targetRpm = when {
            gear == 0 -> 0.18f + throttle * 0.72f
            else -> {
                val loadRatio = if (gearMaxSpeed != 0f) abs(speedMs / gearMaxSpeed).coerceIn(0f, 1.2f) else 0f
                (0.20f + loadRatio * 0.62f + throttle * 0.24f).coerceIn(0.18f, 1.0f)
            }
        }
        rpm = GlMath.lerp(rpm, targetRpm, dt * 5.2f)

        // Ackermann-style steering (positive input = turn right = decrease yaw in Y-up +Z forward!)
        val steerInput = input.steering.coerceIn(-1f, 1f)
        steerVisualDeg = GlMath.lerp(steerVisualDeg, steerInput * 32f, dt * 8f)
        val turnAuthority = (abs(speedMs) / 2.2f).coerceIn(0f, 1f) *
            (if (speedMs >= -0.05f) 1f else -1f)
        val speedDamp = (1.0f - (abs(speedMs) / 24f) * 0.38f).coerceAtLeast(0.55f)
        val yawRate = -steerInput * 66f * turnAuthority * speedDamp * (if (trolleyAttached) 0.88f else 1.0f)
        tractorYawDeg = GlMath.wrapAngleDeg(tractorYawDeg + yawRate * dt)

        // Integrate position
        val newFx = GlMath.sinDeg(tractorYawDeg)
        val newFz = GlMath.cosDeg(tractorYawDeg)
        var nx = tractorX + newFx * speedMs * dt
        var nz = tractorZ + newFz * speedMs * dt

        // World boundary clamp
        val bound = WorldData.HALF_SIZE - 10f
        if (nx < -bound || nx > bound) { nx = nx.coerceIn(-bound, bound); speedMs *= 0.4f }
        if (nz < -bound || nz > bound) { nz = nz.coerceIn(-bound, bound); speedMs *= 0.4f }

        // Solid obstacle collision slide
        val tractorRadius = 1.65f
        for (col in WorldData.COLLIDERS) {
            val dx = nx - col.x
            val dz = nz - col.z
            val minDist = tractorRadius + col.radius
            val d2 = dx * dx + dz * dz
            if (d2 < minDist * minDist && d2 > 0.0001f) {
                val d = sqrt(d2)
                val push = minDist - d
                nx += (dx / d) * push
                nz += (dz / d) * push
                speedMs *= 0.62f
            }
        }

        tractorX = nx
        tractorZ = nz
        wheelAngleRad += (speedMs / spec.rearWheelRadius) * dt

        // Articulated trolley kinematics
        if (trolleyAttached) {
            val hitchX = getTractorHitchX()
            val hitchZ = getTractorHitchZ()
            val dx = hitchX - trolleyX
            val dz = hitchZ - trolleyZ
            // Trolley rear axle tracks toward hitch point
            trolleyX = hitchX
            trolleyZ = hitchZ
            if (abs(speedMs) > 0.08f) {
                val wheelBaseTrolley = 3.4f
                val tFx = GlMath.sinDeg(trolleyYawDeg)
                val tFz = GlMath.cosDeg(trolleyYawDeg)
                val rearX = hitchX - tFx * wheelBaseTrolley
                val rearZ = hitchZ - tFz * wheelBaseTrolley
                // Blend articulated yaw smoothly
                val moveDirYaw = (atan2(hitchX - rearX, hitchZ - rearZ) * GlMath.RAD2DEG)
                val relDiff = GlMath.wrapAngleDeg(tractorYawDeg - trolleyYawDeg)
                val turnTrolley = if (speedMs >= 0f) {
                    relDiff * (speedMs * dt / wheelBaseTrolley) * 1.15f
                } else {
                    // Realistic reverse steering feel with gentle stabilization so players can actually back up cleanly!
                    -relDiff * (abs(speedMs) * dt / wheelBaseTrolley) * 0.52f
                }
                trolleyYawDeg = GlMath.wrapAngleDeg(trolleyYawDeg + turnTrolley)
                // Clamp jackknife angle
                val clampedRel = GlMath.wrapAngleDeg(trolleyYawDeg - tractorYawDeg).coerceIn(-68f, 68f)
                trolleyYawDeg = GlMath.wrapAngleDeg(tractorYawDeg + clampedRel)
                trolleyWheelAngleRad += (speedMs / 0.52f) * dt
                if (moveDirYaw.isNaN() || dx.isNaN() || dz.isNaN()) trolleyYawDeg = tractorYawDeg
            }
        }

        updateHeightsAndNormals()

        // Interactive farming tilling grid!
        if (plowLowered && abs(speedMs) > 0.45f) {
            val plowX = tractorX - newFx * 2.1f
            val plowZ = tractorZ - newFz * 2.1f
            if (WorldData.isInsideFarmPlot(plowX, plowZ)) {
                markFarmCells(plowX, plowZ)
            }
        }

        // Particles: exhaust smoke & tire dust/mud sprays
        emitParticles(dt, newFx, newFz)
        particles.update(dt)

        // Objectives, free-drive discoveries & countdown timer
        checkObjectives(dt)
    }

    private fun updateHeightsAndNormals() {
        tractorY = WorldData.getTerrainHeight(tractorX, tractorZ)
        WorldData.getTerrainNormal(tractorX, tractorZ, tmpNormal)
        val fx = GlMath.sinDeg(tractorYawDeg)
        val fz = GlMath.cosDeg(tractorYawDeg)
        val rx = fz
        val rz = -fx
        val slopePitch = -(tmpNormal[0] * fx + tmpNormal[2] * fz) * 52f
        val slopeRoll = (tmpNormal[0] * rx + tmpNormal[2] * rz) * 52f
        tractorPitchDeg = GlMath.lerp(tractorPitchDeg, slopePitch, 0.28f)
        tractorRollDeg = GlMath.lerp(tractorRollDeg, slopeRoll, 0.28f)

        trolleyY = WorldData.getTerrainHeight(trolleyX, trolleyZ)
        WorldData.getTerrainNormal(trolleyX, trolleyZ, tmpTrolleyNormal)
        val tfx = GlMath.sinDeg(trolleyYawDeg)
        val tfz = GlMath.cosDeg(trolleyYawDeg)
        trolleyPitchDeg = GlMath.lerp(trolleyPitchDeg, -(tmpTrolleyNormal[0] * tfx + tmpTrolleyNormal[2] * tfz) * 48f, 0.25f)
        trolleyRollDeg = GlMath.lerp(trolleyRollDeg, (tmpTrolleyNormal[0] * tfz - tmpTrolleyNormal[2] * tfx) * 48f, 0.25f)
    }

    private fun markFarmCells(px: Float, pz: Float) {
        val n = WorldData.FARM_GRID_N
        val cellW = (WorldData.FARM_MAX_X - WorldData.FARM_MIN_X) / n
        val cellH = (WorldData.FARM_MAX_Z - WorldData.FARM_MIN_Z) / n
        val gx = ((px - WorldData.FARM_MIN_X) / cellW).toInt()
        val gz = ((pz - WorldData.FARM_MIN_Z) / cellH).toInt()
        for (ox in 0..0) {
            for (oz in 0..0) {
                val ix = gx + ox; val iz = gz + oz
                if (ix in 0 until n && iz in 0 until n) {
                    val idx = iz * n + ix
                    if (!farmTilled[idx]) {
                        farmTilled[idx] = true
                        farmTilledCount++
                    }
                }
            }
        }
    }

    private fun emitParticles(dt: Float, fx: Float, fz: Float) {
        // Exhaust diesel smoke puff
        val exRate = 0.22f - rpm * 0.14f
        exhaustTimer += dt
        if (exhaustTimer >= exRate) {
            exhaustTimer = 0f
            val side = spec.exhaustSide * (spec.hoodWidth * 0.52f)
            val rx = fz; val rz = -fx
            val exX = tractorX + fx * 0.55f + rx * side
            val exZ = tractorZ + fz * 0.55f + rz * side
            val exY = tractorY + 2.52f
            val darkness = if (rpm > 0.65f) 0.18f else 0.34f
            particles.spawn(
                exX, exY, exZ,
                (Math.random().toFloat() - 0.5f) * 0.4f - fx * speedMs * 0.15f,
                1.4f + rpm * 1.1f,
                (Math.random().toFloat() - 0.5f) * 0.4f - fz * speedMs * 0.15f,
                0.75f + rpm * 0.45f,
                darkness, darkness, darkness, 0.52f,
            )
        }

        // Tire dust / mud splashes when moving fast or plowing
        if (abs(speedMs) > 1.8f || (plowLowered && abs(speedMs) > 0.7f)) {
            dustTimer += dt
            val dRate = if (currentSurface == SurfaceType.MUD_PIT || rainFactor > 0.4f) 0.055f else 0.085f
            if (dustTimer >= dRate) {
                dustTimer = 0f
                val rx = fz; val rz = -fx
                val side = if (Math.random() > 0.5) 0.85f else -0.85f
                val back = -1.25f
                val px = tractorX + fx * back + rx * side
                val pz = tractorZ + fz * back + rz * side
                val sr = currentSurface.dustR * (1f - rainFactor * 0.35f)
                val sg = currentSurface.dustG * (1f - rainFactor * 0.35f)
                val sb = currentSurface.dustB * (1f - rainFactor * 0.35f)
                particles.spawn(
                    px, tractorY + 0.25f, pz,
                    (Math.random().toFloat() - 0.5f) * 1.4f,
                    0.9f + Math.random().toFloat() * 1.1f,
                    (Math.random().toFloat() - 0.5f) * 1.4f,
                    0.55f,
                    sr, sg, sb, 0.65f,
                )
            }
        }
    }

    private fun checkObjectives(dt: Float) {
        val mission = activeMission
        if (mission != null) {
            timeRemaining -= dt
            if (timeRemaining <= 0f) {
                timeRemaining = 0f
                phase = SessionPhase.FAILED
                onMissionFinished?.invoke(mission.id, 0, 0, 0)
                return
            }

            val goalComplete = when {
                mission.mode == GameMode.FARMING -> farmPercent >= mission.farmGoalPercent
                mission.requiresHitchFirst && !trolleyAttached -> false
                else -> GlMath.dist2D(tractorX, tractorZ, targetX, targetZ) <= targetRadius
            }
            if (goalComplete) {
                val timeRatio = (timeRemaining / missionStartTime).coerceIn(0f, 1f)
                earnedStars = when {
                    timeRatio >= 0.42f -> 3
                    timeRatio >= 0.18f -> 2
                    else -> 1
                }
                earnedCoins = mission.rewardCoins + (earnedStars * 120)
                phase = SessionPhase.COMPLETED
                pendingCompleteSound = true
                val elapsed = (missionStartTime - timeRemaining).toInt()
                onMissionFinished?.invoke(mission.id, earnedStars, earnedCoins, elapsed)
            }
        } else {
            // Sandbox modes
            when (mode) {
                GameMode.FREE_DRIVE -> {
                    // Reward player for discovering village landmarks!
                    for (lm in WorldData.LANDMARKS) {
                        if (lm.name !in discoveredLandmarks && GlMath.dist2D(tractorX, tractorZ, lm.x, lm.z) < 12f) {
                            discoveredLandmarks.add(lm.name)
                            val reward = 100
                            showToast("${lm.name}! +$reward Coins")
                            onBonusCoins?.invoke(reward)
                            pendingCompleteSound = true
                        }
                    }
                    // Distance driving coin trickle
                    freeDriveCoinsAccum += abs(speedMs) * dt * 0.6f
                    if (freeDriveCoinsAccum >= 25f) {
                        freeDriveCoinsAccum -= 25f
                        onBonusCoins?.invoke(25)
                    }
                }
                GameMode.FARMING -> {
                    if (farmPercent >= 50f) {
                        earnedStars = 3; earnedCoins = 750
                        phase = SessionPhase.COMPLETED
                        pendingCompleteSound = true
                        onMissionFinished?.invoke(null, 3, 750, (missionStartTime - timeRemaining).toInt())
                    }
                }
                GameMode.TROLLEY -> {
                    if (trolleyAttached && GlMath.dist2D(tractorX, tractorZ, targetX, targetZ) <= targetRadius) {
                        earnedStars = 3; earnedCoins = 600
                        phase = SessionPhase.COMPLETED
                        pendingCompleteSound = true
                        onMissionFinished?.invoke(null, 3, 600, (missionStartTime - timeRemaining).toInt())
                    }
                }
                GameMode.CARGO -> {
                    if (GlMath.dist2D(tractorX, tractorZ, targetX, targetZ) <= targetRadius) {
                        earnedStars = 3; earnedCoins = 850
                        phase = SessionPhase.COMPLETED
                        pendingCompleteSound = true
                        onMissionFinished?.invoke(null, 3, 850, (missionStartTime - timeRemaining).toInt())
                    }
                }
                GameMode.MISSIONS -> {}
            }
        }
    }

    fun getHudSnapshot(): HudSnapshot {
        val m = activeMission
        val dist = if (hasTarget) {
            if (m?.requiresHitchFirst == true && !trolleyAttached) {
                GlMath.dist2D(tractorX, tractorZ, trolleyX, trolleyZ).toInt()
            } else {
                GlMath.dist2D(tractorX, tractorZ, targetX, targetZ).toInt()
            }
        } else 0

        val hint = when {
            m != null && m.requiresHitchFirst && !trolleyAttached -> "Reverse to Trolley & tap HITCH"
            m != null && m.mode == GameMode.FARMING -> "Lower Plow & till ${m.farmGoalPercent.toInt()}% of farm"
            mode == GameMode.FARMING && !plowLowered -> "Tap PLOW DOWN inside field"
            mode == GameMode.TROLLEY && !trolleyAttached -> "Drive close to Trolley & tap HITCH"
            hasTarget -> "Follow golden beacon (${dist}m)"
            else -> "Explore village — hit landmarks for coins!"
        }

        val surfLabel = when (currentSurface) {
            SurfaceType.ASPHALT_ROAD -> "Village Road"
            SurfaceType.DIRT_ROAD -> "Dirt Track"
            SurfaceType.VILLAGE_PLAZA -> "Panchayat Chowk"
            SurfaceType.MUD_PIT -> "Deep Mud!"
            SurfaceType.FARM_FIELD -> "Farm Field"
            SurfaceType.SAND_QUARRY -> "Sand Quarry"
            SurfaceType.WATER_SHALLOW -> "Canal Splash!"
            SurfaceType.GRASS -> "Meadow"
        }

        return HudSnapshot(
            speedKmh = (abs(speedMs) * 3.6f).toInt(),
            rpmNormalized = rpm,
            gear = gear,
            steeringDeg = steerVisualDeg,
            trolleyAttached = trolleyAttached,
            canHitchTrolley = isInHitchRange(),
            plowLowered = plowLowered,
            headlightsOn = headlightsOn,
            timeOfDayHour = timeOfDayHour,
            weatherRainFactor = rainFactor,
            surfaceName = surfLabel,
            targetDistanceM = dist,
            farmPercent = farmPercent,
            farmGoalPercent = m?.farmGoalPercent ?: if (mode == GameMode.FARMING) 50f else 0f,
            timeRemainingSec = timeRemaining.toInt(),
            phase = phase,
            missionTitle = m?.title ?: mode.title,
            missionHint = hint,
            cargoName = if (trolleyAttached) cargoType.displayName else "No Trolley",
            earnedStars = earnedStars,
            earnedCoins = earnedCoins,
            freeDriveBonusToast = toastText,
            tractorX = tractorX,
            tractorZ = tractorZ,
            tractorYawDeg = tractorYawDeg,
            trolleyX = trolleyX,
            trolleyZ = trolleyZ,
            targetX = if (m?.requiresHitchFirst == true && !trolleyAttached) trolleyX else targetX,
            targetZ = if (m?.requiresHitchFirst == true && !trolleyAttached) trolleyZ else targetZ,
            hasTarget = hasTarget,
            isNight = timeOfDayHour >= 18.8f || timeOfDayHour < 5.6f,
            isRaining = rainFactor > 0.35f,
        )
    }

    // Convenience helper to avoid unused import warnings on min/PI
    @Suppress("unused")
    private fun keepRefs(): Float = min(PI.toFloat(), 1f)
}
