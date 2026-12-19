package com.yertaypert.foodrescue

import androidx.room.Room
import com.yertaypert.foodrescue.data.local.AddressDatabase
import com.yertaypert.foodrescue.data.location.AddressSuggestionCache
import org.junit.After
import android.os.SystemClock
import android.view.MotionEvent
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import com.yertaypert.foodrescue.data.location.AlmatyStreets
import com.yertaypert.foodrescue.data.location.AndroidAlmatyAddressLookup
import com.yertaypert.foodrescue.data.location.GeoapifyAddressSearch
import com.yertaypert.foodrescue.data.location.PhotonAddressSearch
import com.yertaypert.foodrescue.di.NetworkModule
import com.yertaypert.foodrescue.presentation.components.AddressPicker
import com.yertaypert.foodrescue.presentation.components.AddressPickerViewModel
import com.yertaypert.foodrescue.presentation.theme.FoodRescueTheme
import com.yertaypert.foodrescue.domain.location.*
import com.yertaypert.foodrescue.domain.model.LocationData
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test

// Live tests opt in with -e liveAddresses true. Only the restart test uses a dedicated disk cache.
class AddressPickerTest {
    @get:Rule val compose = createComposeRule()
    private val streets = AlmatyStreets()
    private val manual = AndroidAlmatyAddressLookup(
        InstrumentationRegistry.getInstrumentation().targetContext, streets)
    private val database = Room.inMemoryDatabaseBuilder(
        InstrumentationRegistry.getInstrumentation().targetContext, AddressDatabase::class.java
    ).build()
    private fun addressSearch(lookup: AlmatyAddressLookup, db: AddressDatabase) = GeoapifyAddressSearch(
        api = NetworkModule.provideGeoapifyApi(NetworkModule.provideGeoapifyRetrofit()),
        photon = PhotonAddressSearch(NetworkModule.providePhotonApi(NetworkModule.providePhotonRetrofit())),
        streets = streets,
        androidLookup = lookup,
        cache = AddressSuggestionCache(db.addresses())
    )

    private val search by lazy { addressSearch(manual, database) }

    @After fun closeDatabase() = database.close()

    private var outcome: LocationOutcome = LocationOutcome.NoFix
    private val provider = object : LocationProvider {
        override suspend fun getCurrentLocation() = outcome
    }
    private val point = LocationData(43.237, 76.923, "82 Abay Avenue")
    private val fake = object : AddressSearch {
        override val usesGeoapify = false
        override suspend fun suggest(query: String) = listOf(AddressMatch(point, "Abay", "82"))
        override suspend fun reverse(latitude: Double, longitude: Double) = AddressMatch(point, "Abay", "82")
    }

    @Test fun editPersonalAddressKeepsPinAndCustomLabel() {
        val model = AddressPickerViewModel(fake, manual, provider)
        var saved: Pair<LocationData, String>? = null
        compose.setContent {
            FoodRescueTheme(darkTheme = true) {
                AddressPicker(SavedAddress("1", point, "Gym"), false,
                    { location, label -> saved = location to label }, {}, viewModel = model)
            }
        }
        compose.onNodeWithText("Gym").performScrollTo().assertIsDisplayed()
        compose.onNodeWithContentDescription("Edit address").performScrollTo().performClick()
        compose.onNodeWithText(point.displayName).performTextReplacement("82A Abay Avenue")
        compose.onNodeWithText("Confirm address").performClick()
        compose.runOnIdle { assertEquals(point.copy(displayName = "82A Abay Avenue") to "Gym", saved) }
    }

