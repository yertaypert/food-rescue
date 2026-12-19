package com.yertaypert.foodrescue.presentation.screens

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.yertaypert.foodrescue.domain.model.AccountType
import com.yertaypert.foodrescue.domain.model.UserProfile
import com.yertaypert.foodrescue.domain.repository.AuthError
import com.yertaypert.foodrescue.domain.repository.AuthRepository
import com.yertaypert.foodrescue.domain.repository.AuthResult
import com.yertaypert.foodrescue.domain.repository.UserProfileRepository
import com.yertaypert.foodrescue.R
import com.yertaypert.foodrescue.presentation.util.AuthValidation
import com.yertaypert.foodrescue.presentation.util.PendingProfileSaver
import com.yertaypert.foodrescue.presentation.util.ProfileSaveOutcome
import com.yertaypert.foodrescue.presentation.util.UiText
import com.yertaypert.foodrescue.presentation.util.toUserMessage
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject


@HiltViewModel
class SignUpViewModel @Inject constructor(
    private val authRepository: AuthRepository,
    private val userProfileRepository: UserProfileRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(SignUpUiState())
    val uiState: StateFlow<SignUpUiState> = _uiState.asStateFlow()
    private val profileSaver = PendingProfileSaver(authRepository, userProfileRepository)

    fun onNameChange(value: String) = _uiState.update {
        if (it.profileSavePending) it else it.copy(name = value, nameError = null, submitError = null)
    }

    fun onEmailChange(value: String) = _uiState.update {
        if (it.profileSavePending) it else it.copy(email = value, emailError = null, submitError = null)
    }

    fun onPasswordChange(value: String) = _uiState.update {
        if (it.profileSavePending) it else it.copy(password = value, passwordError = null, submitError = null)
    }

    fun onSubmit() {
        val state = _uiState.value
        if (state.isSubmitting) return
        if (profileSaver.pending != null) {
            _uiState.update { it.copy(isSubmitting = true, submitError = null) }
            viewModelScope.launch { savePendingProfile() }
            return
        }

        val name = state.name.trim()
        val email = state.email.trim()
        val nameError = AuthValidation.nameError(name)?.let { UiText.res(it) }
        val emailError = AuthValidation.emailError(email)?.let { UiText.res(it) }
        val passwordError = AuthValidation.signUpPasswordError(state.password)?.let { UiText.res(it) }
        if (nameError != null || emailError != null || passwordError != null) {
            _uiState.update {
                it.copy(
                    nameError = nameError,
                    emailError = emailError,
                    passwordError = passwordError
                )
            }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, submitError = null) }
            val result = try {
                authRepository.signUp(email, state.password, name)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                AuthResult.Error(AuthError.Unknown)
            }
            when (result) {
                AuthResult.Success -> {
                    profileSaver.remember(authRepository.currentUserId?.let { uid ->
                        UserProfile(
                            uid = uid,
                            email = email,
                            accountType = AccountType.USER,
                            displayName = name
                        )
                    })
                    savePendingProfile()
                }
                is AuthResult.Error -> _uiState.update {
                    it.copy(isSubmitting = false, submitError = result.error.toUserMessage())
                }
            }
        }
    }

    fun consumeAccountCreated() = _uiState.update { it.copy(isAccountCreated = false) }

    private suspend fun savePendingProfile() {
        val outcome = profileSaver.save()
        _uiState.update {
            it.copy(
                password = "",
                isSubmitting = false,
                isAccountCreated = outcome == ProfileSaveOutcome.Saved,
                profileSavePending = outcome == ProfileSaveOutcome.Retry,
                submitError = when (outcome) {
                    ProfileSaveOutcome.Saved -> null
                    ProfileSaveOutcome.SignInAgain -> UiText.res(R.string.auth_profile_sign_in_again)
                    ProfileSaveOutcome.Retry -> UiText.res(R.string.auth_profile_retry_save)
                }
            )
        }
    }
}
