package com.yertaypert.foodrescue.presentation

import androidx.lifecycle.ViewModel
import com.yertaypert.foodrescue.domain.analytics.AnalyticsLogger
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject

@HiltViewModel
class AnalyticsViewModel @Inject constructor(
    private val analyticsLogger: AnalyticsLogger
) : ViewModel() {

    fun logScreenView(screenName: String) = analyticsLogger.logScreenView(screenName)
}
