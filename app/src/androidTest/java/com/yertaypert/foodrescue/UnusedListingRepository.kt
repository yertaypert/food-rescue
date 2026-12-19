package com.yertaypert.foodrescue

import com.yertaypert.foodrescue.domain.model.*
import com.yertaypert.foodrescue.domain.repository.ListingRepository

internal object UnusedListingRepository : ListingRepository {
    override fun observeListings() = unused()
    override fun observeListing(id: String) = unused()
    override fun observeMyListings() = unused()
    override fun observeOwnedReservations() = unused()
    override fun observeReservations() = unused()
    override suspend fun getReservationForReminder(uid: String, id: String) = unused()
    override fun observePublishingApproval(userId: String?) = unused()
    override fun observePickupLocations(userId: String) = unused()
    override suspend fun savePickupLocation(id: String?, location: LocationData, label: String) = unused()
    override suspend fun removePickupLocation(id: String) = unused()
    override suspend fun publish(draft: ListingDraft) = unused()
    override suspend fun editListing(original: Listing, changes: ListingDetails) = unused()
    override suspend fun reserve(listingId: String) = unused()
    override suspend fun cancel(reservation: Reservation) = unused()
    override suspend fun getPickupCode(reservation: Reservation) = unused()
    override suspend fun confirmPickup(listing: Listing, code: String) = unused()
    override suspend fun withdraw(listingId: String) = unused()
    override suspend fun getPickupAddress(listingId: String) = unused()
    override suspend fun getPickupInstructions(listingId: String) = unused()
    private fun unused(): Nothing = error("Unexpected repository call")
}
