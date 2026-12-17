package com.yertaypert.foodrescue

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import com.yertaypert.foodrescue.data.location.AlmatyStreets
import com.yertaypert.foodrescue.data.location.AndroidAlmatyAddressLookup
import com.yertaypert.foodrescue.data.location.GeoapifyAddressSearch
import com.yertaypert.foodrescue.data.location.PhotonAddressSearch
import com.yertaypert.foodrescue.presentation.components.AddressPicker
import com.yertaypert.foodrescue.presentation.components.AddressPickerViewModel
import com.yertaypert.foodrescue.presentation.theme.FoodRescueTheme
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test

// Opt in with adb instrumentation argument -e liveAddresses true. No address is saved.
class AddressPickerTest {
    @get:Rule val compose = createComposeRule()
    private val streets = AlmatyStreets()
    private val manual = AndroidAlmatyAddressLookup(
        InstrumentationRegistry.getInstrumentation().targetContext, streets)
    private val search = GeoapifyAddressSearch(PhotonAddressSearch(), streets, manual)

    private fun requireLive() {
        assumeTrue(InstrumentationRegistry.getArguments().getString("liveAddresses") == "true")
    }

    @Test fun pairedAddressesAndPins() {
        requireLive()
        runBlocking {
            val cases = listOf(
                "проспект Абая 44" to "Абай даңғылы 44",
                "проспект Достык 52" to "Достық даңғылы 52",
                "улица Гоголя 40" to "Гоголь көшесі 40",
                "улица Толе би 59" to "Төле Би көшесі 59"
            )
            for ((ru, kk) in cases) {
                val russian = search.suggest(ru).first()
                val kazakh = search.suggest(kk).first()
                assertFalse(ru, russian.approximate)
                assertFalse(kk, kazakh.approximate)
                assertTrue(ru, ru.equals(russian.russianAlias, ignoreCase = true))
                assertEquals(ru, kazakh.location, russian.location)
                val point = russian.location
                val pin = requireNotNull(search.reverse(point.latitude, point.longitude))
                assertEquals(point.latitude, pin.location.latitude, 0.0)
                assertEquals(point.longitude, pin.location.longitude, 0.0)
                assertTrue(ru, ru.equals(pin.russianAlias, ignoreCase = true))
                assertTrue(ru, manual.search(ru).any { ru.equals(it.russianAlias, ignoreCase = true) })
            }
        }
    }

    @Test fun businessPicker() = checkPicker(true)
    @Test fun feedPicker() = checkPicker(false)

    private fun checkPicker(business: Boolean) {
        requireLive()
        val model = AddressPickerViewModel(search, manual)
        compose.setContent {
            FoodRescueTheme {
                AddressPicker(null, business, { _, _ -> error("Should not save") }, {}, viewModel = model)
            }
        }
        compose.onNode(hasSetTextAction()).performTextInput("Абая 44")
        val alias = hasText("проспект Абая 44", ignoreCase = true)
        compose.waitUntil(20000) { compose.onAllNodes(alias).fetchSemanticsNodes().isNotEmpty() }
        compose.onAllNodes(alias)[0].performClick()
        compose.onNodeWithText("Confirm address").assertExists()
        compose.onNode(alias).assertExists()
        compose.onNodeWithText("Save address").assertIsEnabled()
        compose.onNodeWithText("Adjust pin on map").performScrollTo().performClick()
        compose.onNodeWithText("Set pin on map").assertExists()
        compose.waitUntil(25000) { compose.onAllNodes(alias).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Use this pin").assertIsEnabled().performClick()
        compose.onNodeWithText("Confirm address").assertExists()
        compose.onNode(alias).assertExists()
    }
}
