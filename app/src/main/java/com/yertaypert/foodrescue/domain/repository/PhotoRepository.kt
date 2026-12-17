package com.yertaypert.foodrescue.domain.repository

const val MAX_PHOTO_BYTES = 150 * 1024

interface PhotoRepository {
    suspend fun readJpeg(listingId: String): ByteArray?
}
