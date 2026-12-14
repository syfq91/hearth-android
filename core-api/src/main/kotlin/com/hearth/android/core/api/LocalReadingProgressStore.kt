package com.hearth.android.core.api

import android.content.Context
import com.hearth.android.core.model.LocalReadingProgress
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Persists the latest reading position per book on this device, independently
 * of server sync, so progress survives offline periods and process death.
 */
interface LocalReadingProgressStore {
    fun save(progress: LocalReadingProgress)

    fun get(bookId: String): LocalReadingProgress?

    fun markSynced(
        bookId: String,
        locator: String,
    )
}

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

@Singleton
class SharedPrefsLocalReadingProgressStore
    @Inject
    constructor(
        @ApplicationContext context: Context,
    ) : LocalReadingProgressStore {
        private val prefs by lazy {
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        }

        override fun save(progress: LocalReadingProgress) {
            prefs
                .edit()
                .putString(locatorKey(progress.bookId), progress.locator)
                .putString(percentageKey(progress.bookId), progress.percentage.toString())
                .putLong(savedAtKey(progress.bookId), progress.savedAtMs)
                .apply()
        }

        override fun get(bookId: String): LocalReadingProgress? {
            val locator = prefs.getString(locatorKey(bookId), null) ?: return null
            val percentage = prefs.getString(percentageKey(bookId), null)?.toDoubleOrNull() ?: 0.0
            return LocalReadingProgress(
                bookId = bookId,
                locator = locator,
                percentage = percentage,
                savedAtMs = prefs.getLong(savedAtKey(bookId), 0L),
                lastSyncedLocator = prefs.getString(syncedLocatorKey(bookId), null),
            )
        }

        override fun markSynced(
            bookId: String,
            locator: String,
        ) {
            prefs.edit().putString(syncedLocatorKey(bookId), locator).apply()
        }

        private fun locatorKey(bookId: String) = "$bookId.locator"

        private fun percentageKey(bookId: String) = "$bookId.percentage"

        private fun savedAtKey(bookId: String) = "$bookId.saved_at_ms"

        private fun syncedLocatorKey(bookId: String) = "$bookId.synced_locator"

        private companion object {
            const val PREFS_NAME = "hearth_local_reading_progress"
        }
    }
