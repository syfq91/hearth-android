package com.hearth.android.feature.reader

import com.hearth.android.core.model.BookReadingProgress
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.readium.r2.shared.publication.Locator
import org.readium.r2.shared.util.Url
import org.readium.r2.shared.util.mediatype.MediaType
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class ReadingLocatorMapperTest {
    private val samplePositions =
        listOf(
            locator("ch1.xhtml", 0.0, 1),
            locator("ch2.xhtml", 0.25, 2),
            locator("ch3.xhtml", 0.50, 3),
            locator("ch4.xhtml", 0.75, 4),
            locator("ch5.xhtml", 1.0, 5),
        )

    @Test
    fun `resolveInitialLocator parses Readium JSON locator directly`() {
        val original = locator("ch3.xhtml", 0.52, 3)
        val progress =
            BookReadingProgress(
                bookId = "book-1",
                locator = original.toJSON().toString(),
                percentage = 52.0,
                completed = false,
            )

        val resolved = ReadingLocatorMapper.resolveInitialLocator(progress, samplePositions)
        assertNotNull(resolved)
        assertEquals(original.href, resolved?.href)
        assertEquals(0.52, resolved?.locations?.totalProgression ?: 0.0, 0.001)
    }

    @Test
    fun `resolveInitialLocator falls back to percentage for web epubcfi`() {
        val progress =
            BookReadingProgress(
                bookId = "book-1",
                locator = "epubcfi(/6/4[chap03]!/4/2/10)",
                percentage = 51.0,
                completed = false,
            )

        val resolved = ReadingLocatorMapper.resolveInitialLocator(progress, samplePositions)
        assertNotNull(resolved)
        assertEquals(Url("ch3.xhtml"), resolved?.href)
    }

    @Test
    fun `resolveInitialLocator returns null when progress is null`() {
        assertNull(ReadingLocatorMapper.resolveInitialLocator(null, samplePositions))
    }

    @Test
    fun `resolvePageNumber prefers structured page over locator and percentage`() {
        assertEquals(
            18,
            ReadingLocatorMapper.resolvePageNumber(
                BookReadingProgress(
                    bookId = "b",
                    locator = "epubcfi(/6/2)",
                    percentage = 10.0,
                    completed = false,
                    locatorType = "epubcfi",
                    page = 18,
                    totalPages = 100,
                ),
                totalPages = 100,
            ),
        )
        assertEquals(
            14,
            ReadingLocatorMapper.resolvePageNumber(
                BookReadingProgress("b", "page:14", 10.0, false),
                totalPages = 100,
            ),
        )
        assertEquals(
            42,
            ReadingLocatorMapper.resolvePageNumber(
                BookReadingProgress("b", """{"page": 42, "zoom": 1.2}""", 42.0, false),
                totalPages = 100,
            ),
        )
        assertEquals(
            25,
            ReadingLocatorMapper.resolvePageNumber(
                BookReadingProgress("b", "epubcfi(/6/2)", 25.0, false),
                totalPages = 100,
            ),
        )
        assertEquals("page:7", ReadingLocatorMapper.formatPageLocator(7))
    }

    @Test
    fun `resolveChapterPage maps positions and progression within a chapter`() {
        val positions =
            listOf(
                locator("ch1.xhtml", 0.0, 1),
                locator("ch1.xhtml", 0.1, 2),
                locator("ch2.xhtml", 0.2, 3),
                locator("ch2.xhtml", 0.4, 4),
                locator("ch2.xhtml", 0.6, 5),
                locator("ch2.xhtml", 0.8, 6),
            )
        val ranges = ReadingLocatorMapper.buildChapterPositionRanges(positions)

        assertEquals(
            ReadingLocatorMapper.ChapterPage(2, 4),
            ReadingLocatorMapper.resolveChapterPage("ch2.xhtml#sec1", position = 4, progression = null, ranges),
        )
        assertEquals(
            ReadingLocatorMapper.ChapterPage(3, 4),
            ReadingLocatorMapper.resolveChapterPage("ch2.xhtml", position = null, progression = 0.5, ranges),
        )
        assertEquals(
            ReadingLocatorMapper.ChapterPage(4, 4),
            ReadingLocatorMapper.resolveChapterPage("ch2.xhtml", position = null, progression = 1.0, ranges),
        )
        assertNull(
            ReadingLocatorMapper.resolveChapterPage("missing.xhtml", position = 1, progression = 0.0, ranges),
        )
    }

    private fun locator(
        href: String,
        totalProgression: Double,
        position: Int,
    ): Locator =
        Locator(
            href = Url(href)!!,
            mediaType = MediaType.XHTML,
            locations =
                Locator.Locations(
                    totalProgression = totalProgression,
                    position = position,
                ),
        )
}
