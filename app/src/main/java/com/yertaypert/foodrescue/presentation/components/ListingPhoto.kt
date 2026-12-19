package com.yertaypert.foodrescue.presentation.components
import androidx.compose.ui.res.stringResource

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import com.yertaypert.foodrescue.R
import com.yertaypert.foodrescue.domain.model.Category
import com.yertaypert.foodrescue.domain.model.Listing
import com.yertaypert.foodrescue.domain.repository.MAX_PHOTO_BYTES
import com.yertaypert.foodrescue.domain.repository.PhotoRepository
import com.yertaypert.foodrescue.presentation.theme.Spacing
import com.yertaypert.foodrescue.presentation.util.labelRes
import com.yertaypert.foodrescue.presentation.util.pickupDurationLabel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

internal val Category.illustration: Int
    get() = when (this) {
        Category.Bakery -> R.drawable.food_bakery
        Category.Produce -> R.drawable.food_produce
        Category.Meals -> R.drawable.food_meals
        Category.Drinks -> R.drawable.food_drinks
        Category.Dairy -> R.drawable.food_dairy
    }

@Singleton
class ListingPhotoLoader @Inject constructor(private val photos: PhotoRepository) {
    private val cache = object : LruCache<String, Bitmap>(16 * 1024 * 1024) {
        override fun sizeOf(key: String, value: Bitmap) = value.allocationByteCount
    }
    // The carousel and main list often request the same ID at once.
    private val locks = Array(8) { Mutex() }

    suspend fun load(id: String): Bitmap? = withContext(Dispatchers.IO) {
        locks[id.hashCode() and 7].withLock {
            cache.get(id)?.let { return@withLock it }
            try {
                val bytes = photos.readJpeg(id) ?: return@withLock null
                if (bytes.size !in 1..MAX_PHOTO_BYTES) return@withLock null
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
                if (bounds.outWidth !in 1..1024 || bounds.outHeight !in 1..1024) return@withLock null
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.also { cache.put(id, it) }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                null
            }
        }
    }
}

internal val LocalPhotoLoader = staticCompositionLocalOf<ListingPhotoLoader?> { null }

@Composable
internal fun ListingPhoto(listing: Listing, ratio: Float = 16f / 9f, feedCard: Boolean = false, showCountdown: Boolean = true) {
    val loader = LocalPhotoLoader.current
    var photo by remember(listing.id, listing.hasPhoto, loader) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(listing.id, listing.hasPhoto, loader) {
        if (listing.hasPhoto) photo = loader?.load(listing.id)
    }
    val urgent = listing.minutesLeft < 10
    Box(Modifier.fillMaxWidth().aspectRatio(ratio).background(listing.category.containerColor())) {
        val image = photo
        if (image != null) {
            Image(image.asImageBitmap(), listing.title, Modifier.matchParentSize(), contentScale = ContentScale.Crop)
        } else {
            Image(painterResource(listing.category.illustration), stringResource(listing.category.labelRes()),
                Modifier.matchParentSize(), contentScale = ContentScale.Fit)
        }
        if (!showCountdown) return@Box
        if (feedCard) {
            FeedCountdown(listing.minutesLeft, Modifier.align(Alignment.TopStart).padding(Spacing.sm))
            return@Box
        }
        val colors = MaterialTheme.colorScheme
        Surface(
            modifier = Modifier.align(Alignment.BottomStart).padding(Spacing.md),
            shape = MaterialTheme.shapes.small,
            color = if (urgent) colors.error else colors.surface,
            contentColor = if (urgent) colors.onError else colors.onSurface
        ) {
            Text(
                stringResource(R.string.feed_ends_in, pickupDurationLabel(listing.minutesLeft)),
                Modifier.padding(horizontal = Spacing.sm, vertical = Spacing.xs),
                style = MaterialTheme.typography.labelMedium
            )
        }
    }
}
