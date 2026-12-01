package com.yertaypert.foodrescue.data.firestore

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.ServerTimestamp
import com.yertaypert.foodrescue.domain.model.Claim
import com.yertaypert.foodrescue.domain.model.Listing

/**
 * Firestore representation of a claim: `users/{uid}/claims/{listingId}`.
 *
 * All constructor parameters have defaults so Firestore can instantiate the class
 * reflectively; [Keep] protects it from shrinking in release builds.
 */
@Keep
data class ClaimDocument(
    @DocumentId val id: String = "",
    val listingId: Int = 0,
    val title: String = "",
    val giverName: String = "",
    val pickedUp: Boolean = false,
    @ServerTimestamp val claimedAt: Timestamp? = null
)

fun ClaimDocument.toDomain(): Claim = Claim(
    id = id,
    listingId = listingId,
    title = title,
    giverName = giverName,
    pickedUp = pickedUp,
    claimedAtMillis = claimedAt?.toDate()?.time
)

fun Listing.toClaimDocument(): ClaimDocument = ClaimDocument(
    listingId = id,
    title = title,
    giverName = giverName
)
