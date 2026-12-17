package com.yertaypert.foodrescue.presentation.screens

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.yertaypert.foodrescue.domain.notifications.InboxNotification
import com.yertaypert.foodrescue.domain.repository.NotificationRepository
import com.yertaypert.foodrescue.presentation.AccountAccess
import com.yertaypert.foodrescue.presentation.SessionState
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class NotificationsUiState(
    val session: SessionState = SessionState(),
    val loading: Boolean = true,
    val loadError: Boolean = false,
    val writeError: Boolean = false,
    val items: List<InboxNotification> = emptyList(),
    val now: Long = System.currentTimeMillis()
) {
    val unreadIds = items.filterNot { it.isRead }.mapTo(mutableSetOf()) { it.id }
}

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class NotificationsViewModel @Inject constructor(
    private val repository: NotificationRepository
) : ViewModel() {
    private val account = MutableStateFlow(SessionState())
    private val retry = MutableStateFlow(0)
    private val failedWrite = MutableStateFlow<SessionState?>(null)
    private val clock = flow {
        while (true) {
            val now = System.currentTimeMillis()
            emit(now)
            delay(60_000 - now % 60_000)
        }
    }

    val state = combine(account, retry) { session, _ -> session }.flatMapLatest { session ->
        val uid = session.uid ?: return@flatMapLatest flowOf(NotificationsUiState())
        val business = session.access == AccountAccess.Business
        if (!business && session.access != AccountAccess.Regular) {
            return@flatMapLatest flowOf(NotificationsUiState(session))
        }
        combine(repository.observeHistory(uid, business), clock, failedWrite) { history, _, failure ->
            val now = System.currentTimeMillis()
            NotificationsUiState(session, loading = false, writeError = failure == session,
                items = history.events(business, now), now = now)
        }.onStart { emit(NotificationsUiState(session)) }
            .catch { error ->
                if (error is CancellationException) throw error
                emit(NotificationsUiState(session, loading = false, loadError = true))
            }
    }.flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(replayExpirationMillis = 0), NotificationsUiState())

    fun setAccount(session: SessionState) {
        if (account.value != session) failedWrite.value = null
        account.value = session
    }

    fun retry() { retry.value++ }

    fun markRead(snapshot: NotificationsUiState, item: InboxNotification? = null) {
        val uid = snapshot.session.uid ?: return
        if (snapshot.session != account.value) return
        val ids = if (item == null) snapshot.unreadIds else snapshot.unreadIds.intersect(setOf(item.id))
        if (ids.isEmpty()) return
        failedWrite.value = null
        viewModelScope.launch {
            try {
                repository.markRead(uid, ids)
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                if (account.value == snapshot.session) failedWrite.value = snapshot.session
            }
        }
    }
}
