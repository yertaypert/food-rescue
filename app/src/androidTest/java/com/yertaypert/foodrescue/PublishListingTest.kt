package com.yertaypert.foodrescue

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.lifecycle.viewmodel.compose.viewModel
import com.yertaypert.foodrescue.domain.model.Category
import com.yertaypert.foodrescue.domain.model.Listing
import com.yertaypert.foodrescue.domain.model.ListingDraft
import com.yertaypert.foodrescue.domain.model.Reservation
import com.yertaypert.foodrescue.domain.repository.ListingRepository
import com.yertaypert.foodrescue.domain.usecase.ListingValidationError
import com.yertaypert.foodrescue.domain.usecase.PublishListingUseCase
import com.yertaypert.foodrescue.presentation.screens.MyListingsViewModel
import com.yertaypert.foodrescue.presentation.screens.PickupPublishResult
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import java.time.LocalDateTime

class PublishListingTest {
    @get:Rule val compose = createComposeRule()
    private val writes = mutableListOf<ListingDraft>()
    private var result = CompletableDeferred<Unit>()
    private val repository = object : ListingRepository by UnusedListingRepository {
        override fun observeMyListings() = flowOf(emptyList<Listing>())
        override fun observeReservations() = flowOf(emptyList<Reservation>())
        override fun observePublishingApproval(userId: String?) = flowOf(true)
        override suspend fun publish(draft: ListingDraft) {
            writes.add(draft)
            result.await()
        }
    }
    private val publish = PublishListingUseCase(repository)

    @Test fun invalidDraftNeverWritesAndValidDraftPreservesPhotoAndTrimsText() = runBlocking {
        result.complete(Unit)
        val photo = byteArrayOf(1, 2)
        val draft = ListingDraft(" Bread ", " One loaf ", Category.Bakery, "store", 50, 100, "  ", photo)
        assertEquals(ListingValidationError.Address, publish(draft.copy(addressId = ""), 40))
        assertEquals(ListingValidationError.DeadlineExpired, publish(draft, 100))
        assertTrue(writes.isEmpty())
        assertNull(publish(draft, 40))
        assertEquals(draft.copy(title = "Bread", description = "One loaf", pickupInstructions = null), writes.single())
    }

    @Test fun expiredWindowAndDuplicateTapsDoNotWriteAndRetryCanSucceed() {
        lateinit var model: MyListingsViewModel
        compose.setContent {
            model = viewModel<MyListingsViewModel> { MyListingsViewModel(repository, publish) }
        }
        compose.waitUntil(5000) { model.state.value.approved }
        val end = LocalDateTime.now().plusHours(1)
        fun submit(deadline: LocalDateTime) =
            model.publish("Bread", "One loaf", Category.Bakery, "store", null, deadline, " Side door ")
        compose.runOnIdle {
            assertEquals(PickupPublishResult.DeadlineExpired, submit(end.minusHours(2)))
            assertTrue(writes.isEmpty())
            submit(end)
            submit(end)
            assertEquals("Side door", writes.single().pickupInstructions)
            assertFalse(model.state.value.published)
            result.completeExceptionally(IllegalStateException("offline"))
        }
        compose.waitUntil(5000) { !model.state.value.busy }
        compose.runOnIdle {
            assertNotNull(model.state.value.actionError)
            assertFalse(model.state.value.published)
            result = CompletableDeferred(Unit)
            submit(end)
        }
        compose.waitUntil(5000) { model.state.value.published }
        assertNull(model.state.value.actionError)
        assertEquals(2, writes.size)
    }
}
