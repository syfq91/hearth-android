package com.hearth.android.feature.library

import com.hearth.android.core.api.DetailRepository
import com.hearth.android.core.model.EpisodeInfo
import com.hearth.android.core.model.MediaDetail
import com.hearth.android.core.model.MediaItemType
import com.hearth.android.core.model.SeasonInfo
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
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ItemDetailViewModelTest {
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
    fun `loading series automatically loads first season episodes`() =
        runTest {
            val series =
                MediaDetail.Series(
                    id = "s1",
                    title = "Frieren",
                    seasons =
                        listOf(
                            SeasonInfo("season-1", 1, "Season 1", 28),
                            SeasonInfo("season-2", 2, "Season 2", 12),
                        ),
                )
            val ep1 = EpisodeInfo("e1", 1, "Episode 1")
            val ep2 = EpisodeInfo("e2", 1, "Season 2 Ep 1")
            val vm =
                ItemDetailViewModel(
                    FakeDetailRepo(
                        detail = series,
                        episodesBySeason = mapOf("season-1" to listOf(ep1), "season-2" to listOf(ep2)),
                    ),
                )
            vm.load("s1", MediaItemType.SERIES)
            advanceUntilIdle()

            assertEquals("season-1", vm.uiState.value.selectedSeasonId)
            assertEquals(listOf(ep1), vm.uiState.value.episodes)

            vm.selectSeason("season-2")
            advanceUntilIdle()
            assertEquals("season-2", vm.uiState.value.selectedSeasonId)
            assertEquals(listOf(ep2), vm.uiState.value.episodes)
        }

    @Test
    fun `toggleFavorite updates state on success and reverts on failure`() =
        runTest {
            val movie = MediaDetail.Movie(id = "m1", title = "Spirited Away", isFavorite = false)
            var shouldFail = false
            val vm =
                ItemDetailViewModel(
                    FakeDetailRepo(
                        detail = movie,
                        episodesBySeason = emptyMap(),
                        onSetFavorite = { _, fav ->
                            if (shouldFail) Result.failure(IllegalStateException("Network")) else Result.success(fav)
                        },
                    ),
                )
            vm.load("m1", MediaItemType.MOVIE)
            advanceUntilIdle()
            assertFalse(vm.uiState.value.detail?.isFavorite == true)

            vm.toggleFavorite()
            advanceUntilIdle()
            assertTrue(vm.uiState.value.detail?.isFavorite == true)

            shouldFail = true
            vm.toggleFavorite()
            advanceUntilIdle()
            assertTrue(vm.uiState.value.detail?.isFavorite == true)
        }

    private class FakeDetailRepo(
        private val detail: MediaDetail,
        private val episodesBySeason: Map<String, List<EpisodeInfo>>,
        private val onSetFavorite: suspend (String, Boolean) -> Result<Boolean> = { _, fav -> Result.success(fav) },
    ) : DetailRepository {
        override suspend fun getDetail(
            itemId: String,
            type: MediaItemType,
        ): Result<MediaDetail> = Result.success(detail)

        override suspend fun getSeasonEpisodes(seasonId: String): Result<List<EpisodeInfo>> =
            Result.success(episodesBySeason[seasonId].orEmpty())

        override suspend fun setFavorite(
            itemId: String,
            favorite: Boolean,
        ): Result<Boolean> = onSetFavorite(itemId, favorite)
    }
}
