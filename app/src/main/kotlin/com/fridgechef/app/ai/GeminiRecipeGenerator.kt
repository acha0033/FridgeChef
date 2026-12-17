package com.fridgechef.app.ai

import android.util.Log
import com.fridgechef.app.model.FridgeItem
import com.fridgechef.app.model.NutritionInfo
import com.fridgechef.app.model.Recipe
import com.fridgechef.app.model.RecipeDifficulty
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.UUID
import java.util.concurrent.TimeUnit

/**
 * Cloud-backed and offline-resilient recipe generation engine powered by Google Gemini (Gemini 3.8 / 3.5 Flash).
 *
 * ### What
 * Accepts the user's current [FridgeItem] inventory, waste-priority preference, optional API key,
 * and optional runtime prompt template, returning a prioritized list of [Recipe] suggestions.
 *
 * ### Why
 * Calling Gemini directly over REST with TOON-formatted prompts minimizes token overhead
 * compared to verbose JSON schemas while preserving structured output. Falling back seamlessly
 * to [LocalSmartChef] ensures zero-crash, zero-latency usability when offline, unauthenticated,
 * or rate-limited.
 *
 * ### How
 * - Executes all network and synthesis work on `Dispatchers.IO` via `withContext`.
 * - Encodes inventory into TOON via [ToonParser.encodeFridgeItems], injects placeholders into
 *   `promptTemplate` (or [buildDefaultToonPrompt]), and POSTs to `generateContent` using modern
 *   Gemini endpoints (`gemini-3.8-flash`, `gemini-3.5-flash-lite`, `gemini-3.5-flash`).
 * - Decodes responses with [ToonParser.decodeRecipes] first, falling back to
 *   [tryParseJsonFallback] if the model emits JSON, and finally [LocalSmartChef.synthesizeRecipes]
 *   on empty or failed responses.
 *
 * ### Available Alternatives (APIs used)
 * - **OkHttp + `kotlinx.serialization` REST**: Could be replaced with the official Google GenAI
 *   SDK (`com.google.genai`), **Firebase AI Logic** (with App Check for key security),
 *   **Retrofit** / **Ktor Client**, or on-device **ML Kit GenAI Prompt API / Gemini Nano** via
 *   AICore for offline generative inference.
 */
object GeminiRecipeGenerator {

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    /**
     * Generates zero-waste recipes tailored to [fridgeItems], using Gemini when [apiKey] is
     * provided and falling back to [LocalSmartChef] otherwise.
     *
     * @param fridgeItems Current inventory of tracked fridge ingredients.
     * @param prioritizeExpiring When `true`, instructs the AI/heuristics to favor items with
     * `daysRemaining <= 2`.
     * @param apiKey Gemini API key; if blank, skips network calls and uses [LocalSmartChef].
     * @param promptTemplate Optional custom prompt supporting `{fridgeItems}`, `{expiringItems}`,
     * and `{wastePriority}` placeholders.
     * @return List of generated [Recipe] objects, or an empty list if [fridgeItems] is empty.
     */
    suspend fun brainstormRecipes(
        fridgeItems: List<FridgeItem>,
        prioritizeExpiring: Boolean = true,
        apiKey: String = "",
        promptTemplate: String = ""
    ): List<Recipe> = withContext(Dispatchers.IO) {
        if (fridgeItems.isEmpty()) return@withContext emptyList()

        if (apiKey.isNotBlank()) {
            try {
                val apiResult = callGeminiApi(fridgeItems, prioritizeExpiring, apiKey, promptTemplate)
                if (apiResult.isNotEmpty()) return@withContext apiResult
            } catch (e: Exception) {
                // If API fails or is offline, fallback to built-in smart engine
            }
        }

        // On-device intelligent chef synthesis engine
        LocalSmartChef.synthesizeRecipes(fridgeItems, prioritizeExpiring)
    }

