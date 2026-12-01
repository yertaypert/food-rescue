package com.yertaypert.foodrescue.presentation.screens

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.yertaypert.foodrescue.domain.model.Claim
import com.yertaypert.foodrescue.domain.repository.ClaimsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

private const val TAG = "ClaimsViewModel"

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class ClaimsViewModel @Inject constructor(
    private val claimsRepository: ClaimsRepository
) : ViewModel() {

    private val retryTrigger = MutableStateFlow(0)

    /**
     * Live claims from Firestore, following the notes example:
     * `map` to the success state, `catch` to the error state, `stateIn` to expose a StateFlow.
     * The retry trigger re-subscribes after a failed snapshot listener.
     */
    val uiState: StateFlow<ClaimsUiState> = retryTrigger
        .flatMapLatest {
            claimsRepository.observeClaims()
                .map<List<Claim>, ClaimsUiState> { claims ->
                    ClaimsUiState.Success(claims)
                }
                .onStart { emit(ClaimsUiState.Loading) }
                .catch { e ->
                    Log.w(TAG, "Could not observe claims", e)
                    emit(ClaimsUiState.Error("Could not load your claims. Please try again."))
                }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = ClaimsUiState.Loading
        )

    fun onRetry() {
        retryTrigger.update { it + 1 }
    }

    fun onPickedUpChange(id: String, pickedUp: Boolean) {
        viewModelScope.launch {
            try {
                claimsRepository.setPickedUp(id, pickedUp)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Could not update claim $id", e)
            }
        }
    }

    fun onDelete(id: String) {
        viewModelScope.launch {
            try {
                claimsRepository.delete(id)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Could not delete claim $id", e)
            }
        }
    }
}
