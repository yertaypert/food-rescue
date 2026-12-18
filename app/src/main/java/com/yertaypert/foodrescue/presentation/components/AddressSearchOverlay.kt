package com.yertaypert.foodrescue.presentation.components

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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.yertaypert.foodrescue.domain.location.AddressMatch
import com.yertaypert.foodrescue.presentation.theme.Spacing

@Composable
internal fun AddressSearchOverlay(
    model: AddressPickerViewModel,
    onBack: () -> Unit,
    onSelect: (AddressMatch) -> Unit
) {
    var query by rememberSaveable { mutableStateOf("") }
    var manual by rememberSaveable { mutableStateOf(false) }
    val results by model.suggestions.collectAsStateWithLifecycle()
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
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, "Back to map")
                    }
                },
                trailingIcon = {
                    if (query.isNotEmpty()) IconButton(onClick = { query = ""; model.clearSearch() }) {
                        Icon(Icons.Outlined.Close, "Clear search")
                    }
                },
                placeholder = { Text(if (manual) "Street and building number" else "Search for an address") },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { submit() })
            )
            if (results.loading) LinearProgressIndicator(Modifier.fillMaxWidth())
            Column(Modifier.verticalScroll(rememberScrollState())) {
                if (manual) PrimaryButton(onClick = { submit() }, enabled = query.isNotBlank() && !results.loading) {
                    Text("Search")
                }
                results.error?.let {
                    Text(it, color = MaterialTheme.colorScheme.error)
                    if (!manual) TextButton(onClick = { submit() }) { Text("Retry search") }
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
                }) { Text(if (manual) "Use address suggestions" else "Enter address manually") }
                AddressCredits(model.usesGeoapify, manual = manual)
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
internal fun AddressCredits(usesGeoapify: Boolean, map: Boolean = false, manual: Boolean = false) {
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