    /**
     * Executes a synchronous OkHttp POST request to the Gemini `generateContent` endpoint and
     * parses the resulting TOON or JSON recipe payload.
     *
     * @param items Non-empty fridge inventory to serialize.
     * @param prioritizeExpiring Whether to emphasize expiring items in the prompt.
     * @param apiKey Non-blank Google AI Studio / Gemini API key.
     * @param customPromptTemplate Optional user-defined template overriding [buildDefaultToonPrompt].
     * @return Parsed [Recipe] list, or an empty list on HTTP/parsing failure.
     */
    private fun callGeminiApi(
        items: List<FridgeItem>,
        prioritizeExpiring: Boolean,
        apiKey: String,
        customPromptTemplate: String
    ): List<Recipe> {
        // Format ingredients using Token-Oriented Object Notation (TOON)
        val toonFridgeInventory = ToonParser.encodeFridgeItems(items)
        val expiringItems = items.filter { it.daysRemaining <= 2 }.map { it.name }
        val expiringSoonText = if (expiringItems.isNotEmpty()) {
            expiringItems.joinToString(", ")
        } else {
            "None"
        }

        val prompt = if (customPromptTemplate.isNotBlank()) {
            // Support placeholders in custom template
            customPromptTemplate
                .replace("{fridgeItems}", toonFridgeInventory)
                .replace("{expiringItems}", expiringSoonText)
                .replace(
                    "{wastePriority}",
                    if (prioritizeExpiring) "STRONGLY prioritize using the expiring items to prevent food waste." else ""
                )
        } else {
            buildDefaultToonPrompt(toonFridgeInventory, expiringSoonText, prioritizeExpiring)
        }

        val requestBodyJson = """
            {
              "contents": [
                {
                  "parts": [
                    { "text": ${Json.encodeToString(kotlinx.serialization.serializer(), prompt)} }
                  ]
                }
              ],
              "generationConfig": {
                "temperature": 0.4
              }
            }
        """.trimIndent()

        // Modern Gemini model endpoints with automatic fallback for high reliability
        val candidateModels = listOf("gemini-3.8-flash", "gemini-3.5-flash-lite", "gemini-3.5-flash")
        for (model in candidateModels) {
            val url = "https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent?key=$apiKey"
            val request = Request.Builder()
                .url(url)
                .post(requestBodyJson.toRequestBody("application/json".toMediaType()))
                .build()

            try {
                Log.d("GeminiRecipeGenerator", "Requesting recipe generation with model: $model")
                val response = httpClient.newCall(request).execute()
                if (!response.isSuccessful) {
                    val errBody = response.body?.string() ?: ""
                    Log.w("GeminiRecipeGenerator", "Model $model returned HTTP ${response.code}: $errBody")
                    continue
                }

                val responseString = response.body?.string() ?: continue
                Log.d("GeminiRecipeGenerator", "Received response from $model (${responseString.length} chars)")
                val parsedJson = json.parseToJsonElement(responseString)
                val textContent = parsedJson.jsonObject["candidates"]
                    ?.jsonArray?.firstOrNull()?.jsonObject
                    ?.get("content")?.jsonObject
                    ?.get("parts")?.jsonArray?.firstOrNull()?.jsonObject
                    ?.get("text")?.jsonPrimitive?.content ?: continue

                // Decode recipes using TOON parser with expiring items list
                val toonRecipes = ToonParser.decodeRecipes(textContent, expiringItems)
                if (toonRecipes.isNotEmpty()) {
                    Log.d("GeminiRecipeGenerator", "Successfully parsed ${toonRecipes.size} recipes via TOON from $model")
                    return toonRecipes
                }

                // Fallback: in case Gemini returned JSON despite TOON prompt instructions
                val fallbackRecipes = tryParseJsonFallback(textContent, expiringItems)
                if (fallbackRecipes.isNotEmpty()) {
                    Log.d("GeminiRecipeGenerator", "Successfully parsed ${fallbackRecipes.size} recipes via JSON fallback from $model")
                    return fallbackRecipes
                }
            } catch (e: Exception) {
                Log.w("GeminiRecipeGenerator", "Error calling $model: ${e.message}")
                // If a network timeout or parsing issue occurs on one model, attempt the next candidate
            }
        }
        Log.w("GeminiRecipeGenerator", "All candidate Gemini models failed or timed out. Falling back to LocalSmartChef.")
        return emptyList()
    }

