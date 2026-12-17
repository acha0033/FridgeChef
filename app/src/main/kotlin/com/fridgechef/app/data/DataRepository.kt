package com.fridgechef.app.data

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

/**
 * Minimal reactive data source contract retained from the Android template scaffold.
 *
 * ### What
 * Exposes a cold [Flow] of string items for [MainScreenViewModel].
 *
 * ### Why
 * Decouples [MainScreenViewModel] from concrete data implementations, enabling unit testing
 * with fake repositories.
 *
 * ### How
 * Implementations emit `List<String>` snapshots through [data].
 *
 * ### Available Alternatives (APIs used)
 * - **Kotlin Coroutines `Flow<List<String>>`**: Alternatives include `StateFlow` (for hot,
 *   replay-1 state as used in [FridgeRepository]), Room `@Query` returning `Flow`, or
 *   Paging 3 `Flow<PagingData<T>>` for large datasets.
 *
 * @property data Cold stream of string entries consumed by [MainScreenViewModel].
 */
interface DataRepository {
  val data: Flow<List<String>>
}

/**
 * Default in-memory implementation of [DataRepository] emitting a static sample list.
 *
 * ### What
 * Emits `listOf("Android")` once when collected.
 *
 * ### Why
 * Provides a zero-dependency default for Compose previews and template [MainScreen] flows.
 *
 * ### How
 * Uses the `flow { emit(...) }` builder on the collector's coroutine context.
 *
 * ### Available Alternatives (APIs used)
 * - **`flow { emit(...) }`**: Could use `flowOf(listOf("Android"))`, `MutableStateFlow`, or
 *   a Room/DataStore-backed repository.
 */
class DefaultDataRepository : DataRepository {
  override val data: Flow<List<String>> = flow { emit(listOf("Android")) }
}
