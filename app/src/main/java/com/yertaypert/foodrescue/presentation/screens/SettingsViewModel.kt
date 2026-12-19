package com.yertaypert.foodrescue.presentation.screens

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.yertaypert.foodrescue.R
import com.yertaypert.foodrescue.domain.repository.*
import com.yertaypert.foodrescue.presentation.util.UiText
import com.yertaypert.foodrescue.presentation.util.toUserMessage
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

data class SettingsUiState(
    val email: String,
    val appearance: Appearance,
    val sending: Boolean = false,
    val message: UiText? = null,
    val failed: Boolean = false
)

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val auth: AuthRepository,
    private val preferences: AppearanceRepository
) : ViewModel() {
    private val uid = auth.currentUserId
    private val reset = MutableStateFlow(SettingsUiState(auth.currentUserEmail.orEmpty(), preferences.appearance.value))
    val state = combine(reset, preferences.appearance) { current, mode -> current.copy(appearance = mode) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, reset.value)

    fun select(appearance: Appearance) = preferences.select(appearance)

    fun resetPassword() {
        val email = reset.value.email
        if (reset.value.sending || uid == null || auth.currentUserId != uid ||
            email.isBlank() || auth.currentUserEmail != email) return
        reset.update { it.copy(sending = true, message = null, failed = false) }
        viewModelScope.launch {
            val result = try {
                auth.sendPasswordResetEmail(email)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                AuthResult.Error(AuthError.Unknown)
            }
            val error = (result as? AuthResult.Error)?.error?.takeUnless { it == AuthError.UserNotFound }
            reset.update { it.copy(sending = false, failed = error != null,
                message = error?.toUserMessage() ?: UiText.res(R.string.settings_reset_sent, email)) }
        }
    }
}
