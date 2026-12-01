package com.yertaypert.foodrescue.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.yertaypert.foodrescue.domain.repository.PushTokenRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Activity-scoped ViewModel used right after authentication, so the token save
 * survives the login/sign-up screen being popped from the back stack.
 */
@HiltViewModel
class PushTokenViewModel @Inject constructor(
    private val pushTokenRepository: PushTokenRepository
) : ViewModel() {

    fun syncToken() {
        viewModelScope.launch {
            pushTokenRepository.syncToken()
        }
    }
}
