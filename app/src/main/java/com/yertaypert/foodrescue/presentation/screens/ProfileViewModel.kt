package com.yertaypert.foodrescue.presentation.screens

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.yertaypert.foodrescue.domain.repository.AuthRepository
import com.yertaypert.foodrescue.domain.repository.UserProfileRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

@HiltViewModel
class ProfileViewModel @Inject constructor(
    private val auth: AuthRepository,
    private val profiles: UserProfileRepository
) : ViewModel() {
    private val uid = auth.currentUserId
    private val initial = ProfileUiState(auth.currentUserEmail.orEmpty())
    private val state = MutableStateFlow(initial)
    val uiState = state.asStateFlow()
    private var observation: Job? = null

    init { retry() }

    fun retry() {
        val id = uid ?: return
        observation?.cancel()
        observation = viewModelScope.launch {
            state.value = initial
            try {
                profiles.observeProfile(id).collect {
                    state.value = initial.copy(profile = it, loading = false)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                state.value = initial.copy(loading = false)
            }
        }
    }

    fun onSignOut() {
        if (uid == auth.currentUserId) auth.signOut()
    }
}
