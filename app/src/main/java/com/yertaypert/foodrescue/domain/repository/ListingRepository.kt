package com.yertaypert.foodrescue.domain.repository

import com.yertaypert.foodrescue.domain.location.SavedAddress
import com.yertaypert.foodrescue.domain.model.Listing
import com.yertaypert.foodrescue.domain.model.ListingDraft
import com.yertaypert.foodrescue.domain.model.ListingDetails
import com.yertaypert.foodrescue.domain.model.LocationData
import com.yertaypert.foodrescue.domain.model.PickupAddress
import com.yertaypert.foodrescue.domain.model.Reservation
import kotlinx.coroutines.flow.Flow

interface ListingRepository {
    fun observeListings(): Flow<List<Listing>>
    fun observeListing(id: String): Flow<Listing?>
    fun observeMyListings(): Flow<List<Listing>>
    fun observeOwnedReservations(): Flow<List<Reservation>>
    fun observeReservations(): Flow<List<Reservation>>
    suspend fun getReservationForReminder(uid: String, id: String): Reservation?
    fun observePublishingApproval(userId: String? = null): Flow<Boolean>
    fun observePickupLocations(userId: String): Flow<PickupAddressBookSnapshot>
    suspend fun savePickupLocation(id: String?, location: LocationData, label: String): SavedAddress
    suspend fun removePickupLocation(id: String)
    suspend fun publish(draft: ListingDraft)
    suspend fun editListing(original: Listing, changes: ListingDetails)
    suspend fun reserve(listingId: String): String
    suspend fun cancel(reservation: Reservation)
    suspend fun getPickupCode(reservation: Reservation): String
    suspend fun confirmPickup(listing: Listing, code: String): PickupConfirmation
    suspend fun withdraw(listingId: String)
    suspend fun getPickupAddress(listingId: String): PickupAddress
    suspend fun getPickupInstructions(listingId: String): String?
}

class ListingUnavailableException : Exception()
class InvalidPickupAddressException : Exception()
class PickupAddressBookAccessDeniedException : Exception()

enum class PickupConfirmation { Confirmed, IncorrectCode, AttemptLimit, ReservationChanged }

sealed interface PickupAddressBookSnapshot {
    data object Cached : PickupAddressBookSnapshot
    data class Current(val addresses: List<SavedAddress>) : PickupAddressBookSnapshot
}
