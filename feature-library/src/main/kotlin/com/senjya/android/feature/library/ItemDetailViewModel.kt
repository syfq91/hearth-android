package com.senjya.android.feature.library

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.senjya.android.core.api.DetailRepository
import com.senjya.android.core.api.DownloadRepository
import com.senjya.android.core.api.UiStrings
import com.senjya.android.core.api.UserFacingException
import com.senjya.android.core.api.resolve
import com.senjya.android.core.api.toUiMessage
import com.senjya.android.core.model.AudioTrackOption
import com.senjya.android.core.model.DownloadMediaType
import com.senjya.android.core.model.DownloadStatus
import com.senjya.android.core.model.DownloadedItem
import com.senjya.android.core.model.EpisodeInfo
import com.senjya.android.core.model.MediaDetail
import com.senjya.android.core.model.MediaItemType
import com.senjya.android.core.model.PlaybackTrackSelection
import com.senjya.android.core.model.SeasonInfo
import com.senjya.android.core.model.SubtitleTrackOption
import com.senjya.android.core.model.TrackInfo
import com.senjya.android.core.model.formatEpisodeCode
import com.senjya.android.core.model.toFileUriString
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File
import javax.inject.Inject
import com.senjya.android.core.api.R as ApiR

data class ItemDetailUiState(
    val isLoading: Boolean = false,
    val detail: MediaDetail? = null,
    val selectedSeasonId: String? = null,
    val parentSeasonPosterUrl: String? = null,
    val episodes: List<EpisodeInfo> = emptyList(),
    val isLoadingEpisodes: Boolean = false,
    val downloadItem: DownloadedItem? = null,
    val downloadsByItemId: Map<String, DownloadedItem> = emptyMap(),
    val isEnqueuingDownload: Boolean = false,
    val trackSelection: PlaybackTrackSelection = PlaybackTrackSelection(),
    val errorMessage: String? = null,
    val episodesErrorMessage: String? = null,
    val downloadErrorMessage: String? = null,
) {
    val activeTrackSelection: PlaybackTrackSelection?
        get() =
            trackSelection.takeIf {
                it.audioTrackIndex != null || it.subtitleTrackId != null || it.subtitlesDisabled
            }

    val hasOngoingProgress: Boolean
        get() =
            when (val current = detail) {
                is MediaDetail.Movie -> current.positionMs > 0L
                is MediaDetail.Series -> (episodes.firstOrNull()?.positionMs ?: 0L) > 0L
                is MediaDetail.Book -> (current.progressPercent ?: 0.0) > 0.0
                is MediaDetail.Album -> false
                null -> false
            }

    /** Overall download status: for albums, derived from every track's state. */
    val effectiveDownloadStatus: DownloadStatus?
        get() =
            when (val current = detail) {
                is MediaDetail.Album -> {
                    val trackIds = current.tracks.map { it.id }
                    val items = trackIds.mapNotNull { downloadsByItemId[it] }
                    when {
                        trackIds.isNotEmpty() &&
                            items.size == trackIds.size &&
                            items.all { it.status == DownloadStatus.COMPLETED } -> DownloadStatus.COMPLETED
                        items.any {
                            it.status == DownloadStatus.DOWNLOADING || it.status == DownloadStatus.QUEUED
                        } -> DownloadStatus.DOWNLOADING
                        items.any { it.status == DownloadStatus.FAILED } -> DownloadStatus.FAILED
                        else -> null
                    }
                }
                else -> downloadItem?.status
            }

    /** Average progress of an album's tracks, or the single item's progress. */
    val effectiveDownloadProgress: Float?
        get() =
            when (val current = detail) {
                is MediaDetail.Album -> {
                    val trackIds = current.tracks.map { it.id }
                    if (trackIds.isEmpty()) {
                        null
                    } else {
                        val sum =
                            trackIds.sumOf { id ->
                                downloadsByItemId[id]?.progressFraction?.toDouble() ?: 0.0
                            }
                        (sum / trackIds.size.toDouble()).toFloat().coerceIn(0f, 1f)
                    }
                }
                else -> downloadItem?.progressFraction
            }
}

