package com.fridgechef.app.ui.theme

import androidx.compose.ui.graphics.Color

/**
 * Culinary Fresh Sage & Warm Terracotta Material 3 color tokens and semantic expiry alert accents.
 *
 * ### What
 * Defines light-mode and dark-mode palette constants (`primaryLight`/`Dark`, `secondary*`,
 * `tertiary*`, `background*`, `surface*`) alongside semantic urgency colors ([ExpiryCritical],
 * [ExpiryWarning], [ExpiryGood]) and their soft container backgrounds.
 *
 * ### Why
 * Centralizing color tokens ensures consistent contrast ratios across light/dark themes and
 * keeps food-expiry urgency semantics uniform across badges, banners, and top-bar chips.
 *
 * ### Available Alternatives (APIs used)
 * - **Static `Color(0xFF...)` tokens**: Could be generated via **Material Theme Builder** or
 *   supplemented with Android 12+ **Dynamic Color (`dynamicLightColorScheme` /
 *   `dynamicDarkColorScheme`)** and `CompositionLocalProvider` for custom semantic colors like
 *   [ExpiryCritical].
 */

// Light Colors (Culinary Fresh Sage & Warm Terracotta)
val primaryLight = Color(0xFF2E6930)
val onPrimaryLight = Color(0xFFFFFFFF)
val primaryContainerLight = Color(0xFFB0F1AD)
val onPrimaryContainerLight = Color(0xFF002204)

val secondaryLight = Color(0xFF8E4F23)
val onSecondaryLight = Color(0xFFFFFFFF)
val secondaryContainerLight = Color(0xFFFFDBCB)
val onSecondaryContainerLight = Color(0xFF341100)

val tertiaryLight = Color(0xFF785900)
val onTertiaryLight = Color(0xFFFFFFFF)
val tertiaryContainerLight = Color(0xFFFFDF9E)
val onTertiaryContainerLight = Color(0xFF261A00)

val backgroundLight = Color(0xFFF9FAF5)
val onBackgroundLight = Color(0xFF191C19)
val surfaceLight = Color(0xFFFFFFFF)
val onSurfaceLight = Color(0xFF191C19)
val surfaceVariantLight = Color(0xFFDFE4D8)
val onSurfaceVariantLight = Color(0xFF43483F)

// Dark Colors (Sleek Culinary Night Kitchen)
val primaryDark = Color(0xFF95D593)
val onPrimaryDark = Color(0xFF00390B)
val primaryContainerDark = Color(0xFF13511B)
val onPrimaryContainerDark = Color(0xFFB0F1AD)

val secondaryDark = Color(0xFFFFB68E)
val onSecondaryDark = Color(0xFF532200)
val secondaryContainerDark = Color(0xFF71380D)
val onSecondaryContainerDark = Color(0xFFFFDBCB)

val tertiaryDark = Color(0xFFF2C04B)
val onTertiaryDark = Color(0xFF3F2E00)
val tertiaryContainerDark = Color(0xFF5B4300)
val onTertiaryContainerDark = Color(0xFFFFDF9E)

val backgroundDark = Color(0xFF111411)
val onBackgroundDark = Color(0xFFE2E3DD)
val surfaceDark = Color(0xFF191C19)
val onSurfaceDark = Color(0xFFE2E3DD)
val surfaceVariantDark = Color(0xFF43483F)
val onSurfaceVariantDark = Color(0xFFC3C8BC)

// Expiry Alert Accents
val ExpiryCritical = Color(0xFFD32F2F)
val ExpiryCriticalBg = Color(0xFFFFEBEE)
val ExpiryWarning = Color(0xFFED6C02)
val ExpiryWarningBg = Color(0xFFFFF3E0)
val ExpiryGood = Color(0xFF2E7D32)
val ExpiryGoodBg = Color(0xFFE8F5E9)
