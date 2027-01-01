package com.senjya.android.downloads

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import com.senjya.android.core.model.DownloadScheduler
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class WorkManagerDownloadScheduler
    @Inject
    constructor(
        @ApplicationContext private val context: Context,
    ) : DownloadScheduler {
        private val workManager: WorkManager
            get() = WorkManager.getInstance(context)

        override fun scheduleDownload(
            itemId: String,
            wifiOnly: Boolean,
        ) {
            enqueueDownload(itemId, wifiOnly, ExistingWorkPolicy.KEEP)
        }

        override fun rescheduleDownload(
            itemId: String,
            wifiOnly: Boolean,
        ) {
            enqueueDownload(itemId, wifiOnly, ExistingWorkPolicy.REPLACE)
        }

        private fun enqueueDownload(
            itemId: String,
            wifiOnly: Boolean,
            existingWorkPolicy: ExistingWorkPolicy,
        ) {
            val networkType = if (wifiOnly) NetworkType.UNMETERED else NetworkType.CONNECTED
            val request =
                OneTimeWorkRequestBuilder<MediaDownloadWorker>()
                    .setInputData(workDataOf(MediaDownloadWorker.KEY_ITEM_ID to itemId))
                    .setConstraints(
                        Constraints
                            .Builder()
                            .setRequiredNetworkType(networkType)
                            .setRequiresStorageNotLow(true)
                            .build(),
                    ).setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 15, TimeUnit.SECONDS)
                    .build()

            workManager.enqueueUniqueWork(
                workNameFor(itemId),
                existingWorkPolicy,
                request,
            )
        }

        override fun cancelDownload(itemId: String) {
            workManager.cancelUniqueWork(workNameFor(itemId))
        }

        override fun schedulePendingProgressSync() {
            val request =
                OneTimeWorkRequestBuilder<OfflineProgressSyncWorker>()
                    .setConstraints(
                        Constraints
                            .Builder()
                            .setRequiredNetworkType(NetworkType.CONNECTED)
                            .build(),
                    ).build()
            workManager.enqueueUniqueWork(
                SYNC_WORK_NAME,
                ExistingWorkPolicy.REPLACE,
                request,
            )
        }

        override fun scheduleSmartDownloads() {
            val constraints =
                Constraints
                    .Builder()
                    .setRequiredNetworkType(NetworkType.UNMETERED)
                    .setRequiresStorageNotLow(true)
                    .build()
            val immediateRequest =
                OneTimeWorkRequestBuilder<SmartDownloadsWorker>()
                    .setConstraints(constraints)
                    .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 15, TimeUnit.SECONDS)
                    .build()
            workManager.enqueueUniqueWork(
                SMART_DOWNLOADS_NOW_WORK_NAME,
                ExistingWorkPolicy.REPLACE,
                immediateRequest,
            )
            ensureSmartDownloadsScheduled()
        }

        override fun ensureSmartDownloadsScheduled() {
            val constraints =
                Constraints
                    .Builder()
                    .setRequiredNetworkType(NetworkType.UNMETERED)
                    .setRequiresStorageNotLow(true)
                    .build()
            val periodicRequest =
                PeriodicWorkRequestBuilder<SmartDownloadsWorker>(6, TimeUnit.HOURS)
                    .setConstraints(constraints)
                    .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 15, TimeUnit.SECONDS)
                    .build()
            workManager.enqueueUniquePeriodicWork(
                SMART_DOWNLOADS_PERIODIC_WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                periodicRequest,
            )
        }

        override fun cancelSmartDownloads() {
            workManager.cancelUniqueWork(SMART_DOWNLOADS_NOW_WORK_NAME)
            workManager.cancelUniqueWork(SMART_DOWNLOADS_PERIODIC_WORK_NAME)
        }

        private companion object {
            const val SYNC_WORK_NAME = "senjya_offline_progress_sync"
            const val SMART_DOWNLOADS_NOW_WORK_NAME = "senjya_smart_downloads_now"
            const val SMART_DOWNLOADS_PERIODIC_WORK_NAME = "senjya_smart_downloads_periodic"

            fun workNameFor(itemId: String): String = "senjya_download_$itemId"
        }
    }

@Module
@InstallIn(SingletonComponent::class)
abstract class MobileDownloadModule {
    @Binds
    @Singleton
    abstract fun bindDownloadScheduler(impl: WorkManagerDownloadScheduler): DownloadScheduler
}
