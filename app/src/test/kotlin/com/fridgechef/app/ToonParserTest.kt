package com.fridgechef.app.ai

import com.fridgechef.app.model.FridgeItem
import com.fridgechef.app.model.ItemCategory
import com.fridgechef.app.model.NutritionInfo
import com.fridgechef.app.model.Recipe
import com.fridgechef.app.model.RecipeDifficulty
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ToonParserTest {

    @Test
    fun testEncodeFridgeItems_generatesTabularToon() {
        val items = listOf(
            FridgeItem(id = "1", name = "Whole Milk", category = ItemCategory.DAIRY, quantity = "1 gallon", daysRemaining = 1),
            FridgeItem(id = "2", name = "Fresh Spinach, Organic", category = ItemCategory.PRODUCE, quantity = "2 bags", daysRemaining = 2),
            FridgeItem(id = "3", name = "Eggs", category = ItemCategory.DAIRY, quantity = "12 count", daysRemaining = 10)
        )

        val toon = ToonParser.encodeFridgeItems(items)

        assertTrue(toon.startsWith("items[3]{name,quantity,daysRemaining,category}:"))
        assertTrue(toon.contains("Whole Milk,1 gallon,1,DAIRY"))
        // Check escaping of item containing comma
        assertTrue(toon.contains("\"Fresh Spinach, Organic\",2 bags,2,PRODUCE"))
        assertTrue(toon.contains("Eggs,12 count,10,DAIRY"))
    }

    @Test
    fun testDecodeRecipes_structuredListFormat() {
        val toonOutput = """
            recipes[2]:
              - title: Zero-Waste Frittata
                description: Delicious baked egg skillet
                prepTimeMinutes: 5
                cookTimeMinutes: 15
                difficulty: EASY
                matchPercentage: 98
                fridgeIngredients[2]: Whole Milk, Farm Eggs
                pantryIngredients[2]: Olive oil, Salt
                instructions[2]:
                  - Whisk eggs and milk in a bowl.
                  - Pour into hot oiled skillet and cook 15 mins.
                chefTip: Uses up leftover milk easily.
                calories: 320
                proteinGrams: 20
                carbsGrams: 4
                fatGrams: 18
              - title: Berry Smoothie
                description: Refreshing cold breakfast
                prepTimeMinutes: 3
                cookTimeMinutes: 0
                difficulty: EASY
                matchPercentage: 90
                fridgeIngredients[1]: Whole Milk
                pantryIngredients[1]: Honey
                instructions[1]:
                  - Blend milk and berries until smooth.
                chefTip: Freeze ripe fruit before it spoils.
                calories: 180
                proteinGrams: 8
                carbsGrams: 24
                fatGrams: 4
        """.trimIndent()

        val expiringItems = listOf("Whole Milk")
        val recipes = ToonParser.decodeRecipes(toonOutput, expiringItems)

        assertEquals(2, recipes.size)

        val r1 = recipes[0]
        assertEquals("Zero-Waste Frittata", r1.title)
        assertEquals("Delicious baked egg skillet", r1.description)
        assertEquals(5, r1.prepTimeMinutes)
        assertEquals(15, r1.cookTimeMinutes)
        assertEquals(RecipeDifficulty.EASY, r1.difficulty)
        assertEquals(98, r1.matchPercentage)
        assertEquals(listOf("Whole Milk", "Farm Eggs"), r1.fridgeIngredients)
        assertEquals(listOf("Olive oil", "Salt"), r1.pantryIngredients)
        assertEquals(2, r1.instructions.size)
        assertEquals("Whisk eggs and milk in a bowl.", r1.instructions[0])
        assertEquals("Uses up leftover milk easily.", r1.chefTip)
        assertTrue(r1.usesExpiringItems)
        assertEquals(listOf("Whole Milk"), r1.expiringItemsUsed)
        assertEquals(320, r1.nutrition?.calories)

        val r2 = recipes[1]
        assertEquals("Berry Smoothie", r2.title)
        assertEquals(0, r2.cookTimeMinutes)
        assertEquals(1, r2.instructions.size)
        assertTrue(r2.usesExpiringItems)
    }

    @Test
    fun testDecodeRecipes_markdownCodeFenceStripping() {
        val fenced = """
            ```toon
            recipes[1]:
              - title: Toasted Melt
                description: Warm sandwich
                prepTimeMinutes: 5
                cookTimeMinutes: 5
                difficulty: MEDIUM
                matchPercentage: 85
                fridgeIngredients[1]: Cheddar Cheese
                pantryIngredients[1]: Bread
                instructions[1]:
                  - Toast in pan.
                chefTip: Great for stale bread.
                calories: 400
                proteinGrams: 15
                carbsGrams: 30
                fatGrams: 20
            ```
        """.trimIndent()

        val recipes = ToonParser.decodeRecipes(fenced)
        assertEquals(1, recipes.size)
        assertEquals("Toasted Melt", recipes[0].title)
        assertEquals(RecipeDifficulty.MEDIUM, recipes[0].difficulty)
    }

    @Test
    fun testDecodeRecipes_tabularFormat() {
        val tabularToon = """
            recipes[2]{title,description,prepTimeMinutes,cookTimeMinutes,difficulty,matchPercentage,fridgeIngredients,pantryIngredients,instructions,chefTip,calories,proteinGrams,carbsGrams,fatGrams}:
              Quick Omelet,Fast breakfast,5,5,EASY,95,"Eggs,Milk",Salt,Beat eggs and cook in pan,Eat hot,250,18,2,15
              Avocado Toast,Simple snack,3,2,EASY,90,Avocado,"Bread,Salt",Toast bread and mash avocado,Add red pepper flakes,220,5,22,12
        """.trimIndent()

        val recipes = ToonParser.decodeRecipes(tabularToon)
        assertEquals(2, recipes.size)
        assertEquals("Quick Omelet", recipes[0].title)
        assertEquals(listOf("Eggs", "Milk"), recipes[0].fridgeIngredients)
        assertEquals("Avocado Toast", recipes[1].title)
        assertEquals(listOf("Bread", "Salt"), recipes[1].pantryIngredients)
    }

    @Test
    fun testEncodeRecipes_producesValidToon() {
        val original = Recipe(
            id = "test-1",
            title = "Savory Crepe",
            description = "French-style thin pancake",
            prepTimeMinutes = 10,
            cookTimeMinutes = 8,
            difficulty = RecipeDifficulty.MEDIUM,
            matchPercentage = 92,
            fridgeIngredients = listOf("Milk", "Eggs"),
            pantryIngredients = listOf("Flour", "Butter"),
            instructions = listOf("Mix batter.", "Cook 2 mins per side."),
            chefTip = "Keep pan hot.",
            nutrition = NutritionInfo(calories = 280, proteinGrams = 10, carbsGrams = 30, fatGrams = 12),
            tags = listOf("Breakfast", "French")
        )

        val encoded = ToonParser.encodeRecipes(listOf(original))
        val decoded = ToonParser.decodeRecipes(encoded)

        assertEquals(1, decoded.size)
        assertEquals("Savory Crepe", decoded[0].title)
        assertEquals(10, decoded[0].prepTimeMinutes)
        assertEquals(8, decoded[0].cookTimeMinutes)
        assertEquals(RecipeDifficulty.MEDIUM, decoded[0].difficulty)
        assertEquals(listOf("Milk", "Eggs"), decoded[0].fridgeIngredients)
        assertEquals(listOf("Flour", "Butter"), decoded[0].pantryIngredients)
        assertEquals(2, decoded[0].instructions.size)
    }

    @Test
    fun testParseCsvRow_quotesAndEscapes() {
        val row = """Eggs, "Whole Milk, Organic", "He said \"cook it\"", Plain Salt"""
        val parsed = ToonParser.parseCsvRow(row)

        assertEquals(4, parsed.size)
        assertEquals("Eggs", parsed[0])
        assertEquals("Whole Milk, Organic", parsed[1])
        assertEquals("He said \"cook it\"", parsed[2])
        assertEquals("Plain Salt", parsed[3])
    }

    @Test
    fun testUnescapeScalar_escapedBackslashesAndNewlines() {
        // Escaped newline \n -> actual newline
        val inputWithNewline = "\"Line 1\\nLine 2\""
        assertEquals("Line 1\nLine 2", ToonParser.unescapeScalar(inputWithNewline))

        // Literal backslash followed by n \\n -> \n
        val inputLiteralSlashN = "\"Literal \\\\n test\""
        assertEquals("Literal \\n test", ToonParser.unescapeScalar(inputLiteralSlashN))

        // Escaped quotes
        val inputQuotes = "\"He said \\\"Hello\\\"\""
        assertEquals("He said \"Hello\"", ToonParser.unescapeScalar(inputQuotes))
    }

    @Test
    fun testBlankTitleIgnored() {
        val toonWithBlankTitle = """
            recipes[1]:
              - title: "   "
                description: Invalid recipe
                prepTimeMinutes: 5
                cookTimeMinutes: 5
        """.trimIndent()
        val decoded = ToonParser.decodeRecipes(toonWithBlankTitle)
        assertTrue(decoded.isEmpty())

        val tabularBlankTitle = """
            recipes[1]{title,description}:
              " ",Some description
        """.trimIndent()
        val decodedTabular = ToonParser.decodeRecipes(tabularBlankTitle)
        assertTrue(decodedTabular.isEmpty())
    }

    @Test
    fun testTryParseJsonFallback_handlesFencedJson() {
        val fencedJson = """
            ```json
            [
              {
                "title": "Fallback Skillet",
                "description": "JSON fallback response",
                "prepTimeMinutes": 5,
                "cookTimeMinutes": 10,
                "difficulty": "EASY",
                "matchPercentage": 90,
                "fridgeIngredients": ["Eggs"],
                "pantryIngredients": ["Salt"],
                "instructions": ["Cook in pan"],
                "chefTip": "Fast meal",
                "calories": 200,
                "proteinGrams": 14,
                "carbsGrams": 2,
                "fatGrams": 12
              }
            ]
            ```
        """.trimIndent()

        val result = GeminiRecipeGenerator.tryParseJsonFallback(fencedJson, emptyList())
        assertEquals(1, result.size)
        assertEquals("Fallback Skillet", result[0].title)
    }

    @Test
    fun testDecodeRecipes_handlesMalformedOrEmptyInputGracefully() {
        assertTrue(ToonParser.decodeRecipes("").isEmpty())
        assertTrue(ToonParser.decodeRecipes("   ").isEmpty())
        assertTrue(ToonParser.decodeRecipes("garbage non-toon text without any keys").isEmpty())
    }
}
