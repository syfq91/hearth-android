package com.senjya.android.core.api

import android.content.Context
import android.os.Build
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ListenableWorker
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequest
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import java.util.concurrent.TimeUnit

abstract class BaseAppUpdateCheckWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {
    protected abstract val variant: AppUpdateVariant

    @EntryPoint
    @InstallIn(SingletonComponent::class)
    interface UpdateWorkerEntryPoint {
        fun appUpdateRepository(): AppUpdateRepository

        fun updatePreferencesStore(): UpdatePreferencesStore
    }

    override suspend fun doWork(): Result {
        val entryPoint =
            EntryPointAccessors.fromApplication(
                applicationContext,
                UpdateWorkerEntryPoint::class.java,
            )
        val prefs = entryPoint.updatePreferencesStore()
        if (!prefs.get().autoCheckDaily) return Result.success()

        val currentVersion =
            runCatching {
                applicationContext.packageManager
                    .getPackageInfo(applicationContext.packageName, 0)
                    .versionName
                    .orEmpty()
            }.getOrDefault("")
        if (currentVersion.isBlank()) return Result.success()

        return entryPoint
            .appUpdateRepository()
            .checkForUpdate(
                currentVersion = currentVersion,
                variant = variant,
                supportedAbis = Build.SUPPORTED_ABIS.toList(),
            ).fold(
                onSuccess = { info ->
                    prefs.setLastCheckResult(
                        checkedAtMs = System.currentTimeMillis(),
                        latestAvailableVersion = info?.versionName,
                    )
                    Result.success()
                },
                onFailure = { Result.retry() },
            )
    }
}

fun setAppUpdateCheckEnabled(
    context: Context,
    enabled: Boolean,
    workerClass: Class<out ListenableWorker>,
    workName: String,
) {
    val workManager = WorkManager.getInstance(context)
    if (enabled) {
        val request =
            PeriodicWorkRequest
                .Builder(workerClass, 1, TimeUnit.DAYS)
                .setConstraints(
                    Constraints
                        .Builder()
                        .setRequiredNetworkType(NetworkType.CONNECTED)
                        .build(),
                ).build()
        workManager.enqueueUniquePeriodicWork(
            workName,
            ExistingPeriodicWorkPolicy.UPDATE,
            request,
        )
    } else {
        workManager.cancelUniqueWork(workName)
    }
}
