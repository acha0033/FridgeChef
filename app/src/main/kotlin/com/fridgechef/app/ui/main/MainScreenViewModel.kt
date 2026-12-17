package com.fridgechef.app.ui.main

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fridgechef.app.data.DataRepository
import com.fridgechef.app.ui.main.MainScreenUiState.Success
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

/**
 * [ViewModel] exposing reactive [MainScreenUiState] backed by [DataRepository].
 *
 * ### What
 * Transforms the cold [DataRepository.data] `Flow` into a hot, lifecycle-aware
 * `StateFlow<MainScreenUiState>` with loading and error handling.
 *
 * ### Why
 * Survives configuration changes and keeps upstream flow collection active only while UI
 * subscribers are present (plus a 5-second grace period).
 *
 * ### How
 * Chains `.map(::Success)`, `.catch { emit(Error(it)) }`, and
 * `.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), Loading)`.
 *
 * ### Available Alternatives (APIs used)
 * - **AndroidX `ViewModel` + `stateIn(WhileSubscribed(5000))`**: Could be replaced with
 *   Hilt-injected `@HiltViewModel` or Compose `produceState` for simpler, non-shared streams.
 *
 * @param dataRepository Source repository providing `Flow<List<String>>`.
 * @property uiState Hot [StateFlow] emitting [MainScreenUiState] updates.
 */
class MainScreenViewModel(dataRepository: DataRepository) : ViewModel() {
  val uiState: StateFlow<MainScreenUiState> =
    dataRepository.data
      .map<List<String>, MainScreenUiState>(::Success)
      .catch { emit(MainScreenUiState.Error(it)) }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), MainScreenUiState.Loading)
}

/**
 * Exhaustive UI state contract for [MainScreen].
 *
 * ### What
 * Models the three mutually exclusive screen states: [Loading], [Error], and [Success].
 *
 * ### Why
 * Sealed interfaces guarantee compile-time exhaustiveness in Compose `when` branches.
 *
 * ### Available Alternatives (APIs used)
 * - **`sealed interface` UI state**: Could use Kotlin's `Result<List<String>>` or a single
 *   immutable state data class with `isLoading`/`error`/`data` fields.
 */
sealed interface MainScreenUiState {
  /** Initial state while awaiting the first repository emission. */
  object Loading : MainScreenUiState

  /** Terminal error state wrapping the [throwable] caught from the upstream flow. */
  data class Error(val throwable: Throwable) : MainScreenUiState

  /** Ready state carrying the loaded [data] list. */
  data class Success(val data: List<String>) : MainScreenUiState
}
