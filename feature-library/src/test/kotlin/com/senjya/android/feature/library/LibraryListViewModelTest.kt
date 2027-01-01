package com.senjya.android.feature.library

import com.senjya.android.core.api.LibraryRepository
import com.senjya.android.core.api.TestUiStrings
import com.senjya.android.core.model.Library
import com.senjya.android.core.model.LibraryType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class LibraryListViewModelTest {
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
    fun `loaded libraries are exposed in uiState`() =
        runTest {
            val libraries = listOf(Library("1", "Anime", LibraryType.TV))
            val vm = LibraryListViewModel(FakeRepo { Result.success(libraries) }, uiStrings = TestUiStrings)
            advanceUntilIdle()
            assertEquals(LibraryListUiState.Loaded(libraries), vm.uiState.value)
        }

    @Test
    fun `empty list emits Empty state`() =
        runTest {
            val vm = LibraryListViewModel(FakeRepo { Result.success(emptyList()) }, uiStrings = TestUiStrings)
            advanceUntilIdle()
            assertEquals(LibraryListUiState.Empty, vm.uiState.value)
        }

    @Test
    fun `failure emits Error state`() =
        runTest {
            val vm = LibraryListViewModel(FakeRepo { Result.failure(IllegalStateException("Network down")) }, uiStrings = TestUiStrings)
            advanceUntilIdle()
            assertTrue(vm.uiState.value is LibraryListUiState.Error)
        }

    @Test
    fun `failure with cached libraries keeps cached list`() =
        runTest {
            val cached = listOf(Library("1", "Anime", LibraryType.TV))
            val vm =
                LibraryListViewModel(
                    FakeRepo(cached = cached) { Result.failure(IllegalStateException("Offline")) },
                    uiStrings = TestUiStrings,
                )
            advanceUntilIdle()
            assertEquals(
                LibraryListUiState.Loaded(cached, isRefreshing = false, refreshErrorMessage = "Offline"),
                vm.uiState.value,
            )
        }

    private class FakeRepo(
        private val cached: List<Library>? = null,
        private val block: suspend () -> Result<List<Library>>,
    ) : LibraryRepository {
        override suspend fun getCachedLibraries(): List<Library>? = cached

        override suspend fun getLibraries(): Result<List<Library>> = block()
    }
}
