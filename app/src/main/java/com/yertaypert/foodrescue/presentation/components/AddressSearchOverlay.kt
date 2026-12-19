package com.yertaypert.foodrescue.presentation.components
import androidx.compose.ui.res.stringResource
import com.yertaypert.foodrescue.R
import com.yertaypert.foodrescue.presentation.util.asString

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.withLink
import com.yertaypert.foodrescue.domain.location.AddressMatch
import com.yertaypert.foodrescue.presentation.theme.Spacing

@Composable
internal fun AddressSearchOverlay(
    model: AddressPickerViewModel,
    results: AddressResults,
    onBack: () -> Unit,
    onSelect: (AddressMatch) -> Unit
) {
    var query by rememberSaveable { mutableStateOf("") }
    var manual by rememberSaveable { mutableStateOf(false) }
    val focus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    LaunchedEffect(Unit) { focus.requestFocus() }
    fun submit() {
        keyboard?.hide()
        model.lookup(query, manual)
    }
    Surface(Modifier.fillMaxSize()) {
        Column(Modifier.padding(Spacing.md), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            OutlinedTextField(
                query, {
                    if (it.length <= 300) {
                        query = it
                        if (manual) model.clearSearch() else model.lookup(it, false)
                    }
                },
                modifier = Modifier.fillMaxWidth().focusRequester(focus),
                singleLine = true,
                shape = MaterialTheme.shapes.large,
                leadingIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, stringResource(R.string.address_back_to_map))
                    }
                },
                trailingIcon = {
                    if (query.isNotEmpty()) IconButton(onClick = { query = ""; model.clearSearch() }) {
                        Icon(Icons.Outlined.Close, stringResource(R.string.common_clear_search_content_description))
                    }
                },
                placeholder = { Text(stringResource(if (manual) R.string.address_street_label else R.string.address_search_placeholder)) },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { submit() })
            )
            if (results.loading) LinearProgressIndicator(Modifier.fillMaxWidth())
            Column(Modifier.verticalScroll(rememberScrollState())) {
                if (manual) PrimaryButton(onClick = { submit() }, enabled = query.isNotBlank() && !results.loading) {
                    Text(stringResource(R.string.address_search_button))
                }
                results.error?.let {
                    Text(it.asString(), color = MaterialTheme.colorScheme.error)
                    if (!manual) TextButton(onClick = { submit() }) { Text(stringResource(R.string.address_retry_search)) }
                }
                results.matches.forEach { match ->
                    Row(
                        Modifier.fillMaxWidth().clickable { onSelect(match) }.padding(vertical = Spacing.md),
                        horizontalArrangement = Arrangement.spacedBy(Spacing.sm)
                    ) {
                        Icon(Icons.Outlined.LocationOn, null, tint = MaterialTheme.colorScheme.primary)
                        AddressResult(match)
                    }
                    HorizontalDivider()
                }
                TextButton(onClick = {
                    manual = !manual
                    if (manual) model.clearSearch() else model.lookup(query, false)
                    focus.requestFocus()
                    keyboard?.show()
                }) { Text(stringResource(if (manual) R.string.address_use_suggestions else R.string.address_enter_manually)) }
                AddressCredits(model.usesGeoapify, manual = manual)
            }
        }
    }
}

@Composable
internal fun AddressResult(match: AddressMatch) {
    Column(Modifier.fillMaxWidth()) {
        if (match.approximate) Text(stringResource(R.string.address_approximate), style = MaterialTheme.typography.labelSmall)
        Text(match.location.displayName)
        match.russianAlias?.let {
            Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
internal fun AddressCredits(usesGeoapify: Boolean, map: Boolean = false, manual: Boolean = false) {
    val geocoder = stringResource(R.string.address_android_geocoder)
    val geoapify = stringResource(R.string.address_powered_by_geoapify)
    val photon = stringResource(R.string.address_photon)
    val openFreeMap = stringResource(R.string.address_openfreemap)
    val osm = stringResource(R.string.address_osm)
    val openMapTiles = stringResource(R.string.address_openmaptiles)
    Text(buildAnnotatedString {
        if (manual) append(geocoder)
        else if (usesGeoapify) withLink(LinkAnnotation.Url("https://www.geoapify.com/")) { append(geoapify) }
        else {
            withLink(LinkAnnotation.Url("https://photon.komoot.io/")) { append(photon) }
            if (map) {
                append(" · ")
                withLink(LinkAnnotation.Url("https://openfreemap.org/")) { append(openFreeMap) }
            }
        }
        append(" · ")
        withLink(LinkAnnotation.Url("https://www.openstreetmap.org/copyright")) { append(osm) }
        if (map) {
            append(" · ")
            withLink(LinkAnnotation.Url("https://openmaptiles.org/")) { append(openMapTiles) }
        }
    }, style = MaterialTheme.typography.bodySmall)
}
