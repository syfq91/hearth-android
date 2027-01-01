package com.senjya.android.feature.reader

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.senjya.android.core.api.AndroidDeviceInfoProvider
import com.senjya.android.core.api.BookRepository
import com.senjya.android.core.api.DeviceInfoProvider
import com.senjya.android.core.api.DownloadRepository
import com.senjya.android.core.api.IoDispatcher
import com.senjya.android.core.api.LocalReadingProgressStore
import com.senjya.android.core.api.ReaderPreferencesStore
import com.senjya.android.core.api.UiStrings
import com.senjya.android.core.api.resolve
import com.senjya.android.core.api.toUiMessage
import com.senjya.android.core.model.BookReadingProgress
import com.senjya.android.core.model.BookTocEntry
import com.senjya.android.core.model.ComicReadingDirection
import com.senjya.android.core.model.DownloadMediaType
import com.senjya.android.core.model.LocalReadingProgress
import com.senjya.android.core.model.PendingProgressSync
import com.senjya.android.core.model.ReaderFontFamily
import com.senjya.android.core.model.ReaderFormat
import com.senjya.android.core.model.ReaderOrientation
import com.senjya.android.core.model.ReaderPageTurnMode
import com.senjya.android.core.model.ReaderPreferences
import com.senjya.android.core.model.ReaderTheme
import com.senjya.android.core.model.UiMessage
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import org.readium.r2.shared.publication.Locator
import org.readium.r2.shared.publication.Publication
import java.io.File
import javax.inject.Inject
import com.senjya.android.core.api.R as ApiR

data class ReaderUiState(
    val isLoading: Boolean = false,
    val bookId: String = "",
    val title: String = "",
    val format: ReaderFormat = ReaderFormat.EPUB,
    val publication: Publication? = null,
    val initialLocator: Locator? = null,
    val cbzArchivePath: String? = null,
    val cbzEntries: List<String> = emptyList(),
    val totalPages: Int = 0,
    val currentPage: Int = 1,
    val currentPageInChapter: Int = 0,
    val totalPagesInChapter: Int = 0,
    val currentPercentage: Double = 0.0,
    val currentChapterTitle: String? = null,
    val toc: List<BookTocEntry> = emptyList(),
    val comicScrollTargetPage: Int = 0,
    val comicScrollRequestId: Int = 0,
    val preferences: ReaderPreferences = ReaderPreferences(),
    val comicReadingDirectionOverride: ComicReadingDirection? = null,
    val showControls: Boolean = false,
    val showToc: Boolean = false,
    val showSettings: Boolean = false,
    val errorMessage: String? = null,
) {
    val isStreamedComic: Boolean
        get() = publication == null && (format == ReaderFormat.CBR || format == ReaderFormat.CBZ) && totalPages > 0

    val effectiveComicReadingDirection: ComicReadingDirection
        get() = comicReadingDirectionOverride ?: preferences.comicReadingDirection
}

