package com.fridgechef.app.model

import kotlinx.serialization.Serializable

/**
 * Categorization of tracked fridge and pantry items with shelf-life defaults and UI icons.
 *
 * ### What
 * Classifies every [FridgeItem] into a culinary storage group, carrying a human-readable
 * [displayName], a heuristic [defaultExpiryDays] estimate, and a representative [emoji].
 *
 * ### Why
 * ML Kit Image Labeling and Object Detection return generic food labels without shelf-life
 * metadata. Grouping items into coarse categories provides immediate, zero-config expiry
 * estimation and enables single-tap category filtering in [InventoryScreen].
 *
 * ### How
 * Each enum constant stores immutable metadata used by [FridgeVisionAnalyzer] when mapping
 * ML labels and by [AddIngredientDialog] when pre-filling expiry days on category selection.
 *
 * ### Available Alternatives (APIs used)
 * - **`@Serializable enum class`**: Could be backed by a Room lookup table or remote food
 *   ontology API (e.g., USDA FoodData Central / Open Food Facts) for per-item shelf-life
 *   precision, or Material vector `ImageVector` icons instead of emoji strings.
 *
 * @property displayName User-facing category label shown in inventory cards and filter chips.
 * @property defaultExpiryDays Baseline shelf-life in days assumed when no explicit date is given.
 * @property emoji Visual emoji icon rendered alongside item names.
 */
@Serializable
enum class ItemCategory(val displayName: String, val defaultExpiryDays: Int, val emoji: String) {
    DAIRY("Dairy & Eggs", 7, "🧀"),
    PRODUCE("Fresh Produce", 5, "🥦"),
    PROTEIN("Meat & Seafood", 3, "🥩"),
    BEVERAGE("Beverages", 10, "🧃"),
    CONDIMENT("Condiments & Sauces", 30, "🥫"),
    GRAIN("Bakery & Grains", 6, "🍞"),
    LEFTOVER("Prepared Leftovers", 3, "🍲"),
    OTHER("Pantry & Other", 14, "🧂")
}

/**
 * Discrete urgency tiers derived from a [FridgeItem]'s remaining shelf life.
 *
 * ### What
 * Represents four visual and notification priority levels: [EXPIRED], [CRITICAL], [WARNING],
 * and [GOOD].
 *
 * ### Why
 * Mapping continuous `daysRemaining` integers to discrete urgency states keeps badge colors,
 * warning banners, and accessibility copy consistent across [ExpiryBadge], [InventoryScreen],
 * and background notifications.
 *
 * ### How
 * Computed dynamically by [FridgeItem.urgency] from `daysRemaining`.
 *
 * ### Available Alternatives (APIs used)
 * - **Kotlin `enum class` with `@Serializable`**: Could be replaced by a sealed class carrying
 *   associated color/label tokens, or computed from `java.time.LocalDate` / `kotlinx-datetime`
 *   calendar diffs rather than integer day counts.
 */
@Serializable
enum class ExpiryUrgency {
    EXPIRED,
    CRITICAL,   // <= 24 hours
    WARNING,    // 2-3 days
    GOOD        // > 3 days
}

/**
 * Domain model representing a single ingredient tracked in the user's refrigerator.
 *
 * ### What
 * Holds identity, display metadata, quantity, ML detection confidence, and shelf-life
 * tracking fields for a fridge item.
 *
 * ### Why
 * Modeling items as immutable `@Serializable` data classes ensures thread-safe emission through
 * `StateFlow<List<FridgeItem>>`, clean Compose diffing via `key = { it.id }`, and readiness
 * for JSON/DataStore persistence.
 *
 * ### How
 * - [urgency] is a computed property evaluated against [daysRemaining] (`< 0` -> EXPIRED,
 *   `<= 1` -> CRITICAL, `<= 3` -> WARNING, else GOOD).
 * - [daysRemaining] can be adjusted in-place via `.copy(...)` in [FridgeRepository].
 *
 * ### Available Alternatives (APIs used)
 * - **`@Serializable data class` with `daysRemaining: Int`**: Could be modeled as a Room
 *   `@Entity` storing an absolute `expiryEpochMillis` or `java.time.LocalDate` so remaining
 *   days decrement automatically with wall-clock time.
 *
 * @property id Unique identifier (typically UUID) used for list keys and mutations.
 * @property name Canonical ingredient name (e.g., `"Whole Milk"`).
 * @property category Culinary [ItemCategory] for grouping and icon display.
 * @property quantity Human-readable amount string (e.g., `"1 Carton"`, `"400g"`).
 * @property addedTimestamp Epoch milliseconds when the item was added or scanned.
 * @property expiryDaysTotal Original estimated shelf-life in days at creation time.
 * @property daysRemaining Current days remaining until spoilage.
 * @property confidence ML Kit detection confidence score in `[0.0, 1.0]`.
 * @property isExpiringSoon Snapshot flag indicating whether `daysRemaining <= 2` at creation.
 */
@Serializable
data class FridgeItem(
    val id: String,
    val name: String,
    val category: ItemCategory,
    val quantity: String = "1 item",
    val addedTimestamp: Long = System.currentTimeMillis(),
    val expiryDaysTotal: Int = category.defaultExpiryDays,
    val daysRemaining: Int = category.defaultExpiryDays,
    val confidence: Float = 0.95f,
    val isExpiringSoon: Boolean = daysRemaining <= 2
) {
    /**
     * Dynamically computed [ExpiryUrgency] tier based on current [daysRemaining].
     */
    val urgency: ExpiryUrgency
        get() = when {
            daysRemaining < 0 -> ExpiryUrgency.EXPIRED
            daysRemaining <= 1 -> ExpiryUrgency.CRITICAL
            daysRemaining <= 3 -> ExpiryUrgency.WARNING
            else -> ExpiryUrgency.GOOD
        }
}

/**
 * Normalized bounding-box coordinates for an object detected in the fridge scanner canvas.
 *
 * ### What
 * Stores a detected item's label, confidence, and normalized `[0.0, 1.0]` LTRB coordinates.
 *
 * ### Why
 * Normalizing coordinates relative to image dimensions decouples [FridgeVisionAnalyzer] from
 * pixel densities and allows [ScannerScreen] to overlay boxes proportionally on any preview
 * container size.
 *
 * ### How
 * Produced by dividing ML Kit's `Rect` coordinates by bitmap width/height and clamping to
 * `[0f, 1f]`.
 *
 * ### Available Alternatives (APIs used)
 * - **Custom normalized `data class`**: Could use `android.graphics.RectF` or Compose
 *   `androidx.compose.ui.geometry.Rect`, though a `@Serializable` data class avoids Android
 *   framework dependencies in pure Kotlin/model layers.
 *
 * @property label Display label for the detected object.
 * @property confidence Detection confidence score in `[0.0, 1.0]`.
 * @property left Normalized left edge (`0f..1f`).
 * @property top Normalized top edge (`0f..1f`).
 * @property right Normalized right edge (`0f..1f`).
 * @property bottom Normalized bottom edge (`0f..1f`).
 */
@Serializable
data class DetectedObjectBox(
    val label: String,
    val confidence: Float,
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float
)
