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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import com.hearth.android.core.ui.theme.HearthTheme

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
) {
    Column(
        modifier =
            modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(24.dp)
                .widthIn(max = 640.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (onBackClick != null) {
                IconButton(onClick = onBackClick) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = stringResource(R.string.settings_back),
                    )
                }
            }
            Text(
                text = stringResource(R.string.profile_title),
                style = MaterialTheme.typography.headlineMedium,
            )
        }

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
                        serverVersion = "1.0.0",
                        allowCleartext = true,
                    ),
                onSignOutClicked = {},
                onChangeServerClicked = {},
            )
        }
    }
}
