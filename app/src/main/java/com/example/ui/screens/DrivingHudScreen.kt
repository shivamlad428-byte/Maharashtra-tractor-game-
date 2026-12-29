package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Agriculture
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.Highlight
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.LinkOff
import androidx.compose.material.icons.rounded.MonetizationOn
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.game.GameUiState
import com.example.game.data.GameMode
import com.example.game.data.SteeringStyle
import com.example.game.physics.SessionPhase
import com.example.ui.components.CoinBadge
import com.example.ui.components.HudRoundIconButton
import com.example.ui.components.MiniRadarCompass
import com.example.ui.components.PedalControl
import com.example.ui.components.RpmSpeedGauge
import com.example.ui.components.StarRow
import com.example.ui.components.SteeringWheelControl
import com.example.ui.theme.BrakeRed
import com.example.ui.theme.ForestBorder
import com.example.ui.theme.ForestGlass
import com.example.ui.theme.ForestSurface
import com.example.ui.theme.ForestVoid
import com.example.ui.theme.MarigoldBright
import com.example.ui.theme.MarigoldGold
import com.example.ui.theme.MonsoonBlue
import com.example.ui.theme.MutedSage
import com.example.ui.theme.PedalGreen
import com.example.ui.theme.PedalGreenBright
import com.example.ui.theme.SoftCream
import com.example.ui.theme.TractorCrimson
import com.example.ui.theme.WarmCream
import kotlinx.coroutines.delay

