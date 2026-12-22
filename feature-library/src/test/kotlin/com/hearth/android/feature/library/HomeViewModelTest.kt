package com.hearth.android.feature.library

import com.hearth.android.core.api.HomeRepository
import com.hearth.android.core.model.HomeShelves
import com.hearth.android.core.model.MediaItemSummary
import com.hearth.android.core.model.MediaItemType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModelTest {
    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `empty shelves emit Empty state`() =
        runTest {
            val vm = HomeViewModel(FakeHomeRepo { Result.success(HomeShelves()) })
            advanceUntilIdle()
            assertEquals(HomeUiState.Empty, vm.uiState.value)
        }

    @Test
    fun `non-empty shelves emit Loaded state`() =
        runTest {
            val shelves =
                HomeShelves(
                    continueWatching = listOf(MediaItemSummary("1", "Frieren", type = MediaItemType.SERIES)),
                )
            val vm = HomeViewModel(FakeHomeRepo { Result.success(shelves) })
            advanceUntilIdle()
            assertEquals(HomeUiState.Loaded(shelves), vm.uiState.value)
        }

    @Test
    fun `cached shelves render before network refresh completes`() =
        runTest {
            val cached =
                HomeShelves(
                    continueWatching = listOf(MediaItemSummary("1", "Cached", type = MediaItemType.SERIES)),
                )
            val fresh =
                HomeShelves(
                    continueWatching = listOf(MediaItemSummary("2", "Fresh", type = MediaItemType.SERIES)),
                )
            val vm =
                HomeViewModel(
                    FakeHomeRepo(
                        cached = cached,
                        block = { Result.success(fresh) },
                    ),
                )
            advanceUntilIdle()
            assertEquals(HomeUiState.Loaded(fresh, isRefreshing = false), vm.uiState.value)
        }

    @Test
    fun `removeFromContinueWatching immediately removes item and empties state when last`() =
        runTest {
            val shelves =
                HomeShelves(
                    continueWatching = listOf(MediaItemSummary("1", "Frieren", type = MediaItemType.SERIES)),
                )
            val vm = HomeViewModel(FakeHomeRepo { Result.success(shelves) })
            advanceUntilIdle()

            vm.removeFromContinueWatching("1")

            assertEquals(HomeUiState.Empty, vm.uiState.value)
        }

    @Test
    fun `removeFromContinueReading immediately removes only matching book`() =
        runTest {
            val book1 = MediaItemSummary("b1", "Spice and Wolf", type = MediaItemType.BOOK)
            val book2 = MediaItemSummary("b2", "Ascendance of a Bookworm", type = MediaItemType.BOOK)
            val shelves = HomeShelves(continueReading = listOf(book1, book2))
            val vm = HomeViewModel(FakeHomeRepo { Result.success(shelves) })
            advanceUntilIdle()

            vm.removeFromContinueReading("b1")

            assertEquals(
                HomeUiState.Loaded(HomeShelves(continueReading = listOf(book2))),
                vm.uiState.value,
            )
        }

    @Test
    fun `network failure with cached shelves keeps cached content`() =
        runTest {
            val cached =
                HomeShelves(
                    continueWatching = listOf(MediaItemSummary("1", "Cached", type = MediaItemType.SERIES)),
                )
            val vm =
                HomeViewModel(
                    FakeHomeRepo(
                        cached = cached,
                        block = { Result.failure(IllegalStateException("Offline")) },
                    ),
                )
            advanceUntilIdle()
            assertEquals(
                HomeUiState.Loaded(cached, isRefreshing = false, refreshErrorMessage = "Offline"),
                vm.uiState.value,
            )
        }

    private class FakeHomeRepo(
        private val cached: HomeShelves? = null,
        private val block: suspend () -> Result<HomeShelves>,
    ) : HomeRepository {
        override suspend fun getCachedHomeShelves(limit: Int): HomeShelves? = cached

        override suspend fun getHomeShelves(limit: Int): Result<HomeShelves> = block()
    }
}
