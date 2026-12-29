package com.example.ui.screens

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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ExitToApp
import androidx.compose.material.icons.rounded.Agriculture
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.LocalShipping
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RvHookup
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.game.GameScreen
import com.example.game.GameUiState
import com.example.game.data.GameMode
import com.example.game.data.GraphicsQuality
import com.example.game.data.SteeringStyle
import com.example.game.data.TRACTOR_CATALOG
import com.example.game.data.TimePreset
import com.example.game.data.WeatherType
import com.example.ui.components.CoinBadge
import com.example.ui.components.GameMenuButton
import com.example.ui.components.SmallChoiceChip
import com.example.ui.theme.BrakeRed
import com.example.ui.theme.ForestBorder
import com.example.ui.theme.ForestGlass
import com.example.ui.theme.ForestSurface
import com.example.ui.theme.ForestVoid
import com.example.ui.theme.MarigoldBright
import com.example.ui.theme.MarigoldGold
import com.example.ui.theme.MonsoonBlue
import com.example.ui.theme.MutedSage
import com.example.ui.theme.PedalGreenBright
import com.example.ui.theme.SoftCream
import com.example.ui.theme.TractorCrimson
import com.example.ui.theme.WarmCream

@Composable
fun MainMenuScreen(
    state: GameUiState,
    onNavigate: (GameScreen) -> Unit,
    onQuickPlay: () -> Unit,
    onExitApp: () -> Unit,
) {
    val activeTractor = TRACTOR_CATALOG.find { it.id == state.selectedTractorId } ?: TRACTOR_CATALOG[0]

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.horizontalGradient(
                    listOf(Color(0xD80A140C), Color(0x660A140C), Color(0x11000000))
                )
            )
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 20.dp, vertical = 14.dp),
    ) {
        // Top-right player wallet & tractor chip
        Row(
            modifier = Modifier.align(Alignment.TopEnd),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Surface(
                color = ForestGlass,
                shape = RoundedCornerShape(50),
                border = BorderStroke(1.dp, ForestBorder),
            ) {
                Text(
                    text = "${activeTractor.brand} ${activeTractor.model}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MarigoldBright,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                )
            }
            CoinBadge(state.coins)
        }

        // Left side crisp title + all 6 requested main menu buttons
        Column(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .width(280.dp)
                .fillMaxHeight(),
            verticalArrangement = Arrangement.Center,
        ) {
            Text(
                text = "OFFLINE 3D SIMULATOR",
                style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 2.sp),
                color = MarigoldBright,
            )
            Text(
                text = "INDIAN TRACTOR",
                style = MaterialTheme.typography.displayMedium.copy(fontSize = 31.sp, lineHeight = 33.sp),
                color = WarmCream,
            )
            Text(
                text = "MASTER PRO",
                style = MaterialTheme.typography.displayMedium.copy(fontSize = 31.sp, lineHeight = 33.sp),
                color = MarigoldGold,
            )
            Spacer(Modifier.height(14.dp))

            GameMenuButton(
                label = "Play Game",
                icon = Icons.Rounded.PlayArrow,
                onClick = { onNavigate(GameScreen.MODE_SELECT) },
                testTag = "menu_play_button",
                isPrimary = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(7.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                GameMenuButton(
                    label = "Tractors",
                    icon = Icons.Rounded.DirectionsCar,
                    onClick = { onNavigate(GameScreen.SELECT_TRACTOR) },
                    testTag = "menu_select_tractor_button",
                    modifier = Modifier.weight(1f),
                )
                GameMenuButton(
                    label = "Garage",
                    icon = Icons.Rounded.Build,
                    onClick = { onNavigate(GameScreen.GARAGE) },
                    testTag = "menu_garage_button",
                    modifier = Modifier.weight(1f),
                )
            }
            Spacer(Modifier.height(7.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                GameMenuButton(
                    label = "Missions",
                    icon = Icons.Rounded.Flag,
                    onClick = { onNavigate(GameScreen.MISSIONS) },
                    testTag = "menu_missions_button",
                    modifier = Modifier.weight(1f),
                )
                GameMenuButton(
                    label = "Settings",
                    icon = Icons.Rounded.Settings,
                    onClick = { onNavigate(GameScreen.SETTINGS) },
                    testTag = "menu_settings_button",
                    modifier = Modifier.weight(1f),
                )
            }
            Spacer(Modifier.height(7.dp))
            GameMenuButton(
                label = "Exit Game",
                icon = Icons.AutoMirrored.Rounded.ExitToApp,
                onClick = onExitApp,
                testTag = "menu_exit_button",
                accentColor = BrakeRed,
                modifier = Modifier.fillMaxWidth(),
            )
        }

        // Bottom-right quick Free Drive launch pill
        Surface(
            onClick = onQuickPlay,
            modifier = Modifier.align(Alignment.BottomEnd).testTag("quick_drive_button"),
            shape = RoundedCornerShape(14.dp),
            color = ForestGlass,
            border = BorderStroke(1.2.dp, MarigoldGold.copy(alpha = 0.7f)),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(Icons.Rounded.Explore, null, tint = MarigoldBright, modifier = Modifier.size(18.dp))
                Text("QUICK FREE DRIVE", style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp), color = WarmCream)
            }
        }
    }
}

