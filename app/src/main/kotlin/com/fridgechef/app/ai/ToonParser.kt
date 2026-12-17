package com.fridgechef.app.ai

import com.fridgechef.app.model.FridgeItem
import com.fridgechef.app.model.NutritionInfo
import com.fridgechef.app.model.Recipe
import com.fridgechef.app.model.RecipeDifficulty
import java.util.UUID

/**
 * Token-Oriented Object Notation (TOON) Parser and Serializer.
 *
 * ### What
 * Converts domain models ([FridgeItem], [Recipe]) to and from TOON, a compact,
 * indentation-and-CSV-hybrid text format designed for LLM prompts and completions.
 *
 * ### Why
 * Standard JSON repeats object keys for every element and requires heavy punctuation
 * (`{ } [ ] "`), inflating prompt and completion token counts. TOON's tabular headers
 * (`items[N]{name,quantity,...}:`) and YAML-like list blocks reduce token usage and latency
 * while remaining human-readable in [SettingsScreen].
 *
 * ### How
 * - [encodeFridgeItems] emits a CSV-style tabular header with RFC-like quote escaping.
 * - [encodeRecipes] emits structured `- title:` blocks with inline arrays (`field[N]: a, b`).
 * - [decodeRecipes] strips markdown code fences via [extractToonContent], attempts tabular
 *   decoding ([tryDecodeTabularRecipes]) first, and falls back to [decodeListFormatRecipes].
 * - Handles quoted values, escaped newlines (`\n`), doubled quotes (`""`), and semicolon/pipe
 *   delimiters gracefully.
 *
 * ### Available Alternatives (APIs used)
 * - **Custom Kotlin string parser/serializer (`ToonParser`)**: Alternatives include Gemini
 *   **Structured Outputs (`responseSchema` / `responseMimeType = "application/json"`)** with
 *   `kotlinx.serialization`, **Protocol Buffers**, or YAML libraries such as **kaml**.
 */
object ToonParser {

    /**
     * Serializes a list of [FridgeItem] instances into compact tabular TOON format.
     *
     * @param items Fridge ingredients to serialize.
     * @return Tabular TOON string starting with `items[N]{name,quantity,daysRemaining,category}:`.
     */
    fun encodeFridgeItems(items: List<FridgeItem>): String {
        val sb = StringBuilder()
        sb.appendLine("items[${items.size}]{name,quantity,daysRemaining,category}:")
        for (item in items) {
            val nameEscaped = escapeTabularValue(item.name)
            val qtyEscaped = escapeTabularValue(item.quantity)
            val days = item.daysRemaining
            val category = item.category.name
            sb.appendLine("  $nameEscaped,$qtyEscaped,$days,$category")
        }
        return sb.toString().trimEnd()
    }

    /**
     * Serializes a list of [Recipe] objects into indented TOON list format.
     *
     * @param recipes Recipes to serialize.
     * @return Multi-line TOON representation starting with `recipes[N]:`.
     */
    fun encodeRecipes(recipes: List<Recipe>): String {
        val sb = StringBuilder()
        sb.appendLine("recipes[${recipes.size}]:")
        for (recipe in recipes) {
            sb.appendLine("  - title: ${escapeScalar(recipe.title)}")
            sb.appendLine("    description: ${escapeScalar(recipe.description)}")
            sb.appendLine("    prepTimeMinutes: ${recipe.prepTimeMinutes}")
            sb.appendLine("    cookTimeMinutes: ${recipe.cookTimeMinutes}")
            sb.appendLine("    difficulty: ${recipe.difficulty.name}")
            sb.appendLine("    matchPercentage: ${recipe.matchPercentage}")
            sb.appendLine("    fridgeIngredients[${recipe.fridgeIngredients.size}]: ${encodeInlineList(recipe.fridgeIngredients)}")
            sb.appendLine("    pantryIngredients[${recipe.pantryIngredients.size}]: ${encodeInlineList(recipe.pantryIngredients)}")
            sb.appendLine("    instructions[${recipe.instructions.size}]:")
            for (step in recipe.instructions) {
                sb.appendLine("      - ${escapeScalar(step)}")
            }
            sb.appendLine("    chefTip: ${escapeScalar(recipe.chefTip)}")
            recipe.nutrition?.let { n ->
                sb.appendLine("    nutrition:")
                sb.appendLine("      calories: ${n.calories}")
                sb.appendLine("      proteinGrams: ${n.proteinGrams}")
                sb.appendLine("      carbsGrams: ${n.carbsGrams}")
                sb.appendLine("      fatGrams: ${n.fatGrams}")
            }
            if (recipe.tags.isNotEmpty()) {
                sb.appendLine("    tags[${recipe.tags.size}]: ${encodeInlineList(recipe.tags)}")
            }
        }
        return sb.toString().trimEnd()
    }

