package com.senjya.android.feature.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.senjya.android.core.api.AppThemeMode
import com.senjya.android.core.api.AppUpdateStatus
import com.senjya.android.core.api.SubtitleMode
import com.senjya.android.core.api.isNewerAppVersion
import com.senjya.android.core.model.ServerConnectionResult
import com.senjya.android.core.ui.components.SenjyaPageHeader
import com.senjya.android.core.ui.theme.SenjyaSpacing
import kotlin.math.roundToInt

data class SettingsActions(
    val onSignOutClicked: () -> Unit = {},
    val onChangeServerClicked: () -> Unit = {},
    val onBackClick: () -> Unit = {},
    val onEditServerClicked: () -> Unit = {},
    val onEditServerUrlChanged: (String) -> Unit = {},
    val onEditLocalUrlChanged: (String) -> Unit = {},
    val onEditAllowCleartextChanged: (Boolean) -> Unit = {},
    val onSaveServerClicked: () -> Unit = {},
    val onCancelEditServerClicked: () -> Unit = {},
    val onWifiOnlyDownloadsChanged: (Boolean) -> Unit = {},
    val onSmartDownloadsEnabledChanged: (Boolean) -> Unit = {},
    val onSmartDownloadEpisodesPerShowChanged: (Int) -> Unit = {},
    val onSmartDownloadMaxShowsChanged: (Int) -> Unit = {},
    val onSmartDownloadMaxMoviesChanged: (Int) -> Unit = {},
    val onThemeModeChanged: (AppThemeMode) -> Unit = {},
    val onDynamicColorEnabledChanged: (Boolean) -> Unit = {},
    val onOpenDownloadsClicked: () -> Unit = {},
    val onAutoLandscapeVideoChanged: (Boolean) -> Unit = {},
    val onPreferredAudioLanguageChanged: (String?) -> Unit = {},
    val onPreferredSubtitleLanguageChanged: (String?) -> Unit = {},
    val onSubtitleModeChanged: (SubtitleMode) -> Unit = {},
    val onResetPlaybackLanguageOverridesClicked: () -> Unit = {},
    val onAutoCheckUpdatesDailyChanged: (Boolean) -> Unit = {},
    val onCheckForUpdateClicked: () -> Unit = {},
    val onDownloadUpdateClicked: () -> Unit = {},
    val onInstallUpdateClicked: (String) -> Unit = {},
)

