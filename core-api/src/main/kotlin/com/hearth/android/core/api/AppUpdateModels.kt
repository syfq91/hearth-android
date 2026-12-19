package com.hearth.android.core.api

enum class AppUpdateVariant(
    val assetPrefix: String,
) {
    MOBILE("hearth-mobile-"),
    TV("hearth-tv-"),
}

data class AppUpdateInfo(
    val tagName: String,
    val versionName: String,
    val releaseNotes: String?,
    val assetName: String,
    val downloadUrl: String,
    val sizeBytes: Long,
    val checksumUrl: String?,
    val htmlUrl: String?,
)

sealed interface AppUpdateStatus {
    data object Idle : AppUpdateStatus

    data object Checking : AppUpdateStatus

    data object UpToDate : AppUpdateStatus

    data class Available(
        val info: AppUpdateInfo,
    ) : AppUpdateStatus

    data class Downloading(
        val info: AppUpdateInfo,
        val progress: Float?,
    ) : AppUpdateStatus

    data class ReadyToInstall(
        val info: AppUpdateInfo,
        val apkPath: String,
    ) : AppUpdateStatus

    data class Error(
        val message: String,
    ) : AppUpdateStatus
}