@Composable
fun DrivingHudScreen(
    state: GameUiState,
    onSteering: (Float) -> Unit,
    onThrottle: (Boolean) -> Unit,
    onBrake: (Boolean) -> Unit,
    onHorn: (Boolean) -> Unit,
    onShiftUp: () -> Unit,
    onShiftDown: () -> Unit,
    onToggleReverse: () -> Unit,
    onToggleHitch: () -> Unit,
    onTogglePlow: () -> Unit,
    onToggleHeadlights: () -> Unit,
    onCycleCamera: () -> Unit,
    onClearCameraToast: () -> Unit,
    onCycleWeather: () -> Unit,
    onCycleTime: () -> Unit,
    onPause: () -> Unit,
    onRestart: () -> Unit,
    onNextMission: () -> Unit,
    onExitToMenu: () -> Unit,
) {
    val hud = state.hud
    var hornPressed by remember { mutableStateOf(false) }

    LaunchedEffect(state.cameraToast) {
        if (state.cameraToast != null) {
            delay(1800)
            onClearCameraToast()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 12.dp, vertical = 8.dp),
    ) {
        // TOP LEFT: Pause + Mission Objective pill
        Row(
            modifier = Modifier.align(Alignment.TopStart),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            HudRoundIconButton(
                icon = Icons.Rounded.Pause,
                contentDescription = "Pause",
                onClick = onPause,
                testTag = "hud_pause_button",
            )
            Surface(
                color = ForestGlass,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, ForestBorder),
            ) {
                Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(hud.missionTitle.uppercase(), style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp), color = MarigoldBright)
                        if (hud.hasTarget && hud.timeRemainingSec > 0) {
                            val mins = hud.timeRemainingSec / 60
                            val secs = hud.timeRemainingSec % 60
                            Text(
                                "%d:%02d".format(mins, secs),
                                style = MaterialTheme.typography.labelMedium,
                                color = if (hud.timeRemainingSec < 20) BrakeRed else WarmCream,
                            )
                        }
                    }
                    Text(hud.missionHint, style = MaterialTheme.typography.labelSmall, color = SoftCream)
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(hud.surfaceName, style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp), color = MutedSage)
                        if (hud.farmGoalPercent > 0f) {
                            Text(
                                "Tilled: ${hud.farmPercent.toInt()}% / ${hud.farmGoalPercent.toInt()}%",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                                color = PedalGreenBright,
                            )
                        } else if (hud.trolleyAttached) {
                            Text("Cargo: ${hud.cargoName}", style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp), color = MarigoldGold)
                        }
                    }
                }
            }
        }

        // TOP CENTER: Camera / Bonus toast banners
        Column(
            modifier = Modifier.align(Alignment.TopCenter),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            AnimatedVisibility(visible = state.cameraToast != null, enter = fadeIn(), exit = fadeOut()) {
                Surface(color = Color(0xCC0C170E), shape = RoundedCornerShape(50), border = BorderStroke(1.dp, MarigoldGold)) {
                    Text(state.cameraToast ?: "", style = MaterialTheme.typography.labelMedium, color = WarmCream, modifier = Modifier.padding(horizontal = 14.dp, vertical = 5.dp))
                }
            }
            AnimatedVisibility(visible = hud.freeDriveBonusToast != null, enter = fadeIn(), exit = fadeOut()) {
                Surface(color = MarigoldGold, shape = RoundedCornerShape(50)) {
                    Text(hud.freeDriveBonusToast ?: "", style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp), color = ForestVoid, modifier = Modifier.padding(horizontal = 14.dp, vertical = 5.dp))
                }
            }
        }

        // TOP RIGHT: Utility quick controls + Coins + Mini-radar
        Column(
            modifier = Modifier.align(Alignment.TopEnd),
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                CoinBadge(state.coins)
                HudRoundIconButton(
                    icon = if (hud.isNight) Icons.Rounded.NightsStay else Icons.Rounded.WbSunny,
                    contentDescription = "Cycle Time",
                    onClick = onCycleTime,
                    testTag = "hud_time_button",
                    active = hud.isNight,
                    activeColor = Color(0xFF90CAF9),
                )
                HudRoundIconButton(
                    icon = Icons.Rounded.WaterDrop,
                    contentDescription = "Cycle Weather",
                    onClick = onCycleWeather,
                    testTag = "hud_weather_button",
                    active = hud.isRaining,
                    activeColor = MonsoonBlue,
                )
                HudRoundIconButton(
                    icon = Icons.Rounded.Highlight,
                    contentDescription = "Headlights",
                    onClick = onToggleHeadlights,
                    testTag = "hud_lights_button",
                    active = hud.headlightsOn,
                )
                HudRoundIconButton(
                    icon = Icons.Rounded.Videocam,
                    contentDescription = "Switch Camera",
                    onClick = onCycleCamera,
                    testTag = "hud_camera_button",
                    label = state.cameraAngle.label.uppercase(),
                )
            }
            MiniRadarCompass(hud = hud)
        }

        // BOTTOM LEFT: Steering Wheel (or Arrow buttons) + Action buttons (Horn, Hitch, Plow)
        Column(
            modifier = Modifier.align(Alignment.BottomStart),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                // Iconic Indian Tractor Air Horn (hold button!)
                Surface(
                    color = if (hornPressed) MarigoldBright else ForestGlass,
                    shape = CircleShape,
                    border = BorderStroke(1.4.dp, if (hornPressed) WarmCream else MarigoldGold),
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("hud_horn_button")
                        .pointerInput(Unit) {
                            awaitPointerEventScope {
                                while (true) {
                                    val ev = awaitPointerEvent()
                                    val down = ev.changes.any { it.pressed && !it.changedToUpIgnoreConsumed() }
                                    if (down != hornPressed) {
                                        hornPressed = down
                                        onHorn(down)
                                    }
                                }
                            }
                        },
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.Campaign, "Horn", tint = if (hornPressed) ForestVoid else MarigoldBright, modifier = Modifier.size(24.dp))
                    }
                }

                // Trolley Attach / Detach button (pulses gold when within hitch range!)
                val showHitchActive = hud.trolleyAttached || hud.canHitchTrolley
                HudRoundIconButton(
                    icon = if (hud.trolleyAttached) Icons.Rounded.LinkOff else Icons.Rounded.Link,
                    contentDescription = if (hud.trolleyAttached) "Detach Trolley" else "Attach Trolley",
                    onClick = onToggleHitch,
                    testTag = "hud_hitch_button",
                    active = showHitchActive,
                    activeColor = if (hud.trolleyAttached) BrakeRed else MarigoldGold,
                    label = if (hud.trolleyAttached) "DETACH" else if (hud.canHitchTrolley) "HITCH!" else "TROLLEY",
                )

                // Plow Up/Down button in Farming mode
                if (state.activeMode == GameMode.FARMING) {
                    HudRoundIconButton(
                        icon = Icons.Rounded.Agriculture,
                        contentDescription = "Toggle Plow",
                        onClick = onTogglePlow,
                        testTag = "hud_plow_button",
                        active = hud.plowLowered,
                        activeColor = PedalGreenBright,
                        label = if (hud.plowLowered) "PLOW DOWN" else "PLOW UP",
                    )
                }
            }

            if (state.steeringStyle == SteeringStyle.WHEEL) {
                SteeringWheelControl(onSteeringChanged = onSteering)
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    ArrowSteerButton(isLeft = true, onSteer = { onSteering(if (it) -1f else 0f) })
                    ArrowSteerButton(isLeft = false, onSteer = { onSteering(if (it) 1f else 0f) })
                }
            }
        }

        // BOTTOM RIGHT: Speedometer + Gear Shifter (R / N / 1-5) + Brake & Gas pedals
        Column(
            modifier = Modifier.align(Alignment.BottomEnd),
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            RpmSpeedGauge(
                speedKmh = hud.speedKmh,
                rpmNormalized = hud.rpmNormalized,
                gear = hud.gear,
            )

            Row(
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                // Compact metallic Gear Shifter column
                Surface(
                    color = ForestGlass,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.2.dp, ForestBorder),
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(4.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(48.dp, 32.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color.White.copy(alpha = 0.08f))
                                .clickable(onClick = onShiftUp)
                                .testTag("hud_gear_up"),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Rounded.KeyboardArrowUp, "Gear Up", tint = MarigoldBright, modifier = Modifier.size(22.dp))
                        }
                        Box(
                            modifier = Modifier
                                .size(48.dp, 30.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (hud.gear == -1) BrakeRed else MarigoldGold.copy(alpha = 0.22f))
                                .clickable(onClick = onToggleReverse)
                                .testTag("hud_gear_reverse"),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = when (hud.gear) {
                                    -1 -> "R"
                                    0 -> "N"
                                    else -> "${hud.gear}"
                                },
                                style = MaterialTheme.typography.titleLarge.copy(fontSize = 16.sp),
                                color = WarmCream,
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(48.dp, 32.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color.White.copy(alpha = 0.08f))
                                .clickable(onClick = onShiftDown)
                                .testTag("hud_gear_down"),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Rounded.KeyboardArrowDown, "Gear Down", tint = SoftCream, modifier = Modifier.size(22.dp))
                        }
                    }
                }

                // Multi-touch Brake & Accelerator pedals
                PedalControl(
                    label = "BRAKE",
                    isGas = false,
                    onPressedChanged = onBrake,
                    testTag = "hud_brake_pedal",
                )
                PedalControl(
                    label = "GAS",
                    isGas = true,
                    onPressedChanged = onThrottle,
                    testTag = "hud_gas_pedal",
                )
            }
        }

        // OVERLAYS: Pause, Mission Completed, Mission Failed
        when (hud.phase) {
            SessionPhase.PAUSED -> {
                SessionOverlayCard(
                    title = "GAME PAUSED",
                    subtitle = hud.missionTitle,
                    primaryLabel = "RESUME",
                    primaryIcon = Icons.Rounded.PlayArrow,
                    onPrimary = onPause,
                    onRestart = onRestart,
                    onExit = onExitToMenu,
                )
            }
            SessionPhase.COMPLETED -> {
                MissionCompleteOverlay(
                    title = "MISSION COMPLETE!",
                    missionName = hud.missionTitle,
                    stars = hud.earnedStars,
                    coins = hud.earnedCoins,
                    hasNext = state.activeMissionId != null && state.activeMissionId < 10,
                    onNext = onNextMission,
                    onRetry = onRestart,
                    onMenu = onExitToMenu,
                )
            }
            SessionPhase.FAILED -> {
                SessionOverlayCard(
                    title = "TIME'S UP!",
                    subtitle = "Try again using low gears (1-2) through mud & hills.",
                    primaryLabel = "RETRY",
                    primaryIcon = Icons.Rounded.Refresh,
                    onPrimary = onRestart,
                    onRestart = onRestart,
                    onExit = onExitToMenu,
                    accent = BrakeRed,
                )
            }
            SessionPhase.ACTIVE -> {}
        }
    }
}