@HiltViewModel
class ItemDetailViewModel
    @Inject
    constructor(
        private val detailRepository: DetailRepository,
        private val downloadRepository: DownloadRepository,
        private val uiStrings: UiStrings,
    ) : ViewModel() {
        private val _uiState = MutableStateFlow(ItemDetailUiState())
        val uiState: StateFlow<ItemDetailUiState> = _uiState.asStateFlow()

        private var lastItemId: String? = null
        private var lastItemType: MediaItemType = MediaItemType.UNKNOWN
        private var downloadObserveJob: Job? = null
        private var loadJob: Job? = null
        private var episodesJob: Job? = null
        private var episodesSeasonId: String? = null

        fun load(
            itemId: String,
            type: MediaItemType,
        ) {
            lastItemId = itemId
            lastItemType = type
            loadJob?.cancel()
            episodesJob?.cancel()
            episodesSeasonId = null
            _uiState.value = ItemDetailUiState(isLoading = true)
            observeDownloads(itemId, type)
            loadJob =
                viewModelScope.launch {
                    val cached = detailRepository.getCachedDetail(itemId, type)
                    if (lastItemId != itemId) return@launch
                    if (cached != null) {
                        val cachedFirstSeasonId = (cached as? MediaDetail.Series)?.seasons?.firstOrNull()?.id
                        _uiState.update { state ->
                            state.copy(
                                isLoading = true,
                                detail = cached,
                                selectedSeasonId = cachedFirstSeasonId,
                                errorMessage = null,
                            )
                        }
                    }
                    detailRepository
                        .getDetail(itemId, type)
                        .onSuccess { detail ->
                            if (lastItemId != itemId) return@onSuccess
                            val seasonIds = (detail as? MediaDetail.Series)?.seasons?.map { it.id }.orEmpty()
                            val targetSeasonId =
                                _uiState.value.selectedSeasonId?.takeIf { it in seasonIds } ?: seasonIds.firstOrNull()
                            _uiState.update { state ->
                                state.copy(
                                    isLoading = false,
                                    detail = detail,
                                    selectedSeasonId = targetSeasonId,
                                    errorMessage = null,
                                )
                            }
                            if (targetSeasonId != null && targetSeasonId != episodesSeasonId) {
                                loadEpisodes(targetSeasonId)
                            } else if (detail is MediaDetail.Movie && !detail.seriesId.isNullOrBlank()) {
                                loadParentSeriesEpisodes(detail.seriesId.orEmpty(), detail.seasonNumber, itemId)
                            }
                        }.onFailure { error ->
                            if (lastItemId != itemId) return@onFailure
                            val currentDetail = _uiState.value.detail
                            if (currentDetail == null) {
                                val offlineFallback = buildOfflineDetail(itemId, type)
                                if (offlineFallback != null) {
                                    val (offlineDetail, offlineEpisodes) = offlineFallback
                                    val firstSeasonId =
                                        (offlineDetail as? MediaDetail.Series)?.seasons?.firstOrNull()?.id
                                    _uiState.update { state ->
                                        state.copy(
                                            isLoading = false,
                                            detail = offlineDetail,
                                            selectedSeasonId = firstSeasonId,
                                            episodes = offlineEpisodes,
                                            errorMessage = null,
                                            episodesErrorMessage = null,
                                        )
                                    }
                                    return@onFailure
                                }
                            }
                            _uiState.update { state ->
                                state.copy(
                                    isLoading = false,
                                    errorMessage =
                                        if (state.detail == null) {
                                            error.toUiMessage().resolve(uiStrings)
                                        } else {
                                            null
                                        },
                                )
                            }
                        }
                }
        }

        private fun observeDownloads(
            itemId: String,
            type: MediaItemType,
        ) {
            downloadObserveJob?.cancel()
            downloadObserveJob =
                viewModelScope.launch {
                    if (type == MediaItemType.SERIES || type == MediaItemType.ALBUM) {
                        downloadRepository.observeByParentId(itemId).collect { children ->
                            _uiState.update { state ->
                                state.copy(downloadsByItemId = children.associateBy { it.itemId })
                            }
                        }
                    } else {
                        downloadRepository.observeDownload(itemId).collect { item ->
                            _uiState.update { state -> state.copy(downloadItem = item) }
                        }
                    }
                }
        }

        fun retry() {
            val id = lastItemId ?: return
            load(id, lastItemType)
        }

        fun selectSeason(seasonId: String) {
            if (_uiState.value.selectedSeasonId == seasonId) return
            _uiState.update { it.copy(selectedSeasonId = seasonId, episodes = emptyList()) }
            loadEpisodes(seasonId)
        }

        fun selectAudioTrack(track: AudioTrackOption) {
            _uiState.update { state ->
                state.copy(trackSelection = state.trackSelection.copy(audioTrackIndex = track.index))
            }
        }

        fun selectSubtitleTrack(track: SubtitleTrackOption?) {
            _uiState.update { state ->
                state.copy(
                    trackSelection =
                        if (track == null) {
                            state.trackSelection.copy(
                                subtitleTrackId = null,
                                subtitleStreamIndex = null,
                                subtitlesDisabled = true,
                            )
                        } else {
                            state.trackSelection.copy(
                                subtitleTrackId = track.id,
                                subtitleStreamIndex = track.streamIndex,
                                subtitlesDisabled = false,
                            )
                        },
                )
            }
        }

        fun toggleFavorite(onUpdated: () -> Unit = {}) {
            val detail = _uiState.value.detail ?: return
            val targetFavorite = !detail.isFavorite
            _uiState.update { it.copy(detail = detail.withFavorite(targetFavorite)) }
            viewModelScope.launch {
                detailRepository
                    .setFavorite(detail.id, targetFavorite)
                    .onSuccess { confirmed ->
                        _uiState.update { state ->
                            state.copy(detail = state.detail?.withFavorite(confirmed))
                        }
                        onUpdated()
                    }.onFailure {
                        _uiState.update { state ->
                            state.copy(detail = state.detail?.withFavorite(!targetFavorite))
                        }
                    }
            }
        }

        /**
         * Toggles the watched state and, when the item becomes watched, asks the
         * caller to prune the matching Continue shelf.
         */
        fun toggleWatchedFromDetail(
            onMarkedWatched: (MediaDetail) -> Unit,
            onUpdated: () -> Unit = {},
        ) {
            val detail = _uiState.value.detail ?: return
            val currentWatched =
                when (detail) {
                    is MediaDetail.Movie -> detail.watched
                    is MediaDetail.Series -> detail.watched
                    is MediaDetail.Book -> detail.watched
                    is MediaDetail.Album -> return
                }
            toggleWatched(
                onUpdated = {
                    if (!currentWatched) onMarkedWatched(detail)
                    onUpdated()
                },
            )
        }

        fun toggleWatched(onUpdated: () -> Unit = {}) {
            val detail = _uiState.value.detail ?: return
            val currentWatched =
                when (detail) {
                    is MediaDetail.Movie -> detail.watched
                    is MediaDetail.Series -> detail.watched
                    is MediaDetail.Book -> detail.watched
                    is MediaDetail.Album -> return
                }
            val targetWatched = !currentWatched
            _uiState.update { it.copy(detail = detail.withWatched(targetWatched)) }
            viewModelScope.launch {
                val result =
                    if (detail is MediaDetail.Book) {
                        detailRepository.setBookRead(detail.id, targetWatched)
                    } else {
                        detailRepository.setWatched(detail.id, targetWatched)
                    }
                result
                    .onSuccess { confirmed ->
                        _uiState.update { state ->
                            state.copy(detail = state.detail?.withWatched(confirmed))
                        }
                        onUpdated()
                    }.onFailure {
                        _uiState.update { state ->
                            state.copy(detail = state.detail?.withWatched(currentWatched))
                        }
                    }
            }
        }

        private fun MediaDetail.withFavorite(favorite: Boolean): MediaDetail =
            when (this) {
                is MediaDetail.Movie -> copy(isFavorite = favorite)
                is MediaDetail.Series -> copy(isFavorite = favorite)
                is MediaDetail.Album -> copy(isFavorite = favorite)
                is MediaDetail.Book -> copy(isFavorite = favorite)
            }

        fun toggleEpisodeFavorite(
            episode: EpisodeInfo,
            onUpdated: () -> Unit = {},
        ) {
            val targetFavorite = !episode.isFavorite
            updateEpisode(episode.id) { it.copy(isFavorite = targetFavorite) }
            viewModelScope.launch {
                detailRepository
                    .setFavorite(episode.id, targetFavorite)
                    .onSuccess { confirmed ->
                        updateEpisode(episode.id) { it.copy(isFavorite = confirmed) }
                        onUpdated()
                    }.onFailure {
                        updateEpisode(episode.id) { it.copy(isFavorite = !targetFavorite) }
                    }
            }
        }

        fun toggleEpisodeWatched(
            episode: EpisodeInfo,
            onUpdated: () -> Unit = {},
        ) {
            val targetWatched = !episode.watched
            updateEpisode(episode.id) { it.copy(watched = targetWatched) }
            viewModelScope.launch {
                detailRepository
                    .setWatched(episode.id, targetWatched)
                    .onSuccess { confirmed ->
                        updateEpisode(episode.id) { it.copy(watched = confirmed) }
                        onUpdated()
                    }.onFailure {
                        updateEpisode(episode.id) { it.copy(watched = !targetWatched) }
                    }
            }
        }

        private fun updateEpisode(
            episodeId: String,
            transform: (EpisodeInfo) -> EpisodeInfo,
        ) {
            _uiState.update { state ->
                state.copy(
                    episodes = state.episodes.map { if (it.id == episodeId) transform(it) else it },
                )
            }
        }

        private fun MediaDetail.withWatched(watched: Boolean): MediaDetail =
            when (this) {
                is MediaDetail.Movie -> copy(watched = watched)
                is MediaDetail.Series -> copy(watched = watched)
                is MediaDetail.Book -> copy(watched = watched, progressPercent = if (watched) 100.0 else 0.0)
                is MediaDetail.Album -> this
            }

        fun downloadDetail() {
            val detail = _uiState.value.detail ?: return
            if (_uiState.value.isEnqueuingDownload) return
            _uiState.update { it.copy(isEnqueuingDownload = true, downloadErrorMessage = null) }
            viewModelScope.launch {
                val result =
                    when (detail) {
                        is MediaDetail.Movie ->
                            downloadRepository.enqueueVideoDownload(
                                itemId = detail.id,
                                title = detail.title,
                                subtitle = detail.episodeCode ?: detail.year?.toString(),
                                seriesTitle = detail.seriesTitle,
                                seasonNumber = detail.seasonNumber,
                                episodeNumber = detail.episodeNumber,
                                parentId = detail.seriesId,
                                artworkUrl = detail.posterUrl,
                                libraryId = detail.libraryId,
                            )

                        is MediaDetail.Album -> downloadRepository.enqueueAlbumDownload(detail)

                        is MediaDetail.Book -> {
                            val format = selectDownloadableBookFormat(detail.formats)
                            if (format != null) {
                                downloadRepository.enqueueBookDownload(detail, format)
                            } else {
                                Result.failure(UserFacingException(ApiR.string.error_unsupported_book_format))
                            }
                        }

                        is MediaDetail.Series -> Result.success(Unit)
                    }
                _uiState.update { state ->
                    state.copy(
                        isEnqueuingDownload = false,
                        downloadErrorMessage =
                            result.exceptionOrNull()?.let {
                                it.toUiMessage(ApiR.string.error_could_not_start_download).resolve(uiStrings)
                            },
                    )
                }
            }
        }

        fun downloadEpisode(episode: EpisodeInfo) {
            val series = _uiState.value.detail as? MediaDetail.Series ?: return
            if (_uiState.value.isEnqueuingDownload) return
            _uiState.update { it.copy(isEnqueuingDownload = true, downloadErrorMessage = null) }
            val seasonNumber =
                series.seasons.firstOrNull { it.id == _uiState.value.selectedSeasonId }?.seasonNumber
            val episodeCode = formatEpisodeCode(seasonNumber, episode.episodeNumber)
            viewModelScope.launch {
                val result =
                    downloadRepository.enqueueVideoDownload(
                        itemId = episode.id,
                        title = episode.title,
                        subtitle = episodeCode,
                        seriesTitle = series.title,
                        seasonNumber = seasonNumber,
                        episodeNumber = episode.episodeNumber,
                        parentId = series.id,
                        artworkUrl = series.posterUrl,
                        libraryId = series.libraryId,
                    )
                _uiState.update { state ->
                    state.copy(
                        isEnqueuingDownload = false,
                        downloadErrorMessage =
                            result.exceptionOrNull()?.let {
                                it.toUiMessage(ApiR.string.error_could_not_start_download).resolve(uiStrings)
                            },
                    )
                }
            }
        }

        private fun selectDownloadableBookFormat(formats: List<String>): String? {
            val normalized = formats.map { it.lowercase() }
            return listOf("epub", "cbz", "pdf").firstOrNull { it in normalized }
        }

        fun retryEpisodes() {
            val seasonId = _uiState.value.selectedSeasonId ?: return
            loadEpisodes(seasonId)
        }

        private fun loadParentSeriesEpisodes(
            seriesId: String,
            seasonNumber: Int?,
            currentItemId: String,
        ) {
            episodesJob?.cancel()
            episodesJob =
                viewModelScope.launch {
                    val series =
                        detailRepository
                            .getDetail(seriesId, MediaItemType.SERIES)
                            .getOrNull() as? MediaDetail.Series
                            ?: return@launch
                    if (lastItemId != currentItemId) return@launch
                    val targetSeason =
                        series.seasons.firstOrNull { it.seasonNumber == seasonNumber }
                            ?: series.seasons.firstOrNull()
                            ?: return@launch
                    _uiState.update { state ->
                        state.copy(
                            selectedSeasonId = state.selectedSeasonId ?: targetSeason.id,
                            parentSeasonPosterUrl = targetSeason.posterUrl ?: series.posterUrl,
                        )
                    }
                    loadEpisodes(targetSeason.id)
                }
        }

        private fun loadEpisodes(seasonId: String) {
            episodesSeasonId = seasonId
            episodesJob?.cancel()
            _uiState.update { it.copy(isLoadingEpisodes = true, episodesErrorMessage = null) }
            episodesJob =
                viewModelScope.launch {
                    val itemId = lastItemId
                    detailRepository
                        .getSeasonEpisodes(seasonId)
                        .onSuccess { episodes ->
                            if (lastItemId != itemId || _uiState.value.selectedSeasonId != seasonId) {
                                return@onSuccess
                            }
                            _uiState.update {
                                it.copy(
                                    isLoadingEpisodes = false,
                                    episodes = episodes,
                                    episodesErrorMessage = null,
                                )
                            }
                        }.onFailure { error ->
                            if (lastItemId != itemId || _uiState.value.selectedSeasonId != seasonId) {
                                return@onFailure
                            }
                            val offlineEpisodes = itemId?.let { loadOfflineEpisodesForSeason(it, seasonId) }.orEmpty()
                            if (offlineEpisodes.isNotEmpty()) {
                                _uiState.update {
                                    it.copy(
                                        isLoadingEpisodes = false,
                                        episodes = offlineEpisodes,
                                        episodesErrorMessage = null,
                                    )
                                }
                                return@onFailure
                            }
                            _uiState.update {
                                it.copy(
                                    isLoadingEpisodes = false,
                                    episodesErrorMessage =
                                        error.toUiMessage(ApiR.string.error_could_not_load_episodes).resolve(uiStrings),
                                )
                            }
                        }
                }
        }

        private suspend fun buildOfflineDetail(
            itemId: String,
            type: MediaItemType,
        ): Pair<MediaDetail, List<EpisodeInfo>>? =
            when (type) {
                MediaItemType.SERIES -> {
                    val children =
                        downloadRepository
                            .observeByParentId(itemId)
                            .first()
                            .filter { it.isCompleted && it.mediaType == DownloadMediaType.VIDEO }
                    if (children.isEmpty()) return null
                    val seasonsMap =
                        children
                            .groupBy { it.seasonNumber ?: 1 }
                            .toSortedMap()
                    val seasons =
                        seasonsMap.map { (seasonNumber, eps) ->
                            SeasonInfo(
                                id = offlineSeasonId(seasonNumber),
                                seasonNumber = seasonNumber,
                                title = uiStrings.get(ApiR.string.season_title_format, seasonNumber),
                                episodeCount = eps.size,
                            )
                        }
                    val first = children.first()
                    val firstSeasonNumber = seasonsMap.firstKey()
                    val firstEpisodes =
                        seasonsMap[firstSeasonNumber]
                            .orEmpty()
                            .sortedBy { it.episodeNumber ?: 0 }
                            .map { it.toEpisodeInfo() }
                    val detail =
                        MediaDetail.Series(
                            id = itemId,
                            title = first.seriesTitle ?: first.title,
                            posterUrl = first.offlineArtworkUrl(),
                            seasons = seasons,
                            libraryId = first.libraryId,
                        )
                    detail to firstEpisodes
                }

                MediaItemType.ALBUM -> {
                    val children =
                        downloadRepository
                            .observeByParentId(itemId)
                            .first()
                            .filter { it.isCompleted && it.mediaType == DownloadMediaType.MUSIC_TRACK }
                    if (children.isEmpty()) return null
                    val first = children.first()
                    val tracks =
                        children.mapIndexed { index, track ->
                            TrackInfo(
                                id = track.itemId,
                                trackNumber = index + 1,
                                title = track.title,
                                durationSeconds = (track.durationMs / 1_000L).toInt().takeIf { it > 0 },
                            )
                        }
                    MediaDetail.Album(
                        id = itemId,
                        title = first.subtitle ?: first.title,
                        posterUrl = first.offlineArtworkUrl(),
                        tracks = tracks,
                        libraryId = first.libraryId,
                    ) to emptyList()
                }

                MediaItemType.BOOK -> {
                    val item = downloadRepository.getCompletedDownload(itemId) ?: return null
                    MediaDetail.Book(
                        id = item.itemId,
                        title = item.title,
                        authorName = item.subtitle,
                        formats = listOfNotNull(item.format),
                        coverUrl = item.offlineArtworkUrl(),
                        libraryId = item.libraryId,
                    ) to emptyList()
                }

                else -> {
                    val item = downloadRepository.getCompletedDownload(itemId) ?: return null
                    MediaDetail.Movie(
                        id = item.itemId,
                        title = item.title,
                        runtimeSeconds = (item.durationMs / 1_000L).toInt().takeIf { it > 0 },
                        posterUrl = item.offlineArtworkUrl(),
                        seriesId = item.parentId,
                        seriesTitle = item.seriesTitle,
                        seasonNumber = item.seasonNumber,
                        episodeNumber = item.episodeNumber,
                        libraryId = item.libraryId,
                    ) to emptyList()
                }
            }

        private suspend fun loadOfflineEpisodesForSeason(
            seriesId: String,
            seasonId: String,
        ): List<EpisodeInfo> {
            val targetSeasonNumber =
                _uiState.value.detail
                    ?.let { it as? MediaDetail.Series }
                    ?.seasons
                    ?.firstOrNull { it.id == seasonId }
                    ?.seasonNumber
                    ?: seasonId.removePrefix(OFFLINE_SEASON_PREFIX).toIntOrNull()
                    ?: return emptyList()
            return downloadRepository
                .observeByParentId(seriesId)
                .first()
                .filter {
                    it.isCompleted &&
                        it.mediaType == DownloadMediaType.VIDEO &&
                        (it.seasonNumber ?: 1) == targetSeasonNumber
                }.sortedBy { it.episodeNumber ?: 0 }
                .map { it.toEpisodeInfo() }
        }

        private fun DownloadedItem.toEpisodeInfo(): EpisodeInfo =
            EpisodeInfo(
                id = itemId,
                episodeNumber = episodeNumber ?: 0,
                title = title,
                stillUrl = offlineArtworkUrl(),
                runtimeSeconds = (durationMs / 1_000L).toInt().takeIf { it > 0 },
            )

        private fun DownloadedItem.offlineArtworkUrl(): String? =
            localArtworkPath
                ?.takeIf { File(it).exists() }
                ?.let { File(it).toFileUriString() }
                ?: remoteArtworkUrl

        private companion object {
            const val OFFLINE_SEASON_PREFIX = "offline-season-"

            fun offlineSeasonId(seasonNumber: Int): String = "$OFFLINE_SEASON_PREFIX$seasonNumber"
        }
    }
