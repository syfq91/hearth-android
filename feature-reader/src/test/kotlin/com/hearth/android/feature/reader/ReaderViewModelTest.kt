package com.hearth.android.feature.reader

import com.hearth.android.core.api.BookRepository
import com.hearth.android.core.api.InMemoryReaderPreferencesStore
import com.hearth.android.core.model.BookReadingProgress
import com.hearth.android.core.model.MediaDetail
import com.hearth.android.core.model.ReaderFormat
import com.hearth.android.core.model.ReaderPageTurnMode
import com.hearth.android.core.model.ReaderTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import okhttp3.OkHttpClient
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.readium.r2.shared.publication.Publication
import java.io.File

@OptIn(ExperimentalCoroutinesApi::class)
class ReaderViewModelTest {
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
    fun `selectFormat prefers epub over cbz pdf cbr`() {
        assertEquals(ReaderFormat.EPUB, ReaderViewModel.selectFormat(listOf("cbz", "epub")))
        assertEquals(ReaderFormat.CBZ, ReaderViewModel.selectFormat(listOf("pdf", "cbz")))
        assertEquals(ReaderFormat.PDF, ReaderViewModel.selectFormat(listOf("cbr", "pdf")))
        assertEquals(ReaderFormat.CBR, ReaderViewModel.selectFormat(listOf("cbr")))
        assertEquals(ReaderFormat.UNKNOWN, ReaderViewModel.selectFormat(emptyList()))
    }

    @Test
    fun `preferences updates persist in store and clamp font size`() {
        val store = InMemoryReaderPreferencesStore()
        val vm =
            ReaderViewModel(
                bookRepository = FakeBookRepository(),
                publicationLoader = FakePublicationLoader(),
                preferencesStore = store,
            )

        vm.setTheme(ReaderTheme.SEPIA)
        assertEquals(ReaderTheme.SEPIA, vm.uiState.value.preferences.theme)
        assertEquals(ReaderTheme.SEPIA, store.get().theme)

        vm.adjustFontSize(30)
        assertEquals(130, vm.uiState.value.preferences.fontSizePercent)
        vm.adjustFontSize(500)
        assertEquals(200, vm.uiState.value.preferences.fontSizePercent)
        vm.adjustFontSize(-500)
        assertEquals(75, vm.uiState.value.preferences.fontSizePercent)

        vm.setPageTurnMode(ReaderPageTurnMode.SCROLL)
        assertEquals(ReaderPageTurnMode.SCROLL, vm.uiState.value.preferences.pageTurnMode)
        assertEquals(ReaderPageTurnMode.SCROLL, store.get().pageTurnMode)
    }

    @Test
    fun `toc and settings sheets are mutually exclusive`() {
        val vm =
            ReaderViewModel(
                bookRepository = FakeBookRepository(),
                publicationLoader = FakePublicationLoader(),
                preferencesStore = InMemoryReaderPreferencesStore(),
            )

        vm.setShowToc(true)
        assertTrue(vm.uiState.value.showToc)
        assertFalse(vm.uiState.value.showSettings)

        vm.setShowSettings(true)
        assertFalse(vm.uiState.value.showToc)
        assertTrue(vm.uiState.value.showSettings)
    }

    private class FakeBookRepository : BookRepository {
        override suspend fun getBookDetail(bookId: String): Result<MediaDetail.Book> = Result.failure(UnsupportedOperationException())

        override suspend fun downloadBookFile(
            bookId: String,
            format: String,
            destFile: File,
        ): Result<File> = Result.failure(UnsupportedOperationException())

        override suspend fun getReadingProgress(bookId: String): Result<BookReadingProgress?> = Result.success(null)

        override suspend fun updateReadingProgress(
            bookId: String,
            locator: String,
            percentage: Double,
            completed: Boolean,
            deviceName: String?,
        ): Result<BookReadingProgress> = Result.failure(UnsupportedOperationException())

        override fun comicPageUrl(
            bookId: String,
            pageNumber: Int,
            width: Int?,
        ): String? = null

        override fun authenticatedOkHttpClient(): OkHttpClient = OkHttpClient()
    }

    private class FakePublicationLoader : PublicationLoader {
        override suspend fun openPublication(file: File): Result<Publication> = Result.failure(UnsupportedOperationException())

        override fun cacheFileFor(
            bookId: String,
            format: String,
        ): File = File("/tmp/$bookId.$format")
    }
}
