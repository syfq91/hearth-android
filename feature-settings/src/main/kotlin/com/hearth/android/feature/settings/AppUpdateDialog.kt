package com.hearth.android.feature.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.hearth.android.core.api.AppUpdateInfo
import com.hearth.android.core.api.AppUpdateStatus
import com.hearth.android.core.ui.theme.HearthTheme
import kotlin.math.roundToInt

@Composable
fun AppUpdateDialog(
    updateStatus: AppUpdateStatus,
    onDownloadClicked: () -> Unit,
    onInstallClicked: (String) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val info =
        when (updateStatus) {
            is AppUpdateStatus.Available -> updateStatus.info
            is AppUpdateStatus.Downloading -> updateStatus.info
            is AppUpdateStatus.ReadyToInstall -> updateStatus.info
            else -> return
        }

    var installTriggeredForPath by remember(info.versionName) { mutableStateOf<String?>(null) }
    LaunchedEffect(updateStatus) {
        if (updateStatus is AppUpdateStatus.ReadyToInstall && installTriggeredForPath != updateStatus.apkPath) {
            installTriggeredForPath = updateStatus.apkPath
            onInstallClicked(updateStatus.apkPath)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = modifier,
        title = {
            Text(
                text =
                    when (updateStatus) {
                        is AppUpdateStatus.ReadyToInstall ->
                            stringResource(R.string.settings_updates_ready_format, info.versionName)
                        is AppUpdateStatus.Downloading ->
                            stringResource(R.string.settings_updates_downloading)
                        else -> stringResource(R.string.settings_updates_dialog_title)
                    },
            )
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = stringResource(R.string.settings_updates_available_format, info.versionName),
                    style = MaterialTheme.typography.bodyMedium,
                )
                val notes = info.releaseNotes?.trim().orEmpty()
                if (notes.isNotEmpty()) {
                    Text(
                        text = notes,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier =
                            Modifier
                                .heightIn(max = 200.dp)
                                .verticalScroll(rememberScrollState()),
                    )
                }
                if (updateStatus is AppUpdateStatus.Downloading) {
                    val progress = updateStatus.progress
                    if (progress != null) {
                        Text(
                            text =
                                stringResource(
                                    R.string.settings_updates_downloading_percent_format,
                                    (progress * 100f).roundToInt().coerceIn(0, 100),
                                ),
                            style = MaterialTheme.typography.bodySmall,
                        )
                        LinearProgressIndicator(
                            progress = { progress.coerceIn(0f, 1f) },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    } else {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    when (updateStatus) {
                        is AppUpdateStatus.Available -> onDownloadClicked()
                        is AppUpdateStatus.ReadyToInstall -> onInstallClicked(updateStatus.apkPath)
                        else -> Unit
                    }
                },
                enabled = updateStatus !is AppUpdateStatus.Downloading,
            ) {
                Text(stringResource(R.string.settings_updates_install))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.settings_updates_close))
            }
        },
    )
}

@Preview
@Composable
private fun AppUpdateDialogPreview() {
    HearthTheme(darkTheme = true) {
        AppUpdateDialog(
            updateStatus =
                AppUpdateStatus.Available(
                    AppUpdateInfo(
                        versionName = "0.2.0",
                        releaseNotes = "Bug fixes and playback improvements.",
                        assetName = "hearth-mobile-0.2.0-arm64-v8a.apk",
                        downloadUrl = "https://github.com/syfq91/hearth-android/releases/download/v0.2.0/app.apk",
                        sizeBytes = 10_000_000L,
                        checksumUrl = null,
                        htmlUrl = null,
                    ),
                ),
            onDownloadClicked = {},
            onInstallClicked = {},
            onDismiss = {},
        )
    }
}