@Composable
fun ModeSelectScreen(
    state: GameUiState,
    onBack: () -> Unit,
    onSelectMode: (GameMode) -> Unit,
    onTimePreset: (TimePreset) -> Unit,
    onWeatherPreset: (WeatherType) -> Unit,
) {
    val previewPainter = if (LocalInspectionMode.current) painterResource(R.drawable.img_menu_banner) else null

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xEA0C160E))
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 18.dp, vertical = 10.dp),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("mode_back_button")) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back", tint = WarmCream)
                    }
                    Text("SELECT GAME MODE", style = MaterialTheme.typography.headlineMedium, color = WarmCream)
                }
                CoinBadge(state.coins)
            }

            Spacer(Modifier.height(6.dp))

            // Banner strip with generated village art
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(64.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .border(1.dp, ForestBorder, RoundedCornerShape(14.dp)),
            ) {
                AsyncImage(
                    model = R.drawable.img_menu_banner,
                    contentDescription = "Indian village fields",
                    placeholder = previewPainter,
                    error = previewPainter,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Brush.horizontalGradient(listOf(Color(0xCC0C170E), Color(0x550C170E)))),
                )
                Row(
                    modifier = Modifier.fillMaxSize().padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("TIME:", style = MaterialTheme.typography.labelSmall, color = MarigoldBright)
                        listOf(TimePreset.DYNAMIC, TimePreset.MORNING, TimePreset.SUNSET, TimePreset.NIGHT).forEach { tp ->
                            SmallChoiceChip(
                                label = tp.label,
                                selected = state.timePreset == tp,
                                onClick = { onTimePreset(tp) },
                                testTag = "mode_time_${tp.name.lowercase()}",
                            )
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("WEATHER:", style = MaterialTheme.typography.labelSmall, color = MonsoonBlue)
                        listOf(WeatherType.CLEAR, WeatherType.RAIN, WeatherType.DYNAMIC).forEach { wp ->
                            SmallChoiceChip(
                                label = wp.label,
                                selected = state.weatherPreset == wp,
                                onClick = { onWeatherPreset(wp) },
                                testTag = "mode_weather_${wp.name.lowercase()}",
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            // 5 Game Mode cards
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 200.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                items(GameMode.entries) { mode ->
                    ModeCard(mode = mode, onClick = { onSelectMode(mode) })
                }
            }
        }
    }
}

@Composable
private fun ModeCard(mode: GameMode, onClick: () -> Unit) {
    val (icon, tint) = when (mode) {
        GameMode.FREE_DRIVE -> Icons.Rounded.Explore to PedalGreenBright
        GameMode.FARMING -> Icons.Rounded.Agriculture to MarigoldGold
        GameMode.TROLLEY -> Icons.Rounded.RvHookup to Color(0xFF42A5F5)
        GameMode.CARGO -> Icons.Rounded.LocalShipping to Color(0xFFFF8A65)
        GameMode.MISSIONS -> Icons.Rounded.Flag to TractorCrimson
    }
    Surface(
        onClick = onClick,
        modifier = Modifier.height(102.dp).testTag("mode_card_${mode.name.lowercase()}"),
        shape = RoundedCornerShape(16.dp),
        color = ForestSurface,
        border = BorderStroke(1.3.dp, tint.copy(alpha = 0.55f)),
    ) {
        Row(
            modifier = Modifier.fillMaxSize().padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(50.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(tint.copy(alpha = 0.2f))
                    .border(1.dp, tint, RoundedCornerShape(14.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, null, tint = tint, modifier = Modifier.size(28.dp))
            }
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(mode.title.uppercase(), style = MaterialTheme.typography.titleLarge.copy(fontSize = 17.sp), color = WarmCream)
                Text(mode.subtitle, style = MaterialTheme.typography.bodyMedium, color = SoftCream, maxLines = 2)
            }
        }
    }
}

