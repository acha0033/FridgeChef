package com.fridgechef.app.ui.main

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation3.runtime.NavKey
import com.fridgechef.app.R
import com.fridgechef.app.data.DefaultDataRepository
import com.fridgechef.app.ui.theme.FridgeChefTheme

/**
 * Template stateful entry composable retained from the Android Architecture scaffold.
 *
 * ### What
 * Collects [MainScreenViewModel.uiState] via `collectAsStateWithLifecycle()` and renders
 * loading, error, or [MainScreen] content states.
 *
 * ### Why
 * Demonstrates standard ViewModel + sealed `UiState` + `StateFlow` integration alongside the
 * primary [com.fridgechef.app.ui.FridgeChefApp] shell.
 *
 * ### How
 * Instantiates [MainScreenViewModel] with [DefaultDataRepository] via `viewModel { ... }` and
 * switches exhaustively on [MainScreenUiState].
 *
 * ### Available Alternatives (APIs used)
 * - **`viewModel { ... }` factory lambda + `collectAsStateWithLifecycle()`**: Could use
 *   **Hilt (`hiltViewModel()`)** for constructor injection.
 *
 * @param onItemClick Navigation callback receiving a [NavKey].
 * @param modifier Optional [Modifier] for layout customization.
 * @param viewModel [MainScreenViewModel] supplying reactive [MainScreenUiState].
 */
@Composable
fun MainScreen(
  onItemClick: (NavKey) -> Unit,
  modifier: Modifier = Modifier,
  viewModel: MainScreenViewModel = viewModel { MainScreenViewModel(DefaultDataRepository()) },
) {
  val uiState by viewModel.uiState.collectAsStateWithLifecycle()
  when (val state = uiState) {
    MainScreenUiState.Loading -> {
      Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
      ) {
        CircularProgressIndicator()
      }
    }
    is MainScreenUiState.Success -> {
      MainScreen(data = state.data, modifier = modifier)
    }
    is MainScreenUiState.Error -> {
      Text("Error loading data: ${state.throwable.message}")
    }
  }
}

/**
 * Stateless presentation overload of [MainScreen] rendering a [Scaffold] with a list of
 * [Greeting] items.
 *
 * @param data List of names emitted by [DataRepository].
 * @param modifier Optional [Modifier] for the [Scaffold].
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun MainScreen(data: List<String>, modifier: Modifier = Modifier) {
  Scaffold(
    modifier = modifier,
    topBar = {
      CenterAlignedTopAppBar(
        title = { Text(stringResource(R.string.app_name)) },
        colors = TopAppBarDefaults.topAppBarColors(
          containerColor = MaterialTheme.colorScheme.primaryContainer,
          titleContentColor = MaterialTheme.colorScheme.primary
        )
      )
    }
  ) { innerPadding ->

    // App Content

    Column(
      modifier = Modifier.padding(innerPadding),
      verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
      data.forEach { Greeting(it) }
      Button(
        modifier = Modifier.padding(24.dp, 24.dp),
        onClick = { /* Button clicked */ }
      ) {
        Text("OK")
      }

      // TODO: Extend app UI with more Jetpack Compose UI elements here

    }
  }
}

/**
 * Renders a greeting text row for [name].
 *
 * @param name Subject name to greet.
 * @param modifier Optional [Modifier] for padding/styling.
 */
@Composable
fun Greeting(name: String, modifier: Modifier = Modifier) {
  Text(
    text = "Hello $name !",
    modifier = modifier.padding(16.dp, 16.dp),
    style = MaterialTheme.typography.bodyLarge
  )
}

/**
 * Design-time Compose preview for [MainScreen].
 */
@Preview(showBackground = true, showSystemUi = true)
@Composable
fun MainScreenPreview() {
  FridgeChefTheme { MainScreen(listOf("Android")) }
}

/**
 * Secondary design-time Compose preview for [MainScreen].
 */
@Preview(showBackground = true, showSystemUi = true)
@Composable
fun HomeScreenPreview() {
  FridgeChefTheme { MainScreen(listOf("Android")) }
}

