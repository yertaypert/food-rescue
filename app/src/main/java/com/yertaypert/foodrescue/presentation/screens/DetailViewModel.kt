package com.yertaypert.foodrescue.presentation.screens

import android.util.Log
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.yertaypert.foodrescue.domain.analytics.AnalyticsLogger
import com.yertaypert.foodrescue.domain.repository.AuthRepository
import com.yertaypert.foodrescue.domain.repository.ClaimsRepository
import com.yertaypert.foodrescue.domain.repository.FavouritesRepository
import com.yertaypert.foodrescue.domain.repository.ListingRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import retrofit2.HttpException
import java.io.IOException
import javax.inject.Inject

private const val TAG = "DetailViewModel"

@HiltViewModel
class DetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val listingRepository: ListingRepository,
    private val favouritesRepository: FavouritesRepository,
    private val claimsRepository: ClaimsRepository,
    private val authRepository: AuthRepository,
    private val analyticsLogger: AnalyticsLogger
) : ViewModel() {

    val listingId: Int = checkNotNull(savedStateHandle["listingId"])

    private val _uiState = MutableStateFlow<DetailUiState>(DetailUiState.Loading)
    val uiState: StateFlow<DetailUiState> = _uiState.asStateFlow()

    private var favouriteIds: Set<Int> = emptySet()

    init {
        Log.d(TAG, "init($listingId)")
        loadListing()
        viewModelScope.launch {
            favouritesRepository.favouriteIds.collect { ids ->
                favouriteIds = ids
                (_uiState.value as? DetailUiState.Success)?.let { state ->
                    _uiState.value = state.copy(isFavourite = listingId in ids)
                }
            }
        }
    }

    fun onFavouriteClick() {
        favouritesRepository.toggleFavourite(listingId)
    }

    fun onClaimClick() {
        val state = _uiState.value as? DetailUiState.Success ?: return
        if (authRepository.currentUserId == null) {
            _uiState.value = state.copy(isAuthDialogVisible = true)
            return
        }
        if (state.isClaimed || state.isClaiming) return

        viewModelScope.launch {
            val current = _uiState.value as? DetailUiState.Success ?: return@launch
            _uiState.value = current.copy(isClaiming = true, claimError = null)
            try {
                claimsRepository.claim(current.listing)
                analyticsLogger.logClaimCreated(current.listing)
                (_uiState.value as? DetailUiState.Success)?.let {
                    _uiState.value = it.copy(isClaimed = true, isClaiming = false)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Could not claim listing ${current.listing.id}", e)
                (_uiState.value as? DetailUiState.Success)?.let {
                    _uiState.value = it.copy(
                        isClaiming = false,
                        claimError = "Could not save your claim. Check your connection and try again."
                    )
                }
            }
        }
    }

    fun onAuthDialogDismiss() {
        (_uiState.value as? DetailUiState.Success)?.let { state ->
            _uiState.value = state.copy(isAuthDialogVisible = false)
        }
    }

    fun onRetry() = loadListing()

    private fun loadListing() {
        viewModelScope.launch {
            _uiState.value = DetailUiState.Loading
            try {
                val listing = listingRepository.getListing(listingId)
                _uiState.value = if (listing == null) {
                    DetailUiState.NotFound
                } else {
                    DetailUiState.Success(
                        listing = listing,
                        isFavourite = listingId in favouriteIds,
                        isClaimed = claimsRepository.isClaimed(listingId)
                    )
                }
            } catch (e: IOException) {
                _uiState.value = DetailUiState.Error(
                    "No internet connection. Check your connection and try again."
                )
            } catch (e: HttpException) {
                _uiState.value = DetailUiState.Error(
                    "Server error (${e.code()}). Please try again later."
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.value = DetailUiState.Error(
                    "Something went wrong. Please try again."
                )
            }
        }
    }

    override fun onCleared() {
        Log.d(TAG, "onCleared")
        super.onCleared()
    }
}
