package com.fridgechef.app.data

import com.fridgechef.app.BuildConfig
import com.fridgechef.app.ai.GeminiRecipeGenerator
import com.fridgechef.app.ml.FridgeScanPreset
import com.fridgechef.app.ml.FridgeVisionAnalyzer
import com.fridgechef.app.model.FridgeItem
import com.fridgechef.app.model.Recipe
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Central reactive state holder and coordinator for fridge inventory, AI recipe generation,
 * and user preferences.
 *
 * ### What
 * Manages [items], [recipes], [isLoadingRecipes], [prioritizeExpiring], [geminiApiKey],
 * [promptTemplate], and [notificationThresholdDays] via immutable [StateFlow] streams, and
 * triggers [GeminiRecipeGenerator] whenever inventory or AI settings change.
 *
 * ### Why
 * Keeping a single source of truth shared between the Compose UI and [ExpiryCheckWorker]
 * guarantees that expiry alerts and recipe suggestions stay synchronized without prop drilling
 * or duplicate network calls.
 *
 * ### How
 * - Uses a dedicated `CoroutineScope(SupervisorJob() + Dispatchers.Default)` so recipe
 *   generation survives individual coroutine failures and runs off the main thread.
 * - Pre-populates [items] in `init` from the first [FridgeVisionAnalyzer.getPresets] scene and
 *   immediately triggers [generateRecipes] for an instant out-of-the-box experience.
 * - Reads the default Gemini API key from `BuildConfig.DEFAULT_GEMINI_API_KEY`.
 *
 * ### Available Alternatives (APIs used)
 * - **In-memory `StateFlow` + `lazy` singleton**: Could be upgraded to **Room** (for persistent
 *   inventory/recipes across app restarts) + **Jetpack DataStore** (Preferences or Proto, with
 *   EncryptedSharedPreferences/Keystore for API keys) + **Hilt** (`@Singleton` DI) for
 *   lifecycle-managed dependency injection and testability.
 *
 * @property items Reactive list of currently tracked [FridgeItem] entries.
 * @property recipes Reactive list of generated or synthesized [Recipe] suggestions.
 * @property isLoadingRecipes `true` while [GeminiRecipeGenerator.brainstormRecipes] is in flight.
 * @property prioritizeExpiring When `true`, recipes using expiring items are prioritized.
 * @property geminiApiKey Active Gemini API key (defaults to `BuildConfig.DEFAULT_GEMINI_API_KEY`).
 * @property promptTemplate Active TOON prompt template with `{fridgeItems}`, `{expiringItems}`,
 * and `{wastePriority}` placeholders.
 * @property notificationThresholdDays Maximum `daysRemaining` considered "expiring soon".
 */
class FridgeRepository {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private val _items = MutableStateFlow<List<FridgeItem>>(emptyList())
    val items: StateFlow<List<FridgeItem>> = _items.asStateFlow()

    private val _recipes = MutableStateFlow<List<Recipe>>(emptyList())
    val recipes: StateFlow<List<Recipe>> = _recipes.asStateFlow()

    private val _isLoadingRecipes = MutableStateFlow(false)
    val isLoadingRecipes: StateFlow<Boolean> = _isLoadingRecipes.asStateFlow()

    private val _prioritizeExpiring = MutableStateFlow(true)
    val prioritizeExpiring: StateFlow<Boolean> = _prioritizeExpiring.asStateFlow()

    // Read default API key safely from BuildConfig (configured via local.properties or env)
    private val _geminiApiKey = MutableStateFlow(BuildConfig.DEFAULT_GEMINI_API_KEY)
    val geminiApiKey: StateFlow<String> = _geminiApiKey.asStateFlow()

    private val _promptTemplate = MutableStateFlow(DEFAULT_PROMPT_TEMPLATE)
    val promptTemplate: StateFlow<String> = _promptTemplate.asStateFlow()

    private val _notificationThresholdDays = MutableStateFlow(2)
    val notificationThresholdDays: StateFlow<Int> = _notificationThresholdDays.asStateFlow()

    init {
        // Initial setup with a pre-populated fridge
        val defaultPreset = FridgeVisionAnalyzer.getPresets().first()
        _items.value = defaultPreset.detectedItems
        generateRecipes()
    }

    /**
     * Returns all tracked [FridgeItem] entries whose `daysRemaining` is at or below
     * [notificationThresholdDays].
     *
     * @return Filtered list of expiring items for badges, banners, and notifications.
     */
    fun getExpiringItems(): List<FridgeItem> {
        val threshold = _notificationThresholdDays.value
        return _items.value.filter { it.daysRemaining <= threshold }
    }

    /**
     * Prepends [item] to the fridge inventory (replacing any existing item with the same `id`)
     * and refreshes [recipes].
     *
     * @param item New or updated [FridgeItem] to store.
     */
    fun addItem(item: FridgeItem) {
        _items.value = listOf(item) + _items.value.filter { it.id != item.id }
        generateRecipes()
    }

    /**
     * Removes the item matching [itemId] from the fridge inventory and refreshes [recipes].
     *
     * @param itemId Unique identifier of the [FridgeItem] to remove.
     */
    fun removeItem(itemId: String) {
        _items.value = _items.value.filter { it.id != itemId }
        generateRecipes()
    }

