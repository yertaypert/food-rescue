package com.yertaypert.foodrescue

import com.yertaypert.foodrescue.domain.model.*
import com.yertaypert.foodrescue.presentation.screens.MyListingsUiState
import org.junit.Assert.assertEquals
import org.junit.Test

class MyListingsTest {
    @Test fun onlyOpenListingsStayActiveUntilDeadline() {
        val listing = Listing("1", "Bread", "Shop", null, Category.Bakery, 1, "",
            pickupStartMillis = 50, pickupEndMillis = 100)
        val all = ListingStatus.entries.map { listing.copy(id = it.name, status = it) }
        val state = MyListingsUiState(listings = all, now = 49)
        val open = all.filter { it.status == ListingStatus.Available || it.status == ListingStatus.Reserved }
        assertEquals(open, state.active)
        assertEquals(all - open.toSet(), state.past)
        assertEquals(open, state.copy(now = 99).active)
        assertEquals(all, state.copy(now = 100).past)
        assertEquals(emptyList<Listing>(), state.copy(now = 101).active)
    }
}
