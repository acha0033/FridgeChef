package com.fridgechef.app.ui

import androidx.compose.animation.Crossfade
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Kitchen
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.RestaurantMenu
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.Kitchen
import androidx.compose.material.icons.outlined.RestaurantMenu
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fridgechef.app.data.FridgeRepositoryInstance
import com.fridgechef.app.ui.inventory.InventoryScreen
import com.fridgechef.app.ui.recipes.RecipesScreen
import com.fridgechef.app.ui.scanner.ScannerScreen
import com.fridgechef.app.ui.settings.SettingsScreen
import com.fridgechef.app.ui.theme.ExpiryCritical
import com.fridgechef.app.ui.theme.ExpiryCriticalBg

/**
 * Top-level bottom navigation destinations within [FridgeChefApp].
 *
 * ### What
 * Defines the four primary application tabs: [SCAN], [INVENTORY], [RECIPES], and [SETTINGS].
 *
 * ### Why
 * Modeling tabs as a strongly typed enum eliminates magic route strings and keeps tab
 * switching exhaustive in `when` expressions.
 *
 * ### How
 * Stored in `remember { mutableStateOf(FridgeTab.SCAN) }` inside [FridgeChefApp].
 *
 * ### Available Alternatives (APIs used)
 * - **Kotlin `enum class`**: Could be replaced by `@Serializable` Navigation 3 `NavKey`
 *   destinations for deep-linking and multi-backstack preservation across configuration changes.
 *
 * @property title Human-readable tab label.
 */
enum class FridgeTab(val title: String) {
    SCAN("Scan"),
    INVENTORY("My Fridge"),
    RECIPES("Recipes"),
    SETTINGS("Settings")
}

