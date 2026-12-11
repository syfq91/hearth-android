package com.hearth.android.core.model

import java.time.Instant

enum class ReaderFormat(
    val apiName: String,
) {
    EPUB("epub"),
    PDF("pdf"),
    CBZ("cbz"),
    CBR("cbr"),
    UNKNOWN("unknown"),
    ;

    companion object {
        fun fromString(raw: String): ReaderFormat =
            when (raw.trim().lowercase()) {
                "epub" -> EPUB
                "pdf" -> PDF
                "cbz" -> CBZ
                "cbr" -> CBR
                else -> UNKNOWN
            }
    }
}

enum class ReaderTheme {
    LIGHT,
    DARK,
    SEPIA,
}

enum class ReaderFontFamily {
    DEFAULT,
    SANS_SERIF,
    SERIF,
    OPEN_DYSLEXIC,
}

enum class ReaderPageTurnMode {
    PAGINATED,
    SCROLL,
}

enum class ReaderOrientation {
    SENSOR,
    PORTRAIT,
    LANDSCAPE,
}

enum class ReaderImageFilterQuality {
    LOW,
    MEDIUM,
    HIGH,
    NONE,
}

enum class ComicReadingDirection {
    LEFT_TO_RIGHT,
    RIGHT_TO_LEFT,
    VERTICAL,
}

data class BookTocEntry(
    val title: String,
    val href: String,
    val children: List<BookTocEntry> = emptyList(),
)

data class BookReadingProgress(
    val bookId: String,
    val locator: String,
    val percentage: Double,
    val completed: Boolean,
    val updatedAt: String? = null,
    val deviceName: String? = null,
)

/**
 * Last reading position persisted on this device before server sync.
 *
 * [lastSyncedLocator] is the locator the server last acknowledged; when it
 * differs from [locator] this device holds unsynced progress that must win
 * over the server copy on the next open.
 */
data class LocalReadingProgress(
    val bookId: String,
    val locator: String,
    val percentage: Double,
    val savedAtMs: Long,
    val lastSyncedLocator: String? = null,
) {
    val hasUnsyncedChanges: Boolean
        get() = locator != lastSyncedLocator

    fun toBookReadingProgress(): BookReadingProgress =
        BookReadingProgress(
            bookId = bookId,
            locator = locator,
            percentage = percentage,
            completed = percentage >= 99.0,
            updatedAt = Instant.ofEpochMilli(savedAtMs).toString(),
        )
}

data class ReaderPreferences(
    val theme: ReaderTheme = ReaderTheme.LIGHT,
    val fontFamily: ReaderFontFamily = ReaderFontFamily.DEFAULT,
    val fontSizePercent: Int = 100,
    val pageTurnMode: ReaderPageTurnMode = ReaderPageTurnMode.PAGINATED,
    val readerOrientation: ReaderOrientation = ReaderOrientation.SENSOR,
    val imageFilterQuality: ReaderImageFilterQuality = ReaderImageFilterQuality.LOW,
    val comicReadingDirection: ComicReadingDirection = ComicReadingDirection.LEFT_TO_RIGHT,
)
