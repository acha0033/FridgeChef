package com.fridgechef.app

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

/**
 * Serializable Navigation 3 route key representing the primary [FridgeChefApp] destination.
 *
 * ### What
 * Serves as the root [NavKey] entry in [MainNavigation]'s back stack.
 *
 * ### Why
 * Marking navigation keys with `@Serializable` and implementing [NavKey] enables Navigation 3
 * to save and restore the back stack across process death and configuration changes.
 *
 * ### How
 * Declared as a Kotlin `data object` so it has value equality, a stable `toString()`, and zero
 * per-instance allocation overhead.
 *
 * ### Available Alternatives (APIs used)
 * - **Kotlinx Serialization `@Serializable data object : NavKey`**: Alternatives include
 *   `Parcelable` route keys (if using custom state savers), enum/sealed-class tab keys for
 *   in-memory navigation, or string-based route constants in Navigation 2.
 */
@Serializable data object Main : NavKey
