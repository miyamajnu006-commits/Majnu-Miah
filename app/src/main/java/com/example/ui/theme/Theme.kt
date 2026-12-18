package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp

private val LosSantoshColorScheme = darkColorScheme(
    primary = SunsetGold,
    onPrimary = MidnightAsphalt,
    primaryContainer = SunsetGoldDark,
    onPrimaryContainer = TextPrimary,
    secondary = ElectricCyan,
    onSecondary = MidnightAsphalt,
    secondaryContainer = ElevatedSlate,
    onSecondaryContainer = TextPrimary,
    tertiary = ViceCoral,
    onTertiary = TextPrimary,
    background = MidnightAsphalt,
    onBackground = TextPrimary,
    surface = DeepCarbon,
    onSurface = TextPrimary,
    surfaceVariant = ElevatedSlate,
    onSurfaceVariant = TextSecondary,
    error = ViceCoral,
    onError = TextPrimary,
    outline = GlassBorder,
)

private val LosSantoshShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
)

@Composable
fun LosSantoshTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = LosSantoshColorScheme,
        typography = LosSantoshTypography,
        shapes = LosSantoshShapes,
        content = content,
    )
}
