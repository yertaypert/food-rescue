package com.yertaypert.foodrescue

import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import com.yertaypert.foodrescue.data.local.AddressDatabase
import com.yertaypert.foodrescue.data.location.AddressSuggestionCache
import com.yertaypert.foodrescue.data.location.AlmatyStreets
import com.yertaypert.foodrescue.domain.location.AddressMatch
import com.yertaypert.foodrescue.domain.model.LocationData
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.*
import org.junit.Test
import java.io.IOException
import java.util.UUID

class AddressCacheTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val name = "address-test-${UUID.randomUUID()}.db"
    private fun open() = Room.databaseBuilder(context, AddressDatabase::class.java, name).build()
    private var database = open()
    private val exact = AddressMatch(LocationData(43.237, 76.923, "Abay Avenue 44"), "Abay Avenue", "44")
    private val approximate = AddressMatch(LocationData(43.24, 76.92, "Abay Avenue"), "Abay Avenue", null)

    @After fun cleanUp() {
        database.close()
        context.deleteDatabase(name)
    }

    @Test fun offlineBilingualSearchAfterReopen() = runBlocking {
        val matcher = AlmatyStreets().matcher()
        val query = "проспект Абая 44"
        val results = listOf(approximate, exact)
        AddressSuggestionCache(database.addresses()).lookup(matcher.localQuery(query), false) { results }
        database.close()
        database = open()
        val cache = AddressSuggestionCache(database.addresses())
        val offline = matcher.suggestions("Абай даңғылы 44", primary = {
            cache.lookup(it, false) { throw IOException("Offline") }
        }, fallback = { error("An exact cached building should skip fallback") })
        assertEquals(exact.location.latitude, offline.first().location.latitude, 0.0)
        assertEquals(exact.location.longitude, offline.first().location.longitude, 0.0)
        assertTrue(query.equals(offline.first().russianAlias, ignoreCase = true))
        assertFalse(offline.first().approximate)
        assertTrue(offline.last().approximate)
    }

    @Test fun refreshReplacesWholeListAndKeepsProvidersAndSuffixesSeparate() = runBlocking {
        val cache = AddressSuggestionCache(database.addresses())
        suspend fun offline(key: String, geoapify: Boolean = false) =
            cache.lookup(key, geoapify) { throw IOException("Offline") }
        val query = "Abay 44"
        cache.lookup(query, false) { listOf(approximate, exact) }
        assertEquals(listOf(approximate, exact), offline(" ABAY  44 "))
        cache.lookup(query, true) { listOf(approximate) }
        cache.lookup(query, false) { listOf(exact) }
        assertEquals(listOf(exact), offline(query))
        assertEquals(listOf(approximate), offline(query, true))
        cache.lookup(query, true) { emptyList() }
        for (key in listOf("Abay 44A", "Abay 44/1", query)) {
            try {
                offline(key, geoapify = key == query)
                fail("Expected a cache miss")
            } catch (_: IOException) {
                // The matcher can still try the Android geocoder.
            }
        }
        try {
            cache.lookup(query, false) { throw CancellationException() }
            fail("A cancelled search must not return cached data")
        } catch (_: CancellationException) {
            assertEquals(listOf(exact), offline(query))
        }
    }

    @Test fun evictsWholeQueries() = runBlocking {
        val dao = database.addresses()
        repeat(101) { dao.replace("query-$it", listOf(exact, approximate)) }
        assertTrue(dao.observe("query-0").first().isEmpty())
        assertEquals(2, dao.observe("query-1").first().size)
        assertEquals(2, dao.observe("query-100").first().size)
    }
}
