package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MonetizationOn
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.game.gl.GlMath
import com.example.game.gl.WorldData
import com.example.game.physics.HudSnapshot
import com.example.ui.theme.BrakeRed
import com.example.ui.theme.ForestBorder
import com.example.ui.theme.ForestGlass
import com.example.ui.theme.ForestSurfaceElevated
import com.example.ui.theme.ForestVoid
import com.example.ui.theme.MarigoldBright
import com.example.ui.theme.MarigoldGold
import com.example.ui.theme.MutedSage
import com.example.ui.theme.PedalGreen
import com.example.ui.theme.PedalGreenBright
import com.example.ui.theme.TractorCrimson
import com.example.ui.theme.WarmCream
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun CoinBadge(coins: Int, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        color = ForestGlass,
        shape = RoundedCornerShape(50),
        border = BorderStroke(1.2.dp, MarigoldGold.copy(alpha = 0.7f)),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.MonetizationOn,
                contentDescription = "Coins",
                tint = MarigoldBright,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = "%,d".format(coins),
                style = MaterialTheme.typography.labelMedium.copy(fontSize = 14.sp),
                color = WarmCream,
            )
        }
    }
}

@Composable
fun GameMenuButton(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier,
    isPrimary: Boolean = false,
    accentColor: Color = MarigoldGold,
) {
    val bgBrush = if (isPrimary) {
        Brush.horizontalGradient(listOf(TractorCrimson, Color(0xFFB52517)))
    } else {
        Brush.horizontalGradient(listOf(ForestGlass, Color(0xD91A2E1E)))
    }
    val borderColor = if (isPrimary) MarigoldBright else accentColor.copy(alpha = 0.45f)

    Box(
        modifier = modifier
            .height(48.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(bgBrush)
            .border(1.4.dp, borderColor, RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .testTag(testTag)
            .padding(horizontal = 16.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (isPrimary) MarigoldBright else accentColor,
                modifier = Modifier.size(21.dp),
            )
            Text(
                text = label.uppercase(),
                style = MaterialTheme.typography.labelLarge.copy(
                    fontSize = if (isPrimary) 16.sp else 14.sp,
                    letterSpacing = 1.1.sp,
                ),
                color = WarmCream,
            )
        }
    }
}

@Composable
fun StarRow(stars: Int, size: Dp = 16.dp) {
    Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
        for (i in 1..3) {
            Icon(
                imageVector = if (i <= stars) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                contentDescription = null,
                tint = if (i <= stars) MarigoldBright else MutedSage.copy(alpha = 0.5f),
                modifier = Modifier.size(size),
            )
        }
    }
}

@Composable
fun StatBar(label: String, value: Float, color: Color = MarigoldGold) {
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MutedSage)
            Text("${(value * 100).toInt()}%", style = MaterialTheme.typography.labelSmall, color = WarmCream)
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(Color.Black.copy(alpha = 0.45f)),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(value.coerceIn(0.05f, 1f))
                    .height(6.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(color),
            )
        }
    }
}

/**
 * Ergonomic multi-touch interactive Steering Wheel.
 * Tracks angular drag around center up to ±125° and smoothly snaps back when released.
 */
