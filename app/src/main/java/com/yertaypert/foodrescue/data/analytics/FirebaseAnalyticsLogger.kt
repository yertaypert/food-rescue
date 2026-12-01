package com.yertaypert.foodrescue.data.analytics

import com.google.firebase.analytics.FirebaseAnalytics
import com.google.firebase.analytics.logEvent
import com.yertaypert.foodrescue.domain.analytics.AnalyticsLogger
import com.yertaypert.foodrescue.domain.model.Listing
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

private const val EVENT_CLAIM_CREATED = "claim_created"
private const val PARAM_LENGTH = "length"
private const val PARAM_LISTING_ID = "listing_id"
private const val PARAM_CATEGORY = "category"
private const val LONG_TITLE_THRESHOLD = 50

@Singleton
class FirebaseAnalyticsLogger @Inject constructor(
    private val analytics: FirebaseAnalytics
) : AnalyticsLogger {

    override fun logScreenView(screenName: String) {
        analytics.logEvent(FirebaseAnalytics.Event.SCREEN_VIEW) {
            param(FirebaseAnalytics.Param.SCREEN_NAME, screenName)
        }
    }

    override fun logClaimCreated(listing: Listing) {
        analytics.logEvent(EVENT_CLAIM_CREATED) {
            param(
                PARAM_LENGTH,
                if (listing.title.length > LONG_TITLE_THRESHOLD) "long" else "short"
            )
            param(PARAM_LISTING_ID, listing.id.toString())
            param(PARAM_CATEGORY, listing.category.name.lowercase(Locale.US))
        }
    }
}
