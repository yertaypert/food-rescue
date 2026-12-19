package com.yertaypert.foodrescue.presentation.screens

import com.yertaypert.foodrescue.presentation.util.UiText
import com.yertaypert.foodrescue.domain.model.Listing

sealed interface DetailUiState {
    data object Loading : DetailUiState

    data object NotFound : DetailUiState

    data class Success(
        val listing: Listing,
        val isAuthDialogVisible: Boolean = false,
        val reservationId: String? = null,
        val isClaiming: Boolean = false,
        val canReserve: Boolean = true,
        val claimError: UiText? = null,
        val now: Long = System.currentTimeMillis(),
        val pickupInstructions: PickupInstructionsUiState? = null
    ) : DetailUiState {
        val isClaimed: Boolean get() = reservationId != null
    }

    data class Error(val message: UiText) : DetailUiState
}

data class PickupInstructionsUiState(
    val userId: String,
    val text: String? = null,
    val loadFailed: Boolean = false
)
