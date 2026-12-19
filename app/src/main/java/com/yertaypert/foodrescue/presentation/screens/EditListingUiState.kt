package com.yertaypert.foodrescue.presentation.screens

import com.yertaypert.foodrescue.domain.model.Category
import com.yertaypert.foodrescue.domain.model.Listing
import com.yertaypert.foodrescue.domain.model.ListingDetails
import com.yertaypert.foodrescue.presentation.components.PickupWindowSelection
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId

internal sealed interface EditListingUiState {
    data object Loading : EditListingUiState
    data object Error : EditListingUiState
    data object Unavailable : EditListingUiState
    data object Saved : EditListingUiState

    data class Form(
        val original: Listing,
        val now: Long,
        val title: String = original.title,
        val description: String = original.description,
        val category: Category = original.category,
        val replacement: PickupWindowSelection? = null,
        val saving: Boolean = false,
        val error: String? = null
    ) : EditListingUiState {
        val changed get() = title.trim() != original.title || description.trim() != original.description ||
            category != original.category || replacement != null

        fun selection(zone: ZoneId): PickupWindowSelection {
            fun local(time: Long) = LocalDateTime.ofInstant(Instant.ofEpochMilli(time), zone)
            return replacement ?: PickupWindowSelection(local(original.pickupEndMillis),
                original.pickupStartMillis.takeIf { it > now }?.let(::local))
        }

        fun changes(at: Long, zone: ZoneId): ListingDetails? {
            if (!original.canEdit(at)) return null
            val start = original.pickupStartMillis
            val times = if (replacement == null) PickupPublishTimes.Valid(start, original.pickupEndMillis)
                else pickupPublishTimes(replacement.start, replacement.end, zone, at)
            if (times !is PickupPublishTimes.Valid || times.startMillis >= times.endMillis) return null
            // Extending an already-open window should not move its opening time.
            val keepStart = replacement != null && replacement.start == null && start <= at
            return ListingDetails(title.trim(), description.trim(), category,
                if (keepStart) start else times.startMillis, times.endMillis)
        }
    }
}

internal fun foodDetailsError(title: String, description: String): String? = when {
    title.trim().length !in 1..100 -> "Enter a food name between 1 and 100 characters."
    description.trim().length !in 1..1000 -> "Enter a description between 1 and 1,000 characters."
    else -> null
}
