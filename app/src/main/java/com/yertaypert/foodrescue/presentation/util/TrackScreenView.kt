package com.yertaypert.foodrescue.presentation.util

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.yertaypert.foodrescue.presentation.AnalyticsViewModel

/**
 * Logs one Firebase Analytics SCREEN_VIEW event when the destination is composed.
 * Used from routes so stateless screen previews never touch Firebase.
 */
@Composable
fun TrackScreenView(
    screenName: String,
    viewModel: AnalyticsViewModel = hiltViewModel()
) {
    LaunchedEffect(Unit) {
        viewModel.logScreenView(screenName)
    }
}