@Composable
private fun ArrowSteerButton(isLeft: Boolean, onSteer: (Boolean) -> Unit) {
    var down by remember { mutableStateOf(false) }
    Box(
        modifier = Modifier
            .size(66.dp)
            .clip(CircleShape)
            .background(if (down) MarigoldGold else ForestGlass)
            .border(1.6.dp, if (down) WarmCream else ForestBorder, CircleShape)
            .testTag(if (isLeft) "hud_steer_left" else "hud_steer_right")
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        val ev = awaitPointerEvent()
                        val d = ev.changes.any { it.pressed && !it.changedToUpIgnoreConsumed() }
                        if (d != down) {
                            down = d
                            onSteer(d)
                        }
                    }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            if (isLeft) Icons.AutoMirrored.Rounded.ArrowBack else Icons.AutoMirrored.Rounded.ArrowForward,
            if (isLeft) "Steer Left" else "Steer Right",
            tint = if (down) ForestVoid else WarmCream,
            modifier = Modifier.size(30.dp),
        )
    }
}

@Composable
private fun SessionOverlayCard(
    title: String,
    subtitle: String,
    primaryLabel: String,
    primaryIcon: androidx.compose.ui.graphics.vector.ImageVector,
    onPrimary: () -> Unit,
    onRestart: () -> Unit,
    onExit: () -> Unit,
    accent: Color = MarigoldGold,
) {
    Box(
        modifier = Modifier.fillMaxSize().background(Color(0xA6080F09)),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            color = ForestSurface,
            shape = RoundedCornerShape(20.dp),
            border = BorderStroke(1.6.dp, accent),
            modifier = Modifier.width(340.dp),
        ) {
            Column(
                modifier = Modifier.padding(22.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(title, style = MaterialTheme.typography.displayMedium.copy(fontSize = 26.sp), color = accent)
                Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = SoftCream)
                Spacer(Modifier.height(4.dp))
                Button(
                    onClick = onPrimary,
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = TractorCrimson),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Icon(primaryIcon, null)
                    Spacer(Modifier.width(6.dp))
                    Text(primaryLabel, style = MaterialTheme.typography.labelLarge)
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = onRestart,
                        modifier = Modifier.weight(1f).height(48.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF28422B)),
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        Text("RESTART", style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp))
                    }
                    Button(
                        onClick = onExit,
                        modifier = Modifier.weight(1f).height(48.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2C2322)),
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        Text("MAIN MENU", style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp))
                    }
                }
            }
        }
    }
}

