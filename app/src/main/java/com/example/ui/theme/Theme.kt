package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val Sa4cDarkColorScheme = darkColorScheme(
    primary = CyanElectric,
    onPrimary = ObsidianDeep,
    primaryContainer = CyanDeep,
    onPrimaryContainer = CyanSoft,
    secondary = EmeraldCore,
    onSecondary = ObsidianDeep,
    secondaryContainer = EmeraldContainerDark,
    onSecondaryContainer = Color(0xFFA7F3D0),
    tertiary = AmberWarn,
    onTertiary = ObsidianDeep,
    background = ObsidianDeep,
    onBackground = SlateTextPrimaryDark,
    surface = ObsidianSurface,
    onSurface = SlateTextPrimaryDark,
    surfaceVariant = ObsidianContainer,
    onSurfaceVariant = SlateTextSecondaryDark,
    surfaceContainerLow = ObsidianSurface,
    surfaceContainer = ObsidianContainer,
    surfaceContainerHigh = ObsidianContainerHigh,
    outline = OutlineDark,
    error = CrimsonFault,
    onError = Color.White
)

private val Sa4cLightColorScheme = lightColorScheme(
    primary = CyanLightPrimary,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFCFF4FC),
    onPrimaryContainer = Color(0xFF002028),
    secondary = EmeraldLightSecondary,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFD1FAE5),
    onSecondaryContainer = Color(0xFF022C1D),
    tertiary = Color(0xFFB45309),
    onTertiary = Color.White,
    background = PorcelainLight,
    onBackground = SlateTextPrimaryLight,
    surface = SurfaceWhite,
    onSurface = SlateTextPrimaryLight,
    surfaceVariant = SurfaceBlueTint,
    onSurfaceVariant = SlateTextSecondaryLight,
    surfaceContainerLow = PorcelainLight,
    surfaceContainer = SurfaceBlueTint,
    surfaceContainerHigh = SurfaceBlueTintHigh,
    outline = OutlineLight,
    error = Color(0xFFDC2626),
    onError = Color.White
)

val Sa4cShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp)
)

@Composable
fun Sa4cTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) Sa4cDarkColorScheme else Sa4cLightColorScheme
    MaterialTheme(
        colorScheme = colorScheme,
        typography = Sa4cTypography,
        shapes = Sa4cShapes,
        content = content
    )
}
