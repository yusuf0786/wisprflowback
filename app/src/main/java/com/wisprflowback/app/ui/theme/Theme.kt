package com.wisprflowback.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import com.wisprflowback.app.core.model.ThemeMode

private val ColorContainerLight = androidx.compose.ui.graphics.Color(0xFFE7E7FF)
private val ColorContainerDark = androidx.compose.ui.graphics.Color(0xFF2B2D5C)

private val LightColors = lightColorScheme(
    primary = IndigoPrimary,
    onPrimary = LightSurface,
    primaryContainer = ColorContainerLight,
    onPrimaryContainer = IndigoDark,
    secondary = CoralAccent,
    onSecondary = LightSurface,
    background = LightBackground,
    onBackground = LightOnBackground,
    surface = LightSurface,
    onSurface = LightOnSurface,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = LightOnSurfaceVariant,
    outline = LightOutline,
    error = CrimsonError
)

private val DarkColors = darkColorScheme(
    primary = IndigoLight,
    onPrimary = DarkBackground,
    primaryContainer = ColorContainerDark,
    onPrimaryContainer = DarkOnSurface,
    secondary = CoralAccent,
    onSecondary = DarkBackground,
    background = DarkBackground,
    onBackground = DarkOnBackground,
    surface = DarkSurface,
    onSurface = DarkOnSurface,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkOnSurfaceVariant,
    outline = DarkOutline,
    error = CrimsonError
)

@Composable
fun WisprFlowBackTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    content: @Composable () -> Unit
) {
    val darkTheme = when (themeMode) {
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        typography = WisprTypography,
        content = content
    )
}
