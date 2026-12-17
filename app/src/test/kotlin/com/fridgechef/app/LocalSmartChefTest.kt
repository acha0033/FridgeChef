package com.fridgechef.app

import com.fridgechef.app.ai.LocalSmartChef
import com.fridgechef.app.model.FridgeItem
import com.fridgechef.app.model.ItemCategory
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LocalSmartChefTest {

    @Test
    fun testSynthesizeRecipes_prioritizesExpiringItems() {
        val testItems = listOf(
            FridgeItem(id = "1", name = "Farm Fresh Eggs", category = ItemCategory.DAIRY, daysRemaining = 12),
            FridgeItem(id = "2", name = "Whole Milk", category = ItemCategory.DAIRY, daysRemaining = 1), // Expiring
            FridgeItem(id = "3", name = "Baby Spinach", category = ItemCategory.PRODUCE, daysRemaining = 2), // Expiring
            FridgeItem(id = "4", name = "Cheddar Cheese", category = ItemCategory.DAIRY, daysRemaining = 10)
        )

        val recipes = LocalSmartChef.synthesizeRecipes(testItems, prioritizeExpiring = true)

        assertFalse("Should generate recipes when matching items exist", recipes.isEmpty())

        val topRecipe = recipes.first()
        assertTrue("Top recipe should use expiring items", topRecipe.usesExpiringItems)
        assertTrue(
            "Top recipe should save Milk or Spinach",
            topRecipe.expiringItemsUsed.any { it.contains("Milk", true) || it.contains("Spinach", true) }
        )
    }

    @Test
    fun testSynthesizeRecipes_chickenAndMushroomsGeneratesSkillet() {
        val testItems = listOf(
            FridgeItem(id = "1", name = "Chicken Breast", category = ItemCategory.PROTEIN, daysRemaining = 1),
            FridgeItem(id = "2", name = "Cremini Mushrooms", category = ItemCategory.PRODUCE, daysRemaining = 2)
        )

        val recipes = LocalSmartChef.synthesizeRecipes(testItems, prioritizeExpiring = true)

        assertTrue(recipes.any { it.title.contains("Chicken", ignoreCase = true) })
    }
}
