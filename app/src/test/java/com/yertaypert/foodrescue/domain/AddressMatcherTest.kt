package com.yertaypert.foodrescue.domain

import com.google.gson.Gson
import com.yertaypert.foodrescue.data.location.AlmatyStreets
import com.yertaypert.foodrescue.data.location.PhotonAddressSearch
import com.yertaypert.foodrescue.domain.location.AddressMatch
import com.yertaypert.foodrescue.domain.location.Street
import com.yertaypert.foodrescue.domain.location.StreetDictionary
import com.yertaypert.foodrescue.domain.model.LocationData
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class AddressMatcherTest {
    private val matcher = runBlocking { AlmatyStreets().matcher() }

    private fun saved(name: String): List<AddressMatch> =
        requireNotNull(javaClass.getResourceAsStream("/photon/photon-$name.json")).bufferedReader().use {
            Gson().fromJson(it, PhotonAddressSearch.Results::class.java).matches()
        }

    private fun result(street: String, number: String?) =
        AddressMatch(LocationData(43.24, 76.92, "$street $number"), street, number)

    @Test fun bilingualStreetAndNumberAreRequired() = runBlocking {
        val cases = listOf(
            listOf("abay", "проспект Абая", "Абай даңғылы", "Abay Avenue", "44"),
            listOf("dostyk", "проспект Достык", "Достық даңғылы", "Dostyk Avenue", "52"),
            listOf("gogol", "улица Гоголя", "Гоголь көшесі", "Gogol Street", "40"),
            listOf("tole", "улица Толе би", "Төле би көшесі", "Tole Bi Street", "59")
        )
        for ((id, ru, kk, en, number) in cases) {
            val query = "$ru $number"
            val local = "$kk $number"
            val matches = matcher.suggestions(query, {
                assertTrue(it.equals(local, ignoreCase = true))
                saved("$id-kk")
            }, { error("Exact matches must skip fallback") })
            val top = matches.first()
            assertFalse(top.approximate)
            assertEquals(number, top.number)
            assertTrue(top.russianAlias.equals(query, ignoreCase = true))
            assertEquals(1, matches.count { !it.approximate })
            assertEquals(1, matcher.exact(local, listOf(result(ru, number))).size)
            assertEquals(1, matcher.exact(query, listOf(result(en, number))).size)
            val pin = saved("$id-pin").single()
            assertTrue(matcher.label(pin).russianAlias.equals(query, ignoreCase = true))
            assertEquals(pin.location, matcher.label(pin).location)
        }
    }

    @Test fun misleadingPhotonResultsNeverBlockFallback() = runBlocking {
        for ((id, query, street, number) in listOf(
            listOf("abay", "Абая 44", "Abay Avenue", "44"),
            listOf("dostyk", "Достык 52", "Dostyk Avenue", "52"),
            listOf("gogol", "Гоголя 40", "Gogol Street", "40"),
            listOf("tole", "Толе би 59", "Tole Bi Street", "59")
        )) {
            val weak = saved("$id-ru")
            val matches = matcher.suggestions(query, { weak }, {
                assertEquals(query, it)
                listOf(result(street, number))
            })
            assertFalse(matches.first().approximate)
            assertEquals(street, matches.first().street)
            assertTrue(matches.drop(1).all { it.approximate })
        }
        assertTrue(saved("gogol-ru").isEmpty())
    }

    @Test fun checkNumbersAndConflictingAliases() {
        val choices = listOf("44", "44/2", "44а", "44-А").map { result("Абай даңғылы", it) } +
            listOf(result("Достық даңғылы", "44"), result("Абай даңғылы", null))
        for (n in listOf("44", "44/2", "44а", "44-А")) {
            assertEquals(n, matcher.exact("  АБАЯ,  $n ", choices).single().number)
        }
        assertEquals("Абай даңғылы 44", matcher.localQuery("Abay Ave 44"))
        assertEquals("44", matcher.exact("44 Абая", choices).single().number)
        assertTrue(matcher.exact("Абая", choices).isEmpty())
        assertEquals("Other Street 4", matcher.localQuery("Other Street 4"))
        assertEquals(1, matcher.exact("Other Street 4", listOf(result("other street", "4"))).size)
        val dictionary = StreetDictionary(listOf(Street("First", null, listOf("X")),
            Street("Second", null, listOf("x"))))
        assertNull(dictionary.resolve("X"))
        assertFalse(dictionary.sameStreet("X", "First"))
        assertFalse(dictionary.sameStreet("X", "x"))
    }

    @Test fun fallbackFailuresPreserveWeakMatches() = runBlocking {
        val matches = matcher.suggestions("Абая 44", { saved("abay-ru") }, { error("Offline") })
        assertTrue(matches.isNotEmpty() && matches.all { it.approximate })
        val backup = matcher.suggestions("Абая 44", { error("Offline") }, { listOf(result("Abay Ave", "44")) })
        assertFalse(backup.single().approximate)
    }

    @Test(expected = CancellationException::class)
    fun cancellationDoesNotStartFallback() {
        runBlocking { matcher.suggestions("Абая 44", { throw CancellationException() }, { error("Unexpected") }) }
    }
}
