package com.yertaypert.foodrescue.presentation.screens

import com.yertaypert.foodrescue.domain.model.Claim

sealed interface ClaimsUiState {
    data object Loading : ClaimsUiState

    data class Success(val claims: List<Claim>) : ClaimsUiState

    data class Error(val message: String) : ClaimsUiState
}
