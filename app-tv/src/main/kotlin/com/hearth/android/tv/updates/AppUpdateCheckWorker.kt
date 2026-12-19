package com.hearth.android.tv.updates

import android.content.Context
import android.os.Build
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.hearth.android.core.api.AppUpdateRepository
import com.hearth.android.core.api.AppUpdateVariant
import com.hearth.android.core.api.UpdatePreferencesStore
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import java.util.concurrent.TimeUnit

class AppUpdateCheckWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {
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
                variant = AppUpdateVariant.TV,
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

    companion object {
        private const val WORK_NAME = "hearth_tv_daily_update_check"

        fun setEnabled(
            context: Context,
            enabled: Boolean,
        ) {
            val wm = WorkManager.getInstance(context)
            if (enabled) {
                val request =
                    PeriodicWorkRequestBuilder<AppUpdateCheckWorker>(1, TimeUnit.DAYS)
                        .setConstraints(
                            Constraints
                                .Builder()
                                .setRequiredNetworkType(NetworkType.CONNECTED)
                                .build(),
                        ).build()
                wm.enqueueUniquePeriodicWork(
                    WORK_NAME,
                    ExistingPeriodicWorkPolicy.UPDATE,
                    request,
                )
            } else {
                wm.cancelUniqueWork(WORK_NAME)
            }
        }
    }
}
