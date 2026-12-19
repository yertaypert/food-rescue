package com.yertaypert.foodrescue.presentation.util

import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.WorkOutline
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import com.yertaypert.foodrescue.R
import com.yertaypert.foodrescue.domain.location.SavedAddress
import com.yertaypert.foodrescue.domain.model.Category
import com.yertaypert.foodrescue.domain.model.ReservationStatus
import com.yertaypert.foodrescue.domain.repository.Appearance

@StringRes
fun Category.labelRes(): Int = when (this) {
    Category.Bakery -> R.string.category_bakery
    Category.Produce -> R.string.category_produce
    Category.Meals -> R.string.category_meals
    Category.Drinks -> R.string.category_drinks
    Category.Dairy -> R.string.category_dairy
}

@Composable
fun Category.displayLabel(): String = stringResource(labelRes())

@StringRes
fun ReservationStatus.labelRes(): Int = when (this) {
    ReservationStatus.Reserved -> R.string.reservation_status_reserved
    ReservationStatus.PickedUp -> R.string.reservation_status_picked_up
    ReservationStatus.Cancelled -> R.string.reservation_status_cancelled
    ReservationStatus.Expired -> R.string.reservation_status_expired
}

@Composable
fun ReservationStatus.displayLabel(): String = stringResource(labelRes())

@StringRes
fun Appearance.labelRes(): Int = when (this) {
    Appearance.System -> R.string.appearance_system_default
    Appearance.Light -> R.string.appearance_light
    Appearance.Dark -> R.string.appearance_dark
}

@Composable
fun Appearance.displayLabel(): String = stringResource(labelRes())

@StringRes
fun Appearance.valueLabelRes(): Int = when (this) {
    Appearance.System -> R.string.appearance_system
    Appearance.Light -> R.string.appearance_light
    Appearance.Dark -> R.string.appearance_dark
}

@Composable
fun Appearance.valueLabel(): String = stringResource(valueLabelRes())

private val businessTypeResources = mapOf(
    "Restaurant" to R.string.business_type_restaurant,
    "Café" to R.string.business_type_cafe,
    "Bakery" to R.string.business_type_bakery,
    "Grocery store" to R.string.business_type_grocery,
    "Convenience store" to R.string.business_type_convenience,
    "Other" to R.string.business_type_other
)

@StringRes
fun businessTypeLabelRes(value: String): Int? = businessTypeResources[value]

@Composable
fun businessTypeLabel(value: String): String =
    businessTypeLabelRes(value)?.let { stringResource(it) } ?: value

@Composable
fun businessTypeOptions(): List<String> = listOf(
    R.string.business_type_restaurant,
    R.string.business_type_cafe,
    R.string.business_type_bakery,
    R.string.business_type_grocery,
    R.string.business_type_convenience,
    R.string.business_type_other
).map { stringResource(it) }

@Composable
fun SavedAddress.displayTitle(): String = when (label.trim().lowercase()) {
    "home" -> stringResource(R.string.address_label_home)
    "work" -> stringResource(R.string.address_label_work)
    else -> title
}

fun savedAddressIcon(label: String): ImageVector = when (label.trim().lowercase()) {
    "home" -> Icons.Outlined.Home
    "work" -> Icons.Outlined.WorkOutline
    else -> Icons.Outlined.LocationOn
}
