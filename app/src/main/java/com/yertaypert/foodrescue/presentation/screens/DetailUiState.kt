package com.yertaypert.foodrescue.presentation.screens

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
        val claimError: String? = null,
        val pickupWindowLabel: String = listing.pickupWindow,
        val pickupInstructions: String? = null,
        val pickupInstructionsError: Boolean = false
    ) : DetailUiState {
        val isClaimed: Boolean get() = reservationId != null
    }

    data class Error(val message: String) : DetailUiState
}

data class PickupInstructionsUiState(
    val userId: String? = null,
    val text: String? = null,
    val loadFailed: Boolean = false
)
