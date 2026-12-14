package com.hearth.android.core.api

import com.hearth.android.core.model.AuthTokens
import com.hearth.android.core.model.ComicReadingDirection
import com.hearth.android.core.model.LocalReadingProgress
import com.hearth.android.core.model.ReaderFontFamily
import com.hearth.android.core.model.ReaderOrientation
import com.hearth.android.core.model.ReaderPageTurnMode
import com.hearth.android.core.model.ReaderPreferences
import com.hearth.android.core.model.ReaderTheme
import com.hearth.android.core.model.ServerConfig
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class InMemoryLocalReadingProgressStore : LocalReadingProgressStore {
    private val entries = mutableMapOf<String, LocalReadingProgress>()

    @Synchronized
    override fun save(progress: LocalReadingProgress) {
        val existing = entries[progress.bookId]
        entries[progress.bookId] =
            progress.copy(lastSyncedLocator = existing?.lastSyncedLocator ?: progress.lastSyncedLocator)
    }

    @Synchronized
    override fun get(bookId: String): LocalReadingProgress? = entries[bookId]

    @Synchronized
    override fun markSynced(
        bookId: String,
        locator: String,
    ) {
        entries[bookId]?.let { entries[bookId] = it.copy(lastSyncedLocator = locator) }
    }
}

class InMemoryReaderPreferencesStore(
    initial: ReaderPreferences = ReaderPreferences(),
) : ReaderPreferencesStore {
    private var prefs = initial

    override fun get(): ReaderPreferences = prefs

    override fun saveTheme(theme: ReaderTheme) {
        prefs = prefs.copy(theme = theme)
    }

    override fun saveFontFamily(fontFamily: ReaderFontFamily) {
        prefs = prefs.copy(fontFamily = fontFamily)
    }

    override fun saveFontSizePercent(percent: Int) {
        prefs = prefs.copy(fontSizePercent = percent.coerceIn(60, 250))
    }

    override fun savePageTurnMode(mode: ReaderPageTurnMode) {
        prefs = prefs.copy(pageTurnMode = mode)
    }

    override fun saveReaderOrientation(orientation: ReaderOrientation) {
        prefs = prefs.copy(readerOrientation = orientation)
    }

    override fun saveComicReadingDirection(direction: ComicReadingDirection) {
        prefs = prefs.copy(comicReadingDirection = direction)
    }
}

class InMemoryServerConfigStore(
    initial: ServerConfig? = null,
) : ServerConfigStore {
    private val state = MutableStateFlow(initial)
    override val serverConfig: StateFlow<ServerConfig?> = state.asStateFlow()

    override fun get(): ServerConfig? = state.value

    override fun save(config: ServerConfig) {
        state.value = config
    }

    override fun clear() {
        state.value = null
    }
}

class InMemoryTokenStore(
    initial: AuthTokens? = null,
) : TokenStore {
    @Volatile
    private var tokens: AuthTokens? = initial

    override fun getTokens(): AuthTokens? = tokens

    override fun saveTokens(tokens: AuthTokens) {
        this.tokens = tokens
    }

    override fun clear() {
        this.tokens = null
    }
}
