package com.yertaypert.foodrescue.domain.analytics

import com.yertaypert.foodrescue.domain.model.Listing

interface AnalyticsLogger {
    fun logScreenView(screenName: String)

    fun logClaimCreated(listing: Listing)
}
