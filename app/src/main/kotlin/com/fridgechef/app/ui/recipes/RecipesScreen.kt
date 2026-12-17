package com.fridgechef.app.ui.recipes

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fridgechef.app.model.Recipe
import com.fridgechef.app.model.RecipeDifficulty
import com.fridgechef.app.ui.components.MatchBadge
import com.fridgechef.app.ui.components.ZeroWasteCallout
import com.fridgechef.app.ui.theme.ExpiryCritical
import com.fridgechef.app.ui.theme.ExpiryCriticalBg

/**
 * AI-powered zero-waste recipe discovery screen with waste-priority toggle, quick filters,
 * expandable recipe cards, and an interactive cooking bottom sheet.
 *
 * ### What
 * Renders a header with a manual regenerate action, a "Zero-Waste Priority Mode" [Switch],
 * filter chips (`All`, `Expiring`, `Quick`, `Easy`), a [LazyColumn] of [RecipeCard]s, and a
 * [RecipeDetailBottomSheet] when a recipe is selected.
 *
 * ### Why
 * Separating high-level recipe scanning ([RecipeCard] with progressive disclosure) from
 * active cooking ([RecipeDetailBottomSheet] with step check-offs) keeps cognitive load low
 * while cooking in the kitchen.
 *
 * ### How
 * - Filters `recipes` locally in memory based on `recipeFilter`.
 * - Displays a centered [CircularProgressIndicator] while `isLoading` is `true` and a
 *   helpful empty-state card when no recipes match.
 *
 * ### Available Alternatives (APIs used)
 * - **Stateless `LazyColumn` + `ModalBottomSheet`**: Could migrate recipe details to a
 *   dedicated Navigation 3 destination or `SupportingPaneScaffold` for two-pane tablet layouts.
 *
 * @param recipes Generated or synthesized [Recipe] list to display.
 * @param isLoading `true` while [com.fridgechef.app.ai.GeminiRecipeGenerator] is executing.
 * @param prioritizeExpiring Current state of Zero-Waste Priority Mode.
 * @param onTogglePrioritizeExpiring Callback when the user toggles Zero-Waste Priority Mode.
 * @param onRegenerateRecipes Callback to manually re-run recipe generation.
 * @param modifier Optional [Modifier] for the root [LazyColumn].
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun RecipesScreen(
    recipes: List<Recipe>,
    isLoading: Boolean,
    prioritizeExpiring: Boolean,
    onTogglePrioritizeExpiring: (Boolean) -> Unit,
    onRegenerateRecipes: () -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedRecipeForDetails by remember { mutableStateOf<Recipe?>(null) }
    var recipeFilter by remember { mutableStateOf("All") }

    val filteredRecipes = when (recipeFilter) {
        "Expiring" -> recipes.filter { it.usesExpiringItems }
        "Quick" -> recipes.filter { it.totalTimeMinutes <= 20 }
        "Easy" -> recipes.filter { it.difficulty == RecipeDifficulty.EASY }
        else -> recipes
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        contentPadding = PaddingValues(top = 16.dp, bottom = 48.dp)
    ) {
        // Screen Header
        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "👨‍🍳 AI Chef Suggestions",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Smart zero-waste meal suggestions",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    IconButton(
                        onClick = onRegenerateRecipes,
                        enabled = !isLoading
                    ) {
                        if (isLoading) {
                            CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.5.dp)
                        } else {
                            Icon(Icons.Default.Refresh, contentDescription = "Regenerate Recipes")
                        }
                    }
                }

                // Prioritize Expiring Items Toggle Card
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (prioritizeExpiring) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
                    else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                    border = BorderStroke(
                        1.dp,
                        if (prioritizeExpiring) MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)
                        else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f)
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                            .fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                Icons.Default.LocalFireDepartment,
                                contentDescription = null,
                                tint = if (prioritizeExpiring) MaterialTheme.colorScheme.primary else Color.Gray,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Column {
                                Text(
                                    text = "Zero-Waste Priority Mode",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp
                                )
                                Text(
                                    text = "Uses items expiring soonest first",
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Switch(
                            checked = prioritizeExpiring,
                            onCheckedChange = onTogglePrioritizeExpiring,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = MaterialTheme.colorScheme.primary,
                                checkedTrackColor = MaterialTheme.colorScheme.primaryContainer
                            )
                        )
                    }
                }

                // Interactive Filter Chips: Quick, Expiring, Easy, All
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(top = 4.dp)
                ) {
                    val filterOptions = listOf("All", "Expiring", "Quick", "Easy")
                    items(filterOptions) { opt ->
                        val count = when (opt) {
                            "Expiring" -> recipes.count { it.usesExpiringItems }
                            "Quick" -> recipes.count { it.totalTimeMinutes <= 20 }
                            "Easy" -> recipes.count { it.difficulty == RecipeDifficulty.EASY }
                            else -> recipes.size
                        }
                        FilterChip(
                            selected = recipeFilter == opt,
                            onClick = { recipeFilter = opt },
                            label = {
                                Text(
                                    text = "$opt ($count)",
                                    fontSize = 12.sp,
                                    fontWeight = if (recipeFilter == opt) FontWeight.Bold else FontWeight.Normal
                                )
                            },
                            shape = RoundedCornerShape(10.dp),
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        )
                    }
                }
            }
        }

        // Recipe Cards List
        if (isLoading) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 48.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        CircularProgressIndicator(
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(36.dp)
                        )
                        Text(
                            text = "AI Chef is crafting recipes from your fridge...",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }
        } else if (filteredRecipes.isEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("🍽️", fontSize = 32.sp)
                        Text(
                            text = if (recipes.isEmpty()) "No recipes yet" else "No matching recipes",
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = if (recipes.isEmpty())
                                "Scan your fridge or add ingredients to let AI Chef brainstorm meal ideas."
                            else
                                "Try selecting 'All' filter or regenerate recipes.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center
                        )
                    }
                }
            }
        } else {
            items(filteredRecipes, key = { it.id }) { recipe ->
                RecipeCard(
                    recipe = recipe,
                    onClick = { selectedRecipeForDetails = recipe }
                )
            }
        }
    }

    // Recipe Step-by-Step Cooking Bottom Sheet
    selectedRecipeForDetails?.let { recipe ->
        RecipeDetailBottomSheet(
            recipe = recipe,
            onDismiss = { selectedRecipeForDetails = null }
        )
    }
}

/**
 * Progressive-disclosure card summarizing a [Recipe] with match score, expiring-item badge,
 * timing/nutrition pills, ingredient chips, and a "Start Cooking" CTA.
 *
 * ### What
 * Shows a compact 2-line preview by default and expands inline via `isExpanded` to reveal
 * full description, all fridge ingredients, and [ZeroWasteCallout].
 *
 * ### Why
 * Progressive disclosure prevents long ingredient lists from crowding the feed while still
 * letting users inspect details without committing to the full-screen cooking sheet.
 *
 * ### How
 * Uses local `remember { mutableStateOf(false) }` for inline expansion and delegates full
 * step-by-step cooking to [onClick].
 *
 * ### Available Alternatives (APIs used)
 * - **Material 3 `Surface` + `FlowRow`**: Could use `ElevatedCard` with `AnimatedVisibility`
 *   for animated expand/collapse transitions.
 *
 * @param recipe The [Recipe] to render.
 * @param onClick Callback invoked when the user taps "Start Cooking".
 * @param modifier Optional [Modifier] for the card [Surface].
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RecipeCard(
    recipe: Recipe,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    var isExpanded by remember { mutableStateOf(false) }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
        shadowElevation = 1.dp,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Header Row: Match badge & Expiring pill
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                MatchBadge(percentage = recipe.matchPercentage)

                if (recipe.usesExpiringItems && recipe.expiringItemsUsed.isNotEmpty()) {
                    Surface(
                        color = ExpiryCriticalBg,
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = "⚡ Uses ${recipe.expiringItemsUsed.size} expiring",
                                color = ExpiryCritical,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            // Recipe Title & Brief Description
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = recipe.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = recipe.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = if (isExpanded) 10 else 2
                )
            }

            // Key Info Pills (Time, Difficulty, Calories)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Icon(
                            Icons.Default.Schedule,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = "${recipe.totalTimeMinutes}m",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Icon(
                            Icons.Default.Restaurant,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = recipe.difficulty.displayName,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                recipe.nutrition?.let {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                    ) {
                        Text(
                            text = "${it.calories} kcal",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            // Progressive Disclosure: Fridge Ingredients Preview
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    val ingredientsToShow = if (isExpanded) recipe.fridgeIngredients else recipe.fridgeIngredients.take(3)
                    ingredientsToShow.forEach { ing ->
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
                        ) {
                            Text(
                                text = "✓ $ing",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }

                    if (!isExpanded && recipe.fridgeIngredients.size > 3) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                            modifier = Modifier.clickable { isExpanded = true }
                        ) {
                            Text(
                                text = "+${recipe.fridgeIngredients.size - 3} more",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
            }

            // Zero Waste Tip (only in expanded or if critical)
            if (isExpanded && recipe.chefTip.isNotBlank()) {
                ZeroWasteCallout(tip = recipe.chefTip)
            }

            // Action Buttons Row: Quick preview toggle + Start Cooking button
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = { isExpanded = !isExpanded },
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Icon(
                        imageVector = if (isExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(if (isExpanded) "Less" else "Details", fontSize = 12.sp)
                }

                Button(
                    onClick = onClick,
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary
                    ),
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Text("Start Cooking (${recipe.instructions.size} steps)", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }
            }
        }
    }
}

/**
 * Interactive [ModalBottomSheet] guiding the user through ingredients, nutrition, and
 * checkable step-by-step cooking instructions.
 *
 * ### What
 * Displays full recipe metadata, a live `"X of Y steps"` progress banner, 4 macro [NutrPill]s,
 * fridge vs. pantry ingredient lists, clickable instruction steps with strikethrough completion,
 * and [ZeroWasteCallout].
 *
 * ### Why
 * Keeping step completion in `mutableStateListOf<Int>()` inside a modal sheet lets cooks
 * track their place hands-free between steps without navigating away from the recipe list.
 *
 * ### How
 * Configures `rememberModalBottomSheetState(skipPartiallyExpanded = true)` so the cooking
 * guide opens directly to full height.
 *
 * ### Available Alternatives (APIs used)
 * - **Material 3 `ModalBottomSheet` + `LazyColumn`**: Could be replaced with a full-screen
 *   Navigation 3 route with `WakeLock` / `keepScreenOn = true` or **Text-to-Speech (TTS)**
 *   step narration.
 *
 * @param recipe Selected [Recipe] to cook.
 * @param onDismiss Callback invoked when the sheet is closed or swiped away.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RecipeDetailBottomSheet(
    recipe: Recipe,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val completedSteps = remember { mutableStateListOf<Int>() }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            contentPadding = PaddingValues(top = 8.dp, bottom = 48.dp)
        ) {
            // Header
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        MatchBadge(percentage = recipe.matchPercentage)
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = recipe.title,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${recipe.prepTimeMinutes}m prep • ${recipe.cookTimeMinutes}m cook • ${recipe.difficulty.displayName}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Close")
                    }
                }
            }

            // Progress Header (e.g., 2 of 5 completed)
            item {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (completedSteps.size == recipe.instructions.size && recipe.instructions.isNotEmpty())
                        MaterialTheme.colorScheme.primaryContainer
                    else
                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = if (completedSteps.size == recipe.instructions.size && recipe.instructions.isNotEmpty())
                                    Icons.Default.DoneAll
                                else
                                    Icons.Default.Restaurant,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "Cooking Progress: ${completedSteps.size} of ${recipe.instructions.size} steps",
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 13.sp
                            )
                        }

                        if (completedSteps.isNotEmpty()) {
                            Text(
                                text = "Clear",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.clickable { completedSteps.clear() }
                            )
                        }
                    }
                }
            }

            // Nutrition Pills
            recipe.nutrition?.let { nutr ->
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        NutrPill("Calories", "${nutr.calories} kcal", Modifier.weight(1f))
                        NutrPill("Protein", "${nutr.proteinGrams}g", Modifier.weight(1f))
                        NutrPill("Carbs", "${nutr.carbsGrams}g", Modifier.weight(1f))
                        NutrPill("Fat", "${nutr.fatGrams}g", Modifier.weight(1f))
                    }
                }
            }

            // Required Ingredients Checklist
            item {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Ingredients Needed",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )

                        recipe.fridgeIngredients.forEach { ing ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("🧊", fontSize = 13.sp)
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = "$ing (In your fridge)",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }

                        recipe.pantryIngredients.forEach { ing ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("🧂", fontSize = 13.sp)
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = "$ing (Pantry staple)",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            // Step-by-Step Cooking Guide header
            item {
                Text(
                    text = "Step-by-Step Cooking Guide",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
            }

            // Instructions Checklist Items
            items(recipe.instructions.indices.toList()) { index ->
                val isDone = completedSteps.contains(index)
                val instructionText = recipe.instructions[index]

                Surface(
                    onClick = {
                        if (isDone) completedSteps.remove(index) else completedSteps.add(index)
                    },
                    shape = RoundedCornerShape(12.dp),
                    color = if (isDone) MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                    else MaterialTheme.colorScheme.surface,
                    border = BorderStroke(
                        1.dp,
                        if (isDone) MaterialTheme.colorScheme.primary.copy(alpha = 0.3f)
                        else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(
                            imageVector = if (isDone) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                            contentDescription = null,
                            tint = if (isDone) MaterialTheme.colorScheme.primary else Color.Gray,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "Step ${index + 1}",
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp,
                                color = if (isDone) MaterialTheme.colorScheme.outline else MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = instructionText,
                                style = MaterialTheme.typography.bodyMedium,
                                textDecoration = if (isDone) TextDecoration.LineThrough else TextDecoration.None,
                                color = if (isDone) MaterialTheme.colorScheme.outline else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(top = 2.dp)
                            )
                        }
                    }
                }
            }

            // Zero-waste tip
            if (recipe.chefTip.isNotBlank()) {
                item {
                    ZeroWasteCallout(tip = recipe.chefTip)
                }
            }
        }
    }
}

/**
 * Compact rounded metric pill displaying a single nutrition [label] and formatted [value].
 *
 * @param label Metric name (e.g., `"Calories"`, `"Protein"`).
 * @param value Formatted amount (e.g., `"320 kcal"`, `"24g"`).
 * @param modifier Optional [Modifier] (typically `Modifier.weight(1f)`).
 */
@Composable
private fun NutrPill(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
        modifier = modifier
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(vertical = 8.dp)
        ) {
            Text(value, fontWeight = FontWeight.Bold, fontSize = 12.sp)
            Text(label, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
