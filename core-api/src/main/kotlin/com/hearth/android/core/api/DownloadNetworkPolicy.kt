package com.hearth.android.core.api

import com.hearth.android.core.model.DownloadScheduler
import com.hearth.android.core.model.DownloadStatus
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.util.Optional
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Reconciles scheduled download work with the current Wi-Fi-only preference.
 */
interface DownloadNetworkPolicy {
    suspend fun reapplyWifiOnlyPolicy()
}

/**
 * Serializes download progress updates with network-policy changes so a
 * cancelled worker cannot overwrite the queued state set by a policy change.
 */
@Singleton
class DownloadStateLock
    @Inject
    constructor() {
        val mutex = Mutex()
    }

@Singleton
class HearthDownloadNetworkPolicy
    @Inject
    constructor(
        private val dao: DownloadDao,
        private val preferencesStore: DownloadPreferencesStore,
        private val schedulerOptional: Optional<DownloadScheduler>,
        private val stateLock: DownloadStateLock,
    ) : DownloadNetworkPolicy {
        private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO

        override suspend fun reapplyWifiOnlyPolicy() {
            val scheduler = schedulerOptional.orElse(null) ?: return
            withContext(ioDispatcher + NonCancellable) {
                stateLock.mutex.withLock {
                    val wifiOnly = preferencesStore.get().wifiOnly
                    val activeStatuses =
                        setOf(
                            DownloadStatus.QUEUED.name,
                            DownloadStatus.DOWNLOADING.name,
                        )
                    val activeItems = dao.getAllOnce().filter { it.status in activeStatuses }
                    for (item in activeItems) {
                        if (item.status == DownloadStatus.DOWNLOADING.name) {
                            dao.updateProgress(
                                itemId = item.itemId,
                                status = DownloadStatus.QUEUED.name,
                                bytesDownloaded = item.bytesDownloaded,
                                totalBytes = item.totalBytes,
                                errorMessage = null,
                            )
                        }
                        scheduler.rescheduleDownload(
                            itemId = item.itemId,
                            wifiOnly = wifiOnly,
                        )
                    }
                }
            }
        }
    }
