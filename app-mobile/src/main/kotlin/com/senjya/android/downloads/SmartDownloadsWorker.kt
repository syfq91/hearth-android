package com.senjya.android.downloads

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.senjya.android.core.api.SmartDownloadsReconciler
import com.senjya.android.core.api.isRetryableNetworkError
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
        return reconciler.reconcile().fold(
            onSuccess = { Result.success() },
            onFailure = { error -> if (error.isRetryableNetworkError()) Result.retry() else Result.failure() },
        )
    }
}
