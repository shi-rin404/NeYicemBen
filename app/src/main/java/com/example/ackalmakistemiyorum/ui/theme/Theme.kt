package com.example.ackalmakistemiyorum.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val BlackColorScheme = darkColorScheme(
    primary = SageLight,
    secondary = OliveLight,
    tertiary = ClayLight,
    background = Color.Black,
    surface = Color.Black,
    onBackground = Color(0xFFF0F0F0),
    onSurface = Color(0xFFF0F0F0),
    onSurfaceVariant = Color(0xFFC8CAC5),
    surfaceDim = Color.Black,
    surfaceBright = Color(0xFF292929),
    surfaceContainerLowest = Color.Black,
    surfaceContainerLow = Color(0xFF101010),
    surfaceContainer = Color(0xFF171717),
    surfaceContainerHigh = Color(0xFF202020),
    surfaceContainerHighest = Color(0xFF292929)
)

private val LightColorScheme = lightColorScheme(
    primary = SageDark,
    secondary = OliveDark,
    tertiary = ClayDark
)

@Composable
fun AcKalmakIstemiyorumTheme(
    blackTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (blackTheme) BlackColorScheme else LightColorScheme,
        typography = Typography,
        content = content
    )
}
