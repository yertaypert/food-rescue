package com.yertaypert.foodrescue.domain.repository

import com.yertaypert.foodrescue.domain.model.Claim
import com.yertaypert.foodrescue.domain.model.Listing
import kotlinx.coroutines.flow.Flow

interface ClaimsRepository {
    /** Live claims of the signed-in user, newest first. Emits an empty list when signed out. */
    fun observeClaims(): Flow<List<Claim>>

    /** False when signed out, when the claim does not exist, or when the lookup fails. */
    suspend fun isClaimed(listingId: Int): Boolean

    suspend fun claim(listing: Listing)

    suspend fun setPickedUp(id: String, pickedUp: Boolean)

    suspend fun delete(id: String)
}
