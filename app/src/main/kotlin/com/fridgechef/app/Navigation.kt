package com.fridgechef.app

import androidx.compose.runtime.Composable
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.ui.NavDisplay
import com.fridgechef.app.ui.FridgeChefApp

/**
 * Top-level Navigation 3 host composable for FridgeChef.
 *
 * ### What
 * Configures a type-safe navigation back stack starting at [Main] and renders the active
 * destination via [NavDisplay].
 *
 * ### Why
 * Adopting Jetpack Navigation 3 (`androidx.navigation3`) decouples destination keys from
 * string routes and gives the app direct ownership of its back stack state, making future
 * multi-pane, deep-link, or detail-screen expansions straightforward.
 *
 * ### How
 * - Initializes a persistent back stack with [rememberNavBackStack] seeded with [Main].
 * - Maps [Main] to [FridgeChefApp] inside an [entryProvider] DSL block.
 * - Handles system back presses by popping the top key with `removeLastOrNull()`.
 *
 * ### Available Alternatives (APIs used)
 * - **Navigation 3 (`NavDisplay` + `rememberNavBackStack`)**: Alternatives include Jetpack
 *   Navigation Compose (`NavHost` / `NavController` with `@Serializable` routes), Compose
 *   state-driven switching (`Crossfade` as currently used inside [FridgeChefApp]), or
 *   third-party libraries such as Voyager or Circuit.
 */
@Composable
fun MainNavigation() {
    val backStack = rememberNavBackStack(Main)

    NavDisplay(
        backStack = backStack,
        onBack = { backStack.removeLastOrNull() },
        entryProvider = entryProvider {
            entry<Main> {
                FridgeChefApp()
            }
        }
    )
}
