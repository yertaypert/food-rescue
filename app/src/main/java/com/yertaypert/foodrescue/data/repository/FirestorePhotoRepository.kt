package com.yertaypert.foodrescue.data.repository

import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Source
import com.yertaypert.foodrescue.domain.repository.PhotoRepository
import kotlinx.coroutines.tasks.await
import javax.inject.Inject

class FirestorePhotoRepository @Inject constructor(
    private val firestore: FirebaseFirestore
) : PhotoRepository {
    override suspend fun readJpeg(listingId: String): ByteArray? {
        val ref = firestore.collection("listingPhotos").document(listingId)
        // Photos are immutable. Reuse the SDK's disk cache across app launches.
        val cached = try {
            ref.get(Source.CACHE).await().getBlob("jpeg")
        } catch (_: FirebaseFirestoreException) {
            null
        }
        return (cached ?: ref.get(Source.SERVER).await().getBlob("jpeg"))?.toBytes()
    }
}
