package com.yertaypert.foodrescue.domain.model

/**
 * A listing claimed by the signed-in user.
 *
 * The listing fields are snapshotted at claim time so the list still renders even
 * if the remote feed changes or the listing disappears.
 */
data class Claim(
    val id: String = "",
    val listingId: Int = 0,
    val title: String = "",
    val giverName: String = "",
    val pickedUp: Boolean = false,
    val claimedAtMillis: Long? = null
)
