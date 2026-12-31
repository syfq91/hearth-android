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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Button
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.OutlinedButton
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import com.senjya.android.core.api.AppUpdateStatus
import com.senjya.android.core.api.SubtitleMode
import com.senjya.android.core.api.isNewerAppVersion
import com.senjya.android.core.model.ServerConnectionResult
import com.senjya.android.feature.settings.PLAYBACK_LANGUAGE_CODES
import com.senjya.android.feature.settings.SettingsUiState
import com.senjya.android.feature.settings.formatServerVersionLabel
import com.senjya.android.feature.settings.toDisplayMessage
import kotlinx.coroutines.launch
import kotlin.math.roundToInt
import com.senjya.android.feature.settings.R as SettingsR

@Composable
fun TvSettingsScreen(
    uiState: SettingsUiState,
    onSignOutClicked: () -> Unit,
    onChangeServerClicked: () -> Unit,
    modifier: Modifier = Modifier,
    onEditServerClicked: (() -> Unit)? = null,
    onEditServerUrlChanged: ((String) -> Unit)? = null,
    onEditLocalUrlChanged: ((String) -> Unit)? = null,
    onEditAllowCleartextChanged: ((Boolean) -> Unit)? = null,
    onSaveServerClicked: (() -> Unit)? = null,
    onCancelEditServerClicked: (() -> Unit)? = null,
    onPreferredAudioLanguageChanged: ((String?) -> Unit)? = null,
    onPreferredSubtitleLanguageChanged: ((String?) -> Unit)? = null,
    onSubtitleModeChanged: ((SubtitleMode) -> Unit)? = null,
    onResetPlaybackLanguageOverridesClicked: (() -> Unit)? = null,
    appVersionName: String? = null,
    onAutoCheckUpdatesDailyChanged: ((Boolean) -> Unit)? = null,
    onCheckForUpdateClicked: (() -> Unit)? = null,
    onDownloadUpdateClicked: (() -> Unit)? = null,
    onInstallUpdateClicked: ((String) -> Unit)? = null,
) {
    val scrollState = rememberScrollState()
    val coroutineScope = rememberCoroutineScope()
    val editState = uiState.serverEdit
    val isEditingServer = editState.isEditing && onSaveServerClicked != null && onCancelEditServerClicked != null
    val serverUrlFocusRequester = remember { FocusRequester() }
    val localUrlFocusRequester = remember { FocusRequester() }
    val allowCleartextFocusRequester = remember { FocusRequester() }
    val editServerFocusRequester = remember { FocusRequester() }
    var wasEditingServer by remember { mutableStateOf(isEditingServer) }
    LaunchedEffect(isEditingServer) {
        if (isEditingServer && !wasEditingServer) {
            runCatching { serverUrlFocusRequester.requestFocus() }
        } else if (!isEditingServer && wasEditingServer) {
            runCatching { editServerFocusRequester.requestFocus() }
        }
        wasEditingServer = isEditingServer
    }
    val firstFocusableId =
        when {
            isEditingServer -> "server_url"
            onEditServerClicked != null -> "edit_server"
            onPreferredAudioLanguageChanged != null -> "audio_lang"
            onPreferredSubtitleLanguageChanged != null -> "subtitle_lang"
            onSubtitleModeChanged != null -> "subtitle_mode"
            onAutoCheckUpdatesDailyChanged != null -> "auto_check"
            onCheckForUpdateClicked != null -> "check_update"
            else -> "sign_out"
        }
    var focusedId by remember { mutableStateOf<String?>(null) }

    fun Modifier.trackFocus(id: String): Modifier =
        onFocusChanged { state ->
            if (state.isFocused) {
                focusedId = id
            } else if (focusedId == id) {
                focusedId = null
            }
        }

    Column(
        modifier =
            modifier
                .fillMaxSize()
                .widthIn(max = 680.dp)
                .imePadding()
                .onPreviewKeyEvent { keyEvent ->
                    if (keyEvent.type == KeyEventType.KeyDown &&
                        keyEvent.key == Key.DirectionUp &&
                        scrollState.value > 0 &&
                        focusedId == firstFocusableId
                    ) {
                        coroutineScope.launch { scrollState.animateScrollTo(0) }
                        true
                    } else {
                        false
                    }
                }.verticalScroll(scrollState)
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
                if (isEditingServer) {
                    val fieldColors =
                        OutlinedTextFieldDefaults.colors(
                            focusedTextColor = MaterialTheme.colorScheme.onSurface,
                            unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
                            focusedBorderColor = MaterialTheme.colorScheme.primary,
                            unfocusedBorderColor = MaterialTheme.colorScheme.onSurfaceVariant,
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
                            value = editState.serverUrlInput,
                            onValueChange = { onEditServerUrlChanged?.invoke(it) },
                            label = { Text(stringResource(SettingsR.string.server_url_label)) },
                            placeholder = { Text(stringResource(SettingsR.string.server_url_placeholder)) },
                            singleLine = true,
                            enabled = !editState.isSaving,
                            isError = editState.error is ServerConnectionResult.InvalidUrl,
                            keyboardOptions =
                                KeyboardOptions(
                                    keyboardType = KeyboardType.Uri,
                                    imeAction = ImeAction.Done,
                                ),
                            keyboardActions = KeyboardActions(onDone = { onSaveServerClicked() }),
                            colors = fieldColors,
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .focusRequester(serverUrlFocusRequester)
                                    .trackFocus("server_url"),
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
                            value = editState.localUrlInput,
                            onValueChange = { onEditLocalUrlChanged?.invoke(it) },
                            label = { Text(stringResource(SettingsR.string.server_local_url_label)) },
                            placeholder = { Text(stringResource(SettingsR.string.server_local_url_placeholder)) },
                            singleLine = true,
                            enabled = !editState.isSaving,
                            isError = editState.error is ServerConnectionResult.InvalidLocalUrl,
                            keyboardOptions =
                                KeyboardOptions(
                                    keyboardType = KeyboardType.Uri,
                                    imeAction = ImeAction.Done,
                                ),
                            keyboardActions = KeyboardActions(onDone = { onSaveServerClicked() }),
                            colors = fieldColors,
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .focusRequester(localUrlFocusRequester)
                                    .focusProperties {
                                        up = serverUrlFocusRequester
                                        down = allowCleartextFocusRequester
                                    }.trackFocus("local_url"),
                        )
                    }
                    OutlinedButton(
                        onClick = { onEditAllowCleartextChanged?.invoke(!editState.allowCleartext) },
                        enabled = !editState.isSaving,
                        modifier =
                            Modifier
                                .focusRequester(allowCleartextFocusRequester)
                                .focusProperties { up = localUrlFocusRequester },
                    ) {
                        val stateLabel =
                            stringResource(
                                if (editState.allowCleartext) {
                                    SettingsR.string.settings_updates_on
                                } else {
                                    SettingsR.string.settings_updates_off
                                },
                            )
                        Text(
                            stringResource(
                                SettingsR.string.settings_toggle_label_format,
                                stringResource(SettingsR.string.server_allow_cleartext_label),
                                stateLabel,
                            ),
                        )
                    }
                    editState.error?.let { error ->
                        Text(
                            text = error.toDisplayMessage(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Button(
                            onClick = onSaveServerClicked,
                            enabled = !editState.isSaving,
                        ) {
                            Text(
                                stringResource(
                                    if (editState.isSaving) SettingsR.string.server_connecting else SettingsR.string.settings_save_server,
                                ),
                            )
                        }
                        OutlinedButton(
                            onClick = onCancelEditServerClicked,
                            enabled = !editState.isSaving,
                        ) {
                            Text(stringResource(SettingsR.string.settings_cancel_edit_server))
                        }
                    }
                } else {
                    TvSettingsRow(
                        label = stringResource(SettingsR.string.settings_server_url_label),
                        value = uiState.serverUrl.ifBlank { "-" },
                    )
                    if (uiState.localServerUrl.isNotBlank()) {
                        TvSettingsRow(
                            label = stringResource(SettingsR.string.settings_server_local_url_label),
                            value = uiState.localServerUrl,
                        )
                    }
                    uiState.serverVersion?.let { version ->
                        TvSettingsRow(
                            label = stringResource(SettingsR.string.settings_server_version_label),
                            value =
                                formatServerVersionLabel(
                                    version = version,
                                    build = uiState.serverBuild,
                                    commit = uiState.serverCommit,
                                ),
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
                    if (onEditServerClicked != null) {
                        OutlinedButton(
                            onClick = onEditServerClicked,
                            enabled = !uiState.isSigningOut,
                            modifier = Modifier.focusRequester(editServerFocusRequester).trackFocus("edit_server"),
                        ) {
                            Text(stringResource(SettingsR.string.settings_edit_server))
                        }
                    }
                }
            }
        }

        if (onPreferredAudioLanguageChanged != null ||
            onPreferredSubtitleLanguageChanged != null ||
            onSubtitleModeChanged != null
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
                        text = stringResource(SettingsR.string.settings_playback_section),
                        style = MaterialTheme.typography.titleLarge,
                    )
                    if (onPreferredAudioLanguageChanged != null) {
                        TvLanguageChoiceRow(
                            label = stringResource(SettingsR.string.settings_playback_audio_language),
                            selectedCode = uiState.preferredAudioLanguage,
                            onSelect = onPreferredAudioLanguageChanged,
                            buttonModifier = Modifier.trackFocus("audio_lang"),
                        )
                    }
                    if (onPreferredSubtitleLanguageChanged != null) {
                        TvLanguageChoiceRow(
                            label = stringResource(SettingsR.string.settings_playback_subtitle_language),
                            selectedCode = uiState.preferredSubtitleLanguage,
                            onSelect = onPreferredSubtitleLanguageChanged,
                            buttonModifier = Modifier.trackFocus("subtitle_lang"),
                        )
                    }
                    if (onSubtitleModeChanged != null) {
                        val subtitleModeOptions =
                            SubtitleMode.entries.map { mode ->
                                mode to
                                    stringResource(
                                        when (mode) {
                                            SubtitleMode.SMART -> SettingsR.string.settings_playback_subtitle_mode_smart
                                            SubtitleMode.ALWAYS -> SettingsR.string.settings_playback_subtitle_mode_always
                                            SubtitleMode.NEVER -> SettingsR.string.settings_playback_subtitle_mode_never
                                        },
                                    )
                            }
                        val selectedLabel =
                            subtitleModeOptions.firstOrNull { it.first == uiState.subtitleMode }?.second
                                ?: subtitleModeOptions.first().second
                        TvDropdownRow(
                            label = stringResource(SettingsR.string.settings_playback_subtitle_mode),
                            selectedLabel = selectedLabel,
                            options = subtitleModeOptions,
                            onOptionSelected = onSubtitleModeChanged,
                            buttonModifier = Modifier.trackFocus("subtitle_mode"),
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text =
                                stringResource(
                                    if (uiState.hasLocalPlaybackLanguageOverride) {
                                        SettingsR.string.settings_playback_overridden_locally
                                    } else {
                                        SettingsR.string.settings_playback_using_server_default
                                    },
                                ),
                            style = MaterialTheme.typography.bodySmall,
                        )
                        if (uiState.hasLocalPlaybackLanguageOverride && onResetPlaybackLanguageOverridesClicked != null) {
                            OutlinedButton(onClick = onResetPlaybackLanguageOverridesClicked) {
                                Text(stringResource(SettingsR.string.settings_playback_reset_to_server))
                            }
                        }
                    }
                }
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
                            uiState.latestAvailableUpdateVersion
                                ?.takeIf { version ->
                                    appVersionName?.let { current -> isNewerAppVersion(version, current) } == true
                                }?.let { version ->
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
                        is AppUpdateStatus.Available -> {
                            Text(
                                text = stringResource(SettingsR.string.settings_updates_available_format, status.info.versionName),
                                style = MaterialTheme.typography.bodyMedium,
                            )
                            val notes =
                                status.info.releaseNotes
                                    ?.trim()
                                    ?.takeIf { it.isNotEmpty() }
                            if (notes != null) {
                                Text(
                                    text = notes,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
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
                            OutlinedButton(
                                onClick = { onAutoCheckUpdatesDailyChanged(!uiState.autoCheckUpdatesDaily) },
                                modifier = Modifier.trackFocus("auto_check"),
                            ) {
                                val stateLabel =
                                    stringResource(
                                        if (uiState.autoCheckUpdatesDaily) {
                                            SettingsR.string.settings_updates_on
                                        } else {
                                            SettingsR.string.settings_updates_off
                                        },
                                    )
                                Text(
                                    stringResource(
                                        SettingsR.string.settings_toggle_label_format,
                                        stringResource(SettingsR.string.settings_updates_auto_check),
                                        stateLabel,
                                    ),
                                )
                            }
                        }
                        when (val status = uiState.updateStatus) {
                            is AppUpdateStatus.Available ->
                                onDownloadUpdateClicked?.let { onDownload ->
                                    Button(
                                        onClick = onDownload,
                                        modifier = Modifier.trackFocus("check_update"),
                                    ) {
                                        Text(stringResource(SettingsR.string.settings_updates_download))
                                    }
                                }
                            is AppUpdateStatus.ReadyToInstall ->
                                onInstallUpdateClicked?.let { onInstall ->
                                    Button(
                                        onClick = { onInstall(status.apkPath) },
                                        modifier = Modifier.trackFocus("check_update"),
                                    ) {
                                        Text(stringResource(SettingsR.string.settings_updates_install))
                                    }
                                }
                            AppUpdateStatus.Checking, is AppUpdateStatus.Downloading -> Unit
                            else ->
                                onCheckForUpdateClicked?.let { onCheck ->
                                    Button(
                                        onClick = onCheck,
                                        modifier = Modifier.trackFocus("check_update"),
                                    ) {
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
                modifier = Modifier.trackFocus("sign_out"),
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
private fun TvLanguageChoiceRow(
    label: String,
    selectedCode: String?,
    onSelect: (String?) -> Unit,
    buttonModifier: Modifier = Modifier,
) {
    val autoLabel = stringResource(SettingsR.string.settings_playback_language_auto)
    val options = PLAYBACK_LANGUAGE_CODES.map { (code, name) -> code to (name ?: autoLabel) }
    val selectedLabel =
        options
            .firstOrNull { (code, _) ->
                if (code == null) {
                    selectedCode.isNullOrBlank()
                } else {
                    selectedCode.equals(code, ignoreCase = true)
                }
            }?.second ?: autoLabel
    TvDropdownRow(
        label = label,
        selectedLabel = selectedLabel,
        options = options,
        onOptionSelected = onSelect,
        buttonModifier = buttonModifier,
    )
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
