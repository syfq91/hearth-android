package com.senjya.android.core.api

import com.senjya.android.core.model.DownloadMediaType
import com.senjya.android.core.model.DownloadScheduler
import com.senjya.android.core.model.MediaDetail
import com.senjya.android.core.model.MediaItemType
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.util.Optional
import javax.inject.Inject
import javax.inject.Singleton

data class SmartDownloadsReport(
    val enqueuedCount: Int = 0,
    val deletedCount: Int = 0,
)

data class SmartDownloadTarget(
    val itemId: String,
    val title: String,
    val subtitle: String? = null,
    val seriesTitle: String? = null,
    val seasonNumber: Int? = null,
    val episodeNumber: Int? = null,
    val parentId: String? = null,
    val artworkUrl: String? = null,
    val libraryId: String? = null,
)

/**
 * Reconciles scheduled smart-download work with the current preference.
 */
interface SmartDownloadsPolicy {
    fun reapplySmartDownloadsPolicy()

    fun ensureSmartDownloadsScheduled() = Unit
}

@Singleton
class SenjyaSmartDownloadsPolicy
    @Inject
    constructor(
        private val preferencesStore: DownloadPreferencesStore,
        private val schedulerOptional: Optional<DownloadScheduler>,
    ) : SmartDownloadsPolicy {
        override fun reapplySmartDownloadsPolicy() {
            val scheduler = schedulerOptional.orElse(null) ?: return
            if (preferencesStore.get().smartDownloadsEnabled) {
                scheduler.scheduleSmartDownloads()
            } else {
                scheduler.cancelSmartDownloads()
            }
        }

        override fun ensureSmartDownloadsScheduled() {
            val scheduler = schedulerOptional.orElse(null) ?: return
            if (preferencesStore.get().smartDownloadsEnabled) {
                scheduler.ensureSmartDownloadsScheduled()
            } else {
                scheduler.cancelSmartDownloads()
            }
        }
    }

/**
 * Keeps the next unwatched episodes of started shows and a small set of
 * in-progress/favorite movies downloaded, deleting smart downloads once they
 * are watched. Manual downloads are never deleted.
 */
@Singleton
class SmartDownloadsReconciler
    @Inject
    constructor(
        private val preferencesStore: DownloadPreferencesStore,
        private val homeRepository: HomeRepository,
        private val detailRepository: DetailRepository,
        private val downloadRepository: DownloadRepository,
    ) {
        private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO

        suspend fun reconcile(): Result<SmartDownloadsReport> =
            withContext(ioDispatcher) {
                try {
                    val prefs = preferencesStore.get()
                    if (!prefs.smartDownloadsEnabled) {
                        return@withContext Result.success(SmartDownloadsReport())
                    }

                    // Push any offline watched state before deciding what to delete.
                    val flushResult = downloadRepository.flushPendingProgress()
                    if (flushResult.isFailure) {
                        return@withContext Result.failure(
                            flushResult.exceptionOrNull() ?: IllegalStateException("Pending progress sync failed"),
                        )
                    }

                    val shelvesResult = homeRepository.getHomeShelves()
                    val shelves =
                        shelvesResult.getOrElse { error ->
                            return@withContext Result.failure(error)
                        }

                    val targets = LinkedHashMap<String, SmartDownloadTarget>()

                    // Movies: in-progress first, then unwatched favorites.
                    val movieCandidates =
                        (shelves.continueWatching + shelves.favorites)
                            .filter { it.type == MediaItemType.MOVIE && !it.watched }
                            .distinctBy { it.id }
                            .take(prefs.smartDownloadMaxMovies)
                    for (movie in movieCandidates) {
                        targets[movie.id] =
                            SmartDownloadTarget(
                                itemId = movie.id,
                                title = movie.title,
                                subtitle = movie.subtitle ?: movie.year?.toString(),
                                artworkUrl = movie.imageUrl,
                                libraryId = movie.libraryId,
                            )
                    }

                    // Shows: resolve started series from nextUp and continueWatching episodes.
                    val episodeSeeds =
                        (shelves.nextUp + shelves.continueWatching)
                            .filter { it.type == MediaItemType.EPISODE }
                            .distinctBy { it.id }
                    val seriesIds = LinkedHashSet<String>()
                    for (epSeed in episodeSeeds) {
                        if (seriesIds.size >= prefs.smartDownloadMaxShows) break
                        val epDetail =
                            detailRepository.getDetail(epSeed.id, MediaItemType.EPISODE).getOrNull() as? MediaDetail.Movie
                                ?: continue
                        val seriesId = epDetail.seriesId ?: continue
                        seriesIds += seriesId
                    }

                    for (seriesId in seriesIds) {
                        val series =
                            detailRepository.getDetail(seriesId, MediaItemType.SERIES).getOrNull() as? MediaDetail.Series
                                ?: continue
                        val regularSeasons = series.seasons.filter { it.seasonNumber > 0 }.sortedBy { it.seasonNumber }
                        val orderedSeasons =
                            if (regularSeasons.isNotEmpty()) {
                                regularSeasons
                            } else {
                                series.seasons.sortedBy { it.seasonNumber }
                            }
                        var collectedForSeries = 0
                        for (season in orderedSeasons) {
                            if (collectedForSeries >= prefs.smartDownloadEpisodesPerShow) break
                            val episodes =
                                detailRepository
                                    .getSeasonEpisodes(season.id)
                                    .getOrNull()
                                    .orEmpty()
                                    .sortedBy { it.episodeNumber }
                            for (episode in episodes) {
                                if (collectedForSeries >= prefs.smartDownloadEpisodesPerShow) break
                                if (episode.watched) continue
                                targets[episode.id] =
                                    SmartDownloadTarget(
                                        itemId = episode.id,
                                        title = episode.title,
                                        subtitle = "S${season.seasonNumber} E${episode.episodeNumber}",
                                        seriesTitle = series.title,
                                        seasonNumber = season.seasonNumber,
                                        episodeNumber = episode.episodeNumber,
                                        parentId = series.id,
                                        artworkUrl = episode.stillUrl ?: series.posterUrl,
                                        libraryId = series.libraryId,
                                    )
                                collectedForSeries++
                            }
                        }
                    }

                    val existingDownloads = downloadRepository.observeAllDownloads().first()
                    val existingIds = existingDownloads.map { it.itemId }.toSet()

                    var deletedCount = 0
                    for (existing in existingDownloads) {
                        if (existing.isSmartDownload &&
                            existing.mediaType == DownloadMediaType.VIDEO &&
                            existing.itemId !in targets
                        ) {
                            downloadRepository.cancelOrDeleteDownload(existing.itemId)
                            deletedCount++
                        }
                    }

                    var enqueuedCount = 0
                    for (target in targets.values) {
                        if (target.itemId in existingIds) continue
                        val enqueueResult =
                            downloadRepository.enqueueVideoDownload(
                                itemId = target.itemId,
                                title = target.title,
                                subtitle = target.subtitle,
                                seriesTitle = target.seriesTitle,
                                seasonNumber = target.seasonNumber,
                                episodeNumber = target.episodeNumber,
                                parentId = target.parentId,
                                artworkUrl = target.artworkUrl,
                                libraryId = target.libraryId,
                                isSmartDownload = true,
                            )
                        if (enqueueResult.isSuccess) {
                            enqueuedCount++
                        }
                    }

                    Result.success(
                        SmartDownloadsReport(
                            enqueuedCount = enqueuedCount,
                            deletedCount = deletedCount,
                        ),
                    )
                } catch (ce: CancellationException) {
                    throw ce
                } catch (e: Exception) {
                    Result.failure(e)
                }
            }
    }