    /**
     * Decodes a TOON response from Gemini into a list of [Recipe] domain objects.
     *
     * Supports both itemized list format (`- title: ...`) and tabular CSV-header format
     * (`recipes[N]{...}: ...`), automatically stripping markdown code fences.
     *
     * @param toonText Raw LLM output or TOON payload.
     * @param expiringItemNames Names of expiring ingredients used to populate [Recipe.usesExpiringItems].
     * @return Decoded [Recipe] list, or an empty list if [toonText] is blank or unparseable.
     */
    fun decodeRecipes(toonText: String, expiringItemNames: List<String> = emptyList()): List<Recipe> {
        val cleaned = extractToonContent(toonText)
        if (cleaned.isBlank()) return emptyList()

        // 1. Try decoding tabular format
        val tabularRecipes = tryDecodeTabularRecipes(cleaned, expiringItemNames)
        if (tabularRecipes.isNotEmpty()) return tabularRecipes

        // 2. Fall back to structured list format
        return decodeListFormatRecipes(cleaned, expiringItemNames)
    }

    /**
     * Strips leading/trailing whitespace and optional markdown code fences (e.g., ```` ```toon ````).
     *
     * @param raw Raw text returned by an LLM.
     * @return Cleaned inner payload ready for TOON or JSON parsing.
     */
    fun extractToonContent(raw: String): String {
        var text = raw.trim()
        if (text.startsWith("```")) {
            val firstLineEnd = text.indexOf('\n')
            if (firstLineEnd != -1) {
                text = text.substring(firstLineEnd + 1)
            }
            val lastFence = text.lastIndexOf("```")
            if (lastFence != -1) {
                text = text.substring(0, lastFence)
            }
        }
        return text.trim()
    }

    private fun tryDecodeTabularRecipes(text: String, expiringItemNames: List<String>): List<Recipe> {
        val lines = text.lines().map { it.trimEnd() }.filter { it.isNotBlank() }
        val headerIndex = lines.indexOfFirst {
            it.trim().startsWith("recipes[") && it.contains("{") && it.contains("}")
        }
        if (headerIndex == -1) return emptyList()

        val headerLine = lines[headerIndex].trim()
        val openBrace = headerLine.indexOf('{')
        val closeBrace = headerLine.indexOf('}', openBrace)
        if (openBrace == -1 || closeBrace == -1) return emptyList()

        val fields = headerLine.substring(openBrace + 1, closeBrace).split(",").map { it.trim() }
        val recipes = mutableListOf<Recipe>()

        for (i in (headerIndex + 1) until lines.size) {
            val line = lines[i].trim()
            if (line.startsWith("-") || (line.contains(":") && !line.startsWith(" "))) {
                if (!line.contains(",")) break
            }
            val values = parseCsvRow(line)
            if (values.size < fields.size) continue

            val map = fields.zip(values).toMap()
            val recipe = buildRecipeFromMap(map, expiringItemNames)
            if (recipe != null) recipes.add(recipe)
        }
        return recipes
    }