/**
 * Root Jetpack Compose shell hosting the app bar, bottom navigation bar, snackbar host, and
 * active tab content.
 *
 * ### What
 * Collects reactive state from [FridgeRepositoryInstance] using lifecycle-aware
 * `collectAsStateWithLifecycle`, renders a Material 3 [Scaffold] with a [CenterAlignedTopAppBar]
 * and 4-tab [NavigationBar] (including an expiring-items [Badge]), and transitions between
 * [ScannerScreen], [InventoryScreen], [RecipesScreen], and [SettingsScreen].
 *
 * ### Why
 * Centralizing state collection in the root shell keeps child screens stateless and previewable
 * (unidirectional data flow) while sharing a single [SnackbarHostState] and expiring-count
 * indicator across all tabs.
 *
 * ### How
 * - Uses `collectAsStateWithLifecycle()` so upstream `StateFlow` collection pauses safely when
 *   the host lifecycle drops below `STARTED`.
 * - Uses [Crossfade] for smooth visual transitions between tabs.
 *
 * ### Available Alternatives (APIs used)
 * - **Material 3 `NavigationBar` + `Crossfade`**: Alternatives include **Navigation 3
 *   `NavDisplay`** with per-tab back stacks, **Material 3 Adaptive `NavigationSuiteScaffold`**
 *   (auto-adapts to `NavigationRail` on tablets/foldables), or `HorizontalPager` for swipeable
 *   tabs.
 * - **Direct `FridgeRepositoryInstance` access**: Could be replaced with `hiltViewModel()`
 *   or a `ViewModel` scoped to `MainActivity`.
 *
 * @param modifier Optional [Modifier] applied to the root [Scaffold].
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FridgeChefApp(
    modifier: Modifier = Modifier
) {
    val repository = FridgeRepositoryInstance
    val items by repository.items.collectAsStateWithLifecycle()
    val recipes by repository.recipes.collectAsStateWithLifecycle()
    val isLoadingRecipes by repository.isLoadingRecipes.collectAsStateWithLifecycle()
    val prioritizeExpiring by repository.prioritizeExpiring.collectAsStateWithLifecycle()
    val apiKey by repository.geminiApiKey.collectAsStateWithLifecycle()
    val promptTemplate by repository.promptTemplate.collectAsStateWithLifecycle()
    val thresholdDays by repository.notificationThresholdDays.collectAsStateWithLifecycle()

    var currentTab by remember { mutableStateOf(FridgeTab.SCAN) }
    val snackbarHostState = remember { SnackbarHostState() }

    val expiringCount = items.count { it.daysRemaining <= thresholdDays }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            CenterAlignedTopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("🥬 ", fontSize = 20.sp)
                        Text(
                            text = "FridgeChef",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                },
                actions = {
                    if (expiringCount > 0) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = ExpiryCriticalBg,
                            modifier = Modifier.padding(end = 12.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(ExpiryCritical)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = "$expiringCount expiring",
                                    color = ExpiryCritical,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        },
        bottomBar = {
            NavigationBar(
                containerColor = MaterialTheme.colorScheme.surface,
                tonalElevation = 2.dp
            ) {
                // 1. Scan Tab
                NavigationBarItem(
                    selected = currentTab == FridgeTab.SCAN,
                    onClick = { currentTab = FridgeTab.SCAN },
                    icon = {
                        Icon(
                            imageVector = if (currentTab == FridgeTab.SCAN) Icons.Filled.CameraAlt else Icons.Outlined.CameraAlt,
                            contentDescription = "Scan"
                        )
                    },
                    label = { Text("Scan", fontSize = 11.sp) },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = MaterialTheme.colorScheme.primary,
                        indicatorColor = MaterialTheme.colorScheme.primaryContainer
                    )
                )

                // 2. Inventory Tab
                NavigationBarItem(
                    selected = currentTab == FridgeTab.INVENTORY,
                    onClick = { currentTab = FridgeTab.INVENTORY },
                    icon = {
                        BadgedBox(
                            badge = {
                                if (expiringCount > 0) {
                                    Badge(
                                        containerColor = ExpiryCritical,
                                        contentColor = Color.White
                                    ) {
                                        Text("$expiringCount")
                                    }
                                }
                            }
                        ) {
                            Icon(
                                imageVector = if (currentTab == FridgeTab.INVENTORY) Icons.Filled.Kitchen else Icons.Outlined.Kitchen,
                                contentDescription = "My Fridge"
                            )
                        }
                    },
                    label = { Text("My Fridge", fontSize = 11.sp) },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = MaterialTheme.colorScheme.primary,
                        indicatorColor = MaterialTheme.colorScheme.primaryContainer
                    )
                )

                // 3. Recipes Tab
                NavigationBarItem(
                    selected = currentTab == FridgeTab.RECIPES,
                    onClick = { currentTab = FridgeTab.RECIPES },
                    icon = {
                        Icon(
                            imageVector = if (currentTab == FridgeTab.RECIPES) Icons.Filled.RestaurantMenu else Icons.Outlined.RestaurantMenu,
                            contentDescription = "Recipes"
                        )
                    },
                    label = { Text("Recipes", fontSize = 11.sp) },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = MaterialTheme.colorScheme.primary,
                        indicatorColor = MaterialTheme.colorScheme.primaryContainer
                    )
                )

                // 4. Settings Tab
                NavigationBarItem(
                    selected = currentTab == FridgeTab.SETTINGS,
                    onClick = { currentTab = FridgeTab.SETTINGS },
                    icon = {
                        Icon(
                            imageVector = if (currentTab == FridgeTab.SETTINGS) Icons.Filled.Settings else Icons.Outlined.Settings,
                            contentDescription = "Settings"
                        )
                    },
                    label = { Text("Settings", fontSize = 11.sp) },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = MaterialTheme.colorScheme.primary,
                        indicatorColor = MaterialTheme.colorScheme.primaryContainer
                    )
                )
            }
        }
    ) { paddingValues ->
        Crossfade(
            targetState = currentTab,
            label = "tab_transition",
            modifier = Modifier.padding(paddingValues)
        ) { tab ->
            when (tab) {
                FridgeTab.SCAN -> {
                    ScannerScreen(
                        onImportSuccess = { newItems ->
                            repository.setDetectedItems(newItems)
                        },
                        onNavigateToRecipes = {
                            currentTab = FridgeTab.RECIPES
                        }
                    )
                }
                FridgeTab.INVENTORY -> {
                    InventoryScreen(
                        items = items,
                        onAddItem = { repository.addItem(it) },
                        onRemoveItem = { repository.removeItem(it) },
                        onUpdateDaysRemaining = { id, days -> repository.updateDaysRemaining(id, days) },
                        onNavigateToRecipes = { currentTab = FridgeTab.RECIPES }
                    )
                }
                FridgeTab.RECIPES -> {
                    RecipesScreen(
                        recipes = recipes,
                        isLoading = isLoadingRecipes,
                        prioritizeExpiring = prioritizeExpiring,
                        onTogglePrioritizeExpiring = { repository.setPrioritizeExpiring(it) },
                        onRegenerateRecipes = { repository.generateRecipes() }
                    )
                }
                FridgeTab.SETTINGS -> {
                    SettingsScreen(
                        currentApiKey = apiKey,
                        onSaveApiKey = { repository.setGeminiApiKey(it) },
                        promptTemplate = promptTemplate,
                        onSavePromptTemplate = { repository.setPromptTemplate(it) },
                        onResetPromptTemplate = { repository.resetPromptTemplate() },
                        notificationThresholdDays = thresholdDays,
                        onThresholdChanged = { repository.setNotificationThreshold(it) },
                        expiringItems = repository.getExpiringItems(),
                        topRecipeTitle = recipes.firstOrNull()?.title ?: "Skillet Veggie Frittata",
                        snackbarHostState = snackbarHostState
                    )
                }
            }
        }
    }
}