    /**
     * Constructs the default zero-waste TOON prompt sent to Gemini when no custom template is set.
     *
     * @param toonInventory Tabular TOON representation of [FridgeItem] rows.
     * @param expiringSoonText Comma-separated expiring ingredient names, or `"None"`.
     * @param prioritizeExpiring Whether to include the strong waste-reduction directive.
     * @return Complete prompt string instructing Gemini to reply in strict TOON format.
     */
    private fun buildDefaultToonPrompt(
        toonInventory: String,
        expiringSoonText: String,
        prioritizeExpiring: Boolean
    ): String {
        return """
            You are Chef Fridge, an expert zero-waste home cooking AI.
            Available Fridge Inventory in TOON (Token-Oriented Object Notation) format:
            $toonInventory

            Expiring Soon Priority Items:
            $expiringSoonText

            Create 3 to 4 distinct, delicious, realistic recipes using PRIMARILY these ingredients plus standard pantry staples (salt, pepper, olive oil, water, flour).
            ${if (prioritizeExpiring) "STRONGLY prioritize using the expiring items to prevent food waste." else ""}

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

    /**
     * Attempts to parse a JSON array of recipes when Gemini ignores TOON formatting instructions.
     *
     * @param textContent Raw candidate text returned by the Gemini API (may include markdown fences).
     * @param expiringItems Names of ingredients expiring soon, used to flag [Recipe.usesExpiringItems].
     * @return Decoded [Recipe] list, or an empty list if [textContent] is not valid recipe JSON.
     */
    fun tryParseJsonFallback(textContent: String, expiringItems: List<String>): List<Recipe> {
        return try {
            val cleaned = ToonParser.extractToonContent(textContent)
            val recipeArray = json.parseToJsonElement(cleaned).jsonArray
            val recipes = mutableListOf<Recipe>()

            for (elem in recipeArray) {
                val obj = elem.jsonObject
                val title = obj["title"]?.jsonPrimitive?.content ?: "Chef's Special"
                val desc = obj["description"]?.jsonPrimitive?.content ?: ""
                val prep = obj["prepTimeMinutes"]?.jsonPrimitive?.content?.toIntOrNull() ?: 10
                val cook = obj["cookTimeMinutes"]?.jsonPrimitive?.content?.toIntOrNull() ?: 15
                val diffStr = obj["difficulty"]?.jsonPrimitive?.content ?: "EASY"
                val diff = when (diffStr.uppercase()) {
                    "CHEF" -> RecipeDifficulty.CHEF
                    "MEDIUM" -> RecipeDifficulty.MEDIUM
                    else -> RecipeDifficulty.EASY
                }
                val match = obj["matchPercentage"]?.jsonPrimitive?.content?.toIntOrNull() ?: 90
                val fridgeIngs = obj["fridgeIngredients"]?.jsonArray?.map { it.jsonPrimitive.content } ?: emptyList()
                val pantryIngs = obj["pantryIngredients"]?.jsonArray?.map { it.jsonPrimitive.content } ?: emptyList()
                val instrs = obj["instructions"]?.jsonArray?.map { it.jsonPrimitive.content } ?: emptyList()
                val tip = obj["chefTip"]?.jsonPrimitive?.content ?: "Store leftovers in an airtight container."
                val cal = obj["calories"]?.jsonPrimitive?.content?.toIntOrNull() ?: 380
                val prot = obj["proteinGrams"]?.jsonPrimitive?.content?.toIntOrNull() ?: 20
                val carbs = obj["carbsGrams"]?.jsonPrimitive?.content?.toIntOrNull() ?: 25
                val fat = obj["fatGrams"]?.jsonPrimitive?.content?.toIntOrNull() ?: 12

                val usedExpiring = fridgeIngs.filter { used ->
                    expiringItems.any { expiring -> used.contains(expiring, ignoreCase = true) }
                }

                recipes.add(
                    Recipe(
                        id = UUID.randomUUID().toString(),
                        title = title,
                        description = desc,
                        prepTimeMinutes = prep,
                        cookTimeMinutes = cook,
                        difficulty = diff,
                        matchPercentage = match,
                        fridgeIngredients = fridgeIngs,
                        pantryIngredients = pantryIngs,
                        instructions = instrs,
                        chefTip = tip,
                        usesExpiringItems = usedExpiring.isNotEmpty(),
                        expiringItemsUsed = usedExpiring,
                        nutrition = NutritionInfo(cal, prot, carbs, fat),
                        tags = listOf("AI Chef", "${prep + cook}m", diff.displayName)
                    )
                )
            }
            recipes
        } catch (e: Exception) {
            emptyList()
        }
    }
}

/**
 * On-device heuristic recipe synthesis engine providing instant, zero-latency fallback results.
 *
 * ### What
 * Matches detected [FridgeItem] names against curated culinary templates (frittata, chicken
 * skillet, grilled cheese, yogurt parfait, tofu stir-fry) and ranks them by waste reduction.
 *
 * ### Why
 * Guarantees that the Recipes tab is immediately populated on first launch, in airplane mode,
 * or without a Gemini API key, avoiding empty states and blocking spinners.
 *
 * ### How
 * Performs case-insensitive substring matching on ingredient names, cross-references expiring
 * items (`daysRemaining <= 2`), and sorts descending by `expiringItemsUsed.size * 100 + matchPercentage`
 * when [prioritizeExpiring] is enabled.
 *
 * ### Available Alternatives (APIs used)
 * - **Pure Kotlin rule-based heuristics**: Could be upgraded to an on-device **LiteRT-LM**
 *   (e.g., Gemma `.litertlm`) or **ML Kit GenAI Prompt API (Gemini Nano)** model for open-ended
 *   offline recipe generation, or a local SQLite/FTS5 recipe corpus.
 */
object LocalSmartChef {

    /**
     * Synthesizes and ranks matching [Recipe] suggestions from [items].
     *
     * @param items Current tracked fridge ingredients.
     * @param prioritizeExpiring When `true`, boosts recipes that consume items expiring within 2 days.
     * @return Sorted list of matching [Recipe] objects.
     */
    fun synthesizeRecipes(items: List<FridgeItem>, prioritizeExpiring: Boolean): List<Recipe> {
        val lowerNames = items.map { it.name.lowercase() }
        val expiringItems = items.filter { it.daysRemaining <= 2 }
        val expiringNames = expiringItems.map { it.name }

        val hasEggs = lowerNames.any { it.contains("egg") }
        val hasMilk = lowerNames.any { it.contains("milk") }
        val hasCheese = lowerNames.any { it.contains("cheese") || it.contains("cheddar") || it.contains("mozzarella") }
        val hasSpinach = lowerNames.any { it.contains("spinach") || it.contains("kale") || it.contains("lettuce") }
        val hasChicken = lowerNames.any { it.contains("chicken") || it.contains("poultry") }
        val hasMushroom = lowerNames.any { it.contains("mushroom") || it.contains("cremini") }
        val hasBread = lowerNames.any { it.contains("bread") || it.contains("toast") || it.contains("sourdough") }
        val hasYogurt = lowerNames.any { it.contains("yogurt") }
        val hasBerries = lowerNames.any { it.contains("berry") || it.contains("strawberr") || it.contains("blueberr") }
        val hasTofu = lowerNames.any { it.contains("tofu") }
        val hasPeppers = lowerNames.any { it.contains("pepper") || it.contains("bell pepper") }
        val hasAvocado = lowerNames.any { it.contains("avocado") }

        val recipes = mutableListOf<Recipe>()

        // 1. Skillet Frittata
        if (hasEggs) {
            val usedFridge = mutableListOf("Farm Fresh Eggs")
            if (hasMilk) usedFridge.add("Whole Milk")
            if (hasCheese) usedFridge.add("Cheddar Cheese")
            if (hasSpinach) usedFridge.add("Baby Spinach")
            if (hasMushroom) usedFridge.add("Cremini Mushrooms")

            val usedExpiring = usedFridge.filter { f -> expiringNames.any { f.contains(it, true) || it.contains(f, true) } }

            recipes.add(
                Recipe(
                    id = "recipe-frittata",
                    title = "Skillet Zero-Waste Garden Frittata",
                    description = "A golden baked egg skillet that gracefully rescues expiring veggies, greens, and cheeses.",
                    prepTimeMinutes = 8,
                    cookTimeMinutes = 15,
                    difficulty = RecipeDifficulty.EASY,
                    matchPercentage = 100,
                    fridgeIngredients = usedFridge,
                    pantryIngredients = listOf("Olive oil", "Black pepper", "Sea salt"),
                    instructions = listOf(
                        "Whisk 4 eggs with a splash of milk, salt, and pepper in a medium bowl.",
                        "Heat olive oil in an oven-safe nonstick skillet over medium heat.",
                        "Add spinach, mushrooms, and veggies; sauté 2 minutes until wilted.",
                        "Pour whisked eggs evenly over greens, sprinkle cheese on top.",
                        "Cook on stovetop for 5 mins until edges set, then broil for 3 mins until golden."
                    ),
                    chefTip = "Throw in any wilting herbs or limp peppers to give them a crisp revival in this baked skillet!",
                    usesExpiringItems = usedExpiring.isNotEmpty(),
                    expiringItemsUsed = usedExpiring,
                    nutrition = NutritionInfo(calories = 320, proteinGrams = 24, carbsGrams = 6, fatGrams = 22),
                    tags = listOf("High Protein", "Low Carb", "Fast 20m")
                )
            )
        }

        // 2. Pan-Seared Chicken & Mushroom Skillet
        if (hasChicken || hasMushroom) {
            val usedFridge = mutableListOf<String>()
            if (hasChicken) usedFridge.add("Chicken Breast")
            if (hasMushroom) usedFridge.add("Cremini Mushrooms")
            if (hasSpinach) usedFridge.add("Baby Spinach")
            if (hasCheese) usedFridge.add("Cheddar Cheese")

            val usedExpiring = usedFridge.filter { f -> expiringNames.any { f.contains(it, true) || it.contains(f, true) } }

            recipes.add(
                Recipe(
                    id = "recipe-chicken-skillet",
                    title = "Rustic Pan-Seared Chicken & Earthy Mushrooms",
                    description = "Seared tender chicken cutlets accompanied by caramelized garlic mushrooms and wilted garden greens.",
                    prepTimeMinutes = 10,
                    cookTimeMinutes = 18,
                    difficulty = RecipeDifficulty.MEDIUM,
                    matchPercentage = 95,
                    fridgeIngredients = usedFridge,
                    pantryIngredients = listOf("Olive oil", "Garlic (or powder)", "Salt & freshly cracked pepper", "Butter"),
                    instructions = listOf(
                        "Season chicken cutlets generously with salt and pepper.",
                        "Heat 1 tbsp olive oil and butter in a large skillet over medium-high heat.",
                        "Sear chicken for 5-6 minutes per side until deeply browned and internal temp reaches 165°F.",
                        "Transfer chicken to a warm plate. In the same pan, toss sliced mushrooms and cook until caramelized (4 mins).",
                        "Fold in baby spinach right before serving until bright green and tender."
                    ),
                    chefTip = "Don't wipe the pan after searing chicken—the caramelized browned bits enrich the mushrooms immensely.",
                    usesExpiringItems = usedExpiring.isNotEmpty(),
                    expiringItemsUsed = usedExpiring,
                    nutrition = NutritionInfo(calories = 440, proteinGrams = 42, carbsGrams = 8, fatGrams = 26),
                    tags = listOf("Keto", "High Protein", "Dinner")
                )
            )
        }

        // 3. Gourmet Melty Grilled Cheese
        if (hasBread && hasCheese) {
            val usedFridge = mutableListOf("Cheddar Cheese", "Artisan Sourdough Bread")
            if (hasSpinach) usedFridge.add("Baby Spinach")
            if (hasEggs) usedFridge.add("Farm Fresh Eggs")

            val usedExpiring = usedFridge.filter { f -> expiringNames.any { f.contains(it, true) || it.contains(f, true) } }

            recipes.add(
                Recipe(
                    id = "recipe-grilled-cheese",
                    title = "Golden Crisp Cheddar & Spinach Melt",
                    description = "Buttery sourdough toasted to crunchy perfection with molten cheese and savory greens.",
                    prepTimeMinutes = 5,
                    cookTimeMinutes = 7,
                    difficulty = RecipeDifficulty.EASY,
                    matchPercentage = 100,
                    fridgeIngredients = usedFridge,
                    pantryIngredients = listOf("Butter", "Pinch of garlic salt"),
                    instructions = listOf(
                        "Butter one side of each slice of bread generously.",
                        "Place bread butter-side down in a medium skillet on medium-low heat.",
                        "Layer thick cheddar slices, fresh spinach, and top with second bread slice.",
                        "Toast slowly for 3-4 minutes per side until deep golden and cheese is molten."
                    ),
                    chefTip = "Stale bread actually crisps up better than fresh bread in a grilled cheese pan!",
                    usesExpiringItems = usedExpiring.isNotEmpty(),
                    expiringItemsUsed = usedExpiring,
                    nutrition = NutritionInfo(calories = 390, proteinGrams = 16, carbsGrams = 32, fatGrams = 20),
                    tags = listOf("Fast 10m", "Comfort Food", "Kid Friendly")
                )
            )
        }

        // 4. Parfait / Smoothie Bowl
        if (hasYogurt || hasBerries || hasMilk) {
            val usedFridge = mutableListOf<String>()
            if (hasYogurt) usedFridge.add("Greek Yogurt")
            if (hasBerries) usedFridge.add("Fresh Strawberries")
            if (hasMilk) usedFridge.add("Whole Milk")

            val usedExpiring = usedFridge.filter { f -> expiringNames.any { f.contains(it, true) || it.contains(f, true) } }

            recipes.add(
                Recipe(
                    id = "recipe-parfait",
                    title = "Antioxidant Berry & Greek Yogurt Power Bowl",
                    description = "Creamy, protein-packed Greek yogurt bowl topped with macerated fresh strawberries and a touch of honey.",
                    prepTimeMinutes = 4,
                    cookTimeMinutes = 0,
                    difficulty = RecipeDifficulty.EASY,
                    matchPercentage = 100,
                    fridgeIngredients = usedFridge,
                    pantryIngredients = listOf("Honey or maple syrup", "Cinnamon (optional)"),
                    instructions = listOf(
                        "Spoon 1 cup of creamy Greek yogurt into a chilled bowl.",
                        "Slice strawberries and gently crush a few with a fork to release their sweet natural juices.",
                        "Spoon berries over yogurt and drizzle with a spoonful of honey."
                    ),
                    chefTip = "If your berries are getting soft, toss them into this bowl or freeze them for morning smoothies before they spoil!",
                    usesExpiringItems = usedExpiring.isNotEmpty(),
                    expiringItemsUsed = usedExpiring,
                    nutrition = NutritionInfo(calories = 210, proteinGrams = 18, carbsGrams = 22, fatGrams = 4),
                    tags = listOf("No Cook", "High Protein", "Breakfast")
                )
            )
        }

        // 5. Plant-based Stir-Fry
        if (hasTofu || hasPeppers || hasSpinach || hasMushroom) {
            val usedFridge = mutableListOf<String>()
            if (hasTofu) usedFridge.add("Firm Tofu")
            if (hasPeppers) usedFridge.add("Bell Peppers")
            if (hasMushroom) usedFridge.add("Cremini Mushrooms")
            if (hasSpinach) usedFridge.add("Baby Spinach")
            if (hasAvocado) usedFridge.add("Hass Avocado")

            val usedExpiring = usedFridge.filter { f -> expiringNames.any { f.contains(it, true) || it.contains(f, true) } }

            recipes.add(
                Recipe(
                    id = "recipe-tofu-stirfry",
                    title = "Crispy Sesame Tofu & Garden Veggie Skillet",
                    description = "Golden-crusted tofu cubes tossed with crunchy bell peppers and mushrooms in a savory quick glaze.",
                    prepTimeMinutes = 8,
                    cookTimeMinutes = 10,
                    difficulty = RecipeDifficulty.EASY,
                    matchPercentage = 95,
                    fridgeIngredients = usedFridge,
                    pantryIngredients = listOf("Soy sauce", "Cooking oil", "Pinch of garlic powder"),
                    instructions = listOf(
                        "Press tofu lightly with a paper towel and cut into 1-inch cubes.",
                        "Heat oil in a wok or skillet over high heat. Fry tofu cubes until all sides are crisp and golden (6 mins).",
                        "Add sliced peppers and mushrooms; toss vigorously for 3 minutes until tender-crisp.",
                        "Stir in 1 tbsp soy sauce and wilted spinach right at the end."
                    ),
                    chefTip = "Pressing excess moisture from tofu ensures a restaurant-level crispy crust in under 10 minutes.",
                    usesExpiringItems = usedExpiring.isNotEmpty(),
                    expiringItemsUsed = usedExpiring,
                    nutrition = NutritionInfo(calories = 310, proteinGrams = 21, carbsGrams = 12, fatGrams = 19),
                    tags = listOf("Vegan", "Gluten Free", "Dinner")
                )
            )
        }

        // Sort recipes: if prioritizeExpiring is true, put recipes that save expiring items at the top!
        return if (prioritizeExpiring) {
            recipes.sortedByDescending { it.expiringItemsUsed.size * 100 + it.matchPercentage }
        } else {
            recipes.sortedByDescending { it.matchPercentage }
        }
    }
}
