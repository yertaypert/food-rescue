package com.yertaypert.foodrescue.presentation.screens

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.yertaypert.foodrescue.R
import com.yertaypert.foodrescue.domain.repository.AuthRepository
import com.yertaypert.foodrescue.domain.repository.UserProfileRepository
import com.yertaypert.foodrescue.presentation.util.AuthValidation
import com.yertaypert.foodrescue.presentation.util.UiText
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class EditProfileUiState(
    val original: ProfileUiState,
    val name: String = original.profile?.displayName.orEmpty(),
    val type: String = original.profile?.businessType.orEmpty(),
    val address: String = original.profile?.address.orEmpty(),
    val saving: Boolean = false,
    val error: UiText? = null,
    val saved: Boolean = false
) {
    val changed get() = if (original.business) {
        type != original.profile?.businessType.orEmpty() || address.trim() != original.profile?.address.orEmpty()
    } else name.trim() != original.profile?.displayName.orEmpty()

    val fieldError: UiText? get() = when {
        !original.business -> AuthValidation.nameError(name.trim())?.let { UiText.res(it) }
        type !in BUSINESS_TYPES -> UiText.res(R.string.edit_profile_choose_business_type)
        else -> AuthValidation.registrationAddressError(address)?.let { UiText.res(it) }
    }
    val canSave get() = changed && fieldError == null && !saving && !saved
}

@HiltViewModel
class EditProfileViewModel @Inject constructor(
    private val profiles: UserProfileRepository,
    private val auth: AuthRepository
) : ViewModel() {
    private val state = MutableStateFlow<EditProfileUiState?>(null)
    val uiState = state.asStateFlow()

    fun start(profile: ProfileUiState) {
        if (state.value == null && profile.profile != null) state.value = EditProfileUiState(profile)
    }

    fun edit(form: EditProfileUiState) {
        if (state.value?.saving == false) state.value = form.copy(error = null)
    }

    fun save() {
        val form = state.value ?: return
        val uid = form.original.profile?.uid ?: return
        if (auth.currentUserId != uid || !form.canSave) return
        state.value = form.copy(saving = true, error = null)
        viewModelScope.launch {
            var nameSaved = false
            try {
                if (form.original.business) {
                    profiles.updateBusiness(uid, form.type, form.address.trim())
                } else {
                    val name = form.name.trim()
                    profiles.updateName(uid, name)
                    nameSaved = true
                    auth.updateDisplayName(uid, name)
                }
                state.value = form.copy(saved = true)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                state.value = form.copy(error = if (nameSaved)
                    UiText.res(R.string.edit_profile_name_saved_sync_error)
                else UiText.res(R.string.common_save_changes_connection_error))
            }
        }
    }
}
