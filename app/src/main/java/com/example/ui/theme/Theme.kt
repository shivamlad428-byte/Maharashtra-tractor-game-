package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val TractorDarkColorScheme = darkColorScheme(
    primary = MarigoldGold,
    onPrimary = ForestVoid,
    primaryContainer = TractorCrimson,
    onPrimaryContainer = WarmCream,
    secondary = PedalGreen,
    onSecondary = WarmCream,
    secondaryContainer = ForestSurfaceElevated,
    onSecondaryContainer = MarigoldBright,
    tertiary = MonsoonBlue,
    onTertiary = WarmCream,
    background = ForestVoid,
    onBackground = WarmCream,
    surface = ForestSurface,
    onSurface = WarmCream,
    surfaceVariant = ForestSurfaceElevated,
    onSurfaceVariant = SoftCream,
    error = BrakeRed,
    onError = WarmCream,
    outline = ForestBorder,
)

private val TractorShapes = Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
)

@Composable
fun TractorMasterTheme(
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = TractorDarkColorScheme,
        typography = Typography,
        shapes = TractorShapes,
        content = content,
    )
}