    private fun decodeListFormatRecipes(text: String, expiringItemNames: List<String>): List<Recipe> {
        val lines = text.lines()
        val recipes = mutableListOf<Recipe>()

        var currentRecipeMap = mutableMapOf<String, String>()
        var currentFridgeIngs = mutableListOf<String>()
        var currentPantryIngs = mutableListOf<String>()
        var currentInstructions = mutableListOf<String>()
        var currentTags = mutableListOf<String>()

        var activeListKey: String? = null

        fun flushCurrent() {
            if (currentRecipeMap.isNotEmpty()) {
                val title = currentRecipeMap["title"]
                if (title.isNullOrBlank()) {
                    currentRecipeMap = mutableMapOf()
                    currentFridgeIngs = mutableListOf()
                    currentPantryIngs = mutableListOf()
                    currentInstructions = mutableListOf()
                    currentTags = mutableListOf()
                    activeListKey = null
                    return
                }
                val desc = currentRecipeMap["description"] ?: ""
                val prep = currentRecipeMap["prepTimeMinutes"]?.toIntOrNull() ?: 10
                val cook = currentRecipeMap["cookTimeMinutes"]?.toIntOrNull() ?: 15
                val diffStr = currentRecipeMap["difficulty"] ?: "EASY"
                val diff = parseDifficulty(diffStr)
                val match = currentRecipeMap["matchPercentage"]?.toIntOrNull() ?: 90
                val tip = currentRecipeMap["chefTip"] ?: "Enjoy your fresh homemade meal!"
                val cal = currentRecipeMap["calories"]?.toIntOrNull() ?: 380
                val prot = currentRecipeMap["proteinGrams"]?.toIntOrNull() ?: 20
                val carb = currentRecipeMap["carbsGrams"]?.toIntOrNull() ?: 25
                val fat = currentRecipeMap["fatGrams"]?.toIntOrNull() ?: 12

                val usedExpiring = currentFridgeIngs.filter { used ->
                    expiringItemNames.any { exp -> used.contains(exp, ignoreCase = true) }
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
                        fridgeIngredients = currentFridgeIngs.toList(),
                        pantryIngredients = currentPantryIngs.toList(),
                        instructions = currentInstructions.toList().ifEmpty { listOf("Cook and serve hot.") },
                        chefTip = tip,
                        usesExpiringItems = usedExpiring.isNotEmpty(),
                        expiringItemsUsed = usedExpiring,
                        nutrition = NutritionInfo(cal, prot, carb, fat),
                        tags = currentTags.toList().ifEmpty { listOf("Zero-Waste", "${prep + cook}m") }
                    )
                )

                currentRecipeMap = mutableMapOf()
                currentFridgeIngs = mutableListOf()
                currentPantryIngs = mutableListOf()
                currentInstructions = mutableListOf()
                currentTags = mutableListOf()
                activeListKey = null
            }
        }

        for (rawLine in lines) {
            val trimmed = rawLine.trim()
            if (trimmed.isEmpty() || trimmed.startsWith("recipes[")) continue

            // Starting a new recipe item e.g. "- title: ..." or line "- " with no key
            if (trimmed.startsWith("- title:") || trimmed == "-") {
                flushCurrent()
                if (trimmed.startsWith("- title:")) {
                    val value = trimmed.substringAfter("- title:").trim()
                    currentRecipeMap["title"] = unescapeScalar(value)
                }
                activeListKey = null
                continue
            }

            // Check if in itemized list mode (e.g. step under instructions)
            if (trimmed.startsWith("- ") && activeListKey != null) {
                val itemVal = unescapeScalar(trimmed.substring(2).trim())
                when (activeListKey) {
                    "instructions" -> currentInstructions.add(itemVal)
                    "fridgeIngredients" -> currentFridgeIngs.add(itemVal)
                    "pantryIngredients" -> currentPantryIngs.add(itemVal)
                    "tags" -> currentTags.add(itemVal)
                }
                continue
            }

            // Key-value pair line
            val colonIndex = trimmed.indexOf(':')
            if (colonIndex != -1) {
                val fullKey = trimmed.substring(0, colonIndex).trim()
                val valuePart = trimmed.substring(colonIndex + 1).trim()
                val cleanKey = fullKey.substringBefore('[').trim()

                when (cleanKey) {
                    "fridgeIngredients" -> {
                        if (valuePart.isNotBlank()) {
                            currentFridgeIngs.addAll(parseInlineList(valuePart))
                            activeListKey = null
                        } else {
                            activeListKey = "fridgeIngredients"
                        }
                    }
                    "pantryIngredients" -> {
                        if (valuePart.isNotBlank()) {
                            currentPantryIngs.addAll(parseInlineList(valuePart))
                            activeListKey = null
                        } else {
                            activeListKey = "pantryIngredients"
                        }
                    }
                    "instructions" -> {
                        if (valuePart.isNotBlank()) {
                            currentInstructions.addAll(parseInlineList(valuePart))
                            activeListKey = null
                        } else {
                            activeListKey = "instructions"
                        }
                    }
                    "tags" -> {
                        if (valuePart.isNotBlank()) {
                            currentTags.addAll(parseInlineList(valuePart))
                            activeListKey = null
                        } else {
                            activeListKey = "tags"
                        }
                    }
                    "nutrition" -> {
                        activeListKey = null
                    }
                    else -> {
                        activeListKey = null
                        currentRecipeMap[cleanKey] = unescapeScalar(valuePart)
                    }
                }
            }
        }
        flushCurrent()

