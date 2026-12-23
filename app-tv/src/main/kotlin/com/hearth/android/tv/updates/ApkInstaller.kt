package com.hearth.android.tv.updates

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import androidx.core.net.toUri
import java.io.File

/**
 * Starts the package installer for a downloaded update, after verifying that
 * the APK belongs to this app (a different package would install as a new app).
 * Returns false without prompting when the file is missing or is not this app.
 */
internal fun installUpdateApk(
    context: Context,
    apkPath: String,
): Boolean {
    val file = File(apkPath)
    if (!file.exists()) return false
    val archiveInfo =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.packageManager.getPackageArchiveInfo(apkPath, PackageManager.PackageInfoFlags.of(0))
        } else {
            @Suppress("DEPRECATION")
            context.packageManager.getPackageArchiveInfo(apkPath, 0)
        }
    if (archiveInfo == null || archiveInfo.packageName != context.packageName) return false
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !context.packageManager.canRequestPackageInstalls()) {
        val settingsIntent =
            Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                "package:${context.packageName}".toUri(),
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(settingsIntent)
        return true
    }
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    val installIntent =
        Intent(Intent.ACTION_VIEW)
            .setDataAndType(uri, "application/vnd.android.package-archive")
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
    context.startActivity(installIntent)
    return true
}
