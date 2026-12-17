package com.yertaypert.foodrescue.domain.repository

import com.yertaypert.foodrescue.domain.model.AccountType
import com.yertaypert.foodrescue.domain.model.UserProfile
import kotlinx.coroutines.flow.Flow

interface UserProfileRepository {
    fun observeProfile(uid: String): Flow<UserProfile?>
    suspend fun updateName(uid: String, name: String)
    suspend fun updateBusiness(uid: String, type: String, address: String)

    fun observeAccountType(uid: String): Flow<AccountType?>

    /**
     * Persists the profile document for [profile].
     * Returns false when the write could not be performed; the caller decides whether it is fatal.
     */
    suspend fun saveProfile(profile: UserProfile): Boolean
}
