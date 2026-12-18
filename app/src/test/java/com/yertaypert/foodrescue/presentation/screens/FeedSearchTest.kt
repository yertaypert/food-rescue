package com.yertaypert.foodrescue.presentation.screens

import com.yertaypert.foodrescue.domain.model.Category
import com.yertaypert.foodrescue.domain.model.Listing
import com.yertaypert.foodrescue.domain.model.ListingStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FeedSearchTest {
    private val bread = Listing("1", "Banana Bread", "Golden Bakery", 0.3, Category.Bakery,
        10, "Freshly baked", area = "Almaty", pickupEndMillis = 500)
    private val pizza = bread.copy(id = "2", title = "Пицца", giverName = "Golden Дәм",
        category = Category.Meals, distanceKm = 1.0, pickupEndMillis = 300)
    private val listings = listOf(bread, pizza)

    private fun results(query: String, category: Category? = null) =
        availableAlmatyFeed(listings, 100, category, query) { it.distanceKm }

    @Test fun matchesOnlyTitleAndBusinessAcrossScripts() {
        assertEquals(listOf("1"), results("  bReA ").listings.map { it.id })
        assertEquals(listOf("2"), results("ПИЦЦА").listings.map { it.id })
        assertEquals(listOf("2"), results("ДӘМ").listings.map { it.id })
        assertTrue(results("freshly").listings.isEmpty())
        assertTrue(results("Almaty").listings.isEmpty())
    }

    @Test fun categoryAndQueryMustBothMatch() {
        assertEquals(listOf("2"), results("gold", Category.Meals).listings.map { it.id })
        assertTrue(results("bread", Category.Meals).listings.isEmpty())
        assertEquals(listOf("1"), results("", Category.Bakery).endingSoon.map { it.id })
    }

    @Test fun searchPreservesOrderingAndBlankInputRestoresCarousel() {
        val nearby = results("golden")
        assertEquals(listOf("1", "2"), nearby.listings.map { it.id })
        assertTrue(nearby.endingSoon.isEmpty())
        val city = availableAlmatyFeed(listings, 100, null, "golden") { null }
        assertEquals(listOf("2", "1"), city.listings.map { it.id })
        assertEquals(results(""), results("  \t "))
        assertEquals(listOf("2", "1"), results(" ").endingSoon.map { it.id })
    }

    @Test fun onlyAvailableUnexpiredLocalMatchesAreIncluded() {
        val candidates = listOf(bread, pizza, bread.copy(area = "Astana")) +
            listOf(ListingStatus.Reserved, ListingStatus.Withdrawn, ListingStatus.PickedUp)
                .map { bread.copy(status = it) }
        val result = availableAlmatyFeed(candidates, 300, null, "gold") { null }
        assertEquals(listOf("1"), result.listings.map { it.id })
    }
}
