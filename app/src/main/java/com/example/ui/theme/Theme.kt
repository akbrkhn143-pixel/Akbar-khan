package com.example.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

private val LightColorScheme = lightColorScheme(
    primary = FleetNavy800,
    onPrimary = Color.White,
    primaryContainer = FleetNavy100,
    onPrimaryContainer = FleetNavy900,
    secondary = FleetAmber600,
    onSecondary = Color.White,
    secondaryContainer = FleetAmber100,
    onSecondaryContainer = FleetAmber900,
    tertiary = DutyEmerald600,
    onTertiary = Color.White,
    tertiaryContainer = DutyEmerald100,
    onTertiaryContainer = DutyEmerald900,
    error = AlertCrimson600,
    onError = Color.White,
    errorContainer = AlertCrimson100,
    onErrorContainer = AlertCrimson900,
    background = SurfaceLight,
    onBackground = OnSurfaceLight,
    surface = SurfaceContainerLight,
    onSurface = OnSurfaceLight,
    surfaceVariant = SurfaceVariantLight,
    onSurfaceVariant = OnSurfaceMutedLight,
    outline = OutlineLight
)

private val DarkColorScheme = darkColorScheme(
    primary = FleetAmber500,
    onPrimary = FleetNavy900,
    primaryContainer = FleetNavy700,
    onPrimaryContainer = FleetNavy100,
    secondary = FleetAmber500,
    onSecondary = FleetNavy900,
    secondaryContainer = FleetAmber900,
    onSecondaryContainer = FleetAmber100,
    tertiary = DutyEmerald500,
    onTertiary = DutyEmerald900,
    tertiaryContainer = DutyEmerald900,
    onTertiaryContainer = DutyEmerald100,
    error = AlertCrimson600,
    onError = Color.White,
    errorContainer = AlertCrimson900,
    onErrorContainer = AlertCrimson100,
    background = SurfaceDark,
    onBackground = OnSurfaceDark,
    surface = SurfaceContainerDark,
    onSurface = OnSurfaceDark,
    surfaceVariant = SurfaceVariantDark,
    onSurfaceVariant = OnSurfaceMutedDark,
    outline = OutlineDark
)

val AppShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun AkbarDriverProTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> DarkColorScheme
        else -> LightColorScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        shapes = AppShapes,
        content = content
    )
}
