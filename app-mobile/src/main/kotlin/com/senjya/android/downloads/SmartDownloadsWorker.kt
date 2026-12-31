package com.senjya.android.downloads

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.senjya.android.core.api.SmartDownloadsReconciler
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent

class SmartDownloadsWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {
    @EntryPoint
    @InstallIn(SingletonComponent::class)
    interface WorkerEntryPoint {
        fun smartDownloadsReconciler(): SmartDownloadsReconciler
    }

    override suspend fun doWork(): Result {
        val reconciler =
            EntryPointAccessors
                .fromApplication(
                    applicationContext,
                    WorkerEntryPoint::class.java,
                ).smartDownloadsReconciler()
        return if (reconciler.reconcile().isSuccess) Result.success() else Result.retry()
    }
}
