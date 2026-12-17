package com.yertaypert.foodrescue.data.notifications

import android.content.Context
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.yertaypert.foodrescue.domain.notifications.GiverAlerts
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CancellationException

class GiverAlertWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    @EntryPoint
    @InstallIn(SingletonComponent::class)
    interface Dependencies {
        fun alerts(): GiverAlerts
    }

    override suspend fun doWork(): Result {
        val uid = inputData.getString("uid") ?: return Result.failure()
        return try {
            EntryPointAccessors.fromApplication(applicationContext, Dependencies::class.java)
                .alerts().poll(uid)
            Result.success()
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            Log.w("GiverAlertWorker", "Could not refresh reservations", error)
            Result.retry()
        }
    }
}
