package com.yertaypert.foodrescue

import android.app.Application
import com.yertaypert.foodrescue.data.notifications.NotificationHelper
import dagger.hilt.android.HiltAndroidApp

@HiltAndroidApp
class FoodRescueApplication : Application() {

    override fun onCreate() {
        super.onCreate()
        NotificationHelper.createChannel(this)
    }
}
