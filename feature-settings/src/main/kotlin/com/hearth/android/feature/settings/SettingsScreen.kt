package com.hearth.android.feature.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.hearth.android.core.api.AppUpdateStatus
import com.hearth.android.core.ui.components.HearthPageHeader
import com.hearth.android.core.ui.theme.HearthSpacing
import com.hearth.android.core.ui.theme.HearthTheme
import kotlin.math.roundToInt

@Composable
fun SettingsScreen(
    uiState: SettingsUiState,
    onSignOutClicked: () -> Unit,
    onChangeServerClicked: () -> Unit,
    modifier: Modifier = Modifier,
    onBackClick: (() -> Unit)? = null,
    onWifiOnlyDownloadsChanged: ((Boolean) -> Unit)? = null,
    onOpenDownloadsClicked: (() -> Unit)? = null,
    onAutoLandscapeVideoChanged: ((Boolean) -> Unit)? = null,
    appVersionName: String? = null,
    onAutoCheckUpdatesDailyChanged: ((Boolean) -> Unit)? = null,
    onCheckForUpdateClicked: (() -> Unit)? = null,
    onDownloadUpdateClicked: (() -> Unit)? = null,
    onInstallUpdateClicked: ((String) -> Unit)? = null,
) {
    Column(modifier = modifier.fillMaxSize()) {
        HearthPageHeader(
            title = stringResource(R.string.profile_title),
            onBackClick = onBackClick,
        )
        Column(
            modifier =
                Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = HearthSpacing.ScreenHorizontal, vertical = 8.dp)
                    .widthIn(max = 640.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = stringResource(R.string.settings_account_section),
                        style = MaterialTheme.typography.titleMedium,
                    )
                    SettingsRow(
                        label = stringResource(R.string.settings_username_label),
                        value = uiState.username.ifBlank { "-" },
                    )
                    SettingsRow(
                        label = stringResource(R.string.settings_role_label),
                        value = uiState.role.ifBlank { "-" },
                    )
                    OutlinedButton(
                        onClick = onSignOutClicked,
                        enabled = !uiState.isSigningOut,
                    ) {
                        Text(stringResource(R.string.settings_sign_out))
                    }
                }
            }

            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = stringResource(R.string.settings_server_section),
                        style = MaterialTheme.typography.titleMedium,
                    )
                    SettingsRow(
                        label = stringResource(R.string.settings_server_url_label),
                        value = uiState.serverUrl.ifBlank { "-" },
                    )
                    if (uiState.localServerUrl.isNotBlank()) {
                        SettingsRow(
                            label = stringResource(R.string.settings_server_local_url_label),
                            value = uiState.localServerUrl,
                        )
                    }
                    uiState.serverVersion?.let { version ->
                        SettingsRow(
                            label = stringResource(R.string.settings_server_version_label),
                            value = version,
                        )
                    }
                    uiState.serverVersionWarning?.let { warning ->
                        Text(
                            text = warning,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                    SettingsRow(
                        label = stringResource(R.string.settings_server_security_label),
                        value =
                            stringResource(
                                if (uiState.allowCleartext) {
                                    R.string.settings_security_http
                                } else {
                                    R.string.settings_security_https
                                },
                            ),
                    )
                    OutlinedButton(
                        onClick = onChangeServerClicked,
                        enabled = !uiState.isSigningOut,
                    ) {
                        Text(stringResource(R.string.settings_change_server))
                    }
                }
            }

            if (onWifiOnlyDownloadsChanged != null || onOpenDownloadsClicked != null) {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.settings_downloads_section),
                            style = MaterialTheme.typography.titleMedium,
                        )
                        if (onWifiOnlyDownloadsChanged != null) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f).padding(end = 12.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp),
                                ) {
                                    Text(
                                        text = stringResource(R.string.settings_downloads_wifi_only),
                                        style = MaterialTheme.typography.bodyLarge,
                                    )
                                    Text(
                                        text = stringResource(R.string.settings_downloads_wifi_only_subtitle),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Switch(
                                    checked = uiState.wifiOnlyDownloads,
                                    onCheckedChange = onWifiOnlyDownloadsChanged,
                                )
                            }
                        }
                        if (onOpenDownloadsClicked != null) {
                            OutlinedButton(onClick = onOpenDownloadsClicked) {
                                Text(stringResource(R.string.settings_downloads_manage))
                            }
                        }
                    }
                }
            }

            if (onAutoLandscapeVideoChanged != null) {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.settings_playback_section),
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(
                                modifier = Modifier.weight(1f).padding(end = 12.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                Text(
                                    text = stringResource(R.string.settings_playback_auto_landscape),
                                    style = MaterialTheme.typography.bodyLarge,
                                )
                                Text(
                                    text = stringResource(R.string.settings_playback_auto_landscape_subtitle),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Switch(
                                checked = uiState.autoLandscapeVideo,
                                onCheckedChange = onAutoLandscapeVideoChanged,
                            )
                        }
                    }
                }
            }

            if (onAutoCheckUpdatesDailyChanged != null || onCheckForUpdateClicked != null) {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.settings_updates_section),
                            style = MaterialTheme.typography.titleMedium,
                        )
                        appVersionName?.takeIf { it.isNotBlank() }?.let { version ->
                            SettingsRow(
                                label = stringResource(R.string.settings_updates_version_label),
                                value = version,
                            )
                        }
                        if (onAutoCheckUpdatesDailyChanged != null) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f).padding(end = 12.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp),
                                ) {
                                    Text(
                                        text = stringResource(R.string.settings_updates_auto_check),
                                        style = MaterialTheme.typography.bodyLarge,
                                    )
                                    Text(
                                        text = stringResource(R.string.settings_updates_auto_check_subtitle),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Switch(
                                    checked = uiState.autoCheckUpdatesDaily,
                                    onCheckedChange = onAutoCheckUpdatesDailyChanged,
                                )
                            }
                        }
                        when (val status = uiState.updateStatus) {
                            AppUpdateStatus.Idle -> {
                                uiState.latestAvailableUpdateVersion?.let { version ->
                                    Text(
                                        text = stringResource(R.string.settings_updates_available_format, version),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                }
                                onCheckForUpdateClicked?.let { onCheck ->
                                    OutlinedButton(onClick = onCheck) {
                                        Text(stringResource(R.string.settings_updates_check))
                                    }
                                }
                            }

                            AppUpdateStatus.Checking -> {
                                Text(
                                    text = stringResource(R.string.settings_updates_checking),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }

                            AppUpdateStatus.UpToDate -> {
                                Text(
                                    text = stringResource(R.string.settings_updates_up_to_date),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                onCheckForUpdateClicked?.let { onCheck ->
                                    OutlinedButton(onClick = onCheck) {
                                        Text(stringResource(R.string.settings_updates_check))
                                    }
                                }
                            }

                            is AppUpdateStatus.Available -> {
                                Text(
                                    text = stringResource(R.string.settings_updates_available_format, status.info.versionName),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                                onDownloadUpdateClicked?.let { onDownload ->
                                    OutlinedButton(onClick = onDownload) {
                                        Text(stringResource(R.string.settings_updates_download))
                                    }
                                }
                            }

                            is AppUpdateStatus.Downloading -> {
                                val pct = status.progress?.let { (it * 100f).roundToInt() }
                                Text(
                                    text =
                                        if (pct != null) {
                                            stringResource(R.string.settings_updates_downloading_percent_format, pct)
                                        } else {
                                            stringResource(R.string.settings_updates_downloading)
                                        },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                if (status.progress != null) {
                                    LinearProgressIndicator(
                                        progress = { status.progress ?: 0f },
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                } else {
                                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                                }
                            }

                            is AppUpdateStatus.ReadyToInstall -> {
                                Text(
                                    text = stringResource(R.string.settings_updates_ready_format, status.info.versionName),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                                onInstallUpdateClicked?.let { onInstall ->
                                    OutlinedButton(onClick = { onInstall(status.apkPath) }) {
                                        Text(stringResource(R.string.settings_updates_install))
                                    }
                                }
                            }

                            is AppUpdateStatus.Error -> {
                                Text(
                                    text = stringResource(R.string.settings_updates_error_format, status.message),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error,
                                )
                                onCheckForUpdateClicked?.let { onCheck ->
                                    OutlinedButton(onClick = onCheck) {
                                        Text(stringResource(R.string.settings_updates_check))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsRow(
    label: String,
    value: String,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun SettingsScreenPreview() {
    HearthTheme {
        Surface {
            SettingsScreen(
                uiState =
                    SettingsUiState(
                        username = "testuser",
                        role = "user",
                        serverUrl = "http://192.168.0.100:8009",
                        localServerUrl = "http://192.168.0.100:8009",
                        serverVersion = "1.0.0",
                        allowCleartext = true,
                    ),
                onSignOutClicked = {},
                onChangeServerClicked = {},
            )
        }
    }
}
