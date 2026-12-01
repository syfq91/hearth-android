package com.hearth.android.feature.library

import com.hearth.android.core.api.SearchRepository
import com.hearth.android.core.model.MediaItemSummary
import com.hearth.android.core.model.MediaItemType
import com.hearth.android.core.model.SearchResults
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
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
class SearchViewModelTest {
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
    fun `debounced query transitions to Loaded and clearing returns Idle`() =
        runTest {
            val expected =
                SearchResults(
                    series = listOf(MediaItemSummary("1", "Frieren", type = MediaItemType.SERIES)),
                )
            val vm = SearchViewModel(FakeSearchRepo { Result.success(expected) })
            vm.onQueryChanged("Frieren")
            advanceTimeBy(400)
            advanceUntilIdle()
            assertEquals(SearchResultState.Loaded(expected), vm.uiState.value.resultState)

            vm.onQueryChanged("")
            assertEquals(SearchResultState.Idle, vm.uiState.value.resultState)
        }

    @Test
    fun `error emits Error state`() =
        runTest {
            val vm = SearchViewModel(FakeSearchRepo { Result.failure(IllegalStateException("Offline")) })
            vm.onQueryChanged("Frieren")
            vm.onSearchSubmitted()
            advanceUntilIdle()
            assertTrue(vm.uiState.value.resultState is SearchResultState.Error)
        }

    private class FakeSearchRepo(
        private val block: suspend (String) -> Result<SearchResults>,
    ) : SearchRepository {
        override suspend fun search(
            query: String,
            limitPerType: Int,
        ): Result<SearchResults> = block(query)
    }
}