@Composable
private fun MissionCompleteOverlay(
    title: String,
    missionName: String,
    stars: Int,
    coins: Int,
    hasNext: Boolean,
    onNext: () -> Unit,
    onRetry: () -> Unit,
    onMenu: () -> Unit,
) {
    Box(
        modifier = Modifier.fillMaxSize().background(Color(0xB3080F09)),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            color = ForestSurface,
            shape = RoundedCornerShape(22.dp),
            border = BorderStroke(2.dp, MarigoldGold),
            modifier = Modifier.width(360.dp),
        ) {
            Column(
                modifier = Modifier.padding(22.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(title, style = MaterialTheme.typography.displayMedium.copy(fontSize = 26.sp), color = MarigoldBright)
                Text(missionName, style = MaterialTheme.typography.titleMedium, color = SoftCream)
                StarRow(stars = stars, size = 34.dp)
                Surface(
                    color = Brush.horizontalGradient(listOf(Color(0x33FFB300), Color(0x11FFB300))).let { Color(0x28FFB300) },
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(1.dp, MarigoldGold),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(Icons.Rounded.MonetizationOn, null, tint = MarigoldBright, modifier = Modifier.size(20.dp))
                        Text("+$coins COINS EARNED", style = MaterialTheme.typography.labelLarge, color = WarmCream)
                    }
                }
                Spacer(Modifier.height(4.dp))
                Button(
                    onClick = if (hasNext) onNext else onMenu,
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = PedalGreen),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Text(if (hasNext) "NEXT MISSION" else "BACK TO MENU", style = MaterialTheme.typography.labelLarge)
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = onRetry,
                        modifier = Modifier.weight(1f).height(48.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF28422B)),
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        Text("REPLAY", style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp))
                    }
                    Button(
                        onClick = onMenu,
                        modifier = Modifier.weight(1f).height(48.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2C2322)),
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        Text("MENU", style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp))
                    }
                }
            }
        }
    }
}
