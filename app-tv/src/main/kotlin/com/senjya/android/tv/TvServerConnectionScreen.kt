package com.senjya.android.tv

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Button
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Surface
import androidx.tv.material3.Switch
import androidx.tv.material3.Text
import com.senjya.android.core.model.ServerConnectionResult
import com.senjya.android.core.ui.components.SenjyaLogo
import com.senjya.android.core.ui.components.SenjyaLogoLayout
import com.senjya.android.core.ui.theme.SenjyaThemeTokens
import com.senjya.android.feature.settings.ServerConnectionUiState
import com.senjya.android.feature.settings.toDisplayMessage
import com.senjya.android.feature.settings.R as SettingsR

@Composable
fun TvServerConnectionScreen(
    uiState: ServerConnectionUiState,
    onUrlChanged: (String) -> Unit,
    onLocalUrlChanged: (String) -> Unit,
    onAllowCleartextChanged: (Boolean) -> Unit,
    onConnectClicked: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val urlFocusRequester = remember { FocusRequester() }
    val localUrlFocusRequester = remember { FocusRequester() }
    val allowCleartextFocusRequester = remember { FocusRequester() }
    val connectFocusRequester = remember { FocusRequester() }

    Box(
        modifier =
            modifier
                .fillMaxSize()
                .padding(horizontal = 48.dp, vertical = 27.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier =
                Modifier
                    .imePadding()
                    .verticalScroll(rememberScrollState())
                    .widthIn(max = 560.dp)
                    .fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            SenjyaLogo(
                layout = SenjyaLogoLayout.STACKED,
                markSize = 48.dp,
                modifier = Modifier.align(Alignment.CenterHorizontally),
            )
            Text(
                text = stringResource(SettingsR.string.server_connection_title),
                style = MaterialTheme.typography.headlineMedium,
            )
            Text(
                text = stringResource(SettingsR.string.server_connection_subtitle),
                style = MaterialTheme.typography.bodyMedium,
            )

            Box(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .onPreviewKeyEvent { event ->
                            if (event.type == KeyEventType.KeyDown && event.key == Key.DirectionDown) {
                                localUrlFocusRequester.requestFocus()
                                true
                            } else {
                                false
                            }
                        },
            ) {
                OutlinedTextField(
                    value = uiState.serverUrlInput,
                    onValueChange = onUrlChanged,
                    label = { Text(stringResource(SettingsR.string.server_url_label)) },
                    placeholder = { Text(stringResource(SettingsR.string.server_url_placeholder)) },
                    singleLine = true,
                    enabled = !uiState.isConnecting,
                    isError = uiState.isServerUrlError,
                    keyboardOptions =
                        KeyboardOptions(
                            keyboardType = KeyboardType.Uri,
                            imeAction = ImeAction.Next,
                        ),
                    keyboardActions = KeyboardActions(onNext = { localUrlFocusRequester.requestFocus() }),
                    colors =
                        OutlinedTextFieldDefaults.colors(
                            focusedTextColor = MaterialTheme.colorScheme.onSurface,
                            unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
                            focusedBorderColor = SenjyaThemeTokens.colors.focus,
                            unfocusedBorderColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        ),
                    modifier = Modifier.fillMaxWidth().focusRequester(urlFocusRequester),
                )
            }

            Box(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .onPreviewKeyEvent { event ->
                            if (event.type == KeyEventType.KeyDown && event.key == Key.DirectionDown) {
                                allowCleartextFocusRequester.requestFocus()
                                true
                            } else {
                                false
                            }
                        },
            ) {
                OutlinedTextField(
                    value = uiState.localUrlInput,
                    onValueChange = onLocalUrlChanged,
                    label = { Text(stringResource(SettingsR.string.server_local_url_label)) },
                    placeholder = { Text(stringResource(SettingsR.string.server_local_url_placeholder)) },
                    supportingText = { Text(stringResource(SettingsR.string.server_local_url_description)) },
                    singleLine = true,
                    enabled = !uiState.isConnecting,
                    isError = uiState.isLocalUrlError,
                    keyboardOptions =
                        KeyboardOptions(
                            keyboardType = KeyboardType.Uri,
                            imeAction = ImeAction.Done,
                        ),
                    keyboardActions = KeyboardActions(onDone = { onConnectClicked() }),
                    colors =
                        OutlinedTextFieldDefaults.colors(
                            focusedTextColor = MaterialTheme.colorScheme.onSurface,
                            unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
                            focusedBorderColor = SenjyaThemeTokens.colors.focus,
                            unfocusedBorderColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        ),
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .focusRequester(localUrlFocusRequester)
                            .focusProperties {
                                up = urlFocusRequester
                                down = allowCleartextFocusRequester
                            },
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth().semantics(mergeDescendants = true) {},
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 24.dp)) {
                    Text(
                        text = stringResource(SettingsR.string.server_allow_cleartext_label),
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Text(
                        text = stringResource(SettingsR.string.server_allow_cleartext_description),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
                Switch(
                    checked = uiState.allowCleartext,
                    onCheckedChange = onAllowCleartextChanged,
                    enabled = !uiState.isConnecting,
                    modifier =
                        Modifier
                            .focusRequester(allowCleartextFocusRequester)
                            .focusProperties {
                                up = localUrlFocusRequester
                                down = connectFocusRequester
                            },
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Button(
                    onClick = onConnectClicked,
                    enabled = !uiState.isConnecting,
                    modifier =
                        Modifier
                            .focusRequester(connectFocusRequester)
                            .focusProperties { up = allowCleartextFocusRequester },
                ) {
                    Text(
                        text =
                            if (uiState.isConnecting) {
                                stringResource(SettingsR.string.server_connecting)
                            } else {
                                stringResource(SettingsR.string.server_connect_button)
                            },
                    )
                }

                uiState.result?.let { result ->
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(
                            text = result.toDisplayMessage(),
                            style = MaterialTheme.typography.bodyMedium,
                            color =
                                if (result is ServerConnectionResult.Success) {
                                    SenjyaThemeTokens.colors.success
                                } else {
                                    MaterialTheme.colorScheme.error
                                },
                            modifier =
                                Modifier
                                    .padding(horizontal = 12.dp, vertical = 8.dp)
                                    .semantics { liveRegion = LiveRegionMode.Polite },
                        )
                    }
                }
            }
        }
    }
}
