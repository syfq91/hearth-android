package com.hearth.android.tv

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Button
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.OutlinedButton
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import com.hearth.android.feature.settings.SettingsUiState
import com.hearth.android.feature.settings.R as SettingsR

@Composable
fun TvSettingsScreen(
    uiState: SettingsUiState,
    onSignOutClicked: () -> Unit,
    onChangeServerClicked: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxSize().widthIn(max = 680.dp),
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