@Composable
fun SteeringWheelControl(
    onSteeringChanged: (Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    var wheelAngleDeg by remember { mutableFloatStateOf(0f) }
    var lastTouchAngle by remember { mutableFloatStateOf(0f) }

    Box(
        modifier = modifier
            .size(136.dp)
            .testTag("steering_wheel_control")
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragStart = { offset ->
                        val cx = size.width * 0.5f
                        val cy = size.height * 0.5f
                        lastTouchAngle = atan2(offset.y - cy, offset.x - cx) * (180f / PI.toFloat())
                    },
                    onDrag = { change, _ ->
                        change.consume()
                        val cx = size.width * 0.5f
                        val cy = size.height * 0.5f
                        val cur = atan2(change.position.y - cy, change.position.x - cx) * (180f / PI.toFloat())
                        var delta = cur - lastTouchAngle
                        if (delta > 180f) delta -= 360f
                        if (delta < -180f) delta += 360f
                        lastTouchAngle = cur
                        wheelAngleDeg = (wheelAngleDeg + delta).coerceIn(-120f, 120f)
                        onSteeringChanged(wheelAngleDeg / 120f)
                    },
                    onDragEnd = {
                        wheelAngleDeg = 0f
                        onSteeringChanged(0f)
                    },
                    onDragCancel = {
                        wheelAngleDeg = 0f
                        onSteeringChanged(0f)
                    },
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val radius = size.minDimension * 0.43f
            val center = Offset(size.width * 0.5f, size.height * 0.5f)
            // Soft outer halo
            drawCircle(Color(0x550E1A10), radius + 6.dp.toPx(), center)
            rotate(degrees = wheelAngleDeg, pivot = center) {
                // Dark rubber rim
                drawCircle(
                    color = Color(0xFF1D2220),
                    radius = radius,
                    center = center,
                    style = Stroke(width = 14.dp.toPx()),
                )
                // Inner warm grip highlight
                drawCircle(
                    color = Color(0xFF3E4440),
                    radius = radius,
                    center = center,
                    style = Stroke(width = 4.dp.toPx()),
                )
                // Marigold top-center orientation marker strip
                drawArc(
                    color = MarigoldGold,
                    startAngle = -102f,
                    sweepAngle = 24f,
                    useCenter = false,
                    topLeft = Offset(center.x - radius, center.y - radius),
                    size = Size(radius * 2f, radius * 2f),
                    style = Stroke(width = 10.dp.toPx(), cap = StrokeCap.Round),
                )
                // Three classic metallic tractor spokes
                for (angle in listOf(90f, 210f, 330f)) {
                    val rad = angle * GlMath.DEG2RAD
                    drawLine(
                        color = Color(0xFFB8C0C5),
                        start = center,
                        end = Offset(center.x + cos(rad) * (radius - 2.dp.toPx()), center.y + sin(rad) * (radius - 2.dp.toPx())),
                        strokeWidth = 9.dp.toPx(),
                        cap = StrokeCap.Round,
                    )
                }
                // Center horn boss emblem
                drawCircle(TractorCrimson, 16.dp.toPx(), center)
                drawCircle(MarigoldGold, 16.dp.toPx(), center, style = Stroke(width = 2.dp.toPx()))
                drawCircle(MarigoldBright, 5.dp.toPx(), center)
            }
        }
    }
}

/**
 * Hold-sensitive multi-touch pedal (Accelerator or Brake).
 * Works independently while player steers with the other thumb!
 */
@Composable
fun PedalControl(
    label: String,
    isGas: Boolean,
    onPressedChanged: (Boolean) -> Unit,
    testTag: String,
    modifier: Modifier = Modifier,
) {
    var pressed by remember { mutableStateOf(false) }
    val activeColor = if (isGas) PedalGreenBright else BrakeRed
    val baseColor = if (isGas) PedalGreen else Color(0xFFB52222)

    Box(
        modifier = modifier
            .width(if (isGas) 74.dp else 64.dp)
            .height(if (isGas) 108.dp else 86.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(
                Brush.verticalGradient(
                    if (pressed) listOf(activeColor, baseColor)
                    else listOf(Color(0xD91A281E), Color(0xE60E1710))
                )
            )
            .border(
                width = if (pressed) 2.5.dp else 1.5.dp,
                color = if (pressed) WarmCream else activeColor.copy(alpha = 0.85f),
                shape = RoundedCornerShape(14.dp),
            )
            .testTag(testTag)
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent()
                        val anyDown = event.changes.any { it.pressed && !it.changedToUpIgnoreConsumed() }
                        if (anyDown != pressed) {
                            pressed = anyDown
                            onPressedChanged(anyDown)
                        }
                    }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            // Metal tread grooves
            for (i in 0..3) {
                Box(
                    modifier = Modifier
                        .width(if (isGas) 42.dp else 34.dp)
                        .height(5.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(if (pressed) WarmCream.copy(alpha = 0.85f) else activeColor.copy(alpha = 0.65f)),
                )
            }
            Spacer(Modifier.height(2.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(fontSize = 11.sp),
                color = WarmCream,
            )
        }
    }
}

/**
 * Compact circular Indian village mini-radar compass.
 */
@Composable
fun MiniRadarCompass(
    hud: HudSnapshot,
    modifier: Modifier = Modifier,
) {
    val worldSpan = WorldData.HALF_SIZE * 2f
    Box(
        modifier = modifier
            .size(86.dp)
            .clip(CircleShape)
            .background(Color(0xB80E1A10))
            .border(1.5.dp, ForestBorder, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize().padding(6.dp)) {
            val w = size.width
            val h = size.height
            val cx = w * 0.5f
            val cy = h * 0.5f
            val scale = w / worldSpan

            // Village roads cross
            drawLine(Color(0x55AAAAAA), Offset(cx, 0f), Offset(cx, h), strokeWidth = 4f)
            drawLine(Color(0x55AAAAAA), Offset(0f, cy), Offset(w, cy), strokeWidth = 3.5f)
            // Farm plot rectangle
            val fx = cx + WorldData.FARM_MIN_X * scale
            val fz = cy - WorldData.FARM_MAX_Z * scale
            drawRoundRect(
                Color(0x55D4A017),
                topLeft = Offset(fx, fz),
                size = Size((WorldData.FARM_MAX_X - WorldData.FARM_MIN_X) * scale, (WorldData.FARM_MAX_Z - WorldData.FARM_MIN_Z) * scale),
                cornerRadius = CornerRadius(3f, 3f),
            )
            // Mud pit indicator
            drawCircle(Color(0x66A66B2F), 5.dp.toPx(), Offset(cx + 48f * scale, cy - 22f * scale))

            // Trolley dot
            val trx = cx + hud.trolleyX * scale
            val trz = cy - hud.trolleyZ * scale
            drawCircle(Color(0xFF42A5F5), 3.dp.toPx(), Offset(trx, trz))

            // Target golden beacon dot
            if (hud.hasTarget) {
                val tx = cx + hud.targetX * scale
                val tz = cy - hud.targetZ * scale
                drawCircle(MarigoldBright, 4.5.dp.toPx(), Offset(tx, tz))
                drawCircle(TractorCrimson, 2.dp.toPx(), Offset(tx, tz))
            }

            // Player tractor heading arrow
            val px = cx + hud.tractorX * scale
            val py = cy - hud.tractorZ * scale
            rotate(degrees = -hud.tractorYawDeg + 180f, pivot = Offset(px, py)) {
                val path = Path().apply {
                    moveTo(px, py - 5.dp.toPx())
                    lineTo(px - 3.8.dp.toPx(), py + 4.dp.toPx())
                    lineTo(px + 3.8.dp.toPx(), py + 4.dp.toPx())
                    close()
                }
                drawPath(path, WarmCream)
            }
        }
        Text(
            "N",
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp, fontWeight = FontWeight.Bold),
            color = MarigoldBright,
            modifier = Modifier.align(Alignment.TopCenter).padding(top = 1.dp),
        )
    }
}