@HiltViewModel
class ReaderViewModel
    @Inject
    constructor(
        private val bookRepository: BookRepository,
        private val publicationLoader: PublicationLoader,
        private val preferencesStore: ReaderPreferencesStore,
        private val downloadRepository: DownloadRepository? = null,
        private val localProgressStore: LocalReadingProgressStore? = null,
        private val deviceInfoProvider: DeviceInfoProvider = AndroidDeviceInfoProvider,
        @IoDispatcher private val ioDispatcher: CoroutineDispatcher,
        private val uiStrings: UiStrings,
    ) : ViewModel() {
        private val _uiState =
            MutableStateFlow(
                ReaderUiState(preferences = preferencesStore.get()),
            )
        val uiState: StateFlow<ReaderUiState> = _uiState.asStateFlow()

        private var openJob: Job? = null
        private var backgroundDownloadJob: Job? = null
        private var syncDebounceJob: Job? = null
        private val syncScope =
            CoroutineScope(
                SupervisorJob() + ioDispatcher + CoroutineExceptionHandler { _, _ -> },
            )
        private var lastFormats: List<String> = emptyList()
        private var latestLocator: String? = null
        private var latestPercentage: Double = 0.0
        private var lastSyncedLocator: String? = null
        private var chapterPositions: Map<String, List<Int>> = emptyMap()

        fun openBook(
            bookId: String,
            title: String,
            formats: List<String>,
        ) {
            openJob?.cancel()
            backgroundDownloadJob?.cancel()
            closeCurrentPublication()
            lastFormats = formats

            val selectedFormat = selectFormat(formats)
            _uiState.update {
                it.copy(
                    isLoading = true,
                    bookId = bookId,
                    title = title,
                    format = selectedFormat,
                    publication = null,
                    initialLocator = null,
                    cbzArchivePath = null,
                    cbzEntries = emptyList(),
                    currentPageInChapter = 0,
                    totalPagesInChapter = 0,
                    currentPercentage = 0.0,
                    currentChapterTitle = null,
                    toc = emptyList(),
                    comicScrollTargetPage = 0,
                    comicScrollRequestId = 0,
                    comicReadingDirectionOverride = null,
                    showControls = false,
                    showToc = false,
                    showSettings = false,
                    errorMessage = null,
                )
            }

            if (selectedFormat == ReaderFormat.UNKNOWN) {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        errorMessage =
                            uiStrings.get(
                                ApiR.string.reader_unsupported_format_simple_format,
                                formats.firstOrNull() ?: selectedFormat.apiName,
                            ),
                    )
                }
                return
            }

            openJob =
                viewModelScope.launch {
                    publicationLoader.prepareCache()
                    val downloaded = downloadRepository?.getCompletedDownload(bookId)
                    if (selectedFormat == ReaderFormat.CBZ) {
                        val localCbz =
                            downloaded?.let { File(it.localFilePath) }
                                ?: publicationLoader
                                    .cacheFileFor(bookId, selectedFormat.apiName)
                                    .takeIf { it.exists() && it.length() > 0L }
                        if (localCbz != null) {
                            openLocalCbz(bookId, localCbz)
                        } else {
                            openServerStreamedComic(bookId, selectedFormat, backgroundDownload = true)
                        }
                        return@launch
                    }

                    if (downloaded != null) {
                        openLocalOrDownloadPublication(bookId, selectedFormat, File(downloaded.localFilePath))
                        return@launch
                    }

                    when (selectedFormat) {
                        ReaderFormat.CBR -> {
                            openServerStreamedComic(bookId, selectedFormat, backgroundDownload = false)
                        }

                        else -> {
                            openLocalOrDownloadPublication(bookId, selectedFormat)
                        }
                    }
                }
        }

        private suspend fun openLocalCbz(
            bookId: String,
            cbzFile: File,
        ) {
            val entries = withContext(ioDispatcher) { CbzArchiveReader.listImageEntries(cbzFile) }
            if (entries.isEmpty()) {
                openServerStreamedComic(bookId, ReaderFormat.CBZ, backgroundDownload = false)
                return
            }
            val (savedProgress, syncedBaseline, serverDirection) =
                coroutineScope {
                    val progressDeferred = async { bookRepository.getReadingProgress(bookId).getOrNull() }
                    val detailDeferred = async { bookRepository.getBookDetail(bookId).getOrNull() }
                    val (progress, baseline) = resolveSavedProgress(bookId, progressDeferred.await())
                    Triple(progress, baseline, serverDirectionToComicDirection(detailDeferred.await()?.readingDirection))
                }
            val totalPages = entries.size
            val startPage = ReadingLocatorMapper.resolvePageNumber(savedProgress, totalPages)
            val pct = (startPage.toDouble() / totalPages.toDouble()) * 100.0
            latestLocator = ReadingLocatorMapper.formatPageLocator(startPage)
            lastSyncedLocator = syncedBaseline
            latestPercentage = pct
            _uiState.update {
                it.copy(
                    isLoading = false,
                    format = ReaderFormat.CBZ,
                    cbzArchivePath = cbzFile.absolutePath,
                    cbzEntries = entries,
                    totalPages = totalPages,
                    currentPage = startPage,
                    currentPercentage = pct,
                    comicReadingDirectionOverride = serverDirection,
                    errorMessage = null,
                )
            }
        }

        private fun openDownloadedPublication(
            bookId: String,
            selectedFormat: ReaderFormat,
        ) {
            openJob =
                viewModelScope.launch {
                    openLocalOrDownloadPublication(bookId, selectedFormat)
                }
        }

        private suspend fun openLocalOrDownloadPublication(
            bookId: String,
            selectedFormat: ReaderFormat,
            localFileOverride: File? = null,
        ) {
            val serverProgress = bookRepository.getReadingProgress(bookId).getOrNull()
            val file =
                if (localFileOverride != null && localFileOverride.exists() && localFileOverride.length() > 0L) {
                    localFileOverride
                } else {
                    val destFile = publicationLoader.cacheFileFor(bookId, selectedFormat.apiName)
                    val downloadResult = bookRepository.downloadBookFile(bookId, selectedFormat.apiName, destFile)
                    downloadResult.getOrElse { error ->
                        _uiState.update {
                            it.copy(
                                isLoading = false,
                                errorMessage =
                                    error.toUiMessage(ApiR.string.reader_failed_to_download_book).resolve(uiStrings),
                            )
                        }
                        return
                    }
                }

            val pubResult = publicationLoader.openPublication(file)
            val publication =
                pubResult.getOrElse { error ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            errorMessage =
                                error
                                    .toUiMessage(
                                        UiMessage.Resource(
                                            ApiR.string.reader_failed_to_open_format,
                                            listOf(selectedFormat.apiName.uppercase()),
                                        ),
                                    ).resolve(uiStrings),
                        )
                    }
                    return
                }

            val (savedProgress, syncedBaseline) = resolveSavedProgress(bookId, serverProgress)
            // Positions power page counts and locator mapping. If the engine
            // cannot compute them the book still opens from its saved locator
            // or the start, rather than failing to open at all.
            val positions = publicationLoader.getPositions(publication).getOrDefault(emptyList())
            val initialLocator = ReadingLocatorMapper.resolveInitialLocator(savedProgress, positions)
            val toc = ReadiumPublicationManager.extractToc(publication)
            chapterPositions =
                if (selectedFormat == ReaderFormat.EPUB) {
                    ReadingLocatorMapper.buildChapterPositionRanges(positions)
                } else {
                    emptyMap()
                }
            val initialChapterPage =
                if (selectedFormat == ReaderFormat.EPUB) {
                    ReadingLocatorMapper.resolveChapterPage(
                        href = initialLocator?.href?.toString(),
                        position = initialLocator?.locations?.position,
                        progression = initialLocator?.locations?.progression,
                        chapterPositions = chapterPositions,
                    )
                } else {
                    null
                }
            latestLocator = savedProgress?.locator
            lastSyncedLocator = syncedBaseline
            latestPercentage = savedProgress?.percentage ?: 0.0
            _uiState.update {
                it.copy(
                    isLoading = false,
                    publication = publication,
                    initialLocator = initialLocator,
                    totalPages = positions.size,
                    currentPageInChapter = initialChapterPage?.currentPage ?: 0,
                    totalPagesInChapter = initialChapterPage?.totalPages ?: 0,
                    currentPercentage = latestPercentage,
                    toc = toc,
                    errorMessage = null,
                )
            }
        }

        private fun openServerStreamedComic(
            bookId: String,
            format: ReaderFormat,
            backgroundDownload: Boolean,
        ) {
            openJob =
                viewModelScope.launch {
                    val detailDeferred = async { bookRepository.getBookDetail(bookId) }
                    val progressDeferred = async { bookRepository.getReadingProgress(bookId).getOrNull() }
                    val detail =
                        detailDeferred.await().getOrElse { error ->
                            if (format == ReaderFormat.CBZ) {
                                openDownloadedPublication(bookId, format)
                            } else {
                                _uiState.update {
                                    it.copy(
                                        isLoading = false,
                                        errorMessage =
                                            error
                                                .toUiMessage(ApiR.string.reader_failed_to_load_comic_details)
                                                .resolve(uiStrings),
                                    )
                                }
                            }
                            return@launch
                        }
                    val totalPages = detail.pageCount ?: 0
                    if (totalPages <= 0) {
                        if (format == ReaderFormat.CBZ) {
                            openDownloadedPublication(bookId, format)
                        } else {
                            _uiState.update {
                                it.copy(
                                    isLoading = false,
                                    errorMessage =
                                        uiStrings.get(
                                            ApiR.string.reader_unsupported_format_format,
                                            format.apiName.uppercase(),
                                        ),
                                )
                            }
                        }
                        return@launch
                    }
                    val (savedProgress, syncedBaseline) = resolveSavedProgress(bookId, progressDeferred.await())
                    val startPage = ReadingLocatorMapper.resolvePageNumber(savedProgress, totalPages)
                    val pct = (startPage.toDouble() / totalPages.toDouble()) * 100.0
                    latestLocator = ReadingLocatorMapper.formatPageLocator(startPage)
                    lastSyncedLocator = syncedBaseline
                    latestPercentage = pct
                    val serverDirection = serverDirectionToComicDirection(detail.readingDirection)
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            format = format,
                            totalPages = totalPages,
                            currentPage = startPage,
                            currentPercentage = pct,
                            comicReadingDirectionOverride = serverDirection,
                            errorMessage = null,
                        )
                    }
                    if (backgroundDownload) {
                        val destFile = publicationLoader.cacheFileFor(bookId, format.apiName)
                        backgroundDownloadJob =
                            viewModelScope.launch {
                                // Best-effort prefetch: on failure the comic keeps
                                // streaming from the server and the next open retries.
                                bookRepository.downloadBookFile(bookId, format.apiName, destFile)
                            }
                    }
                }
        }

        fun comicPageUrl(
            bookId: String,
            pageNumber: Int,
            width: Int = 1440,
        ): String? = bookRepository.comicPageUrl(bookId, pageNumber, width)

        fun authenticatedOkHttpClient(): OkHttpClient = bookRepository.authenticatedOkHttpClient()

        fun onComicPageChanged(pageNumber: Int) {
            val total = _uiState.value.totalPages.coerceAtLeast(1)
            val clampedPage = pageNumber.coerceIn(1, total)
            val pct = (clampedPage.toDouble() / total.toDouble()) * 100.0
            val pageLocator = ReadingLocatorMapper.formatPageLocator(clampedPage)
            latestLocator = pageLocator
            latestPercentage = pct
            persistLocalProgress(_uiState.value.bookId, pageLocator, pct)
            _uiState.update {
                it.copy(
                    currentPage = clampedPage,
                    currentPercentage = pct,
                )
            }
            scheduleProgressSync()
        }

        fun jumpToComicPage(pageNumber: Int) {
            onComicPageChanged(pageNumber)
            val clampedPage =
                pageNumber.coerceIn(1, _uiState.value.totalPages.coerceAtLeast(1))
            _uiState.update {
                it.copy(
                    comicScrollTargetPage = clampedPage,
                    comicScrollRequestId = it.comicScrollRequestId + 1,
                )
            }
        }

        fun retry() {
            val state = _uiState.value
            if (state.bookId.isNotBlank()) {
                openBook(state.bookId, state.title, lastFormats)
            }
        }

        fun onLocationChanged(
            locatorJson: String,
            percentage: Double,
            chapterTitle: String?,
            position: Int? = null,
            href: String? = null,
            progression: Double? = null,
        ) {
            val clamped = percentage.coerceIn(0.0, 100.0)
            val chapterPage =
                if (_uiState.value.format == ReaderFormat.EPUB) {
                    ReadingLocatorMapper.resolveChapterPage(
                        href = href,
                        position = position,
                        progression = progression,
                        chapterPositions = chapterPositions,
                    )
                } else {
                    null
                }
            latestLocator = locatorJson
            latestPercentage = clamped
            persistLocalProgress(_uiState.value.bookId, locatorJson, clamped)
            _uiState.update {
                it.copy(
                    currentPercentage = clamped,
                    currentChapterTitle = chapterTitle ?: it.currentChapterTitle,
                    currentPage =
                        position?.coerceIn(1, it.totalPages.coerceAtLeast(1)) ?: it.currentPage,
                    currentPageInChapter = chapterPage?.currentPage ?: it.currentPageInChapter,
                    totalPagesInChapter = chapterPage?.totalPages ?: it.totalPagesInChapter,
                )
            }
            scheduleProgressSync()
        }

        private fun scheduleProgressSync() {
            syncDebounceJob?.cancel()
            syncDebounceJob =
                viewModelScope.launch {
                    delay(SYNC_DEBOUNCE_MS)
                    flushProgressSync()
                }
        }

        private suspend fun flushProgressSync() {
            val bookId = _uiState.value.bookId
            val locator = latestLocator ?: return
            if (bookId.isBlank() || locator == lastSyncedLocator) return
            val percentage = latestPercentage
            val result =
                bookRepository.updateReadingProgress(
                    bookId = bookId,
                    locator = locator,
                    percentage = percentage,
                    completed = percentage >= BookRepository.COMPLETED_PERCENTAGE_THRESHOLD,
                    deviceName = deviceInfoProvider.deviceName(),
                )
            if (result.isSuccess) {
                lastSyncedLocator = locator
                localProgressStore?.markSynced(bookId, locator)
            } else {
                downloadRepository?.queueOfflineProgress(
                    PendingProgressSync(
                        itemId = bookId,
                        mediaType = DownloadMediaType.BOOK,
                        locator = locator,
                        percentage = percentage,
                        completed = percentage >= BookRepository.COMPLETED_PERCENTAGE_THRESHOLD,
                        updatedAtMs = System.currentTimeMillis(),
                    ),
                )
            }
        }

        private fun persistLocalProgress(
            bookId: String,
            locator: String,
            percentage: Double,
        ) {
            if (bookId.isBlank()) return
            localProgressStore?.save(
                LocalReadingProgress(
                    bookId = bookId,
                    locator = locator,
                    percentage = percentage,
                    savedAtMs = System.currentTimeMillis(),
                ),
            )
        }

        /**
         * Chooses the progress to resume from and the locator baseline the
         * server has acknowledged. Unsynced local progress (never pushed, or
         * queued after a failed sync) wins over the server copy; synced local
         * progress defers to the server so other devices can advance it.
         */
        private fun resolveSavedProgress(
            bookId: String,
            serverProgress: BookReadingProgress?,
        ): Pair<BookReadingProgress?, String?> {
            val local = localProgressStore?.get(bookId)
            if (local == null) return serverProgress to serverProgress?.locator
            if (serverProgress == null || local.hasUnsyncedChanges) {
                return local.toBookReadingProgress() to local.lastSyncedLocator
            }
            return serverProgress to serverProgress.locator
        }

        fun toggleControls() {
            _uiState.update { it.copy(showControls = !it.showControls) }
        }

        fun setShowToc(show: Boolean) {
            _uiState.update { it.copy(showToc = show, showSettings = false) }
        }

        fun setShowSettings(show: Boolean) {
            _uiState.update { it.copy(showSettings = show, showToc = false) }
        }

        fun setTheme(theme: ReaderTheme) {
            preferencesStore.saveTheme(theme)
            _uiState.update { it.copy(preferences = it.preferences.copy(theme = theme)) }
        }

        fun setFontFamily(fontFamily: ReaderFontFamily) {
            preferencesStore.saveFontFamily(fontFamily)
            _uiState.update { it.copy(preferences = it.preferences.copy(fontFamily = fontFamily)) }
        }

        fun setFontSizePercent(percent: Int) {
            val next = percent.coerceIn(60, 250)
            preferencesStore.saveFontSizePercent(next)
            _uiState.update { it.copy(preferences = it.preferences.copy(fontSizePercent = next)) }
        }

        fun setReaderOrientation(orientation: ReaderOrientation) {
            preferencesStore.saveReaderOrientation(orientation)
            _uiState.update { it.copy(preferences = it.preferences.copy(readerOrientation = orientation)) }
        }

        fun setPageTurnMode(mode: ReaderPageTurnMode) {
            preferencesStore.savePageTurnMode(mode)
            _uiState.update { it.copy(preferences = it.preferences.copy(pageTurnMode = mode)) }
        }

        fun setComicReadingDirection(direction: ComicReadingDirection) {
            preferencesStore.saveComicReadingDirection(direction)
            _uiState.update {
                it.copy(
                    preferences = it.preferences.copy(comicReadingDirection = direction),
                    comicReadingDirectionOverride = direction,
                )
            }
        }

        fun closeBook(onProgressSynced: () -> Unit = {}) {
            syncDebounceJob?.cancel()
            val bookId = _uiState.value.bookId
            val locator = latestLocator
            val percentage = latestPercentage
            if (bookId.isNotBlank() && locator != null && locator != lastSyncedLocator) {
                lastSyncedLocator = locator
                syncScope.launch {
                    try {
                        val result =
                            bookRepository.updateReadingProgress(
                                bookId = bookId,
                                locator = locator,
                                percentage = percentage,
                                completed = percentage >= BookRepository.COMPLETED_PERCENTAGE_THRESHOLD,
                                deviceName = deviceInfoProvider.deviceName(),
                            )
                        if (result.isSuccess) {
                            localProgressStore?.markSynced(bookId, locator)
                        } else {
                            downloadRepository?.queueOfflineProgress(
                                PendingProgressSync(
                                    itemId = bookId,
                                    mediaType = DownloadMediaType.BOOK,
                                    locator = locator,
                                    percentage = percentage,
                                    completed = percentage >= BookRepository.COMPLETED_PERCENTAGE_THRESHOLD,
                                    updatedAtMs = System.currentTimeMillis(),
                                ),
                            )
                        }
                    } catch (ce: CancellationException) {
                        throw ce
                    } catch (_: Exception) {
                        // Best effort: the locator is stored locally and retried later.
                    }
                    withContext(Dispatchers.Main.immediate) { onProgressSynced() }
                }
            } else {
                onProgressSynced()
            }
            openJob?.cancel()
            backgroundDownloadJob?.cancel()
            closeCurrentPublication()
            latestLocator = null
            lastSyncedLocator = null
            latestPercentage = 0.0
            chapterPositions = emptyMap()
            _uiState.update {
                it.copy(
                    isLoading = false,
                    publication = null,
                    initialLocator = null,
                    currentPageInChapter = 0,
                    totalPagesInChapter = 0,
                    toc = emptyList(),
                    showControls = false,
                    showToc = false,
                    showSettings = false,
                    errorMessage = null,
                )
            }
        }

        private fun closeCurrentPublication() {
            _uiState.value.publication?.close()
        }

        override fun onCleared() {
            closeCurrentPublication()
            super.onCleared()
        }

        companion object {
            private const val SYNC_DEBOUNCE_MS = 2_000L

            fun serverDirectionToComicDirection(readingDirection: String?): ComicReadingDirection? =
                when (readingDirection?.trim()?.lowercase()) {
                    "rtl" -> ComicReadingDirection.RIGHT_TO_LEFT
                    "ltr" -> ComicReadingDirection.LEFT_TO_RIGHT
                    else -> null
                }

            fun selectFormat(formats: List<String>): ReaderFormat {
                val parsed = formats.map { ReaderFormat.fromString(it) }
                return when {
                    ReaderFormat.EPUB in parsed -> ReaderFormat.EPUB
                    ReaderFormat.CBZ in parsed -> ReaderFormat.CBZ
                    ReaderFormat.PDF in parsed -> ReaderFormat.PDF
                    ReaderFormat.CBR in parsed -> ReaderFormat.CBR
                    else -> parsed.firstOrNull() ?: ReaderFormat.UNKNOWN
                }
            }
        }
    }
