package com.yertaypert.foodrescue.domain.model

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

enum class ListingStatus { Available, Reserved, PickedUp, Withdrawn }
enum class ReservationStatus(val label: String) {
    Reserved("Reserved"), PickedUp("Picked up"), Cancelled("Cancelled"), Expired("Expired")
}

const val MAX_PICKUP_INSTRUCTIONS_LENGTH = 300
const val MAX_LISTING_TITLE_LENGTH = 100
const val MAX_LISTING_DESCRIPTION_LENGTH = 1000

data class ListingDraft(
    val title: String,
    val description: String,
    val category: Category,
    val addressId: String,
    val pickupStartMillis: Long,
    val pickupEndMillis: Long,
    val pickupInstructions: String? = null,
    val photoJpeg: ByteArray? = null
)

data class PickupAddress(val address: String, val pin: LocationData? = null)

data class Reservation(
    val id: String,
    val listingId: String,
    val title: String,
    val giverName: String,
    val pickupStartMillis: Long,
    val pickupEndMillis: Long,
    val status: ReservationStatus,
    val updatedAtMillis: Long,
    val createdAtMillis: Long? = null
) {
    fun statusAt(now: Long) = if (status == ReservationStatus.Reserved && now >= pickupEndMillis) {
        ReservationStatus.Expired
    } else {
        status
    }
}

internal fun remainingPickupMinutes(deadline: Long, now: Long): Int =
    ((deadline - now).coerceAtLeast(0) + 59_999L)
        .div(60_000L).coerceAtMost(Int.MAX_VALUE.toLong()).toInt()

fun pickupWindowLabel(start: Long, end: Long): String {
    val formatter = DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT)
        .withZone(ZoneId.systemDefault())
    return "${formatter.format(Instant.ofEpochMilli(start))} – ${formatter.format(Instant.ofEpochMilli(end))}"
}
