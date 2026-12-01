package com.hearth.android.feature.library

import com.hearth.android.core.api.LibraryItemsRepository
import com.hearth.android.core.model.Library
import com.hearth.android.core.model.LibraryType
import com.hearth.android.core.model.MediaItemSummary
import com.hearth.android.core.model.MediaItemType
import com.hearth.android.core.model.PagedItems
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class LibraryItemsViewModelTest {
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
    fun `openLibrary and loadNextPage append deduplicated items`() =
        runTest {
            val library = Library("lib-1", "Anime", LibraryType.TV)
            val repo =
                FakeItemsRepo { _, cursor, _ ->
                    if (cursor == null) {
                        Result.success(
                            PagedItems(
                                items = listOf(MediaItemSummary("1", "Show 1", type = MediaItemType.SERIES)),
                                nextCursor = "c2",
                                hasMore = true,
                            ),
                        )
                    } else {
                        Result.success(
                            PagedItems(
                                items =
                                    listOf(
                                        MediaItemSummary("1", "Show 1", type = MediaItemType.SERIES),
                                        MediaItemSummary("2", "Show 2", type = MediaItemType.SERIES),
                                    ),
                                nextCursor = null,
                                hasMore = false,
                            ),
                        )
                    }
                }
            val vm = LibraryItemsViewModel(repo)
            vm.openLibrary(library)
            advanceUntilIdle()
            assertEquals(1, vm.uiState.value.items.size)

            vm.loadNextPage()
            advanceUntilIdle()
            assertEquals(2, vm.uiState.value.items.size)
            assertFalse(vm.uiState.value.hasMore)
        }

    private class FakeItemsRepo(
        private val block: suspend (Library, String?, Int) -> Result<PagedItems>,
    ) : LibraryItemsRepository {
        override suspend fun getItemsPage(
            library: Library,
            cursor: String?,
            offset: Int,
            limit: Int,
        ): Result<PagedItems> = block(library, cursor, offset)
    }
}