    /**
     * Updates `daysRemaining` for the item matching [itemId] (clamped to `>= 0`) and refreshes
     * [recipes].
     *
     * @param itemId Unique identifier of the target [FridgeItem].
     * @param newDays Updated remaining shelf-life in days.
     */
    fun updateDaysRemaining(itemId: String, newDays: Int) {
        _items.value = _items.value.map {
            if (it.id == itemId) it.copy(daysRemaining = newDays.coerceAtLeast(0)) else it
        }
        generateRecipes()
    }

    /**
     * Replaces the current inventory with a demo [FridgeScanPreset]'s items and refreshes [recipes].
     *
     * @param preset Pre-configured fridge scene to load.
     */
    fun loadPreset(preset: FridgeScanPreset) {
        _items.value = preset.detectedItems
        generateRecipes()
    }

    /**
     * Replaces the current inventory with newly scanned [newItems] and refreshes [recipes].
     *
     * @param newItems Ingredients detected by [FridgeVisionAnalyzer] or selected from a preset.
     */
    fun setDetectedItems(newItems: List<FridgeItem>) {
        _items.value = newItems
        generateRecipes()
    }

    /**
     * Toggles whether expiring ingredients are prioritized during recipe generation and
     * immediately regenerates [recipes].
     *
     * @param enabled `true` to prioritize expiring items.
     */
    fun setPrioritizeExpiring(enabled: Boolean) {
        _prioritizeExpiring.value = enabled
        generateRecipes()
    }

    /**
     * Updates the active Gemini API key and regenerates [recipes].
     *
     * @param key User-provided Gemini API key (or blank to use [LocalSmartChef] fallback).
     */
    fun setGeminiApiKey(key: String) {
        _geminiApiKey.value = key
        generateRecipes()
    }

    /**
     * Updates the runtime TOON prompt template and regenerates [recipes].
     *
     * @param template Custom prompt template containing optional placeholders.
     */
    fun setPromptTemplate(template: String) {
        _promptTemplate.value = template
        generateRecipes()
    }

    /**
     * Restores [promptTemplate] to [DEFAULT_PROMPT_TEMPLATE] and regenerates [recipes].
     */
    fun resetPromptTemplate() {
        _promptTemplate.value = DEFAULT_PROMPT_TEMPLATE
        generateRecipes()
    }

    /**
     * Updates the perishable alert threshold in days without triggering recipe regeneration.
     *
     * @param days Maximum `daysRemaining` considered expiring soon.
     */
    fun setNotificationThreshold(days: Int) {
        _notificationThresholdDays.value = days
    }

    /**
     * Asynchronously regenerates [recipes] on [scope] using [GeminiRecipeGenerator.brainstormRecipes],
     * toggling [isLoadingRecipes] in a `try/finally` block.
     */
    fun generateRecipes() {
        scope.launch {
            _isLoadingRecipes.value = true
            try {
                val generated = GeminiRecipeGenerator.brainstormRecipes(
                    fridgeItems = _items.value,
                    prioritizeExpiring = _prioritizeExpiring.value,
                    apiKey = _geminiApiKey.value,
                    promptTemplate = _promptTemplate.value
                )
                _recipes.value = generated
            } finally {
                _isLoadingRecipes.value = false
            }
        }
    }

    companion object {
        val DEFAULT_PROMPT_TEMPLATE = """
            You are Chef Fridge, an expert zero-waste home cooking AI.
            Available Fridge Inventory in TOON (Token-Oriented Object Notation) format:
            {fridgeItems}

            Expiring Soon Priority Items:
            {expiringItems}

            Create 3 to 4 distinct, delicious, realistic recipes using PRIMARILY these ingredients plus standard pantry staples (salt, pepper, olive oil, water, flour).
            {wastePriority}

            Return ONLY valid TOON (Token-Oriented Object Notation) without markdown fences or JSON.
            Use this exact TOON structure:
            recipes[3]:
              - title: Recipe Title
                description: Short appetizing description
                prepTimeMinutes: 10
                cookTimeMinutes: 15
                difficulty: EASY
                matchPercentage: 95
                fridgeIngredients[2]: Milk, Eggs
                pantryIngredients[2]: Olive oil, Salt
                instructions[2]:
                  - Step 1...
                  - Step 2...
                chefTip: Zero-waste tip on how this saves expiring food
                calories: 350
                proteinGrams: 22
                carbsGrams: 14
                fatGrams: 18
        """.trimIndent()
    }
}

/**
 * Process-wide lazy singleton instance of [FridgeRepository] shared by the Compose UI and
 * [com.fridgechef.app.notifications.ExpiryCheckWorker].
 *
 * ### Available Alternatives (APIs used)
 * - **Kotlin `by lazy` global singleton**: Could be replaced with **Hilt (`@Singleton`)** or
 *   **Koin** dependency injection, or a `ViewModelProvider.Factory` backed by `Application`
 *   state.
 */
val FridgeRepositoryInstance by lazy { FridgeRepository() }
