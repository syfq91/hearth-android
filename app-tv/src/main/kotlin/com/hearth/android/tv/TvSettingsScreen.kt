package com.hearth.android.tv

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Button
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.OutlinedButton
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import com.hearth.android.core.api.AppUpdateStatus
import com.hearth.android.feature.settings.SettingsUiState
import kotlin.math.roundToInt
import com.hearth.android.feature.settings.R as SettingsR

@Composable
fun TvSettingsScreen(
    uiState: SettingsUiState,
    onSignOutClicked: () -> Unit,
    onChangeServerClicked: () -> Unit,
    modifier: Modifier = Modifier,
    appVersionName: String? = null,
    onAutoCheckUpdatesDailyChanged: ((Boolean) -> Unit)? = null,
    onCheckForUpdateClicked: (() -> Unit)? = null,
    onDownloadUpdateClicked: (() -> Unit)? = null,
    onInstallUpdateClicked: ((String) -> Unit)? = null,
) {
    Column(
        modifier =
            modifier
                .fillMaxSize()
                .widthIn(max = 680.dp)
                .verticalScroll(rememberScrollState())
                .padding(bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        Surface(
            shape = MaterialTheme.shapes.medium,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = stringResource(SettingsR.string.settings_account_section),
                    style = MaterialTheme.typography.titleLarge,
                )
                TvSettingsRow(
                    label = stringResource(SettingsR.string.settings_username_label),
                    value = uiState.username.ifBlank { "-" },
                )
                TvSettingsRow(
                    label = stringResource(SettingsR.string.settings_role_label),
                    value = uiState.role.ifBlank { "-" },
                )
            }
        }

        Surface(
            shape = MaterialTheme.shapes.medium,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = stringResource(SettingsR.string.settings_server_section),
                    style = MaterialTheme.typography.titleLarge,
                )
                TvSettingsRow(
                    label = stringResource(SettingsR.string.settings_server_url_label),
                    value = uiState.serverUrl.ifBlank { "-" },
                )
                uiState.serverVersion?.let { version ->
                    TvSettingsRow(
                        label = stringResource(SettingsR.string.settings_server_version_label),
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
                TvSettingsRow(
                    label = stringResource(SettingsR.string.settings_server_security_label),
                    value =
                        stringResource(
                            if (uiState.allowCleartext) {
                                SettingsR.string.settings_security_http
                            } else {
                                SettingsR.string.settings_security_https
                            },
                        ),
                )
            }
        }

        if (onAutoCheckUpdatesDailyChanged != null || onCheckForUpdateClicked != null) {
            Surface(
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = stringResource(SettingsR.string.settings_updates_section),
                        style = MaterialTheme.typography.titleLarge,
                    )
                    appVersionName?.takeIf { it.isNotBlank() }?.let { version ->
                        TvSettingsRow(
                            label = stringResource(SettingsR.string.settings_updates_version_label),
                            value = version,
                        )
                    }
                    when (val status = uiState.updateStatus) {
                        AppUpdateStatus.Idle -> {
                            uiState.latestAvailableUpdateVersion?.let { version ->
                                Text(
                                    text = stringResource(SettingsR.string.settings_updates_available_format, version),
                                    style = MaterialTheme.typography.bodyMedium,
                                )
                            }
                        }
                        AppUpdateStatus.Checking ->
                            Text(
                                text = stringResource(SettingsR.string.settings_updates_checking),
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        AppUpdateStatus.UpToDate ->
                            Text(
                                text = stringResource(SettingsR.string.settings_updates_up_to_date),
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        is AppUpdateStatus.Available ->
                            Text(
                                text = stringResource(SettingsR.string.settings_updates_available_format, status.info.versionName),
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        is AppUpdateStatus.Downloading -> {
                            val pct = status.progress?.let { (it * 100f).roundToInt() }
                            Text(
                                text =
                                    if (pct != null) {
                                        stringResource(SettingsR.string.settings_updates_downloading_percent_format, pct)
                                    } else {
                                        stringResource(SettingsR.string.settings_updates_downloading)
                                    },
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                        is AppUpdateStatus.ReadyToInstall ->
                            Text(
                                text = stringResource(SettingsR.string.settings_updates_ready_format, status.info.versionName),
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        is AppUpdateStatus.Error ->
                            Text(
                                text = stringResource(SettingsR.string.settings_updates_error_format, status.message),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.error,
                            )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        if (onAutoCheckUpdatesDailyChanged != null) {
                            OutlinedButton(onClick = { onAutoCheckUpdatesDailyChanged(!uiState.autoCheckUpdatesDaily) }) {
                                val stateLabel =
                                    stringResource(
                                        if (uiState.autoCheckUpdatesDaily) {
                                            SettingsR.string.settings_updates_on
                                        } else {
                                            SettingsR.string.settings_updates_off
                                        },
                                    )
                                Text("${stringResource(SettingsR.string.settings_updates_auto_check)}: $stateLabel")
                            }
                        }
                        when (val status = uiState.updateStatus) {
                            is AppUpdateStatus.Available ->
                                onDownloadUpdateClicked?.let { onDownload ->
                                    Button(onClick = onDownload) {
                                        Text(stringResource(SettingsR.string.settings_updates_download))
                                    }
                                }
                            is AppUpdateStatus.ReadyToInstall ->
                                onInstallUpdateClicked?.let { onInstall ->
                                    Button(onClick = { onInstall(status.apkPath) }) {
                                        Text(stringResource(SettingsR.string.settings_updates_install))
                                    }
                                }
                            AppUpdateStatus.Checking, is AppUpdateStatus.Downloading -> Unit
                            else ->
                                onCheckForUpdateClicked?.let { onCheck ->
                                    Button(onClick = onCheck) {
                                        Text(stringResource(SettingsR.string.settings_updates_check))
                                    }
                                }
                        }
                    }
                }
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Button(
                onClick = onSignOutClicked,
                enabled = !uiState.isSigningOut,
            ) {
                Text(stringResource(SettingsR.string.settings_sign_out))
            }

            OutlinedButton(
                onClick = onChangeServerClicked,
                enabled = !uiState.isSigningOut,
            ) {
                Text(stringResource(SettingsR.string.settings_change_server))
            }
        }
    }
}

@Composable
private fun TvSettingsRow(
    label: String,
    value: String,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyLarge,
        )
    }
}
