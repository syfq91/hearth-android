package com.hearth.android.downloads

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import com.hearth.android.core.model.DownloadScheduler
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

        private companion object {
            const val SYNC_WORK_NAME = "hearth_offline_progress_sync"

            fun workNameFor(itemId: String): String = "hearth_download_$itemId"
        }
    }

@Module
@InstallIn(SingletonComponent::class)
abstract class MobileDownloadModule {
    @Binds
    @Singleton
    abstract fun bindDownloadScheduler(impl: WorkManagerDownloadScheduler): DownloadScheduler
}