    @Test fun personalLabelsAndSearchBack() {
        val model = AddressPickerViewModel(fake, manual, provider)
        val labels = mutableListOf<String>()
        compose.setContent {
            FoodRescueTheme {
                AddressPicker(null, false, { _, label -> labels.add(label) }, {}, viewModel = model)
            }
        }
        compose.onNodeWithText("Confirm address").assertIsNotEnabled()
        compose.onNodeWithText("Search for an address").performClick()
        compose.onNodeWithText("Enter address manually").performClick()
        compose.onNodeWithContentDescription("Back to map").performClick()
        compose.onNodeWithText("Search for an address").performClick()
        compose.onNode(hasSetTextAction()).performTextInput("Abay")
        compose.waitUntil(5000) { compose.onAllNodesWithText(point.displayName).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText(point.displayName).performClick()
        for (name in listOf("Home", "Work", "Other")) {
            compose.onNodeWithText(name).performScrollTo().performClick()
            compose.onNodeWithText("Confirm address").performClick()
        }
        compose.runOnIdle { assertEquals(listOf("Home", "Work", ""), labels) }
    }

    @Test fun approximateBusinessAndDeviceFailures() {
        val model = AddressPickerViewModel(fake, manual, provider)
        compose.runOnIdle {
            model.open("business", null, true)
            model.select(AddressMatch(point, "Abay", null))
        }
        compose.waitUntil(5000) { model.uiState.value.draft.resolved }
        compose.runOnIdle {
            assertFalse(model.uiState.value.draft.canSave(true))
            model.editAddress("Abay")
            assertFalse(model.uiState.value.draft.canSave(true))
            model.editAddress("Abay 82")
            assertTrue(model.uiState.value.draft.canSave(true))
            model.permissionDenied()
            assertNotNull(model.uiState.value.draft.locationError)
            for (failure in listOf(LocationOutcome.ServicesOff, LocationOutcome.NoFix)) {
                outcome = failure
                model.locate()
                assertNotNull(model.uiState.value.draft.locationError)
                assertEquals("Abay 82", model.uiState.value.draft.address)
            }
            model.moving()
            assertFalse(model.uiState.value.draft.canSave(true))
            model.settled(model.uiState.value.draft.position.copy(latitude = 43.24))
        }
        compose.waitUntil(5000) { model.uiState.value.draft.resolved }
        assertEquals(43.24, model.uiState.value.draft.location().latitude, 0.0)
    }

    @Test fun mapDragUsesCameraCoordinatesInsteadOfProviderCenter() {
        requireLive()
        val model = AddressPickerViewModel(fake, manual, provider)
        var saved: LocationData? = null
        compose.setContent {
            FoodRescueTheme {
                AddressPicker(SavedAddress("1", point, "Home"), false,
                    { location, _ -> saved = location }, {}, viewModel = model)
            }
        }
        waitForMap()
        val pin = compose.onNodeWithContentDescription("Selected point")
        // Drive the native MapLibre AndroidView with a real-time drag across the pin.
        val bounds = pin.assertIsDisplayed().fetchSemanticsNode().boundsInWindow
        val start = SystemClock.uptimeMillis()
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        for (step in 0..24) {
            val action = when (step) {
                0 -> MotionEvent.ACTION_DOWN
                24 -> MotionEvent.ACTION_UP
                else -> MotionEvent.ACTION_MOVE
            }
            val event = MotionEvent.obtain(start, SystemClock.uptimeMillis(), action,
                bounds.center.x + (step - 12) * bounds.width / 10, bounds.center.y, 0)
            instrumentation.sendPointerSync(event)
            event.recycle()
            SystemClock.sleep(20)
        }
        try {
            compose.waitUntil(8000) {
                val draft = model.uiState.value.draft
                draft.canSave(false) && draft.position.longitude != point.longitude
            }
        } catch (failure: ComposeTimeoutException) {
            throw AssertionError("Map did not settle after drag at $bounds: ${model.uiState.value.draft}", failure)
        }
        compose.onNodeWithText("Confirm address").performClick()
        compose.runOnIdle {
            assertEquals(model.uiState.value.draft.location(), saved)
            assertNotEquals(point.longitude, saved?.longitude)
        }
    }

    @Test fun failedPinCanBeReplacedByManualLookupAndRestored() {
        val offline = object : AddressSearch by fake {
            override suspend fun reverse(latitude: Double, longitude: Double): AddressMatch? = null
        }
        val exact = object : AlmatyAddressLookup by manual {
            override suspend fun search(streetAddress: String) = listOf(AddressMatch(point, "Abay", "82"))
        }
        val model = AddressPickerViewModel(offline, exact, provider)
        compose.runOnIdle {
            model.open("picker", null, false)
            model.moving()
            model.settled(model.uiState.value.draft.position.copy(zoom = 16.0))
        }
        compose.waitUntil(5000) { model.uiState.value.draft.pinError != null }
        compose.runOnIdle {
            assertFalse(model.uiState.value.draft.canSave(false))
            model.lookup("Abay 82", manual = true)
            model.select(model.uiState.value.results.matches.single())
            model.editAddress("Abay 82A")
            model.open("picker", null, false)
            assertEquals(point.copy(displayName = "Abay 82A"), model.uiState.value.draft.location())
            model.open("next", null, false)
            assertFalse(model.uiState.value.draft.canSave(false))
        }
    }

    @Test fun locationFixIsOnlyUsedUntilTheNextSelection() {
        val model = AddressPickerViewModel(fake, manual, provider)
        compose.runOnIdle {
            model.open("new", null, false)
            outcome = LocationOutcome.Success(point.copy(latitude = 43.26))
            model.locate()
            assertTrue(model.uiState.value.draft.lookingUp)
            model.select(AddressMatch(point, "Abay", "82"))
            assertTrue(model.uiState.value.draft.canSave(false))
        }
        compose.runOnIdle { assertEquals(point, model.uiState.value.draft.location()) }
    }

    private fun waitForMap() {
        compose.waitUntil(25000) {
            compose.onAllNodesWithContentDescription("Selected point").fetchSemanticsNodes().isNotEmpty()
        }
    }

    private fun requireLive() {
        assumeTrue(InstrumentationRegistry.getArguments().getString("liveAddresses") == "true")
    }

    // Run with -e cachePhase online, then restart instrumentation in airplane mode with -e cachePhase offline.
    @Test fun cachedPickerAcrossProcesses() {
        requireLive()
        val phase = InstrumentationRegistry.getArguments().getString("cachePhase")
        assumeTrue(phase == "online" || phase == "offline")
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val name = "picker-restart-test.db"
        if (phase == "online") context.deleteDatabase(name)
        val disk = Room.databaseBuilder(context, AddressDatabase::class.java, name).build()
        try {
            val noFallback = object : AlmatyAddressLookup by manual {
                override suspend fun suggest(query: String): List<AddressMatch> =
                    throw AddressLookupUnavailableException()
            }
            val source = addressSearch(noFallback, disk)
            val model = AddressPickerViewModel(source, manual, provider)
            compose.setContent {
                FoodRescueTheme {
                    AddressPicker(null, false, { _, _ -> error("Should not save") }, {}, viewModel = model)
                }
            }
            compose.onNodeWithText("Search for an address").performClick()
            compose.onNode(hasSetTextAction()).performTextInput("Абая 44")
            val alias = hasText("проспект Абая 44", ignoreCase = true)
            compose.waitUntil(20000) { compose.onAllNodes(alias).fetchSemanticsNodes().isNotEmpty() }
            compose.onAllNodes(alias)[0].performClick()
            compose.onNodeWithText("Confirm address").assertIsEnabled()
        } finally {
            disk.close()
            if (phase == "offline") context.deleteDatabase(name)
        }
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
        val model = AddressPickerViewModel(search, manual, provider)
        compose.setContent {
            FoodRescueTheme {
                AddressPicker(null, business, { _, _ -> error("Should not save") }, {}, viewModel = model)
            }
        }
        compose.onNodeWithText("Search for an address").performClick()
        compose.onNode(hasSetTextAction()).performTextInput("Абая 44")
        val alias = hasText("проспект Абая 44", ignoreCase = true)
        compose.waitUntil(20000) { compose.onAllNodes(alias).fetchSemanticsNodes().isNotEmpty() }
        compose.onAllNodes(alias)[0].performClick()
        compose.onNodeWithText("Confirm address").assertExists()
        compose.onNode(alias).assertExists()
        compose.onNodeWithText("Confirm address").assertIsEnabled()
        waitForMap()
        compose.onNodeWithContentDescription("Selected point").assertIsDisplayed()
        compose.onNodeWithContentDescription("Edit address").performScrollTo().performClick()
        compose.onNodeWithText(if (business) "Street and building number" else "Address").assertExists()
        compose.onNode(alias).assertExists()
    }
}
