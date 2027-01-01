package com.senjya.android.feature.library

import com.senjya.android.core.api.LibraryItemsRepository
import com.senjya.android.core.api.TestUiStrings
import com.senjya.android.core.model.Library
import com.senjya.android.core.model.LibraryFolderItem
import com.senjya.android.core.model.LibraryFolderListing
import com.senjya.android.core.model.LibraryType
import com.senjya.android.core.model.MediaItemSummary
import com.senjya.android.core.model.MediaItemType
import com.senjya.android.core.model.PagedItems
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
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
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
                FakeItemsRepo(
                    block = { _, cursor, _ ->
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
                    },
                )
            val vm = LibraryItemsViewModel(repo, uiStrings = TestUiStrings)
            vm.openLibrary(library)
            advanceUntilIdle()
            assertEquals(1, vm.uiState.value.items.size)

            vm.loadNextPage()
            advanceUntilIdle()
            assertEquals(2, vm.uiState.value.items.size)
            assertFalse(vm.uiState.value.hasMore)
        }

    @Test
    fun `openLibrary with browseByFolder loads folders and navigates down and up`() =
        runTest {
            val library = Library("book-lib", "Books", LibraryType.BOOK)
            val sciFiFolder = LibraryFolderItem(name = "Sci-Fi", path = "Sci-Fi", itemCount = 3)
            val classicsFolder = LibraryFolderItem(name = "Classics", path = "Sci-Fi/Classics", itemCount = 1)
            val requestedFolders = mutableListOf<String?>()
            var flatEndpointCalled = false

            val repo =
                FakeItemsRepo(
                    block = { _, _, _ ->
                        flatEndpointCalled = true
                        Result.failure(AssertionError("Flattened getItemsPage should not be called in folder mode"))
                    },
                    foldersBlock = { _, path ->
                        when (path) {
                            null ->
                                Result.success(
                                    LibraryFolderListing(
                                        path = "",
                                        parent = null,
                                        folders = listOf(sciFiFolder),
                                    ),
                                )
                            "Sci-Fi" ->
                                Result.success(
                                    LibraryFolderListing(
                                        path = "Sci-Fi",
                                        parent = "",
                                        folders = listOf(classicsFolder),
                                    ),
                                )
                            else -> Result.success(LibraryFolderListing(path = path.orEmpty(), parent = "Sci-Fi"))
                        }
                    },
                    folderItemsBlock = { _, folder, cursor ->
                        requestedFolders += folder
                        when (folder) {
                            null ->
                                Result.success(
                                    PagedItems(
                                        items = listOf(MediaItemSummary("root-1", "Root Book", type = MediaItemType.BOOK)),
                                        hasMore = false,
                                    ),
                                )
                            "Sci-Fi" ->
                                if (cursor == null) {
                                    Result.success(
                                        PagedItems(
                                            items = listOf(MediaItemSummary("sf-1", "Dune", type = MediaItemType.BOOK)),
                                            nextCursor = "sf-c2",
                                            hasMore = true,
                                        ),
                                    )
                                } else {
                                    Result.success(
                                        PagedItems(
                                            items = listOf(MediaItemSummary("sf-2", "Hyperion", type = MediaItemType.BOOK)),
                                            nextCursor = null,
                                            hasMore = false,
                                        ),
                                    )
                                }
                            else -> Result.success(PagedItems(items = emptyList(), hasMore = false))
                        }
                    },
                )

            val vm = LibraryItemsViewModel(repo, uiStrings = TestUiStrings)
            vm.openLibrary(library, browseByFolder = true)
            advanceUntilIdle()

            assertFalse(flatEndpointCalled)
            assertFalse(vm.uiState.value.isInsideFolder)
            assertEquals(listOf(sciFiFolder), vm.uiState.value.folders)
            assertEquals(
                listOf("root-1"),
                vm.uiState.value.items
                    .map { it.id },
            )
            assertFalse(vm.navigateUp())

            vm.openFolder(sciFiFolder)
            advanceUntilIdle()

            assertTrue(vm.uiState.value.isInsideFolder)
            assertEquals("Sci-Fi", vm.uiState.value.currentFolderPath)
            assertEquals(listOf(classicsFolder), vm.uiState.value.folders)
            assertEquals(
                listOf("sf-1"),
                vm.uiState.value.items
                    .map { it.id },
            )
            assertTrue(vm.uiState.value.hasMore)

            vm.loadNextPage()
            advanceUntilIdle()

            assertEquals(
                listOf("sf-1", "sf-2"),
                vm.uiState.value.items
                    .map { it.id },
            )
            assertFalse(vm.uiState.value.hasMore)

            assertTrue(vm.navigateUp())
            advanceUntilIdle()

            assertFalse(vm.uiState.value.isInsideFolder)
            assertNull(vm.uiState.value.currentFolderPath)
            assertEquals(listOf(sciFiFolder), vm.uiState.value.folders)
            assertEquals(
                listOf("root-1"),
                vm.uiState.value.items
                    .map { it.id },
            )
            assertEquals(listOf(null, "Sci-Fi", "Sci-Fi", null), requestedFolders)
        }

    private class FakeItemsRepo(
        private val block: suspend (Library, String?, Int) -> Result<PagedItems>,
        private val foldersBlock: suspend (Library, String?) -> Result<LibraryFolderListing> = { _, path ->
            Result.success(LibraryFolderListing(path = path.orEmpty()))
        },
        private val folderItemsBlock: suspend (Library, String?, String?) -> Result<PagedItems> = { lib, _, cursor ->
            block(lib, cursor, 0)
        },
    ) : LibraryItemsRepository {
        override suspend fun getItemsPage(
            library: Library,
            cursor: String?,
            offset: Int,
            limit: Int,
        ): Result<PagedItems> = block(library, cursor, offset)

        override suspend fun getFolders(
            library: Library,
            path: String?,
        ): Result<LibraryFolderListing> = foldersBlock(library, path)

        override suspend fun getFolderItemsPage(
            library: Library,
            folder: String?,
            cursor: String?,
            limit: Int,
        ): Result<PagedItems> = folderItemsBlock(library, folder, cursor)
    }
}
