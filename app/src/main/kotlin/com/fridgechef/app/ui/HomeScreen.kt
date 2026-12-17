package com.fridgechef.app.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.fridgechef.app.ui.theme.FridgeChefTheme

/**
 * Convenience wrapper composable delegating to [FridgeChefApp] for entry-point symmetry and
 * Android Studio Compose Preview rendering.
 *
 * ### What
 * Renders [FridgeChefApp] with default parameters.
 *
 * ### Why
 * Provides a lightweight previewable entry point decoupled from `MainActivity` setup.
 *
 * ### How
 * Directly invokes [FridgeChefApp].
 *
 * ### Available Alternatives (APIs used)
 * - **Thin `@Composable` wrapper**: Could be omitted in favor of previewing [FridgeChefApp]
 *   directly with a `@Preview` annotation.
 */
@Composable
fun HomeScreen() {
    FridgeChefApp()
}

/**
 * Design-time Compose preview of [HomeScreen] wrapped in [FridgeChefTheme].
 */
@Preview(showBackground = true, showSystemUi = true)
@Composable
fun HomeScreenPreview() {
    FridgeChefTheme {
        HomeScreen()
    }
}
