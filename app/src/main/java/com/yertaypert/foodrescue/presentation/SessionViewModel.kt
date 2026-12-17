package com.yertaypert.foodrescue.presentation

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.yertaypert.foodrescue.domain.model.AccountType
import com.yertaypert.foodrescue.domain.notifications.GiverAlerts
import com.yertaypert.foodrescue.domain.notifications.PickupReminderScheduler
import com.yertaypert.foodrescue.domain.repository.AuthRepository
import com.yertaypert.foodrescue.domain.repository.ListingRepository
import com.yertaypert.foodrescue.domain.repository.UserProfileRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class AccountAccess {
    Loading, Guest, Regular, Business, MissingProfile, Error
}

data class SessionState(
    val uid: String? = null,
    val access: AccountAccess = AccountAccess.Loading,
    val approved: Boolean = false
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class SessionViewModel @Inject constructor(
    private val authRepository: AuthRepository,
    profiles: UserProfileRepository,
    listings: ListingRepository,
    private val giverAlerts: GiverAlerts,
    reminders: PickupReminderScheduler
) : ViewModel() {
    private val retry = MutableStateFlow(0)

    init {
        viewModelScope.launch {
            authRepository.observeUserId().collectLatest { uid ->
                while (true) {
                    try {
                        reminders.onAccountChanged(uid)
                        if (uid == null) break
                        listings.observeReservations().collect { reservations ->
                            if (authRepository.currentUserId == uid) reminders.reconcile(uid, reservations)
                        }
                        break
                    } catch (error: CancellationException) {
                        throw error
                    } catch (error: Exception) {
                        Log.w("SessionViewModel", "Retrying reminder sync", error)
                        delay(30_000)
                    }
                }
            }
        }
    }

    val state = authRepository.observeUserId().flatMapLatest { uid ->
        if (uid == null) {
            flowOf(SessionState(access = AccountAccess.Guest))
        } else {
            retry.flatMapLatest {
                combine(profiles.observeAccountType(uid), listings.observePublishingApproval(uid)) { role, approved ->
                    val access = when {
                        approved || role == AccountType.BUSINESS -> AccountAccess.Business
                        role == AccountType.USER -> AccountAccess.Regular
                        else -> AccountAccess.MissingProfile
                    }
                    SessionState(uid, access, approved)
                }.onStart { emit(SessionState(uid)) }
                    .catch { error ->
                        Log.w("SessionViewModel", "Could not load account access", error)
                        emit(SessionState(uid, AccountAccess.Error))
                    }
            }
        }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, SessionState())

    private val foreground = MutableStateFlow(false)

    init {
        viewModelScope.launch {
            combine(state, foreground) { session, active -> session to active }
                .collectLatest { (session, active) ->
                    if (session.access == AccountAccess.Loading) return@collectLatest
                    val uid = session.uid.takeIf { session.access == AccountAccess.Business }
                    while (true) {
                        try {
                            giverAlerts.setAccount(uid)
                            if (uid != null && active) giverAlerts.listen(uid)
                            break
                        } catch (error: CancellationException) {
                            throw error
                        } catch (error: Exception) {
                            Log.w("SessionViewModel", "Retrying giver alerts", error)
                            delay(30_000)
                        }
                    }
                }
        }
    }

    fun setForeground(active: Boolean) { foreground.value = active }

    fun isSignedIn(): Boolean = authRepository.currentUserId != null

    fun retryAccountAccess() = retry.update { it + 1 }
}
