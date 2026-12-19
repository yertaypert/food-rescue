package com.yertaypert.foodrescue.presentation.screens

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.yertaypert.foodrescue.R
import com.yertaypert.foodrescue.domain.model.Category
import com.yertaypert.foodrescue.domain.repository.AuthRepository
import com.yertaypert.foodrescue.domain.repository.ListingRepository
import com.yertaypert.foodrescue.domain.repository.ListingUnavailableException
import com.yertaypert.foodrescue.presentation.components.PickupWindowSelection
import com.yertaypert.foodrescue.presentation.screens.EditListingUiState.*
import com.yertaypert.foodrescue.presentation.util.UiText
import com.yertaypert.foodrescue.presentation.util.pickupClock
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.ZoneId
import javax.inject.Inject

@HiltViewModel
internal class EditListingViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val repository: ListingRepository,
    private val auth: AuthRepository
) : ViewModel() {
    private val id: String = checkNotNull(savedStateHandle["listingId"])
    private val state = MutableStateFlow<EditListingUiState>(Loading)
    val uiState = state.asStateFlow()
    private var observation: Job? = null

    init { retry() }

    fun retry() {
        observation?.cancel()
        state.value = Loading
        observation = viewModelScope.launch {
            try {
                combine(repository.observeListing(id), repository.observePublishingApproval(), pickupClock()) {
                    listing, approved, now -> Triple(listing, approved, now)
                }.collect { (listing, approved, now) ->
                    val form = state.value as? Form
                    if (form?.saving == true || state.value == Saved || state.value == Unavailable) return@collect
                    state.value = when {
                        listing == null || !approved || listing.ownerId != auth.currentUserId ||
                            !listing.canEdit(now) -> Unavailable
                        form == null -> Form(listing, now)
                        form.original.editableDetails() != listing.editableDetails() -> Unavailable
                        else -> form.copy(now = now)
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                if (state.value == Loading || (state.value as? Form)?.saving == false) {
                    state.value = EditListingUiState.Error
                }
            }
        }
    }

    private fun edit(change: Form.() -> Form) {
        state.update { if (it is Form && !it.saving) it.change().copy(error = null) else it }
    }

    fun title(value: String) = edit { copy(title = value) }
    fun description(value: String) = edit { copy(description = value) }
    fun category(value: Category) = edit { copy(category = value) }
    fun pickup(value: PickupWindowSelection) = edit { copy(replacement = value) }

    fun save() {
        val form = state.value as? Form ?: return
        if (form.saving || !form.changed) return
        val now = System.currentTimeMillis()
        if (!form.original.canEdit(now)) {
            state.value = Unavailable
            return
        }
        val changes = form.changes(now, ZoneId.systemDefault())
        val error = foodDetailsError(form.title, form.description)
        if (error != null || changes == null) {
            state.value = form.copy(error = error ?: UiText.res(R.string.edit_listing_invalid_pickup_window))
            return
        }
        state.value = form.copy(saving = true, error = null)
        viewModelScope.launch {
            state.value = try {
                repository.editListing(form.original, changes)
                Saved
            } catch (e: CancellationException) {
                throw e
            } catch (_: ListingUnavailableException) {
                Unavailable
            } catch (_: Exception) {
                form.copy(error = UiText.res(R.string.common_save_changes_connection_error))
            }
        }
    }
}
