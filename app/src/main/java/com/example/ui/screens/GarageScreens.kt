package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MonetizationOn
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RvHookup
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.game.GameUiState
import com.example.game.data.BODY_PAINTS
import com.example.game.data.BumperStyle
import com.example.game.data.CanopyStyle
import com.example.game.data.MISSION_LIST
import com.example.game.data.MissionSpec
import com.example.game.data.PaintSwatch
import com.example.game.data.RIM_PAINTS
import com.example.game.data.TRACTOR_CATALOG
import com.example.game.data.TROLLEY_PAINTS
import com.example.game.data.TractorCustomization
import com.example.game.data.WeatherType
import com.example.ui.components.CoinBadge
import com.example.ui.components.SmallChoiceChip
import com.example.ui.components.StarRow
import com.example.ui.components.StatBar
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

@Composable
fun SelectTractorScreen(
    state: GameUiState,
    onBack: () -> Unit,
    onPreviewTractor: (String) -> Unit,
    onSelectOrBuy: (String) -> Unit,
    onDragRotate: (Float) -> Unit,
) {
    val curIdx = TRACTOR_CATALOG.indexOfFirst { it.id == state.previewTractorId }.coerceAtLeast(0)
    val spec = TRACTOR_CATALOG[curIdx]
    val owned = spec.id in state.ownedTractorIds
    val equipped = spec.id == state.selectedTractorId

    Box(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                detectHorizontalDragGestures { _, dragAmount -> onDragRotate(dragAmount) }
            }
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 16.dp, vertical = 10.dp),
    ) {
        // Top header bar
        Row(
            modifier = Modifier.fillMaxWidth().align(Alignment.TopCenter),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("tractor_back_button")) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back", tint = WarmCream)
                }
                Text("SELECT TRACTOR", style = MaterialTheme.typography.headlineMedium, color = WarmCream)
            }
            CoinBadge(state.coins)
        }

        // Right-side stat spec card (keeps center 3D tractor clearly visible!)
        Surface(
            color = ForestGlass,
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.3.dp, ForestBorder),
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .width(245.dp),
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(7.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(spec.brand.uppercase(), style = MaterialTheme.typography.labelSmall, color = MarigoldBright)
                    Text("${spec.horsePower} HP", style = MaterialTheme.typography.labelMedium, color = PedalGreenBright)
                }
                Text(spec.model, style = MaterialTheme.typography.titleLarge, color = WarmCream)
                Text(spec.tagline, style = MaterialTheme.typography.bodyMedium, color = SoftCream)
                Spacer(Modifier.height(2.dp))
                StatBar("Engine Torque", (spec.torqueFactor / 1.7f).coerceIn(0.3f, 1f), MarigoldGold)
                StatBar("Top Speed", (spec.maxSpeedKmh / 62f).coerceIn(0.3f, 1f), PedalGreenBright)
                StatBar("Mud Traction", (spec.mudGrip / 1.3f).coerceIn(0.3f, 1f), Color(0xFF42A5F5))

                Spacer(Modifier.height(4.dp))
                Button(
                    onClick = { onSelectOrBuy(spec.id) },
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("tractor_action_button"),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = when {
                            equipped -> PedalGreen
                            owned -> MarigoldGold
                            else -> TractorCrimson
                        },
                        contentColor = if (owned && !equipped) ForestVoid else WarmCream,
                    ),
                ) {
                    Icon(
                        imageVector = when {
                            equipped -> Icons.Rounded.Check
                            owned -> Icons.Rounded.PlayArrow
                            else -> Icons.Rounded.Lock
                        },
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = when {
                            equipped -> "EQUIPPED"
                            owned -> "EQUIP TRACTOR"
                            else -> "BUY %,d".format(spec.price)
                        },
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
                state.statusBanner?.let {
                    Text(it, style = MaterialTheme.typography.labelSmall, color = MarigoldBright)
                }
            }
        }

        // Bottom selector strip with Prev / Next arrows
        Row(
            modifier = Modifier.align(Alignment.BottomStart).padding(bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Surface(
                onClick = {
                    val prev = (curIdx - 1 + TRACTOR_CATALOG.size) % TRACTOR_CATALOG.size
                    onPreviewTractor(TRACTOR_CATALOG[prev].id)
                },
                shape = CircleShape,
                color = ForestGlass,
                border = BorderStroke(1.2.dp, ForestBorder),
                modifier = Modifier.size(48.dp).testTag("tractor_prev_button"),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Previous", tint = WarmCream)
                }
            }
            Surface(
                color = ForestGlass,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, ForestBorder),
            ) {
                Text(
                    "${curIdx + 1} / ${TRACTOR_CATALOG.size}  •  Drag to rotate",
                    style = MaterialTheme.typography.labelSmall,
                    color = SoftCream,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                )
            }
            Surface(
                onClick = {
                    val next = (curIdx + 1) % TRACTOR_CATALOG.size
                    onPreviewTractor(TRACTOR_CATALOG[next].id)
                },
                shape = CircleShape,
                color = ForestGlass,
                border = BorderStroke(1.2.dp, ForestBorder),
                modifier = Modifier.size(48.dp).testTag("tractor_next_button"),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowForward, "Next", tint = WarmCream)
                }
            }
        }
    }
}

