package com.fridgechef.app.ui.inventory

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowForward
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Fastfood
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fridgechef.app.model.ExpiryUrgency
import com.fridgechef.app.model.FridgeItem
import com.fridgechef.app.model.ItemCategory
import com.fridgechef.app.ui.components.ExpiryBadge
import com.fridgechef.app.ui.theme.ExpiryCritical
import com.fridgechef.app.ui.theme.ExpiryCriticalBg
import java.util.UUID

/**
 * Interactive fridge inventory management screen with category filtering, expiry alerts,
 * day-stepper controls, and manual ingredient entry.
 *
 * ### What
 * Displays all tracked [FridgeItem]s sorted by `daysRemaining` ascending, a perishable warning
 * banner when items expire within 48 hours, horizontal [FilterChip]s (`All`, `Expiring Soon`,
 * `Dairy`, `Produce`, `Protein`), a [FloatingActionButton] opening [AddIngredientDialog], and
 * a shortcut to the Recipes tab.
 *
 * ### Why
 * Keeping [InventoryScreen] stateless (receiving `items` and hoisting mutations via callbacks)
 * ensures single-source-of-truth reactivity with [com.fridgechef.app.data.FridgeRepository]
 * and easy Compose UI testing.
 *
 * ### How
 * - Computes `expiringCount` and `filteredItems` on recomposition, using `key = { it.id }` in
 *   `LazyColumn` so row animations and state remain stable across edits and deletions.
 * - Delegates row rendering to [FridgeItemRow] and manual item creation to [AddIngredientDialog].
 *
 * ### Available Alternatives (APIs used)
 * - **Stateless `Scaffold` + `LazyColumn` + `FilterChip`**: Could add `SwipeToDismissBox`
 *   (Material 3) for swipe-to-delete gestures, or `StickyHeader` grouped by [ExpiryUrgency].
 *
 * @param items Current list of tracked [FridgeItem]s.
 * @param onAddItem Callback invoked when the user confirms a new item in [AddIngredientDialog].
 * @param onRemoveItem Callback invoked with an item's `id` when deleted.
 * @param onUpdateDaysRemaining Callback invoked with `(itemId, newDays)` from the day stepper.
 * @param onNavigateToRecipes Callback to switch to the Recipes tab.
 * @param modifier Optional [Modifier] for the root [Scaffold].
 */
