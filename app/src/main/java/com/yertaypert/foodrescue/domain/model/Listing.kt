package com.yertaypert.foodrescue.domain.model

import java.util.Locale


data class Listing(
    val id: String,
    val title: String,
    val giverName: String,
    val distanceKm: Double?,
    val category: Category,
    val minutesLeft: Int,
    val description: String,
    val pickupWindow: String = "6:00 - 7:30 PM",
    val area: String = "Baker Street area",
    val ownerId: String = "",
    val latitude: Double? = null,
    val longitude: Double? = null,
    val pickupStartMillis: Long = 0,
    val pickupEndMillis: Long = Long.MAX_VALUE,
    val status: ListingStatus = ListingStatus.Available,
    val activeReservationId: String? = null,
    val publicPickupAddress: String? = null,
    val hasPhoto: Boolean = false
) {
    val formattedDistance: String
        get() = distanceKm?.let { String.format(Locale.US, "%.1f km", it) } ?: area

    val proximityLabel: String
        get() = if (distanceKm == null) area else "≈ $formattedDistance"

    fun isAvailable(now: Long) = status == ListingStatus.Available && now < pickupEndMillis

    fun canReserve(userId: String, now: Long) =
        userId.isNotBlank() && userId != ownerId && isAvailable(now) && activeReservationId == null

    fun canEdit(now: Long) = isAvailable(now) && activeReservationId == null

    fun editableDetails() = ListingDetails(title, description, category, pickupStartMillis, pickupEndMillis)

    fun atTime(now: Long): Listing = if (pickupEndMillis == Long.MAX_VALUE) this else copy(
        minutesLeft = remainingPickupMinutes(pickupEndMillis, now)
    )
}

data class ListingDetails(
    val title: String,
    val description: String,
    val category: Category,
    val pickupStartMillis: Long,
    val pickupEndMillis: Long
)
