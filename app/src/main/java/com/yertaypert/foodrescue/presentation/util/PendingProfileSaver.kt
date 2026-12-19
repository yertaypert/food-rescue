package com.yertaypert.foodrescue.presentation.util

import com.yertaypert.foodrescue.domain.model.UserProfile
import com.yertaypert.foodrescue.domain.repository.AuthRepository
import com.yertaypert.foodrescue.domain.repository.UserProfileRepository
import javax.inject.Inject

internal enum class ProfileSaveOutcome { Saved, SignInAgain, Retry }

internal class PendingProfileSaver @Inject constructor(
    private val auth: AuthRepository,
    private val profiles: UserProfileRepository
) {
    var pending: UserProfile? = null
        private set

    fun remember(profile: UserProfile?) {
        pending = profile
    }

    suspend fun save(): ProfileSaveOutcome {
        val profile = pending ?: return ProfileSaveOutcome.SignInAgain
        if (auth.currentUserId != profile.uid) return ProfileSaveOutcome.SignInAgain
        if (!profiles.saveProfile(profile)) return ProfileSaveOutcome.Retry
        pending = null
        return ProfileSaveOutcome.Saved
    }
}