        return recipes
    }

    private fun buildRecipeFromMap(map: Map<String, String>, expiringItemNames: List<String>): Recipe? {
        val title = map["title"]
        if (title.isNullOrBlank()) return null

        val desc = map["description"] ?: ""
        val prep = map["prepTimeMinutes"]?.toIntOrNull() ?: 10
        val cook = map["cookTimeMinutes"]?.toIntOrNull() ?: 15
        val diff = parseDifficulty(map["difficulty"] ?: "EASY")
        val match = map["matchPercentage"]?.toIntOrNull() ?: 90
        val fridge = parseDelimitedList(map["fridgeIngredients"] ?: "")
        val pantry = parseDelimitedList(map["pantryIngredients"] ?: "")
        val instrs = parseDelimitedList(map["instructions"] ?: "").ifEmpty { listOf("Cook and enjoy.") }
        val tip = map["chefTip"] ?: "Zero-waste cooking tip."
        val cal = map["calories"]?.toIntOrNull() ?: 350
        val prot = map["proteinGrams"]?.toIntOrNull() ?: 20
        val carbs = map["carbsGrams"]?.toIntOrNull() ?: 25
        val fat = map["fatGrams"]?.toIntOrNull() ?: 12
        val tags = parseDelimitedList(map["tags"] ?: "")

        val usedExpiring = fridge.filter { used ->
            expiringItemNames.any { exp -> used.contains(exp, ignoreCase = true) }
        }

        return Recipe(
            id = UUID.randomUUID().toString(),
            title = title,
            description = desc,
            prepTimeMinutes = prep,
            cookTimeMinutes = cook,
            difficulty = diff,
            matchPercentage = match,
            fridgeIngredients = fridge,
            pantryIngredients = pantry,
            instructions = instrs,
            chefTip = tip,
            usesExpiringItems = usedExpiring.isNotEmpty(),
            expiringItemsUsed = usedExpiring,
            nutrition = NutritionInfo(cal, prot, carbs, fat),
            tags = tags.ifEmpty { listOf("TOON AI", "${prep + cook}m") }
        )
    }

    private fun parseDifficulty(str: String): RecipeDifficulty = when (str.trim().uppercase()) {
        "CHEF", "ADVANCED" -> RecipeDifficulty.CHEF
        "MEDIUM" -> RecipeDifficulty.MEDIUM
        else -> RecipeDifficulty.EASY
    }

    private fun parseDelimitedList(raw: String): List<String> {
        val clean = unescapeScalar(raw).trim()
        if (clean.isBlank()) return emptyList()

        val delimiter = when {
            clean.contains(';') -> ';'
            clean.contains('|') -> '|'
            else -> ','
        }

        return clean.split(delimiter)
            .map { it.trim().trim('"', '\'') }
            .filter { it.isNotEmpty() }
    }

    /**
     * Parses a comma-delimited inline TOON array value while respecting quoted strings and escapes.
     *
     * @param raw Raw inline list string (e.g., `"Whole Milk, \"Salted, Cultured Butter\""`).
     * @return List of unescaped element strings, or an empty list if [raw] is blank.
     */
    fun parseInlineList(raw: String): List<String> {
        val trimmed = raw.trim()
        if (trimmed.isBlank()) return emptyList()
        return parseCsvRow(trimmed)
    }

    private fun encodeInlineList(items: List<String>): String {
        return items.joinToString(", ") { escapeTabularValue(it) }
    }

    /**
     * Splits a single CSV/TOON row into unescaped fields, honoring double quotes and backslash escapes.
     *
     * @param row Single line of comma-separated values.
     * @return Ordered list of parsed field values.
     */
    fun parseCsvRow(row: String): List<String> {
        val result = mutableListOf<String>()
        val current = StringBuilder()
        var inQuotes = false
        var i = 0

        while (i < row.length) {
            val c = row[i]
            when {
                c == '\\' && i + 1 < row.length -> {
                    val next = row[i + 1]
                    when (next) {
                        'n' -> current.append('\n')
                        'r' -> current.append('\r')
                        't' -> current.append('\t')
                        else -> current.append(next)
                    }
                    i += 2
                }
                c == '"' -> {
                    if (inQuotes && i + 1 < row.length && row[i + 1] == '"') {
                        current.append('"')
                        i += 2
                    } else {
                        inQuotes = !inQuotes
                        i++
                    }
                }
                c == ',' && !inQuotes -> {
                    result.add(unescapeScalar(current.toString().trim()))
                    current.clear()
                    i++
                }
                else -> {
                    current.append(c)
                    i++
                }
            }
        }
        result.add(unescapeScalar(current.toString().trim()))
        return result
    }

    private fun escapeTabularValue(value: String): String {
        if (value.contains(',') || value.contains('"') || value.contains('\n') || value.startsWith(" ") || value.endsWith(" ")) {
            return "\"" + value.replace("\"", "\"\"") + "\""
        }
        return value
    }

    private fun escapeScalar(value: String): String {
        if (value.contains('\n') || value.startsWith(" ") || value.endsWith(" ") || value.contains(": ") || value.startsWith("-")) {
            return "\"" + value.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n") + "\""
        }
        return value
    }

    /**
     * Unwraps matching single or double quotes and resolves escape sequences (`\n`, `\r`, `\t`,
     * `\\`, `\"`, `\'`, and CSV `""`).
     *
     * @param raw Raw scalar token.
     * @return Unescaped string value.
     */
    fun unescapeScalar(raw: String): String {
        var str = raw.trim()
        val isDoubleQuoted = str.startsWith("\"") && str.endsWith("\"") && str.length >= 2
        val isSingleQuoted = str.startsWith("'") && str.endsWith("'") && str.length >= 2

        if (isDoubleQuoted || isSingleQuoted) {
            val inner = str.substring(1, str.length - 1)
            val sb = StringBuilder()
            var i = 0
            while (i < inner.length) {
                val c = inner[i]
                if (c == '\\' && i + 1 < inner.length) {
                    val next = inner[i + 1]
                    when (next) {
                        'n' -> sb.append('\n')
                        'r' -> sb.append('\r')
                        't' -> sb.append('\t')
                        '\\' -> sb.append('\\')
                        '"' -> sb.append('"')
                        '\'' -> sb.append('\'')
                        else -> sb.append(next)
                    }
                    i += 2
                } else if (c == '"' && isDoubleQuoted && i + 1 < inner.length && inner[i + 1] == '"') {
                    // Double quote escape "" in CSV/TOON
                    sb.append('"')
                    i += 2
                } else {
                    sb.append(c)
                    i++
                }
            }
            return sb.toString()
        }
        return str
    }
}