@Composable
fun SettingsScreen(
    uiState: SettingsUiState,
    actions: SettingsActions,
    modifier: Modifier = Modifier,
    appVersionName: String? = null,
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
                        actions.onSignOutClicked()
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
                        actions.onChangeServerClicked()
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
            onBackClick = actions.onBackClick,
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
                    if (editState.isEditing) {
                        OutlinedTextField(
                            value = editState.serverUrlInput,
                            onValueChange = { actions.onEditServerUrlChanged(it) },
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
                            onValueChange = { actions.onEditLocalUrlChanged(it) },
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
                            keyboardActions = KeyboardActions(onDone = { actions.onSaveServerClicked() }),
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
                                onCheckedChange = { actions.onEditAllowCleartextChanged(it) },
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
                                onClick = actions.onSaveServerClicked,
                                enabled = !editState.isSaving,
                            ) {
                                Text(
                                    stringResource(
                                        if (editState.isSaving) R.string.server_connecting else R.string.settings_save_server,
                                    ),
                                )
                            }
                            OutlinedButton(
                                onClick = actions.onCancelEditServerClicked,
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
                            OutlinedButton(
                                onClick = actions.onEditServerClicked,
                                enabled = !uiState.isSigningOut,
                            ) {
                                Text(stringResource(R.string.settings_edit_server))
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

            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = stringResource(R.string.settings_appearance_section),
                        style = MaterialTheme.typography.titleMedium,
                    )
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
                        onOptionSelected = actions.onThemeModeChanged,
                    )
                    if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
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
                                onCheckedChange = actions.onDynamicColorEnabledChanged,
                            )
                        }
                    }
                }
            }

            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = stringResource(R.string.settings_downloads_section),
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Row(
                        modifier =
                            Modifier.fillMaxWidth().semantics(
                                mergeDescendants = true,
                            ) {},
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
                                text =
                                    stringResource(
                                        R.string.settings_downloads_wifi_only_subtitle,
                                    ),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(
                            checked = uiState.wifiOnlyDownloads,
                            onCheckedChange = actions.onWifiOnlyDownloadsChanged,
                        )
                    }
                    Row(
                        modifier =
                            Modifier.fillMaxWidth().semantics(
                                mergeDescendants = true,
                            ) {},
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
                                text =
                                    stringResource(
                                        R.string.settings_downloads_smart_subtitle,
                                    ),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(
                            checked = uiState.smartDownloadsEnabled,
                            onCheckedChange = actions.onSmartDownloadsEnabledChanged,
                        )
                    }
                    if (uiState.smartDownloadsEnabled) {
                        SmartDownloadLimitRow(
                            label = stringResource(R.string.settings_downloads_episodes_per_show),
                            value = uiState.smartDownloadEpisodesPerShow,
                            onChange = actions.onSmartDownloadEpisodesPerShowChanged,
                        )
                        SmartDownloadLimitRow(
                            label = stringResource(R.string.settings_downloads_max_shows),
                            value = uiState.smartDownloadMaxShows,
                            onChange = actions.onSmartDownloadMaxShowsChanged,
                        )
                        SmartDownloadLimitRow(
                            label = stringResource(R.string.settings_downloads_max_movies),
                            value = uiState.smartDownloadMaxMovies,
                            onChange = actions.onSmartDownloadMaxMoviesChanged,
                        )
                    }
                    OutlinedButton(onClick = actions.onOpenDownloadsClicked) {
                        Text(stringResource(R.string.settings_downloads_manage))
                    }
                }
            }

            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = stringResource(R.string.settings_playback_section),
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Row(
                        modifier =
                            Modifier.fillMaxWidth().semantics(
                                mergeDescendants = true,
                            ) {},
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(
                            modifier = Modifier.weight(1f).padding(end = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(
                                text =
                                    stringResource(
                                        R.string.settings_playback_auto_landscape,
                                    ),
                                style = MaterialTheme.typography.bodyLarge,
                            )
                            Text(
                                text =
                                    stringResource(
                                        R.string.settings_playback_auto_landscape_subtitle,
                                    ),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(
                            checked = uiState.autoLandscapeVideo,
                            onCheckedChange = actions.onAutoLandscapeVideoChanged,
                        )
                    }
                    LanguageDropdown(
                        label = stringResource(R.string.settings_playback_audio_language),
                        selectedCode = uiState.preferredAudioLanguage,
                        onSelect = actions.onPreferredAudioLanguageChanged,
                    )
                    LanguageDropdown(
                        label = stringResource(R.string.settings_playback_subtitle_language),
                        selectedCode = uiState.preferredSubtitleLanguage,
                        onSelect = actions.onPreferredSubtitleLanguageChanged,
                    )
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
                        onOptionSelected = actions.onSubtitleModeChanged,
                    )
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
                        if (uiState.hasLocalPlaybackLanguageOverride) {
                            OutlinedButton(
                                onClick = actions.onResetPlaybackLanguageOverridesClicked,
                            ) {
                                Text(stringResource(R.string.settings_playback_reset_to_server))
                            }
                        }
                    }
                }
            }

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
                    Row(
                        modifier =
                            Modifier.fillMaxWidth().semantics(
                                mergeDescendants = true,
                            ) {},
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
                                text =
                                    stringResource(
                                        R.string.settings_updates_auto_check_subtitle,
                                    ),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(
                            checked = uiState.autoCheckUpdatesDaily,
                            onCheckedChange = actions.onAutoCheckUpdatesDailyChanged,
                        )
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
                            OutlinedButton(onClick = actions.onCheckForUpdateClicked) {
                                Text(stringResource(R.string.settings_updates_check))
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
                            OutlinedButton(onClick = actions.onCheckForUpdateClicked) {
                                Text(stringResource(R.string.settings_updates_check))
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
                                OutlinedButton(onClick = actions.onDownloadUpdateClicked) {
                                    Text(stringResource(R.string.settings_updates_download))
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
                            OutlinedButton(onClick = { actions.onInstallUpdateClicked(status.apkPath) }) {
                                Text(stringResource(R.string.settings_updates_install))
                            }
                        }

                        is AppUpdateStatus.Error -> {
                            Text(
                                text = stringResource(R.string.settings_updates_error_format, status.message),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error,
                                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                            )
                            OutlinedButton(onClick = actions.onCheckForUpdateClicked) {
                                Text(stringResource(R.string.settings_updates_check))
                            }
                        }
                    }
                }
            }
        }
    }
}
