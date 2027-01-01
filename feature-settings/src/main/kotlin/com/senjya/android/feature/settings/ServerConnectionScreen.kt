package com.senjya.android.feature.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.senjya.android.core.model.ServerConnectionResult
import com.senjya.android.core.model.ServerInfo
import com.senjya.android.core.ui.components.SenjyaLogo
import com.senjya.android.core.ui.components.SenjyaLogoLayout
import com.senjya.android.core.ui.theme.SenjyaTheme
import com.senjya.android.core.ui.theme.SenjyaThemeTokens

@Composable
fun ServerConnectionScreen(
    uiState: ServerConnectionUiState,
    onUrlChanged: (String) -> Unit,
    onLocalUrlChanged: (String) -> Unit,
    onAllowCleartextChanged: (Boolean) -> Unit,
    onConnectClicked: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier =
            modifier
                .fillMaxSize()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier.widthIn(max = 480.dp).fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            SenjyaLogo(
                layout = SenjyaLogoLayout.STACKED,
                markSize = 64.dp,
                modifier = Modifier.align(Alignment.CenterHorizontally),
            )
            Text(
                text = stringResource(R.string.server_connection_title),
                style = MaterialTheme.typography.headlineMedium,
            )
            Text(
                text = stringResource(R.string.server_connection_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            OutlinedTextField(
                value = uiState.serverUrlInput,
                onValueChange = onUrlChanged,
                label = { Text(stringResource(R.string.server_url_label)) },
                placeholder = { Text(stringResource(R.string.server_url_placeholder)) },
                singleLine = true,
                enabled = !uiState.isConnecting,
                isError = uiState.isServerUrlError,
                keyboardOptions =
                    KeyboardOptions(
                        keyboardType = KeyboardType.Uri,
                        imeAction = ImeAction.Next,
                    ),
                modifier = Modifier.fillMaxWidth(),
            )

            OutlinedTextField(
                value = uiState.localUrlInput,
                onValueChange = onLocalUrlChanged,
                label = { Text(stringResource(R.string.server_local_url_label)) },
                placeholder = { Text(stringResource(R.string.server_local_url_placeholder)) },
                supportingText = { Text(stringResource(R.string.server_local_url_description)) },
                singleLine = true,
                enabled = !uiState.isConnecting,
                isError = uiState.isLocalUrlError,
                keyboardOptions =
                    KeyboardOptions(
                        keyboardType = KeyboardType.Uri,
                        imeAction = ImeAction.Done,
                    ),
                keyboardActions = KeyboardActions(onDone = { onConnectClicked() }),
                modifier = Modifier.fillMaxWidth(),
            )

            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .toggleable(
                            value = uiState.allowCleartext,
                            onValueChange = onAllowCleartextChanged,
                            enabled = !uiState.isConnecting,
                            role = Role.Switch,
                        ),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 16.dp)) {
                    Text(
                        text = stringResource(R.string.server_allow_cleartext_label),
                        style = MaterialTheme.typography.bodyLarge,
                    )
                    Text(
                        text = stringResource(R.string.server_allow_cleartext_description),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(
                    checked = uiState.allowCleartext,
                    onCheckedChange = null,
                    enabled = !uiState.isConnecting,
                )
            }

            uiState.result?.let { result ->
                val isSuccess = result is ServerConnectionResult.Success
                Surface(
                    color =
                        if (isSuccess) {
                            SenjyaThemeTokens.colors.success.copy(alpha = 0.16f)
                        } else {
                            MaterialTheme.colorScheme.errorContainer
                        },
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = result.toDisplayMessage(),
                        color =
                            if (isSuccess) {
                                MaterialTheme.colorScheme.onSurface
                            } else {
                                MaterialTheme.colorScheme.onErrorContainer
                            },
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(12.dp).semantics { liveRegion = LiveRegionMode.Polite },
                    )
                }
            }

            Spacer(modifier = Modifier.height(4.dp))

            Button(
                onClick = onConnectClicked,
                enabled = !uiState.isConnecting,
                modifier = Modifier.fillMaxWidth(),
            ) {
                if (uiState.isConnecting) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                    )
                    Spacer(modifier = Modifier.size(8.dp))
                    Text(stringResource(R.string.server_connecting))
                } else {
                    Text(stringResource(R.string.server_connect_button))
                }
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun ServerConnectionScreenPreview() {
    SenjyaTheme {
        Surface {
            ServerConnectionScreen(
                uiState =
                    ServerConnectionUiState(
                        serverUrlInput = "http://192.168.0.100:8009",
                        allowCleartext = true,
                        result =
                            ServerConnectionResult.Success(
                                ServerInfo(
                                    baseUrl = "http://192.168.0.100:8009",
                                    version = "1.0.0",
                                    apiVersion = "1",
                                ),
                            ),
                    ),
                onUrlChanged = {},
                onLocalUrlChanged = {},
                onAllowCleartextChanged = {},
                onConnectClicked = {},
            )
        }
    }
}