@Composable
fun InventoryScreen(
    items: List<FridgeItem>,
    onAddItem: (FridgeItem) -> Unit,
    onRemoveItem: (String) -> Unit,
    onUpdateDaysRemaining: (String, Int) -> Unit,
    onNavigateToRecipes: () -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedFilter by remember { mutableStateOf("All") }
    var showAddDialog by remember { mutableStateOf(false) }

    val expiringCount = items.count { it.daysRemaining <= 2 }
    val filteredItems = when (selectedFilter) {
        "Expiring Soon" -> items.filter { it.daysRemaining <= 2 }
        "Dairy" -> items.filter { it.category == ItemCategory.DAIRY }
        "Produce" -> items.filter { it.category == ItemCategory.PRODUCE }
        "Protein" -> items.filter { it.category == ItemCategory.PROTEIN }
        else -> items
    }.sortedBy { it.daysRemaining }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showAddDialog = true },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                shape = RoundedCornerShape(16.dp)
            ) {
                Icon(Icons.Default.Add, contentDescription = "Add Ingredient")
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(top = 16.dp, bottom = 80.dp)
        ) {
            // Screen Header
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "🧊 My Fridge Inventory",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${items.size} tracked items",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    OutlinedButton(
                        onClick = onNavigateToRecipes,
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Icon(Icons.Default.Restaurant, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Recipes", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                    }
                }
            }

            // Urgent Perishable Warning Banner (Clean & low cognitive load)
            if (expiringCount > 0) {
                item {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = ExpiryCriticalBg,
                        border = BorderStroke(1.dp, ExpiryCritical.copy(alpha = 0.2f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(CircleShape)
                                    .background(ExpiryCritical.copy(alpha = 0.15f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.Default.NotificationsActive,
                                    contentDescription = null,
                                    tint = ExpiryCritical,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "$expiringCount items expire within 48 hours",
                                    fontWeight = FontWeight.Bold,
                                    color = ExpiryCritical,
                                    fontSize = 13.sp
                                )
                                Text(
                                    text = "Plan meals around them to prevent waste",
                                    color = ExpiryCritical.copy(alpha = 0.85f),
                                    fontSize = 11.sp
                                )
                            }
                            Button(
                                onClick = onNavigateToRecipes,
                                shape = RoundedCornerShape(8.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = ExpiryCritical),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                            ) {
                                Text("Cook", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            // Filter Chips
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val filters = listOf("All", "Expiring Soon", "Dairy", "Produce", "Protein")
                    items(filters) { filter ->
                        FilterChip(
                            selected = selectedFilter == filter,
                            onClick = { selectedFilter = filter },
                            label = {
                                Text(
                                    text = when (filter) {
                                        "Expiring Soon" -> "⚡ Expiring ($expiringCount)"
                                        "All" -> "All (${items.size})"
                                        else -> filter
                                    },
                                    fontSize = 12.sp,
                                    fontWeight = if (selectedFilter == filter) FontWeight.Bold else FontWeight.Normal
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

            // Fridge Items Cards
            if (filteredItems.isEmpty()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 32.dp)
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.padding(24.dp)
                        ) {
                            Text("🥗", fontSize = 32.sp)
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = "No items in this category",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                items(filteredItems, key = { it.id }) { item ->
                    FridgeItemRow(
                        item = item,
                        onDaysChanged = { newDays -> onUpdateDaysRemaining(item.id, newDays) },
                        onDelete = { onRemoveItem(item.id) }
                    )
                }
            }
        }
    }

    // Manual Add Dialog
    if (showAddDialog) {
        AddIngredientDialog(
            onDismiss = { showAddDialog = false },
            onConfirm = { name, category, quantity, days ->
                onAddItem(
                    FridgeItem(
                        id = UUID.randomUUID().toString(),
                        name = name,
                        category = category,
                        quantity = quantity,
                        expiryDaysTotal = days,
                        daysRemaining = days
                    )
                )
                showAddDialog = false
            }
        )
    }
}

/**
 * Single inventory list row displaying an ingredient's category icon, metadata, [ExpiryBadge],
 * inline day-stepper (`-` / `+`), and delete action.
 *
 * ### What
 * Renders a compact card for one [FridgeItem] with direct manipulation controls for
 * `daysRemaining` and removal.
 *
 * ### Why
 * Inline `-`/`+` stepper buttons let users quickly adjust estimated shelf life (e.g., after
 * freezing or opening a package) without opening a modal form.
 *
 * ### How
 * Invokes [onDaysChanged] with `item.daysRemaining ± 1` (clamping happens in the repository)
 * and [onDelete] on trash-icon tap.
 *
 * ### Available Alternatives (APIs used)
 * - **Custom `Surface` + `Row` with `IconButton` stepper**: Could use Material 3 `ListItem`
 *   or open a `DatePickerDialog` for exact calendar expiration dates.
 *
 * @param item The [FridgeItem] to display.
 * @param onDaysChanged Callback receiving the updated `daysRemaining` integer.
 * @param onDelete Callback invoked when the user taps the remove icon.
 * @param modifier Optional [Modifier] for the row [Surface].
 */
@Composable
fun FridgeItemRow(
    item: FridgeItem,
    onDaysChanged: (Int) -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)),
        shadowElevation = 0.5.dp,
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .padding(horizontal = 12.dp, vertical = 10.dp)
                .fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Category Emoji Box
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)),
                contentAlignment = Alignment.Center
            ) {
                Text(item.category.emoji, fontSize = 20.sp)
            }

            Spacer(Modifier.width(12.dp))

            // Details
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.name,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${item.quantity} • ${item.category.displayName}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Spacer(Modifier.height(4.dp))

                // Expiry Badge
                ExpiryBadge(urgency = item.urgency, daysRemaining = item.daysRemaining)
            }

            Spacer(Modifier.width(8.dp))

            // Day Stepper Control (clean pill)
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 2.dp)
                ) {
                    IconButton(
                        onClick = { onDaysChanged(item.daysRemaining - 1) },
                        modifier = Modifier.size(28.dp)
                    ) {
                        Icon(
                            Icons.Default.Remove,
                            contentDescription = "Minus day",
                            modifier = Modifier.size(14.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Text(
                        text = "${item.daysRemaining}d",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 2.dp)
                    )

                    IconButton(
                        onClick = { onDaysChanged(item.daysRemaining + 1) },
                        modifier = Modifier.size(28.dp)
                    ) {
                        Icon(
                            Icons.Default.Add,
                            contentDescription = "Plus day",
                            modifier = Modifier.size(14.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Spacer(Modifier.width(4.dp))

            IconButton(
                onClick = onDelete,
                modifier = Modifier.size(32.dp)
            ) {
                Icon(
                    Icons.Default.DeleteOutline,
                    contentDescription = "Remove",
                    tint = MaterialTheme.colorScheme.error.copy(alpha = 0.6f),
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

/**
 * Modal [AlertDialog] for manually adding a custom ingredient to the fridge inventory.
 *
 * ### What
 * Collects ingredient name, quantity, days until expiry, and [ItemCategory] via
 * [OutlinedTextField]s and a horizontal [FilterChip] selector.
 *
 * ### Why
 * Supplements ML Kit scanning for items that are occluded, packaged, or typed in manually.
 * Selecting a category automatically pre-fills `expiryDaysText` with `cat.defaultExpiryDays`
 * to minimize typing.
 *
 * ### How
 * Filters `expiryDaysText` input to digits only and disables the Confirm button until `name`
 * is non-blank.
 *
 * ### Available Alternatives (APIs used)
 * - **Material 3 `AlertDialog` + `OutlinedTextField`**: Could use a `ModalBottomSheet` or
 *   `ExposedDropdownMenuBox` for category selection, or `SearchBar` with autocomplete from a
 *   local ingredient dictionary.
 *
 * @param onDismiss Callback invoked when the dialog is cancelled or dismissed.
 * @param onConfirm Callback invoked with `(name, category, quantity, expiryDays)` when added.
 */
@Composable
fun AddIngredientDialog(
    onDismiss: () -> Unit,
    onConfirm: (name: String, category: ItemCategory, quantity: String, expiryDays: Int) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var quantity by remember { mutableStateOf("1 item") }
    var selectedCategory by remember { mutableStateOf(ItemCategory.PRODUCE) }
    var expiryDaysText by remember { mutableStateOf("4") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Item to Fridge", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Ingredient Name") },
                    placeholder = { Text("e.g. Avocado, Whole Milk") },
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = quantity,
                    onValueChange = { quantity = it },
                    label = { Text("Quantity") },
                    placeholder = { Text("e.g. 2 pieces, 500ml") },
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = expiryDaysText,
                    onValueChange = { expiryDaysText = it.filter { ch -> ch.isDigit() } },
                    label = { Text("Days until expiry") },
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                Text("Category:", style = MaterialTheme.typography.labelMedium)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(ItemCategory.values()) { cat ->
                        FilterChip(
                            selected = selectedCategory == cat,
                            onClick = {
                                selectedCategory = cat
                                expiryDaysText = cat.defaultExpiryDays.toString()
                            },
                            label = { Text("${cat.emoji} ${cat.displayName}", fontSize = 11.sp) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (name.isNotBlank()) {
                        val days = expiryDaysText.toIntOrNull() ?: selectedCategory.defaultExpiryDays
                        onConfirm(name.trim(), selectedCategory, quantity.trim(), days)
                    }
                },
                enabled = name.isNotBlank()
            ) {
                Text("Add")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
