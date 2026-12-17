package com.fridgechef.app

import com.fridgechef.app.model.ExpiryUrgency
import com.fridgechef.app.model.FridgeItem
import com.fridgechef.app.model.ItemCategory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FridgeItemTest {

    @Test
    fun testExpiryUrgency_criticalWhenOneDayOrLess() {
        val criticalItem = FridgeItem(
            id = "1",
            name = "Whole Milk",
            category = ItemCategory.DAIRY,
            daysRemaining = 1
        )
        assertEquals(ExpiryUrgency.CRITICAL, criticalItem.urgency)
        assertTrue(criticalItem.isExpiringSoon)
    }

    @Test
    fun testExpiryUrgency_warningWhenTwoOrThreeDays() {
        val warningItem = FridgeItem(
            id = "2",
            name = "Baby Spinach",
            category = ItemCategory.PRODUCE,
            daysRemaining = 2
        )
        assertEquals(ExpiryUrgency.WARNING, warningItem.urgency)
        assertTrue(warningItem.isExpiringSoon)
    }

    @Test
    fun testExpiryUrgency_goodWhenMoreThanThreeDays() {
        val goodItem = FridgeItem(
            id = "3",
            name = "Farm Eggs",
            category = ItemCategory.DAIRY,
            daysRemaining = 12
        )
        assertEquals(ExpiryUrgency.GOOD, goodItem.urgency)
    }

    @Test
    fun testExpiryUrgency_expiredWhenNegativeDays() {
        val expiredItem = FridgeItem(
            id = "4",
            name = "Old Cream",
            category = ItemCategory.DAIRY,
            daysRemaining = -1
        )
        assertEquals(ExpiryUrgency.EXPIRED, expiredItem.urgency)
    }
}
