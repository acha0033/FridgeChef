package com.fridgechef.app.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/**
 * Material 3 [Typography] scale configuration for FridgeChef.
 *
 * ### What
 * Defines the baseline [Typography] token set (`bodyLarge` with `16.sp` size, `24.sp` line
 * height, and `0.5.sp` letter spacing) passed into [FridgeChefTheme].
 *
 * ### Why
 * Centralizing typography in a single [Typography] instance ensures consistent text scaling
 * and accessibility font-size responsiveness across all screens.
 *
 * ### Available Alternatives (APIs used)
 * - **Material 3 `Typography` with `FontFamily.Default`**: Could be customized with bundled
 *   variable fonts (`Font(R.font...)`) or **Downloadable Fonts (`androidx.compose.ui:ui-text-google-fonts`)**
 *   for distinct editorial display headings.
 */
val Typography =
  Typography(
    bodyLarge =
      TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Normal,
        fontSize = 16.sp,
        lineHeight = 24.sp,
        letterSpacing = 0.5.sp,
      )
    /* Other default text styles to override
    titleLarge = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Normal,
        fontSize = 22.sp,
        lineHeight = 28.sp,
        letterSpacing = 0.sp
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.5.sp
    )
    */
  )
