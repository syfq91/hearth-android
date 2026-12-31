package com.senjya.android.feature.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.senjya.android.core.api.AppThemeMode
import com.senjya.android.core.api.AppUpdateStatus
import com.senjya.android.core.api.SubtitleMode
import com.senjya.android.core.api.isNewerAppVersion
import com.senjya.android.core.model.ServerConnectionResult
import com.senjya.android.core.ui.components.SenjyaPageHeader
import com.senjya.android.core.ui.theme.SenjyaSpacing
import com.senjya.android.core.ui.theme.SenjyaTheme
import kotlin.math.roundToInt

@Composable
fun SettingsScreen(
    uiState: SettingsUiState,
    onSignOutClicked: () -> Unit,
    onChangeServerClicked: () -> Unit,
    modifier: Modifier = Modifier,
    onBackClick: (() -> Unit)? = null,
    onEditServerClicked: (() -> Unit)? = null,
    onEditServerUrlChanged: ((String) -> Unit)? = null,
    onEditLocalUrlChanged: ((String) -> Unit)? = null,
    onEditAllowCleartextChanged: ((Boolean) -> Unit)? = null,
    onSaveServerClicked: (() -> Unit)? = null,
    onCancelEditServerClicked: (() -> Unit)? = null,
    onWifiOnlyDownloadsChanged: ((Boolean) -> Unit)? = null,
    onSmartDownloadsEnabledChanged: ((Boolean) -> Unit)? = null,
    onThemeModeChanged: ((AppThemeMode) -> Unit)? = null,
    onDynamicColorEnabledChanged: ((Boolean) -> Unit)? = null,
    onOpenDownloadsClicked: (() -> Unit)? = null,
    onAutoLandscapeVideoChanged: ((Boolean) -> Unit)? = null,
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
    var showSignOutConfirm by remember { mutableStateOf(false) }
    var showChangeServerConfirm by remember { mutableStateOf(false) }

    if (showSignOutConfirm) {
        AlertDialog(
            onDismissRequest = { showSignOutConfirm = false },
            title = { Text(stringResource(R.string.settings_sign_out_confirm_title)) },
            text = { Text(stringResource(R.string.settings_sign_out_confirm_message)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showSignOutConfirm = false
                        onSignOutClicked()
                    },
                ) {
                    Text(stringResource(R.string.settings_sign_out))
                }
            },
            dismissButton = {
                TextButton(onClick = { showSignOutConfirm = false }) {
                    Text(stringResource(R.string.settings_cancel_edit_server))
                }
            },
        )
    }

    if (showChangeServerConfirm) {
        AlertDialog(
            onDismissRequest = { showChangeServerConfirm = false },
            title = { Text(stringResource(R.string.settings_change_server_confirm_title)) },
            text = { Text(stringResource(R.string.settings_change_server_confirm_message)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showChangeServerConfirm = false
                        onChangeServerClicked()
                    },
                ) {
                    Text(stringResource(R.string.settings_change_server))
                }
            },
            dismissButton = {
                TextButton(onClick = { showChangeServerConfirm = false }) {
                    Text(stringResource(R.string.settings_cancel_edit_server))
                }
            },
        )
    }

    Column(
        modifier = modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        SenjyaPageHeader(
            title = stringResource(R.string.profile_title),
            onBackClick = onBackClick,
        )
        Column(
            modifier =
                Modifier
                    .weight(1f)
                    .widthIn(max = 640.dp)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = SenjyaSpacing.ScreenHorizontal, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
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
                        onClick = { showSignOutConfirm = true },
                        enabled = !uiState.isSigningOut,
                    ) {
                        Text(stringResource(R.string.settings_sign_out))
                    }
                }
            }

            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = stringResource(R.string.settings_server_section),
                        style = MaterialTheme.typography.titleMedium,
                    )
                    val editState = uiState.serverEdit
                    if (editState.isEditing && onSaveServerClicked != null && onCancelEditServerClicked != null) {
                        OutlinedTextField(
                            value = editState.serverUrlInput,
                            onValueChange = { onEditServerUrlChanged?.invoke(it) },
                            label = { Text(stringResource(R.string.server_url_label)) },
                            placeholder = { Text(stringResource(R.string.server_url_placeholder)) },
                            singleLine = true,
                            enabled = !editState.isSaving,
                            isError = editState.error is ServerConnectionResult.InvalidUrl,
                            keyboardOptions =
                                KeyboardOptions(
                                    keyboardType = KeyboardType.Uri,
                                    imeAction = ImeAction.Next,
                                ),
                            modifier = Modifier.fillMaxWidth(),
                        )
                        OutlinedTextField(
                            value = editState.localUrlInput,
                            onValueChange = { onEditLocalUrlChanged?.invoke(it) },
                            label = { Text(stringResource(R.string.server_local_url_label)) },
                            placeholder = { Text(stringResource(R.string.server_local_url_placeholder)) },
                            supportingText = { Text(stringResource(R.string.server_local_url_description)) },
                            singleLine = true,
                            enabled = !editState.isSaving,
                            isError = editState.error is ServerConnectionResult.InvalidLocalUrl,
                            keyboardOptions =
                                KeyboardOptions(
                                    keyboardType = KeyboardType.Uri,
                                    imeAction = ImeAction.Done,
                                ),
                            keyboardActions = KeyboardActions(onDone = { onSaveServerClicked() }),
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth().semantics(mergeDescendants = true) {},
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(
                                modifier = Modifier.weight(1f).padding(end = 12.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                Text(
                                    text = stringResource(R.string.server_allow_cleartext_label),
                                    style = MaterialTheme.typography.bodyMedium,
                                )
                                Text(
                                    text = stringResource(R.string.server_allow_cleartext_description),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Switch(
                                checked = editState.allowCleartext,
                                onCheckedChange = { onEditAllowCleartextChanged?.invoke(it) },
                                enabled = !editState.isSaving,
                            )
                        }
                        editState.error?.let { error ->
                            Text(
                                text = error.toDisplayMessage(),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error,
                                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Button(
                                onClick = onSaveServerClicked,
                                enabled = !editState.isSaving,
                            ) {
                                Text(
                                    stringResource(
                                        if (editState.isSaving) R.string.server_connecting else R.string.settings_save_server,
                                    ),
                                )
                            }
                            OutlinedButton(
                                onClick = onCancelEditServerClicked,
                                enabled = !editState.isSaving,
                            ) {
                                Text(stringResource(R.string.settings_cancel_edit_server))
                            }
                        }
                    } else {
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
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            if (onEditServerClicked != null) {
                                OutlinedButton(
                                    onClick = onEditServerClicked,
                                    enabled = !uiState.isSigningOut,
                                ) {
                                    Text(stringResource(R.string.settings_edit_server))
                                }
                            }
                            OutlinedButton(
                                onClick = { showChangeServerConfirm = true },
                                enabled = !uiState.isSigningOut,
                            ) {
                                Text(stringResource(R.string.settings_change_server))
                            }
                        }
                    }
                }
            }

            if (onThemeModeChanged != null || onDynamicColorEnabledChanged != null) {
                ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.settings_appearance_section),
                            style = MaterialTheme.typography.titleMedium,
                        )
                        if (onThemeModeChanged != null) {
                            val themeLabels =
                                AppThemeMode.entries.map { mode ->
                                    mode to
                                        stringResource(
                                            when (mode) {
                                                AppThemeMode.SYSTEM -> R.string.settings_appearance_theme_system
                                                AppThemeMode.LIGHT -> R.string.settings_appearance_theme_light
                                                AppThemeMode.DARK -> R.string.settings_appearance_theme_dark
                                            },
                                        )
                                }
                            SettingsDropdown(
                                label = stringResource(R.string.settings_appearance_theme),
                                selectedLabel =
                                    themeLabels
                                        .firstOrNull { it.first == uiState.themeMode }
                                        ?.second
                                        .orEmpty(),
                                options = themeLabels,
                                onOptionSelected = onThemeModeChanged,
                            )
                        }
                        if (onDynamicColorEnabledChanged != null && android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
                            Row(
                                modifier = Modifier.fillMaxWidth().semantics(mergeDescendants = true) {},
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f).padding(end = 16.dp)) {
                                    Text(
                                        text = stringResource(R.string.settings_appearance_dynamic_color),
                                        style = MaterialTheme.typography.bodyLarge,
                                    )
                                    Text(
                                        text = stringResource(R.string.settings_appearance_dynamic_color_description),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Switch(
                                    checked = uiState.dynamicColorEnabled,
                                    onCheckedChange = onDynamicColorEnabledChanged,
                                )
                            }
                        }
                    }
                }
            }

            if (onWifiOnlyDownloadsChanged != null ||
                onSmartDownloadsEnabledChanged != null ||
                onOpenDownloadsClicked != null
            ) {
                ElevatedCard(modifier = Modifier.fillMaxWidth()) {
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
                                modifier = Modifier.fillMaxWidth().semantics(mergeDescendants = true) {},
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
                        if (onSmartDownloadsEnabledChanged != null) {
                            Row(
                                modifier = Modifier.fillMaxWidth().semantics(mergeDescendants = true) {},
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f).padding(end = 12.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp),
                                ) {
                                    Text(
                                        text = stringResource(R.string.settings_downloads_smart),
                                        style = MaterialTheme.typography.bodyLarge,
                                    )
                                    Text(
                                        text = stringResource(R.string.settings_downloads_smart_subtitle),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Switch(
                                    checked = uiState.smartDownloadsEnabled,
                                    onCheckedChange = onSmartDownloadsEnabledChanged,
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

            if (onAutoLandscapeVideoChanged != null ||
                onPreferredAudioLanguageChanged != null ||
                onPreferredSubtitleLanguageChanged != null ||
                onSubtitleModeChanged != null
            ) {
                ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.settings_playback_section),
                            style = MaterialTheme.typography.titleMedium,
                        )
                        if (onAutoLandscapeVideoChanged != null) {
                            Row(
                                modifier = Modifier.fillMaxWidth().semantics(mergeDescendants = true) {},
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
                        if (onPreferredAudioLanguageChanged != null) {
                            LanguageDropdown(
                                label = stringResource(R.string.settings_playback_audio_language),
                                selectedCode = uiState.preferredAudioLanguage,
                                onSelect = onPreferredAudioLanguageChanged,
                            )
                        }
                        if (onPreferredSubtitleLanguageChanged != null) {
                            LanguageDropdown(
                                label = stringResource(R.string.settings_playback_subtitle_language),
                                selectedCode = uiState.preferredSubtitleLanguage,
                                onSelect = onPreferredSubtitleLanguageChanged,
                            )
                        }
                        if (onSubtitleModeChanged != null) {
                            val subtitleModeLabels =
                                SubtitleMode.entries.map { mode ->
                                    mode to
                                        stringResource(
                                            when (mode) {
                                                SubtitleMode.SMART -> R.string.settings_playback_subtitle_mode_smart
                                                SubtitleMode.ALWAYS -> R.string.settings_playback_subtitle_mode_always
                                                SubtitleMode.NEVER -> R.string.settings_playback_subtitle_mode_never
                                            },
                                        )
                                }
                            SettingsDropdown(
                                label = stringResource(R.string.settings_playback_subtitle_mode),
                                selectedLabel =
                                    subtitleModeLabels
                                        .firstOrNull { it.first == uiState.subtitleMode }
                                        ?.second
                                        .orEmpty(),
                                options = subtitleModeLabels,
                                onOptionSelected = onSubtitleModeChanged,
                            )
                        }
                        if (onPreferredAudioLanguageChanged != null ||
                            onPreferredSubtitleLanguageChanged != null ||
                            onSubtitleModeChanged != null
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text =
                                        stringResource(
                                            if (uiState.hasLocalPlaybackLanguageOverride) {
                                                R.string.settings_playback_overridden_locally
                                            } else {
                                                R.string.settings_playback_using_server_default
                                            },
                                        ),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.weight(1f).padding(end = 12.dp),
                                )
                                if (uiState.hasLocalPlaybackLanguageOverride && onResetPlaybackLanguageOverridesClicked != null) {
                                    OutlinedButton(onClick = onResetPlaybackLanguageOverridesClicked) {
                                        Text(stringResource(R.string.settings_playback_reset_to_server))
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (onAutoCheckUpdatesDailyChanged != null || onCheckForUpdateClicked != null) {
                ElevatedCard(modifier = Modifier.fillMaxWidth()) {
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
                                modifier = Modifier.fillMaxWidth().semantics(mergeDescendants = true) {},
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
                                uiState.latestAvailableUpdateVersion
                                    ?.takeIf { version ->
                                        appVersionName?.let { current -> isNewerAppVersion(version, current) } == true
                                    }?.let { version ->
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
                                val uriHandler = LocalUriHandler.current
                                Text(
                                    text = stringResource(R.string.settings_updates_available_format, status.info.versionName),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.primary,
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
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    onDownloadUpdateClicked?.let { onDownload ->
                                        OutlinedButton(onClick = onDownload) {
                                            Text(stringResource(R.string.settings_updates_download))
                                        }
                                    }
                                    val releaseUrl = status.info.htmlUrl?.takeIf { it.startsWith("https://") }
                                    if (releaseUrl != null) {
                                        TextButton(onClick = { uriHandler.openUri(releaseUrl) }) {
                                            Text(stringResource(R.string.settings_updates_view_release))
                                        }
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
                                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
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
private fun LanguageDropdown(
    label: String,
    selectedCode: String?,
    onSelect: (String?) -> Unit,
) {
    val autoLabel = stringResource(R.string.settings_playback_language_auto)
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
    SettingsDropdown(
        label = label,
        selectedLabel = selectedLabel,
        options = options,
        onOptionSelected = onSelect,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun <T> SettingsDropdown(
    label: String,
    selectedLabel: String,
    options: List<Pair<T, String>>,
    onOptionSelected: (T) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    var isFocused by remember { mutableStateOf(false) }
    var anchorWidthPx by remember { mutableIntStateOf(0) }
    val density = LocalDensity.current
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
        )
        Box(modifier = Modifier.fillMaxWidth()) {
            Surface(
                onClick = { expanded = !expanded },
                shape = OutlinedTextFieldDefaults.shape,
                color = Color.Transparent,
                border =
                    BorderStroke(
                        width = if (isFocused || expanded) 2.dp else 1.dp,
                        color =
                            if (isFocused || expanded) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.outline
                            },
                    ),
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp)
                        .onGloballyPositioned { anchorWidthPx = it.size.width }
                        .onFocusChanged { isFocused = it.isFocused },
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                ) {
                    Text(
                        text = selectedLabel,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        modifier = Modifier.weight(1f),
                    )
                    ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded)
                }
            }
            DropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false },
                modifier =
                    if (anchorWidthPx > 0) {
                        Modifier.width(with(density) { anchorWidthPx.toDp() })
                    } else {
                        Modifier
                    },
            ) {
                options.forEach { (value, optionLabel) ->
                    DropdownMenuItem(
                        text = { Text(text = optionLabel) },
                        onClick = {
                            onOptionSelected(value)
                            expanded = false
                        },
                    )
                }
            }
        }
    }
}

val PLAYBACK_LANGUAGE_CODES: List<Pair<String?, String?>> =
    listOf(
        null to null,
        "eng" to "English",
        "jpn" to "Japanese",
        "spa" to "Spanish",
        "fra" to "French",
        "deu" to "German",
        "kor" to "Korean",
        "zho" to "Chinese",
        "msa" to "Malay",
        "ind" to "Indonesian",
    )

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
    SenjyaTheme {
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
