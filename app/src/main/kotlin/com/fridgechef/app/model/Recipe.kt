package com.fridgechef.app.model

import kotlinx.serialization.Serializable

/**
 * Skill level classification for a generated or synthesized [Recipe].
 *
 * ### What
 * Categorizes cooking complexity into [EASY], [MEDIUM], and [CHEF] tiers with a
 * user-facing [displayName].
 *
 * ### Why
 * Allows [RecipesScreen] to filter quick weeknight meals (`"Easy"`) and display consistent
 * difficulty pills across both Gemini-generated and [LocalSmartChef] recipes.
 *
 * ### How
 * Mapped from TOON/JSON string tokens by [ToonParser] and [GeminiRecipeGenerator] with
 * [EASY] as the safe default.
 *
 * ### Available Alternatives (APIs used)
 * - **`@Serializable enum class`**: Could be represented as a numeric complexity score (`1..5`)
 *   or sealed hierarchy if localized string resource IDs (`@StringRes`) are needed.
 *
 * @property displayName Human-readable difficulty label shown in recipe cards and sheets.
 */
@Serializable
enum class RecipeDifficulty(val displayName: String) {
    EASY("Easy"),
    MEDIUM("Medium"),
    CHEF("Advanced")
}

/**
 * Per-serving macronutrient and caloric breakdown for a [Recipe].
 *
 * ### What
 * Encapsulates estimated energy ([calories]) and macronutrients ([proteinGrams],
 * [carbsGrams], [fatGrams]).
 *
 * ### Why
 * Surfacing concise nutrition pills in [RecipeCard] and [RecipeDetailBottomSheet] helps users
 * pick balanced meals without leaving the cooking flow.
 *
 * ### How
 * Parsed from TOON `nutrition:` blocks or flat fields, with sensible fallback defaults in
 * [ToonParser] when an LLM omits optional fields.
 *
 * ### Available Alternatives (APIs used)
 * - **Immutable `@Serializable data class`**: Could be backed by a nutrition database API
 *   (e.g., Edamam / Spoonacular) for verified values rather than LLM estimates.
 *
 * @property calories Estimated kilocalories per serving.
 * @property proteinGrams Estimated protein in grams.
 * @property carbsGrams Estimated carbohydrates in grams.
 * @property fatGrams Estimated fat in grams.
 */
@Serializable
data class NutritionInfo(
    val calories: Int,
    val proteinGrams: Int,
    val carbsGrams: Int,
    val fatGrams: Int
)

/**
 * Domain model representing a zero-waste recipe tailored to the user's current fridge inventory.
 *
 * ### What
 * Aggregates timing, difficulty, fridge-match percentage, separated fridge vs. pantry
 * ingredients, step-by-step instructions, waste-saving tips, and optional [NutritionInfo].
 *
 * ### Why
 * Separating [fridgeIngredients] from [pantryIngredients] and explicitly tracking
 * [usesExpiringItems] / [expiringItemsUsed] lets the UI highlight what the user already has
 * and prioritize rescuing perishable food.
 *
 * ### How
 * Produced by either [GeminiRecipeGenerator] (via [ToonParser] or JSON fallback) or
 * [LocalSmartChef], with [totalTimeMinutes] computed as `prepTimeMinutes + cookTimeMinutes`.
 *
 * ### Available Alternatives (APIs used)
 * - **`@Serializable data class`**: Could be persisted as a Room `@Entity` with type
 *   converters or `@Relation` tables for offline bookmarking and meal-plan history.
 *
 * @property id Unique recipe identifier used for LazyColumn item keys.
 * @property title Recipe name.
 * @property description Short appetizing summary of the dish.
 * @property prepTimeMinutes Preparation time in minutes.
 * @property cookTimeMinutes Active cooking time in minutes.
 * @property difficulty Culinary [RecipeDifficulty] tier.
 * @property matchPercentage Estimated ingredient match score (`0..100`).
 * @property fridgeIngredients Ingredients sourced from the user's tracked fridge inventory.
 * @property pantryIngredients Common staples assumed available (e.g., salt, oil, water).
 * @property instructions Ordered list of cooking steps.
 * @property chefTip Actionable zero-waste or culinary tip.
 * @property usesExpiringItems `true` if at least one expiring fridge item is utilized.
 * @property expiringItemsUsed Names of expiring fridge items incorporated in this recipe.
 * @property nutrition Optional macronutrient breakdown.
 * @property tags Descriptive badges (e.g., `"High Protein"`, `"Fast 20m"`).
 */
@Serializable
data class Recipe(
    val id: String,
    val title: String,
    val description: String,
    val prepTimeMinutes: Int,
    val cookTimeMinutes: Int,
    val difficulty: RecipeDifficulty = RecipeDifficulty.EASY,
    val matchPercentage: Int = 100,
    val fridgeIngredients: List<String> = emptyList(),
    val pantryIngredients: List<String> = emptyList(), // e.g. salt, pepper, oil, water
    val instructions: List<String> = emptyList(),
    val chefTip: String = "",
    val usesExpiringItems: Boolean = false,
    val expiringItemsUsed: List<String> = emptyList(),
    val nutrition: NutritionInfo? = null,
    val tags: List<String> = emptyList()
) {
    /**
     * Total estimated time in minutes ([prepTimeMinutes] + [cookTimeMinutes]).
     */
    val totalTimeMinutes: Int
        get() = prepTimeMinutes + cookTimeMinutes
}
