package com.yertaypert.foodrescue.domain.repository

import com.yertaypert.foodrescue.domain.model.Listing
import com.yertaypert.foodrescue.domain.model.ListingDraft
import com.yertaypert.foodrescue.domain.model.Reservation
import kotlinx.coroutines.flow.Flow

interface ListingRepository {
    fun observeListings(): Flow<List<Listing>>
    fun observeListing(id: String): Flow<Listing?>
    fun observeMyListings(): Flow<List<Listing>>
    fun observeReservations(): Flow<List<Reservation>>
    fun observePublishingApproval(userId: String? = null): Flow<Boolean>
    suspend fun publish(draft: ListingDraft)
    suspend fun reserve(listingId: String)
    suspend fun cancel(reservation: Reservation)
    suspend fun confirmPickup(listing: Listing)
    suspend fun withdraw(listingId: String)
    suspend fun getPickupAddress(listingId: String): String
}

class ListingUnavailableException : Exception()
class InvalidPickupAddressException : Exception()