@Composable
fun SettingsScreen(
    state: GameUiState,
    onBack: () -> Unit,
    onSoundChanged: (Boolean) -> Unit,
    onSteeringStyle: (SteeringStyle) -> Unit,
    onGraphicsQuality: (GraphicsQuality) -> Unit,
    onTimePreset: (TimePreset) -> Unit,
    onWeatherPreset: (WeatherType) -> Unit,
    onResetProgress: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xEB0C160E))
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 18.dp, vertical = 10.dp),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("settings_back_button")) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back", tint = WarmCream)
                }
                Text("SETTINGS", style = MaterialTheme.typography.headlineMedium, color = WarmCream)
            }
            Spacer(Modifier.height(8.dp))

            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                item {
                    SettingsRowCard("Engine Sound & Horn SFX") {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(
                                if (state.soundEnabled) Icons.Rounded.VolumeUp else Icons.Rounded.VolumeOff,
                                null,
                                tint = if (state.soundEnabled) MarigoldBright else MutedSage,
                            )
                            Switch(
                                checked = state.soundEnabled,
                                onCheckedChange = onSoundChanged,
                                colors = SwitchDefaults.colors(checkedTrackColor = MarigoldGold, checkedThumbColor = ForestVoid),
                                modifier = Modifier.testTag("settings_sound_switch"),
                            )
                        }
                    }
                }
                item {
                    SettingsRowCard("Steering Controls") {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            SteeringStyle.entries.forEach { st ->
                                SmallChoiceChip(
                                    label = st.label,
                                    selected = state.steeringStyle == st,
                                    onClick = { onSteeringStyle(st) },
                                    testTag = "settings_steer_${st.name.lowercase()}",
                                )
                            }
                        }
                    }
                }
                item {
                    SettingsRowCard("3D Graphics Quality") {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            GraphicsQuality.entries.forEach { q ->
                                SmallChoiceChip(
                                    label = q.label,
                                    selected = state.graphicsQuality == q,
                                    onClick = { onGraphicsQuality(q) },
                                    testTag = "settings_gfx_${q.name.lowercase()}",
                                )
                            }
                        }
                    }
                }
                item {
                    SettingsRowCard("Default Time of Day") {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            TimePreset.entries.forEach { tp ->
                                SmallChoiceChip(
                                    label = tp.label,
                                    selected = state.timePreset == tp,
                                    onClick = { onTimePreset(tp) },
                                    testTag = "settings_time_${tp.name.lowercase()}",
                                )
                            }
                        }
                    }
                }
                item {
                    SettingsRowCard("Default Weather") {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            WeatherType.entries.forEach { wp ->
                                SmallChoiceChip(
                                    label = wp.label,
                                    selected = state.weatherPreset == wp,
                                    onClick = { onWeatherPreset(wp) },
                                    testTag = "settings_weather_${wp.name.lowercase()}",
                                )
                            }
                        }
                    }
                }
                item {
                    SettingsRowCard("Offline Save Data") {
                        Surface(
                            onClick = onResetProgress,
                            modifier = Modifier.testTag("settings_reset_button"),
                            shape = RoundedCornerShape(10.dp),
                            color = BrakeRed.copy(alpha = 0.25f),
                            border = BorderStroke(1.dp, BrakeRed),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(Icons.Rounded.Refresh, null, tint = BrakeRed, modifier = Modifier.size(18.dp))
                                Text("RESET PROGRESS", style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp), color = WarmCream)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsRowCard(title: String, control: @Composable () -> Unit) {
    Surface(
        color = ForestSurface,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, ForestBorder),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(title, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold), color = WarmCream)
            control()
        }
    }
}
