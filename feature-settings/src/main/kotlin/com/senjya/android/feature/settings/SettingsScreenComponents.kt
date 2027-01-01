package com.senjya.android.feature.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.senjya.android.core.api.DownloadPreferences
import com.senjya.android.core.ui.theme.SenjyaTheme

@Composable
internal fun SmartDownloadLimitRow(
    label: String,
    value: Int,
    onChange: (Int) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.weight(1f),
        )
        IconButton(
            onClick = { onChange((value - 1).coerceAtLeast(DownloadPreferences.MIN_SMART_LIMIT)) },
            enabled = value > DownloadPreferences.MIN_SMART_LIMIT,
        ) {
            Icon(
                imageVector = Icons.Filled.Remove,
                contentDescription = stringResource(R.string.settings_downloads_limit_decrease),
            )
        }
        Text(
            text = value.toString(),
            style = MaterialTheme.typography.bodyMedium,
        )
        IconButton(
            onClick = { onChange((value + 1).coerceAtMost(DownloadPreferences.MAX_SMART_LIMIT)) },
            enabled = value < DownloadPreferences.MAX_SMART_LIMIT,
        ) {
            Icon(
                imageVector = Icons.Filled.Add,
                contentDescription = stringResource(R.string.settings_downloads_limit_increase),
            )
        }
    }
}

@Composable
internal fun LanguageDropdown(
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
internal fun <T> SettingsDropdown(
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
internal fun SettingsRow(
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
internal fun SettingsScreenPreview() {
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
                actions = SettingsActions(),
            )
        }
    }
}
