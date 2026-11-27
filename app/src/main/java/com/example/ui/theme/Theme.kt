package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val InstaPilotDarkColorScheme = darkColorScheme(
    primary = VioletPrimary,
    onPrimary = Color(0xFF160836),
    primaryContainer = VioletContainer,
    onPrimaryContainer = OnVioletContainer,
    secondary = ElectricBlue,
    onSecondary = Color(0xFF061E38),
    secondaryContainer = BlueContainer,
    onSecondaryContainer = OnBlueContainer,
    tertiary = EmeraldSuccess,
    onTertiary = Color(0xFF032117),
    tertiaryContainer = EmeraldContainer,
    onTertiaryContainer = Color(0xFFA7F3D0),
    background = ObsidianBlack,
    onBackground = TextPrimary,
    surface = DeepSpaceSurface,
    onSurface = TextPrimary,
    surfaceVariant = CardSurfaceDark,
    onSurfaceVariant = TextSecondary,
    surfaceContainerLow = DeepSpaceSurface,
    surfaceContainer = CardSurfaceDark,
    surfaceContainerHigh = ElevatedCardDark,
    outline = GlassBorderSubtle,
    outlineVariant = Color(0xFF211E36),
    error = CoralError,
    onError = Color(0xFF2E070D),
    errorContainer = CoralContainer,
    onErrorContainer = Color(0xFFFCA5A5)
)

val InstaPilotShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

object InstaPilotGradients {
    val HeroBackdrop = Brush.linearGradient(
        colors = listOf(
            Color(0xFF1B103B),
            Color(0xFF0D142E),
            ObsidianBlack
        ),
        start = Offset(0f, 0f),
        end = Offset(1000f, 900f)
    )

    val PurpleBlueAccent = Brush.linearGradient(
        colors = listOf(VioletDeep, CobaltBlue)
    )

    val VioletGlowBorder = Brush.linearGradient(
        colors = listOf(
            VioletPrimary.copy(alpha = 0.55f),
            ElectricBlue.copy(alpha = 0.35f),
            GlassBorderSubtle.copy(alpha = 0.4f)
        )
    )

    val CardGradient = Brush.linearGradient(
        colors = listOf(
            ElevatedCardDark.copy(alpha = 0.95f),
            CardSurfaceDark.copy(alpha = 0.98f)
        )
    )
}

@Composable
fun InstaPilotTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = InstaPilotDarkColorScheme,
        typography = InstaPilotTypography,
        shapes = InstaPilotShapes,
        content = content
    )
}
