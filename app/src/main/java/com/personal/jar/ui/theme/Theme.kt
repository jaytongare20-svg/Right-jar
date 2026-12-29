package com.personal.jar.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

data class JarExtendedColors(
    val hairline: Color = JarHairline,
    val gamingAccent: Color = JarGamingAmber,
    val gamingContainer: Color = JarGamingContainer,
    val focusAccent: Color = JarFocusEmerald,
    val focusContainer: Color = JarFocusContainer,
    val mediaAccent: Color = JarMediaViolet,
    val mediaContainer: Color = JarMediaContainer,
    val killAccent: Color = JarKillCrimson,
    val killContainer: Color = JarKillContainer,
    val textMuted: Color = JarTextMuted
)

val LocalJarColors = staticCompositionLocalOf { JarExtendedColors() }

private val JarDarkColorScheme = darkColorScheme(
    primary = JarCyan,
    onPrimary = JarOnCyan,
    primaryContainer = JarCyanContainer,
    onPrimaryContainer = JarCyan,
    secondary = JarFocusEmerald,
    onSecondary = JarObsidian,
    secondaryContainer = JarFocusContainer,
    onSecondaryContainer = JarFocusEmerald,
    tertiary = JarGamingAmber,
    onTertiary = JarObsidian,
    tertiaryContainer = JarGamingContainer,
    onTertiaryContainer = JarGamingAmber,
    error = JarKillCrimson,
    onError = Color.White,
    errorContainer = JarKillContainer,
    onErrorContainer = JarKillCrimson,
    background = JarObsidian,
    onBackground = JarTextPrimary,
    surface = JarSurface,
    onSurface = JarTextPrimary,
    surfaceVariant = JarSurfaceHigh,
    onSurfaceVariant = JarTextSecondary,
    surfaceContainerLowest = JarObsidian,
    surfaceContainerLow = JarSurfaceLow,
    surfaceContainer = JarSurface,
    surfaceContainerHigh = JarSurfaceHigh,
    surfaceContainerHighest = JarSurfaceHighest,
    outline = JarHairline,
    outlineVariant = JarHairline.copy(alpha = 0.65f)
)

private val JarShapes = Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

@Composable
fun JarShellTheme(content: @Composable () -> Unit) {
    val extended = JarExtendedColors()
    CompositionLocalProvider(LocalJarColors provides extended) {
        MaterialTheme(
            colorScheme = JarDarkColorScheme,
            typography = JarTypography,
            shapes = JarShapes,
            content = content
        )
    }
}

object JarTheme {
    val extended: JarExtendedColors
        @Composable get() = LocalJarColors.current
}
