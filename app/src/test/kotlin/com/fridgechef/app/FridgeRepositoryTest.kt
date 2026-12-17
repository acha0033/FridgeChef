package com.fridgechef.app

import com.fridgechef.app.data.FridgeRepository
import com.fridgechef.app.model.FridgeItem
import com.fridgechef.app.model.ItemCategory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FridgeRepositoryTest {

    @Test
    fun testAddItemAndRemoveItem() {
        val repo = FridgeRepository()
        val newItem = FridgeItem(
            id = "test-item-1",
            name = "Greek Yogurt",
            category = ItemCategory.DAIRY,
            daysRemaining = 3
        )

        repo.addItem(newItem)
        assertTrue(repo.items.value.any { it.id == "test-item-1" })

        repo.removeItem("test-item-1")
        assertTrue(repo.items.value.none { it.id == "test-item-1" })
    }

    @Test
    fun testUpdateDaysRemaining() {
        val repo = FridgeRepository()
        val item = repo.items.value.first()

        repo.updateDaysRemaining(item.id, 9)
        val updated = repo.items.value.first { it.id == item.id }
        assertEquals(9, updated.daysRemaining)
    }

    @Test
    fun testGetExpiringItemsWithThreshold() {
        val repo = FridgeRepository()
        repo.setNotificationThreshold(2)
        val expiring = repo.getExpiringItems()

        assertTrue(expiring.all { it.daysRemaining <= 2 })
    }

    @Test
    fun testRuntimePromptConfiguration() {
        val repo = FridgeRepository()
        assertEquals(FridgeRepository.DEFAULT_PROMPT_TEMPLATE, repo.promptTemplate.value)

        val customPrompt = "You are a French Gourmet Chef. Inventory: {fridgeItems}. Make French dishes."
        repo.setPromptTemplate(customPrompt)
        assertEquals(customPrompt, repo.promptTemplate.value)

        repo.resetPromptTemplate()
        assertEquals(FridgeRepository.DEFAULT_PROMPT_TEMPLATE, repo.promptTemplate.value)
    }

    @Test
    fun testGeminiApiKeyConfiguration() {
        val repo = FridgeRepository()
        repo.setGeminiApiKey("custom-test-key-12345")
        assertEquals("custom-test-key-12345", repo.geminiApiKey.value)
    }
}
