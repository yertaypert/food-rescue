package com.yertaypert.foodrescue

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.ExifInterface
import android.net.Uri
import androidx.lifecycle.SavedStateHandle
import com.yertaypert.foodrescue.presentation.screens.PhotoDraftViewModel
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import com.yertaypert.foodrescue.presentation.components.EndingSoonCarousel
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.test.platform.app.InstrumentationRegistry
import com.yertaypert.foodrescue.data.local.SampleData
import com.yertaypert.foodrescue.domain.model.Category
import com.yertaypert.foodrescue.domain.repository.MAX_PHOTO_BYTES
import com.yertaypert.foodrescue.domain.repository.PhotoRepository
import com.yertaypert.foodrescue.presentation.components.ListingCard
import com.yertaypert.foodrescue.presentation.components.ListingPhotoLoader
import com.yertaypert.foodrescue.presentation.screens.DetailScreen
import com.yertaypert.foodrescue.presentation.screens.DetailUiState
import com.yertaypert.foodrescue.presentation.screens.preparePhoto
import com.yertaypert.foodrescue.presentation.theme.FoodRescueTheme
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import java.io.File
import java.util.concurrent.atomic.AtomicInteger

class ListingPhotoTest {
    @get:Rule val compose = createComposeRule()

    @Test fun cameraUriAndGalleryDraftLifecycle() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val saved = SavedStateHandle()
        val draft = PhotoDraftViewModel(context, saved)
        val camera = compose.runOnIdle { draft.cameraUri() }
        val file = File(requireNotNull(saved.get<String>("capture")))
        val bitmap = Bitmap.createBitmap(640, 480, Bitmap.Config.ARGB_8888)
        context.contentResolver.openOutputStream(camera)!!.use {
            assertTrue(bitmap.compress(Bitmap.CompressFormat.JPEG, 90, it))
        }
        compose.runOnIdle { draft.cameraResult(true) }
        compose.waitUntil(5000) { !draft.state.value.processing }
        compose.runOnIdle {
            assertFalse(file.exists())
            assertEquals(640, draft.state.value.preview?.width)
            draft.cameraUri()
            draft.cameraResult(false)
            assertEquals(640, draft.state.value.preview?.width)
            draft.remove()
            assertNull(draft.state.value.jpeg)
            val gallery = draft.cameraUri()
            context.contentResolver.openOutputStream(gallery)!!.use {
                assertTrue(bitmap.compress(Bitmap.CompressFormat.JPEG, 85, it))
            }
            draft.select(gallery)
        }
        compose.waitUntil(5000) { !draft.state.value.processing }
        compose.runOnIdle {
            assertNotNull(draft.state.value.jpeg)
            draft.select(camera)
        }
        compose.waitUntil(5000) { !draft.state.value.processing }
        compose.runOnIdle {
            assertNotNull(draft.state.value.error)
            assertNotNull(draft.state.value.jpeg)
        }
    }

    @Test fun compressRotateStripAndSharePhoto() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val file = File.createTempFile("test", ".jpg", context.cacheDir)
        try {
            val bitmap = Bitmap.createBitmap(2560, 1280, Bitmap.Config.ARGB_8888)
            val random = java.util.Random(1)
            val row = IntArray(bitmap.width)
            repeat(bitmap.height) { y ->
                for (x in row.indices) row[x] = random.nextInt() or 0xff000000.toInt()
                bitmap.setPixels(row, 0, row.size, 0, y, row.size, 1)
            }
            file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, 95, it) }
            bitmap.recycle()
            ExifInterface(file.path).apply {
                setAttribute(ExifInterface.TAG_ORIENTATION, "6")
                setAttribute(ExifInterface.TAG_ARTIST, "Test author")
                saveAttributes()
            }
            val bytes = preparePhoto(context, Uri.fromFile(file))
            assertTrue(bytes.size in 1..MAX_PHOTO_BYTES)
            val decoded = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
            assertTrue(decoded.height in 1..1024 && decoded.height > decoded.width)
            bytes.inputStream().use { assertNull(ExifInterface(it).getAttribute(ExifInterface.TAG_ARTIST)) }

            val reads = AtomicInteger()
            val loader = ListingPhotoLoader(object : PhotoRepository {
                override suspend fun readJpeg(listingId: String): ByteArray {
                    reads.incrementAndGet()
                    delay(50)
                    return if (listingId == "food") bytes else byteArrayOf(1, 2)
                }
            })
            runBlocking {
                val first = async { loader.load("food") }
                val second = async { loader.load("food") }
                assertNotNull(first.await())
                assertSame(first.await(), second.await())
                assertSame(first.await(), loader.load("food"))
                assertEquals(1, reads.get())
                assertNull(loader.load("broken"))
            }
        } finally {
            file.delete()
        }
    }

    @Test fun listingCardOpensDetailAndBackReturnsToCard() {
        val listing = SampleData.listings.first()
        val showDetail = mutableStateOf(false)
        compose.setContent {
            FoodRescueTheme {
                if (showDetail.value) {
                    DetailScreen(
                        uiState = DetailUiState.Success(listing),
                        onBack = { showDetail.value = false },
                        onClaimClick = {},
                        onDismissAuthDialog = {},
                        onRetry = {},
                        onOpenInMaps = {},
                        onRetryPickupInstructions = {}
                    )
                } else {
                    ListingCard(listing, onClick = { showDetail.value = true })
                }
            }
        }
        compose.onNodeWithText(listing.title).assertIsDisplayed().performClick()
        compose.onAllNodesWithText(listing.title)[0].assertIsDisplayed()
        compose.onNodeWithContentDescription("Back").assertIsDisplayed().performClick()
        compose.onNodeWithContentDescription("Back").assertDoesNotExist()
        compose.onNodeWithText(listing.giverName).assertIsDisplayed()
    }

    @Test fun carouselAtLargeFontScaleShowsDeadlineAndOpensCorrectListing() {
        val listing = SampleData.listings.first().copy(minutesLeft = 125)
        var opened: String? = null
        compose.setContent {
            val density = Density(LocalDensity.current.density, fontScale = 2f)
            CompositionLocalProvider(LocalDensity provides density) {
                FoodRescueTheme(darkTheme = true) {
                    Column(Modifier.width(280.dp)) {
                        EndingSoonCarousel(listOf(listing)) { opened = it }
                    }
                }
            }
        }
        compose.onNodeWithText("Ends in 2 h 5 min", useUnmergedTree = true).assertIsDisplayed()
        compose.onNodeWithText(listing.title).assertIsDisplayed().performClick()
        compose.runOnIdle { assertEquals(listing.id, opened) }
    }

    @Test fun compactWidthAndFallbackInBothThemes() {
        val category = mutableStateOf(Category.Bakery)
        val dark = mutableStateOf(false)
        var clicks = 0
        compose.setContent {
            FoodRescueTheme(darkTheme = dark.value) {
                Column(Modifier.width(280.dp)) {
                    ListingCard(SampleData.listings.first().copy(category = category.value,
                        hasPhoto = dark.value, minutesLeft = 65, title = "Long food title ".repeat(6)),
                        onClick = { clicks++ })
                }
            }
        }
        for (item in Category.entries) {
            compose.runOnIdle { category.value = item; dark.value = !dark.value }
            compose.onNodeWithContentDescription(item.label, useUnmergedTree = true).assertIsDisplayed()
            compose.onNodeWithText("Ends in 1 h 5 min", useUnmergedTree = true).assertIsDisplayed()
        }
        compose.onNodeWithText("Golden Crumb").performClick()
        compose.runOnIdle { assertEquals(1, clicks) }
    }
}
