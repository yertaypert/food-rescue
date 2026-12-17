package com.yertaypert.foodrescue.domain.notifications

import com.yertaypert.foodrescue.domain.model.ListingStatus

interface GiverAlerts {
    suspend fun setAccount(uid: String?)
    suspend fun listen(uid: String)
    suspend fun poll(uid: String)
}

internal data class GiverListing(
    val title: String,
    val deadline: Long,
    val status: ListingStatus,
    val reservationId: String
)

internal enum class GiverChange { Reserved, Cancelled, Baseline, Clear, Unchanged }

internal fun GiverListing.change(previousId: String?, now: Long, initialized: Boolean): GiverChange = when {
    deadline <= now -> GiverChange.Clear
    status == ListingStatus.Available && previousId != null -> GiverChange.Cancelled
    status != ListingStatus.Reserved || reservationId.isBlank() -> GiverChange.Clear
    !initialized -> GiverChange.Baseline
    reservationId == previousId -> GiverChange.Unchanged
    else -> GiverChange.Reserved
}
