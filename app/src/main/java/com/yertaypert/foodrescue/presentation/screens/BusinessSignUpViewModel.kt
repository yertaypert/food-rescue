package com.yertaypert.foodrescue.presentation.screens

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.yertaypert.foodrescue.R
import com.yertaypert.foodrescue.domain.model.AccountType
import com.yertaypert.foodrescue.domain.model.UserProfile
import com.yertaypert.foodrescue.domain.repository.AuthError
import com.yertaypert.foodrescue.domain.repository.AuthRepository
import com.yertaypert.foodrescue.domain.repository.AuthResult
import com.yertaypert.foodrescue.domain.repository.UserProfileRepository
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
class BusinessSignUpViewModel @Inject constructor(
    private val authRepository: AuthRepository,
    private val userProfileRepository: UserProfileRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(BusinessSignUpUiState())
    val uiState: StateFlow<BusinessSignUpUiState> = _uiState.asStateFlow()
    private val profileSaver = PendingProfileSaver(authRepository, userProfileRepository)

    fun onBusinessNameChange(value: String) = _uiState.update {
        if (it.profileSavePending) it else it.copy(businessName = value, businessNameError = null, submitError = null)
    }

    fun onBusinessTypeChange(value: String) = _uiState.update {
        if (it.profileSavePending) it else it.copy(businessType = value)
    }

    fun onAddressChange(value: String) = _uiState.update {
        if (it.profileSavePending) it else it.copy(address = value, addressError = null, submitError = null)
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

        val businessName = state.businessName.trim()
        val address = state.address.trim()
        val email = state.email.trim()
        val businessNameError = AuthValidation.nameError(
            businessName,
            emptyMessage = R.string.auth_validation_enter_business_name
        )?.let { UiText.res(it) }
        val addressError = AuthValidation.registrationAddressError(address)?.let { UiText.res(it) }
        val emailError = AuthValidation.emailError(email)?.let { UiText.res(it) }
        val passwordError = AuthValidation.signUpPasswordError(state.password)?.let { UiText.res(it) }
        if (businessNameError != null || addressError != null ||
            emailError != null || passwordError != null
        ) {
            _uiState.update {
                it.copy(
                    businessNameError = businessNameError,
                    addressError = addressError,
                    emailError = emailError,
                    passwordError = passwordError
                )
            }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, submitError = null) }
            val result = try {
                authRepository.signUp(email, state.password, businessName)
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
                            accountType = AccountType.BUSINESS,
                            displayName = businessName,
                            businessType = state.businessType,
                            address = address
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
