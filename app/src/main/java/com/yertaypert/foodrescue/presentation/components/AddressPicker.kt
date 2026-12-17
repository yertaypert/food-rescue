package com.yertaypert.foodrescue.presentation.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withLink
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import com.yertaypert.foodrescue.domain.location.AddressMatch
import com.yertaypert.foodrescue.domain.location.AddressSearch
import com.yertaypert.foodrescue.domain.location.AlmatyAddressLookup
import com.yertaypert.foodrescue.domain.location.SavedAddress
import com.yertaypert.foodrescue.domain.model.LocationData
import com.yertaypert.foodrescue.presentation.theme.Spacing
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import org.maplibre.android.geometry.LatLng
import javax.inject.Inject

@HiltViewModel
class AddressPickerViewModel @Inject constructor(
    internal val search: AddressSearch,
    internal val manualLookup: AlmatyAddressLookup
) : ViewModel()

private enum class PickerPage { Search, Map, Review }

@Composable
internal fun AddressPicker(
    existing: SavedAddress?,
    business: Boolean,
    onSave: (LocationData, String) -> Unit,
    onDismiss: () -> Unit,
    saving: Boolean = false,
    saveError: String? = null,
    viewModel: AddressPickerViewModel = hiltViewModel()
) {
    val usesGeoapify = viewModel.search.usesGeoapify
    var page by rememberSaveable { mutableStateOf(if (existing == null) PickerPage.Search else PickerPage.Review) }
    var query by rememberSaveable { mutableStateOf("") }
    var manual by rememberSaveable { mutableStateOf(false) }
    var submitted by rememberSaveable { mutableStateOf("") }
    var retry by remember { mutableStateOf(0) }
    var matches by remember { mutableStateOf(emptyList<AddressMatch>()) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var label by rememberSaveable { mutableStateOf(existing?.label.orEmpty()) }
    var address by rememberSaveable { mutableStateOf(existing?.location?.displayName.orEmpty()) }
    var latitude by rememberSaveable { mutableStateOf(existing?.location?.latitude ?: 43.239) }
    var longitude by rememberSaveable { mutableStateOf(existing?.location?.longitude ?: 76.945) }
    var zoom by rememberSaveable { mutableStateOf(if (existing == null) 13.0 else 17.0) }
    var russianAlias by rememberSaveable { mutableStateOf<String?>(null) }
    var buildingRequired by rememberSaveable { mutableStateOf(false) }
    var fromApproximate by rememberSaveable { mutableStateOf(false) }
    var pin by remember { mutableStateOf<LatLng?>(null) }
    var pinMatch by remember { mutableStateOf<AddressMatch?>(null) }
    var pinError by remember { mutableStateOf<String?>(null) }
    var mapError by remember { mutableStateOf(false) }
    var mapAttempt by remember { mutableStateOf(0) }

    LaunchedEffect(page, query, manual, submitted, retry) {
        matches = emptyList()
        loading = false
        error = null
        if (page != PickerPage.Search) return@LaunchedEffect
        val text = if (manual) submitted else query.trim()
        if (manual && text.isEmpty() || !manual && text.length < 3) return@LaunchedEffect
        if (manual && text.none(Char::isDigit)) {
            error = "Enter a street and building number."
            return@LaunchedEffect
        }
        loading = true
        try {
            if (!manual) delay(350)
            matches = if (manual) viewModel.manualLookup.search(text)
                else viewModel.search.suggest(text)
            if (matches.isEmpty()) error = "No matching address in Almaty."
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            error = "Address search is unavailable."
        } finally {
            loading = false
        }
    }

    LaunchedEffect(page, pin, mapError, retry) {
        pinMatch = null
        pinError = null
        val point = pin ?: return@LaunchedEffect
        if (page != PickerPage.Map || mapError) return@LaunchedEffect
        try {
            delay(350)
            pinMatch = viewModel.search.reverse(point.latitude, point.longitude)
            if (pinMatch == null) pinError = "Move the pin to an address in Almaty."
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            pinError = "Could not look up this pin."
        }
    }

    fun review(match: AddressMatch) {
        latitude = match.location.latitude
        longitude = match.location.longitude
        zoom = 17.0
        buildingRequired = business && match.approximate
        russianAlias = match.russianAlias
        address = if (buildingRequired) "" else match.location.displayName
        page = PickerPage.Review
    }

    fun openMap(approximate: Boolean = false) {
        fromApproximate = approximate
        mapError = false
        pin = null
        page = PickerPage.Map
    }

    Dialog(onDismissRequest = { if (!saving) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize().imePadding()) {
            Column(Modifier.fillMaxSize().padding(Spacing.md), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                Text(when (page) {
                    PickerPage.Search -> "Find an address in Almaty"
                    PickerPage.Map -> "Set pin on map"
                    PickerPage.Review -> "Confirm address"
                }, style = MaterialTheme.typography.headlineSmall)
                if (page == PickerPage.Map) {
                    if (mapError) {
                        Text("The map could not load.")
                        TextButton(onClick = { mapError = false; mapAttempt++ }) { Text("Retry map") }
                    } else {
                        key(mapAttempt) {
                            AddressMap(LatLng(latitude, longitude), zoom, usesGeoapify,
                                onMoving = { pin = null; pinMatch = null },
                                onIdle = { point, nextZoom ->
                                    latitude = point.latitude
                                    longitude = point.longitude
                                    zoom = nextZoom
                                    pin = point
                                }, onError = { mapError = true }, modifier = Modifier.fillMaxWidth().weight(1f))
                        }
                        pinMatch?.let { AddressResult(it) }
                            ?: Text(pinError ?: "Move the map under the pin.")
                        if (pinError != null) TextButton(onClick = { retry++ }) { Text("Retry lookup") }
                        Button(onClick = { pinMatch?.let { review(it.copy(approximate = fromApproximate || it.approximate)) } }, enabled = pinMatch != null) { Text("Use this pin") }
                    }
                    AddressCredits(usesGeoapify, map = true)
                    TextButton(onClick = { page = PickerPage.Search }) { Text("Back to search") }
                } else {
                    Column(Modifier.weight(1f).verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                        if (page == PickerPage.Search) {
                            OutlinedTextField(query, { if (it.length <= 300) { query = it; submitted = "" } },
                                modifier = Modifier.fillMaxWidth(), singleLine = true,
                                label = { Text(if (manual) "Street and building number" else "Search street or address") })
                            if (manual) Button(onClick = { submitted = query.trim(); retry++ },
                                enabled = query.isNotBlank() && !loading) { Text("Search") }
                            if (loading) LinearProgressIndicator(Modifier.fillMaxWidth())
                            error?.let { Text(it) }
                            if (!manual && error != null) TextButton(onClick = { retry++ }) { Text("Retry search") }
                            matches.forEach { match ->
                                TextButton(onClick = {
                                    if (match.approximate) {
                                        latitude = match.location.latitude
                                        longitude = match.location.longitude
                                        zoom = 16.0
                                        openMap(approximate = true)
                                    } else review(match)
                                }) { AddressResult(match) }
                            }
                            AddressCredits(usesGeoapify, manual = manual)
                            TextButton(onClick = { openMap() }) { Text("Set pin on map") }
                            TextButton(onClick = { manual = !manual; submitted = "" }) {
                                Text(if (manual) "Use address suggestions" else "Enter address manually")
                            }
                        } else {
                            OutlinedTextField(address, {
                                if (it.length <= 300) {
                                    address = it
                                    russianAlias = null
                                }
                            },
                                modifier = Modifier.fillMaxWidth(), enabled = !saving,
                                label = { Text(if (buildingRequired) "Street and building number" else "Address") })
                            if (buildingRequired) Text("Approximate location. Confirm the street and building number.",
                                style = MaterialTheme.typography.bodySmall)
                            russianAlias?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                            OutlinedTextField(label, { if (it.length <= 60) label = it },
                                modifier = Modifier.fillMaxWidth(), singleLine = true, enabled = !saving,
                                label = { Text(if (business) "Location name (optional)" else "Label (optional)") })
                            AddressCredits(usesGeoapify, manual = manual)
                            TextButton(onClick = { page = PickerPage.Search }, enabled = !saving) { Text("Search again") }
                            TextButton(onClick = { openMap() }, enabled = !saving) { Text("Adjust pin on map") }
                            saveError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                            Button(onClick = { onSave(LocationData(latitude, longitude, address.trim()), label.trim()) },
                                enabled = !saving && address.isNotBlank() && (!business || address.any(Char::isDigit))) {
                                Text(if (saving) "Saving…" else "Save address")
                            }
                        }
                    }
                    Row { TextButton(onClick = onDismiss, enabled = !saving) { Text("Cancel") } }
                }
            }
        }
    }
}

@Composable
internal fun AddressResult(match: AddressMatch) {
    Column(Modifier.fillMaxWidth()) {
        if (match.approximate) Text("Approximate", style = MaterialTheme.typography.labelSmall)
        Text(match.location.displayName)
        match.russianAlias?.let {
            Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun AddressCredits(usesGeoapify: Boolean, map: Boolean = false, manual: Boolean = false) {
    Text(buildAnnotatedString {
        if (manual) append("Android Geocoder")
        else if (usesGeoapify) withLink(LinkAnnotation.Url("https://www.geoapify.com/")) { append("Powered by Geoapify") }
        else {
            withLink(LinkAnnotation.Url("https://photon.komoot.io/")) { append("Photon") }
            if (map) {
                append(" · ")
                withLink(LinkAnnotation.Url("https://openfreemap.org/")) { append("OpenFreeMap") }
            }
        }
        append(" · ")
        withLink(LinkAnnotation.Url("https://www.openstreetmap.org/copyright")) { append("© OpenStreetMap contributors · ODbL") }
        if (map) {
            append(" · ")
            withLink(LinkAnnotation.Url("https://openmaptiles.org/")) { append("© OpenMapTiles") }
        }
    }, style = MaterialTheme.typography.bodySmall)
}