@Composable
fun RpmSpeedGauge(
    speedKmh: Int,
    rpmNormalized: Float,
    gear: Int,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .size(width = 112.dp, height = 68.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(ForestGlass)
            .border(1.2.dp, ForestBorder, RoundedCornerShape(14.dp))
            .padding(horizontal = 8.dp, vertical = 5.dp),
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val arcSize = Size(size.width * 0.92f, size.height * 1.45f)
            val topLeft = Offset(size.width * 0.04f, size.height * 0.08f)
            drawArc(
                color = Color.White.copy(alpha = 0.14f),
                startAngle = 195f,
                sweepAngle = 150f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = 5.dp.toPx(), cap = StrokeCap.Round),
            )
            val rpmColor = when {
                rpmNormalized > 0.85f -> BrakeRed
                rpmNormalized > 0.60f -> MarigoldBright
                else -> PedalGreenBright
            }
            drawArc(
                color = rpmColor,
                startAngle = 195f,
                sweepAngle = 150f * rpmNormalized.coerceIn(0.08f, 1f),
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = 5.dp.toPx(), cap = StrokeCap.Round),
            )
        }
        Column(
            modifier = Modifier.align(Alignment.BottomCenter),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = "$speedKmh",
                    style = MaterialTheme.typography.headlineMedium.copy(fontSize = 26.sp, lineHeight = 26.sp),
                    color = WarmCream,
                )
                Text(
                    text = "KM/H",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                    color = MutedSage,
                    modifier = Modifier.padding(bottom = 3.dp),
                )
            }
            val gearText = when (gear) {
                -1 -> "GEAR R"
                0 -> "NEUTRAL"
                else -> "GEAR $gear"
            }
            Text(
                text = gearText,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                color = if (gear == -1) BrakeRed else MarigoldBright,
            )
        }
    }
}

@Composable
fun HudRoundIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    testTag: String,
    active: Boolean = false,
    activeColor: Color = MarigoldGold,
    label: String? = null,
) {
    Surface(
        onClick = onClick,
        modifier = Modifier.testTag(testTag),
        shape = RoundedCornerShape(12.dp),
        color = if (active) activeColor.copy(alpha = 0.90f) else ForestGlass,
        border = BorderStroke(1.2.dp, if (active) WarmCream else ForestBorder),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = if (label != null) 10.dp else 10.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = if (active) ForestVoid else WarmCream,
                modifier = Modifier.size(20.dp),
            )
            if (label != null) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge.copy(fontSize = 11.sp),
                    color = if (active) ForestVoid else WarmCream,
                )
            }
        }
    }
}

@Composable
fun SmallChoiceChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        modifier = modifier.height(40.dp).testTag(testTag),
        shape = RoundedCornerShape(10.dp),
        color = if (selected) MarigoldGold else ForestSurfaceElevated.copy(alpha = 0.85f),
        border = BorderStroke(1.dp, if (selected) WarmCream else ForestBorder),
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 12.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp),
                color = if (selected) ForestVoid else WarmCream,
            )
        }
    }
}
