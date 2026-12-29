package com.example.game

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.game.audio.TractorAudioEngine
import com.example.game.data.BumperStyle
import com.example.game.data.CameraAngle
import com.example.game.data.CanopyStyle
import com.example.game.data.GameDatabase
import com.example.game.data.GameMode
import com.example.game.data.GameRepository
import com.example.game.data.GraphicsQuality
import com.example.game.data.MISSION_LIST
import com.example.game.data.MissionRecordEntity
import com.example.game.data.MissionSpec
import com.example.game.data.PlayerProgressEntity
import com.example.game.data.SteeringStyle
import com.example.game.data.TRACTOR_CATALOG
import com.example.game.data.TimePreset
import com.example.game.data.TractorCustomization
import com.example.game.data.TractorSpec
import com.example.game.data.WeatherType
import com.example.game.gl.RenderSceneMode
import com.example.game.gl.TractorRenderer
import com.example.game.physics.ControlInput
import com.example.game.physics.HudSnapshot
import com.example.game.physics.SessionPhase
import com.example.game.physics.TractorSimulation
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class GameScreen {
    MAIN_MENU,
    MODE_SELECT,
    SELECT_TRACTOR,
    GARAGE,
    MISSIONS,
    SETTINGS,
    DRIVING,
}

data class GameUiState(
    val screen: GameScreen = GameScreen.MAIN_MENU,
    val coins: Int = 1200,
    val selectedTractorId: String = "punjab_5911",
    val previewTractorId: String = "punjab_5911",
    val ownedTractorIds: Set<String> = setOf("punjab_5911"),
    val customizations: Map<String, TractorCustomization> = emptyMap(),
    val missionRecords: Map<Int, MissionRecordEntity> = emptyMap(),
    val soundEnabled: Boolean = true,
    val steeringStyle: SteeringStyle = SteeringStyle.WHEEL,
    val graphicsQuality: GraphicsQuality = GraphicsQuality.HIGH,
    val timePreset: TimePreset = TimePreset.DYNAMIC,
    val weatherPreset: WeatherType = WeatherType.CLEAR,
    val cameraAngle: CameraAngle = CameraAngle.CHASE_WIDE,
    val hud: HudSnapshot = HudSnapshot(),
    val statusBanner: String? = null,
    val cameraToast: String? = null,
    val activeMissionId: Int? = null,
    val activeMode: GameMode = GameMode.FREE_DRIVE,
)

class TractorGameViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = GameRepository(GameDatabase.getInstance(application).dao())

    val controlInput = ControlInput()
    val simulation = TractorSimulation()
    val renderer = TractorRenderer(simulation, controlInput)
    val audioEngine = TractorAudioEngine()

    private val _uiState = MutableStateFlow(GameUiState())
    val uiState: StateFlow<GameUiState> = _uiState.asStateFlow()

    private var currentProgressEntity = PlayerProgressEntity()

    init {
        audioEngine.start()

        simulation.onMissionFinished = { missionId, stars, coins, timeSec ->
            if (stars > 0 && coins > 0) {
                viewModelScope.launch {
                    val newCoins = _uiState.value.coins + coins
                    currentProgressEntity = currentProgressEntity.copy(coins = newCoins)
                    repository.saveProgress(currentProgressEntity)
                    if (missionId != null) {
                        repository.recordMissionCompletion(missionId, stars, timeSec)
                    }
                }
            }
            pushHudSnapshot()
        }

        simulation.onBonusCoins = { bonus ->
            viewModelScope.launch {
                val newCoins = _uiState.value.coins + bonus
                currentProgressEntity = currentProgressEntity.copy(coins = newCoins)
                repository.saveProgress(currentProgressEntity)
            }
        }

        renderer.onHudTick = {
            pushHudSnapshot()
        }

        viewModelScope.launch {
            repository.progressFlow.collect { saved ->
                if (saved == null) {
                    repository.saveProgress(currentProgressEntity)
                    return@collect
                }
                currentProgressEntity = saved
                val owned = saved.ownedTractorsCsv.split(",").filter { it.isNotBlank() }.toSet().ifEmpty { setOf("punjab_5911") }
                val steer = SteeringStyle.entries.getOrElse(saved.steeringStyleOrdinal) { SteeringStyle.WHEEL }
                val gfx = GraphicsQuality.entries.getOrElse(saved.graphicsQualityOrdinal) { GraphicsQuality.HIGH }
                val tp = TimePreset.entries.getOrElse(saved.timePresetOrdinal) { TimePreset.DYNAMIC }
                val wp = WeatherType.entries.getOrElse(saved.weatherPresetOrdinal) { WeatherType.CLEAR }

                audioEngine.enabled = saved.soundEnabled
                renderer.graphicsQuality = gfx

                _uiState.update {
                    it.copy(
                        coins = saved.coins,
                        selectedTractorId = saved.selectedTractorId,
                        previewTractorId = if (it.screen == GameScreen.MAIN_MENU) saved.selectedTractorId else it.previewTractorId,
                        ownedTractorIds = owned,
                        soundEnabled = saved.soundEnabled,
                        steeringStyle = steer,
                        graphicsQuality = gfx,
                        timePreset = tp,
                        weatherPreset = wp,
                    )
                }
                rebuildShowroomTractor()
            }
        }

        viewModelScope.launch {
            repository.customizationsFlow.collect { list ->
                val map = list.associate { entity ->
                    val spec = TRACTOR_CATALOG.find { it.id == entity.tractorId } ?: TRACTOR_CATALOG[0]
                    entity.tractorId to TractorCustomization.fromSerialized(entity.serialized, spec.defaultBodyPaint, spec.defaultRimPaint)
                }
                _uiState.update { it.copy(customizations = map) }
                rebuildShowroomTractor()
            }
        }

        viewModelScope.launch {
            repository.missionRecordsFlow.collect { list ->
                _uiState.update { it.copy(missionRecords = list.associateBy { r -> r.missionId }) }
            }
        }
    }

    private fun pushHudSnapshot() {
        val snap = simulation.getHudSnapshot()
        // Sync audio engine parameters from simulation
        audioEngine.engineActive = (_uiState.value.screen == GameScreen.DRIVING && simulation.phase == SessionPhase.ACTIVE)
        audioEngine.rpm = simulation.rpm
        audioEngine.basePitch = simulation.spec.engineBasePitch
        audioEngine.hornActive = controlInput.hornPressed && _uiState.value.screen == GameScreen.DRIVING
        audioEngine.rainVolume = if (_uiState.value.screen == GameScreen.DRIVING) simulation.rainFactor else 0f

        if (simulation.pendingShiftSound) {
            simulation.pendingShiftSound = false
            audioEngine.triggerShiftSound()
        }
        if (simulation.pendingHitchSound) {
            simulation.pendingHitchSound = false
            audioEngine.triggerHitchSound()
        }
        if (simulation.pendingCompleteSound) {
            simulation.pendingCompleteSound = false
            audioEngine.triggerRewardChime()
        }

        _uiState.update { it.copy(hud = snap) }
    }

    fun getSpec(id: String): TractorSpec = TRACTOR_CATALOG.find { it.id == id } ?: TRACTOR_CATALOG[0]

    fun getCustom(id: String): TractorCustomization {
        val spec = getSpec(id)
        return _uiState.value.customizations[id] ?: TractorCustomization(spec.defaultBodyPaint, spec.defaultRimPaint)
    }

    private fun rebuildShowroomTractor() {
        val st = _uiState.value
        val activeId = if (st.screen == GameScreen.SELECT_TRACTOR || st.screen == GameScreen.GARAGE) {
            st.previewTractorId
        } else {
            st.selectedTractorId
        }
        renderer.requestTractorRebuild(getSpec(activeId), getCustom(activeId))
    }

    fun navigateTo(screen: GameScreen) {
        _uiState.update {
            it.copy(
                screen = screen,
                previewTractorId = if (screen == GameScreen.SELECT_TRACTOR || screen == GameScreen.GARAGE) it.selectedTractorId else it.previewTractorId,
                statusBanner = null,
            )
        }
        when (screen) {
            GameScreen.DRIVING -> {
                renderer.sceneMode = RenderSceneMode.GAMEPLAY
                audioEngine.engineActive = true
            }
            GameScreen.GARAGE -> {
                renderer.sceneMode = RenderSceneMode.SHOWROOM
                renderer.showroomShowTrolley = true
                renderer.showroomAutoRotate = false
                renderer.showroomYawOffset = 38f
                audioEngine.engineActive = false
                controlInput.hornPressed = false
                rebuildShowroomTractor()
            }
            else -> {
                renderer.sceneMode = RenderSceneMode.SHOWROOM
                renderer.showroomShowTrolley = (screen == GameScreen.SELECT_TRACTOR)
                renderer.showroomAutoRotate = true
                audioEngine.engineActive = false
                controlInput.hornPressed = false
                rebuildShowroomTractor()
            }
        }
    }

    fun onGarageDrag(deltaX: Float) {
        renderer.showroomAutoRotate = false
        renderer.showroomYawOffset = (renderer.showroomYawOffset - deltaX * 0.45f) % 360f
    }

    fun toggleGarageTrolley() {
        renderer.showroomShowTrolley = !renderer.showroomShowTrolley
    }

    fun previewTractor(id: String) {
        _uiState.update { it.copy(previewTractorId = id, statusBanner = null) }
        renderer.requestTractorRebuild(getSpec(id), getCustom(id))
    }

    fun selectOrBuyTractor(id: String) {
        val st = _uiState.value
        val spec = getSpec(id)
        if (id in st.ownedTractorIds) {
            currentProgressEntity = currentProgressEntity.copy(selectedTractorId = id)
            viewModelScope.launch { repository.saveProgress(currentProgressEntity) }
            _uiState.update { it.copy(selectedTractorId = id, statusBanner = "${spec.brand} ${spec.model} Equipped!") }
            audioEngine.triggerHitchSound()
        } else {
            if (st.coins >= spec.price) {
                val newOwned = st.ownedTractorIds + id
                currentProgressEntity = currentProgressEntity.copy(
                    coins = st.coins - spec.price,
                    selectedTractorId = id,
                    ownedTractorsCsv = newOwned.joinToString(","),
                )
                viewModelScope.launch { repository.saveProgress(currentProgressEntity) }
                _uiState.update {
                    it.copy(
                        coins = currentProgressEntity.coins,
                        ownedTractorIds = newOwned,
                        selectedTractorId = id,
                        statusBanner = "Unlocked ${spec.brand} ${spec.model}!",
                    )
                }
                audioEngine.triggerRewardChime()
            } else {
                _uiState.update { it.copy(statusBanner = "Need ${spec.price - st.coins} more coins!") }
            }
        }
    }

    fun updateBodyPaint(paintIndex: Int) {
        val id = _uiState.value.selectedTractorId
        val next = getCustom(id).copy(bodyPaintIndex = paintIndex)
        saveCustom(id, next)
    }

    fun updateRimPaint(paintIndex: Int) {
        val id = _uiState.value.selectedTractorId
        val next = getCustom(id).copy(rimPaintIndex = paintIndex)
        saveCustom(id, next)
    }

    fun updateTrolleyPaint(paintIndex: Int) {
        val id = _uiState.value.selectedTractorId
        val next = getCustom(id).copy(trolleyPaintIndex = paintIndex)
        saveCustom(id, next)
    }

    fun updateCanopy(style: CanopyStyle) {
        val id = _uiState.value.selectedTractorId
        val cur = getCustom(id)
        if (cur.canopyStyle == style) return
        val coins = _uiState.value.coins
        if (coins < style.price) {
            _uiState.update { it.copy(statusBanner = "Need ${style.price - coins} more coins") }
            return
        }
        val next = cur.copy(canopyStyle = style)
        if (style.price > 0) deductCoins(style.price)
        saveCustom(id, next)
    }

    fun updateBumper(style: BumperStyle) {
        val id = _uiState.value.selectedTractorId
        val cur = getCustom(id)
        if (cur.bumperStyle == style) return
        val coins = _uiState.value.coins
        if (coins < style.price) {
            _uiState.update { it.copy(statusBanner = "Need ${style.price - coins} more coins") }
            return
        }
        val next = cur.copy(bumperStyle = style)
        if (style.price > 0) deductCoins(style.price)
        saveCustom(id, next)
    }

    fun toggleChromeExhaust() {
        val id = _uiState.value.selectedTractorId
        val cur = getCustom(id)
        val next = cur.copy(chromeExhaust = !cur.chromeExhaust)
        saveCustom(id, next)
    }

    private fun deductCoins(amount: Int) {
        currentProgressEntity = currentProgressEntity.copy(coins = (_uiState.value.coins - amount).coerceAtLeast(0))
        viewModelScope.launch { repository.saveProgress(currentProgressEntity) }
    }

    private fun saveCustom(id: String, custom: TractorCustomization) {
        _uiState.update {
            it.copy(
                customizations = it.customizations + (id to custom),
                statusBanner = "Saved to tractor!",
            )
        }
        renderer.requestTractorRebuild(getSpec(id), custom)
        viewModelScope.launch { repository.saveCustomization(id, custom) }
        audioEngine.triggerHitchSound()
    }

    fun startMode(mode: GameMode) {
        if (mode == GameMode.MISSIONS) {
            navigateTo(GameScreen.MISSIONS)
            return
        }
        val st = _uiState.value
        val spec = getSpec(st.selectedTractorId)
        simulation.startSession(spec, mode, null, st.timePreset, st.weatherPreset)
        renderer.requestTractorRebuild(spec, getCustom(spec.id))
        renderer.sceneMode = RenderSceneMode.GAMEPLAY
        controlInput.steering = 0f; controlInput.throttle = 0f; controlInput.brake = 0f; controlInput.hornPressed = false
        _uiState.update { it.copy(screen = GameScreen.DRIVING, activeMissionId = null, activeMode = mode, hud = simulation.getHudSnapshot()) }
        audioEngine.engineActive = true
    }

    fun startMission(mission: MissionSpec) {
        val st = _uiState.value
        val spec = getSpec(st.selectedTractorId)
        simulation.startSession(spec, mission.mode, mission, TimePreset.entries.find { it.fixedHour == mission.startHour } ?: TimePreset.DYNAMIC, mission.weather)
        renderer.requestTractorRebuild(spec, getCustom(spec.id))
        renderer.sceneMode = RenderSceneMode.GAMEPLAY
        controlInput.steering = 0f; controlInput.throttle = 0f; controlInput.brake = 0f; controlInput.hornPressed = false
        _uiState.update {
            it.copy(
                screen = GameScreen.DRIVING,
                activeMissionId = mission.id,
                activeMode = mission.mode,
                hud = simulation.getHudSnapshot(),
            )
        }
        audioEngine.engineActive = true
    }

    fun restartCurrentSession() {
        val mId = _uiState.value.activeMissionId
        if (mId != null) {
            MISSION_LIST.find { it.id == mId }?.let { startMission(it) }
        } else {
            startMode(_uiState.value.activeMode)
        }
    }

    fun startNextMission() {
        val cur = _uiState.value.activeMissionId ?: return startMode(_uiState.value.activeMode)
        val next = MISSION_LIST.find { it.id == cur + 1 }
        if (next != null) startMission(next) else navigateTo(GameScreen.MISSIONS)
    }

    fun togglePause() {
        if (simulation.phase == SessionPhase.ACTIVE) {
            simulation.phase = SessionPhase.PAUSED
            controlInput.throttle = 0f; controlInput.brake = 0f; controlInput.hornPressed = false
        } else if (simulation.phase == SessionPhase.PAUSED) {
            simulation.phase = SessionPhase.ACTIVE
        }
        pushHudSnapshot()
    }

    fun cycleCamera() {
        val next = CameraAngle.entries[(renderer.cameraAngle.ordinal + 1) % CameraAngle.entries.size]
        renderer.cameraAngle = next
        _uiState.update { it.copy(cameraAngle = next, cameraToast = "Camera: ${next.label}") }
    }

    fun clearCameraToast() {
        _uiState.update { it.copy(cameraToast = null) }
    }

    fun updateSoundEnabled(enabled: Boolean) {
        audioEngine.enabled = enabled
        currentProgressEntity = currentProgressEntity.copy(soundEnabled = enabled)
        viewModelScope.launch { repository.saveProgress(currentProgressEntity) }
    }

    fun updateSteeringStyle(style: SteeringStyle) {
        currentProgressEntity = currentProgressEntity.copy(steeringStyleOrdinal = style.ordinal)
        viewModelScope.launch { repository.saveProgress(currentProgressEntity) }
    }

    fun updateGraphicsQuality(q: GraphicsQuality) {
        renderer.graphicsQuality = q
        currentProgressEntity = currentProgressEntity.copy(graphicsQualityOrdinal = q.ordinal)
        viewModelScope.launch { repository.saveProgress(currentProgressEntity) }
    }

    fun updateTimePreset(tp: TimePreset) {
        simulation.timePreset = tp
        tp.fixedHour?.let { simulation.timeOfDayHour = it }
        currentProgressEntity = currentProgressEntity.copy(timePresetOrdinal = tp.ordinal)
        viewModelScope.launch { repository.saveProgress(currentProgressEntity) }
    }

    fun updateWeatherPreset(wp: WeatherType) {
        simulation.weatherPreset = wp
        currentProgressEntity = currentProgressEntity.copy(weatherPresetOrdinal = wp.ordinal)
        viewModelScope.launch { repository.saveProgress(currentProgressEntity) }
    }

    fun resetProgress() {
        viewModelScope.launch {
            repository.resetAllProgress()
            _uiState.update { it.copy(statusBanner = "Progress reset") }
        }
    }

    fun onPause() {
        audioEngine.stop()
    }

    fun onResume() {
        audioEngine.start()
        audioEngine.enabled = _uiState.value.soundEnabled
    }

    override fun onCleared() {
        super.onCleared()
        audioEngine.stop()
        renderer.release()
    }
}
