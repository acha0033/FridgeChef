package com.fridgechef.app.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext

private val DarkColorScheme = darkColorScheme(
    primary = primaryDark,
    onPrimary = onPrimaryDark,
    primaryContainer = primaryContainerDark,
    onPrimaryContainer = onPrimaryContainerDark,
    secondary = secondaryDark,
    onSecondary = onSecondaryDark,
    secondaryContainer = secondaryContainerDark,
    onSecondaryContainer = onSecondaryContainerDark,
    tertiary = tertiaryDark,
    onTertiary = onTertiaryDark,
    tertiaryContainer = tertiaryContainerDark,
    onTertiaryContainer = onTertiaryContainerDark,
    background = backgroundDark,
    onBackground = onBackgroundDark,
    surface = surfaceDark,
    onSurface = onSurfaceDark,
    surfaceVariant = surfaceVariantDark,
    onSurfaceVariant = onSurfaceVariantDark
)

private val LightColorScheme = lightColorScheme(
    primary = primaryLight,
    onPrimary = onPrimaryLight,
    primaryContainer = primaryContainerLight,
    onPrimaryContainer = onPrimaryContainerLight,
    secondary = secondaryLight,
    onSecondary = onSecondaryLight,
    secondaryContainer = secondaryContainerLight,
    onSecondaryContainer = onSecondaryContainerLight,
    tertiary = tertiaryLight,
    onTertiary = onTertiaryLight,
    tertiaryContainer = tertiaryContainerLight,
    onTertiaryContainer = onTertiaryContainerLight,
    background = backgroundLight,
    onBackground = onBackgroundLight,
    surface = surfaceLight,
    onSurface = onSurfaceLight,
    surfaceVariant = surfaceVariantLight,
    onSurfaceVariant = onSurfaceVariantLight
)

/**
 * Root Material 3 theme wrapper for FridgeChef.
 *
 * ### What
 * Selects between [DarkColorScheme], [LightColorScheme], and (when enabled on Android 12+)
 * wallpaper-derived dynamic color schemes, applying [Typography] to all descendant composables.
 *
 * ### Why
 * Defaulting `dynamicColor = false` preserves FridgeChef's signature Fresh Sage & Terracotta
 * culinary palette consistently across OEM skins while still supporting opt-in Material You
 * theming.
 *
 * ### How
 * Checks `dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S` before falling back
 * to `DarkColorScheme` or `LightColorScheme` based on `darkTheme`.
 *
 * ### Available Alternatives (APIs used)
 * - **Material 3 `MaterialTheme` + `dynamicLightColorScheme`/`dynamicDarkColorScheme`**:
 *   Could enable `dynamicColor = true` by default for Material You alignment, or add a
 *   `SideEffect` configuring `WindowCompat.getInsetsController` system-bar icon contrast.
 *
 * @param darkTheme Whether to use the dark color scheme (defaults to [isSystemInDarkTheme]).
 * @param dynamicColor Whether to use Android 12+ wallpaper-based dynamic colors.
 * @param content Composable hierarchy to theme.
 */
@Composable
fun FridgeChefTheme(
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
        content = content
    )
}
