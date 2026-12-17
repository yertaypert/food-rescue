package com.yertaypert.foodrescue.data.notifications

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.FirebaseFirestoreException.Code
import com.yertaypert.foodrescue.domain.notifications.ReminderAction
import com.yertaypert.foodrescue.domain.notifications.reminderAction
import com.yertaypert.foodrescue.domain.repository.AuthRepository
import com.yertaypert.foodrescue.domain.repository.ListingRepository
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.first

class PickupReminderWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    @EntryPoint
    @InstallIn(SingletonComponent::class)
    interface Dependencies {
        fun auth(): AuthRepository
        fun listings(): ListingRepository
    }

    override suspend fun doWork(): Result {
        val uid = inputData.getString("uid") ?: return Result.failure()
        val id = inputData.getString("id") ?: return Result.failure()
        val deadline = inputData.getLong("deadline", 0)
        if (System.currentTimeMillis() >= deadline) return Result.success()

        val dependencies = EntryPointAccessors.fromApplication(applicationContext, Dependencies::class.java)
        val auth = dependencies.auth()
        if (auth.observeUserId().first() != uid) return Result.success()
        val reservation = try {
            dependencies.listings().getReservationForReminder(uid, id) ?: return Result.success()
        } catch (error: FirebaseFirestoreException) {
            return if (error.code in setOf(Code.NOT_FOUND, Code.PERMISSION_DENIED, Code.UNAUTHENTICATED) ||
                System.currentTimeMillis() >= deadline) Result.success() else Result.retry()
        }

        currentCoroutineContext().ensureActive()
        if (auth.currentUserId != uid) return Result.success()
        return when (reservation.reminderAction(System.currentTimeMillis())) {
            ReminderAction.Cancel -> Result.success()
            ReminderAction.Schedule -> Result.retry()
            ReminderAction.KeepPending -> {
                NotificationHelper.showReminder(applicationContext, uid, reservation)
                Result.success()
            }
        }
    }
}
