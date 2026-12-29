package com.example

import android.opengl.GLSurfaceView
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.game.GameScreen
import com.example.game.TractorGameViewModel
import com.example.game.data.GameMode
import com.example.ui.screens.DrivingHudScreen
import com.example.ui.screens.GarageScreen
import com.example.ui.screens.MainMenuScreen
import com.example.ui.screens.MissionsScreen
import com.example.ui.screens.ModeSelectScreen
import com.example.ui.screens.SelectTractorScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.TractorMasterTheme

class MainActivity : ComponentActivity() {
    private val viewModel: TractorGameViewModel by viewModels()
    private var glSurfaceView: GLSurfaceView? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        hideSystemBars()

        setContent {
            TractorMasterTheme {
                val state by viewModel.uiState.collectAsStateWithLifecycle()

                BackHandler(enabled = state.screen != GameScreen.MAIN_MENU) {
                    if (state.screen == GameScreen.DRIVING) {
                        viewModel.togglePause()
                    } else {
                        viewModel.navigateTo(GameScreen.MAIN_MENU)
                    }
                }

                Box(modifier = Modifier.fillMaxSize()) {
                    // Single persistent full-screen OpenGL 3D world & showroom behind Compose UI
                    AndroidView(
                        modifier = Modifier.fillMaxSize(),
                        factory = { ctx ->
                            GLSurfaceView(ctx).apply {
                                setEGLContextClientVersion(2)
                                preserveEGLContextOnPause = true
                                setRenderer(viewModel.renderer)
                                renderMode = GLSurfaceView.RENDERMODE_CONTINUOUSLY
                                glSurfaceView = this
                            }
                        },
                    )

                    GameOverlayRouter(
                        viewModel = viewModel,
                        onExitApp = { finish() },
                    )
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        hideSystemBars()
        glSurfaceView?.onResume()
        viewModel.onResume()
    }

    override fun onPause() {
        super.onPause()
        viewModel.onPause()
        glSurfaceView?.onPause()
    }

    override fun onDestroy() {
        glSurfaceView = null
        super.onDestroy()
    }

    private fun hideSystemBars() {
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller.hide(WindowInsetsCompat.Type.systemBars())
    }
}

@Composable
private fun GameOverlayRouter(
    viewModel: TractorGameViewModel,
    onExitApp: () -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    when (state.screen) {
        GameScreen.MAIN_MENU -> MainMenuScreen(
            state = state,
            onNavigate = viewModel::navigateTo,
            onQuickPlay = { viewModel.startMode(GameMode.FREE_DRIVE) },
            onExitApp = onExitApp,
        )

        GameScreen.MODE_SELECT -> ModeSelectScreen(
            state = state,
            onBack = { viewModel.navigateTo(GameScreen.MAIN_MENU) },
            onSelectMode = viewModel::startMode,
            onTimePreset = viewModel::updateTimePreset,
            onWeatherPreset = viewModel::updateWeatherPreset,
        )

        GameScreen.SELECT_TRACTOR -> SelectTractorScreen(
            state = state,
            onBack = { viewModel.navigateTo(GameScreen.MAIN_MENU) },
            onPreviewTractor = viewModel::previewTractor,
            onSelectOrBuy = viewModel::selectOrBuyTractor,
            onDragRotate = viewModel::onGarageDrag,
        )

        GameScreen.GARAGE -> GarageScreen(
            state = state,
            custom = viewModel.getCustom(state.selectedTractorId),
            onBack = { viewModel.navigateTo(GameScreen.MAIN_MENU) },
            onDragRotate = viewModel::onGarageDrag,
            onToggleTrolley = viewModel::toggleGarageTrolley,
            onBodyPaint = viewModel::updateBodyPaint,
            onRimPaint = viewModel::updateRimPaint,
            onTrolleyPaint = viewModel::updateTrolleyPaint,
            onCanopy = viewModel::updateCanopy,
            onBumper = viewModel::updateBumper,
            onChromeExhaust = viewModel::toggleChromeExhaust,
        )

        GameScreen.MISSIONS -> MissionsScreen(
            state = state,
            onBack = { viewModel.navigateTo(GameScreen.MAIN_MENU) },
            onStartMission = viewModel::startMission,
        )

        GameScreen.SETTINGS -> SettingsScreen(
            state = state,
            onBack = { viewModel.navigateTo(GameScreen.MAIN_MENU) },
            onSoundChanged = viewModel::updateSoundEnabled,
            onSteeringStyle = viewModel::updateSteeringStyle,
            onGraphicsQuality = viewModel::updateGraphicsQuality,
            onTimePreset = viewModel::updateTimePreset,
            onWeatherPreset = viewModel::updateWeatherPreset,
            onResetProgress = viewModel::resetProgress,
        )

        GameScreen.DRIVING -> DrivingHudScreen(
            state = state,
            onSteering = { viewModel.controlInput.steering = it },
            onThrottle = { viewModel.controlInput.throttle = if (it) 1f else 0f },
            onBrake = { viewModel.controlInput.brake = if (it) 1f else 0f },
            onHorn = { viewModel.controlInput.hornPressed = it },
            onShiftUp = viewModel.simulation::shiftGearUp,
            onShiftDown = viewModel.simulation::shiftGearDown,
            onToggleReverse = {
                if (viewModel.simulation.gear == -1) viewModel.simulation.setGearDirect(1)
                else viewModel.simulation.setGearDirect(-1)
            },
            onToggleHitch = { viewModel.simulation.toggleTrolleyHitch() },
            onTogglePlow = viewModel.simulation::togglePlow,
            onToggleHeadlights = viewModel.simulation::toggleHeadlights,
            onCycleCamera = viewModel::cycleCamera,
            onClearCameraToast = viewModel::clearCameraToast,
            onCycleWeather = viewModel.simulation::cycleWeather,
            onCycleTime = viewModel.simulation::cycleTimePreset,
            onPause = viewModel::togglePause,
            onRestart = viewModel::restartCurrentSession,
            onNextMission = viewModel::startNextMission,
            onExitToMenu = { viewModel.navigateTo(GameScreen.MAIN_MENU) },
        )
    }
}
