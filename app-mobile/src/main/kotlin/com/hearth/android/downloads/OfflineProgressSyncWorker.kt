package com.hearth.android.downloads

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.hearth.android.core.api.DownloadRepository
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent

class OfflineProgressSyncWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {
    @EntryPoint
    @InstallIn(SingletonComponent::class)
    interface WorkerEntryPoint {
        fun downloadRepository(): DownloadRepository
    }

    override suspend fun doWork(): Result {
        val repo =
            EntryPointAccessors
                .fromApplication(
                    applicationContext,
                    WorkerEntryPoint::class.java,
                ).downloadRepository()
        val flushResult = repo.flushPendingProgress()
        return if (flushResult.isSuccess) Result.success() else Result.retry()
    }
}
