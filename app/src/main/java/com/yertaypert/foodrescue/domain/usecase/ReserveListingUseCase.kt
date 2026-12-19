package com.yertaypert.foodrescue.domain.usecase

import com.yertaypert.foodrescue.domain.model.Listing
import com.yertaypert.foodrescue.domain.repository.AuthRepository
import com.yertaypert.foodrescue.domain.repository.ListingRepository
import com.yertaypert.foodrescue.domain.repository.ListingUnavailableException
import javax.inject.Inject

class ReserveListingUseCase @Inject constructor(
    private val listings: ListingRepository,
    private val auth: AuthRepository
) {
    suspend operator fun invoke(listing: Listing): String {
        val uid = auth.currentUserId ?: throw ListingUnavailableException()
        if (!listing.canReserve(uid, System.currentTimeMillis())) throw ListingUnavailableException()
        return listings.reserve(listing.id)
    }
}