@Composable
fun GarageScreen(
    state: GameUiState,
    custom: TractorCustomization,
    onBack: () -> Unit,
    onDragRotate: (Float) -> Unit,
    onToggleTrolley: () -> Unit,
    onBodyPaint: (Int) -> Unit,
    onRimPaint: (Int) -> Unit,
    onTrolleyPaint: (Int) -> Unit,
    onCanopy: (CanopyStyle) -> Unit,
    onBumper: (BumperStyle) -> Unit,
    onChromeExhaust: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                detectHorizontalDragGestures { _, dragAmount -> onDragRotate(dragAmount) }
            }
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 14.dp, vertical = 8.dp),
    ) {
        // Header
        Row(
            modifier = Modifier.fillMaxWidth().align(Alignment.TopCenter),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("garage_back_button")) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back", tint = WarmCream)
                }
                Column {
                    Text("TRACTOR GARAGE", style = MaterialTheme.typography.headlineMedium, color = WarmCream)
                    Text("Drag horizontally to spin 360°", style = MaterialTheme.typography.labelSmall, color = SoftCream)
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Surface(
                    onClick = onToggleTrolley,
                    shape = RoundedCornerShape(10.dp),
                    color = ForestGlass,
                    border = BorderStroke(1.dp, ForestBorder),
                    modifier = Modifier.testTag("garage_toggle_trolley_button"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Icon(Icons.Rounded.RvHookup, null, tint = MarigoldBright, modifier = Modifier.size(18.dp))
                        Text("TROLLEY VIEW", style = MaterialTheme.typography.labelSmall, color = WarmCream)
                    }
                }
                CoinBadge(state.coins)
            }
        }

        // Right customization panel
        Surface(
            color = ForestGlass,
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.3.dp, ForestBorder),
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(top = 48.dp)
                .width(275.dp)
                .fillMaxHeight(),
        ) {
            LazyColumn(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                item {
                    PaintSwatchRow("BODY PAINT", BODY_PAINTS, custom.bodyPaintIndex, "garage_body", onBodyPaint)
                }
                item {
                    PaintSwatchRow("WHEEL RIMS", RIM_PAINTS, custom.rimPaintIndex, "garage_rim", onRimPaint)
                }
                item {
                    PaintSwatchRow("TROLLEY PAINT", TROLLEY_PAINTS, custom.trolleyPaintIndex, "garage_trolley", onTrolleyPaint)
                }
                item {
                    Text("CANOPY / ROOF", style = MaterialTheme.typography.labelSmall, color = MarigoldBright)
                    Spacer(Modifier.height(4.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        itemsIndexed(CanopyStyle.entries) { _, st ->
                            val lbl = if (st.price > 0 && custom.canopyStyle != st) "${st.label} (${st.price})" else st.label
                            SmallChoiceChip(lbl, custom.canopyStyle == st, { onCanopy(st) }, "garage_canopy_${st.name.lowercase()}")
                        }
                    }
                }
                item {
                    Text("FRONT BUMPER", style = MaterialTheme.typography.labelSmall, color = MarigoldBright)
                    Spacer(Modifier.height(4.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        itemsIndexed(BumperStyle.entries) { _, st ->
                            val lbl = if (st.price > 0 && custom.bumperStyle != st) "${st.label} (${st.price})" else st.label
                            SmallChoiceChip(lbl, custom.bumperStyle == st, { onBumper(st) }, "garage_bumper_${st.name.lowercase()}")
                        }
                    }
                }
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("CHROME EXHAUST", style = MaterialTheme.typography.labelSmall, color = MarigoldBright)
                        SmallChoiceChip(
                            label = if (custom.chromeExhaust) "CHROME ON" else "MATTE BLACK",
                            selected = custom.chromeExhaust,
                            onClick = onChromeExhaust,
                            testTag = "garage_chrome_exhaust",
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PaintSwatchRow(
    title: String,
    swatches: List<PaintSwatch>,
    selectedIdx: Int,
    tagPrefix: String,
    onSelect: (Int) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Text(title, style = MaterialTheme.typography.labelSmall, color = MarigoldBright)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            itemsIndexed(swatches) { idx, sw ->
                val isSel = idx == selectedIdx
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(Color(sw.colorInt))
                        .border(if (isSel) 2.5.dp else 1.dp, if (isSel) WarmCream else Color.Black.copy(alpha = 0.5f), CircleShape)
                        .clickable { onSelect(idx) }
                        .testTag("${tagPrefix}_$idx"),
                    contentAlignment = Alignment.Center,
                ) {
                    if (isSel) {
                        Icon(Icons.Rounded.Check, null, tint = if (idx == 6) ForestVoid else WarmCream, modifier = Modifier.size(16.dp))
                    }
                }
            }
        }
    }
}

@Composable
fun MissionsScreen(
    state: GameUiState,
    onBack: () -> Unit,
    onStartMission: (MissionSpec) -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(listOf(Color(0xF00B160D), Color(0xF5122115)))
            )
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 16.dp, vertical = 10.dp),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("missions_back_button")) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back", tint = WarmCream)
                    }
                    Column {
                        Text("CHALLENGING MISSIONS", style = MaterialTheme.typography.headlineMedium, color = WarmCream)
                        val totalStars = state.missionRecords.values.sumOf { it.bestStars }
                        Text("Progress: $totalStars / ${MISSION_LIST.size * 3} Stars", style = MaterialTheme.typography.labelSmall, color = MarigoldBright)
                    }
                }
                CoinBadge(state.coins)
            }
            Spacer(Modifier.height(8.dp))

            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 250.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                items(MISSION_LIST) { mission ->
                    val record = state.missionRecords[mission.id]
                    val isRain = mission.weather == WeatherType.RAIN
                    val isNight = mission.startHour >= 19f || mission.startHour < 5.5f
                    Surface(
                        onClick = { onStartMission(mission) },
                        shape = RoundedCornerShape(14.dp),
                        color = ForestSurface,
                        border = BorderStroke(1.2.dp, if ((record?.bestStars ?: 0) > 0) PedalGreenBright.copy(alpha = 0.6f) else ForestBorder),
                        modifier = Modifier.testTag("mission_card_${mission.id}"),
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text("LEVEL ${mission.id} • ${mission.difficulty.uppercase()}", style = MaterialTheme.typography.labelSmall, color = MarigoldBright)
                                StarRow(record?.bestStars ?: 0, size = 15.dp)
                            }
                            Text(mission.title, style = MaterialTheme.typography.titleLarge.copy(fontSize = 17.sp), color = WarmCream)
                            Text(mission.description, style = MaterialTheme.typography.bodyMedium, color = SoftCream, maxLines = 2)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = when {
                                            isRain -> Icons.Rounded.WaterDrop
                                            isNight -> Icons.Rounded.NightsStay
                                            else -> Icons.Rounded.WbSunny
                                        },
                                        contentDescription = null,
                                        tint = when {
                                            isRain -> MonsoonBlue
                                            isNight -> Color(0xFF90CAF9)
                                            else -> MarigoldBright
                                        },
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Text(mission.cargo.displayName, style = MaterialTheme.typography.labelSmall, color = MutedSage)
                                }
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Icon(Icons.Rounded.MonetizationOn, null, tint = MarigoldBright, modifier = Modifier.size(15.dp))
                                    Text("+${mission.rewardCoins}", style = MaterialTheme.typography.labelMedium, color = MarigoldBright)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
