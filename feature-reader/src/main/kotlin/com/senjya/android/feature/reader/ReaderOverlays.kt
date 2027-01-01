package com.senjya.android.feature.reader

import android.content.Context
import android.text.format.DateFormat
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.key
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.senjya.android.core.model.BookTocEntry
import com.senjya.android.core.model.ComicReadingDirection
import com.senjya.android.core.model.ReaderFontFamily
import com.senjya.android.core.model.ReaderFormat
import com.senjya.android.core.model.ReaderOrientation
import com.senjya.android.core.model.ReaderPageTurnMode
import com.senjya.android.core.model.ReaderPreferences
import com.senjya.android.core.model.ReaderTheme
import com.senjya.android.core.ui.theme.SenjyaDarkBg
import com.senjya.android.core.ui.theme.SenjyaDarkText
import com.senjya.android.core.ui.theme.SenjyaLightBg
import com.senjya.android.core.ui.theme.SenjyaLightText
import com.senjya.android.core.ui.theme.SenjyaTheme
import kotlinx.coroutines.delay
import java.util.Date
import kotlin.math.roundToInt

@Composable
internal fun ReaderLoadingState(title: String) {
    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        CircularProgressIndicator()
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = title.ifBlank { stringResource(R.string.reader_loading) },
            style = MaterialTheme.typography.titleMedium,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ReaderErrorState(
    message: String,
    onBackClick: () -> Unit,
    onRetryClick: () -> Unit,
) {
    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                // The default TopAppBar insets only cover system bars, which
                // are zero while the reader is immersive; safeDrawing also
                // covers the display cutout so the back button stays clear.
                windowInsets =
                    WindowInsets.safeDrawing.only(
                        WindowInsetsSides.Horizontal + WindowInsetsSides.Top,
                    ),
                title = {},
                navigationIcon = {
                    IconButton(onClick = onBackClick) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.reader_back),
                        )
                    }
                },
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(innerPadding).padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Text(
                text = message,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.error,
            )
            Spacer(modifier = Modifier.height(16.dp))
            Button(onClick = onRetryClick) {
                Text(stringResource(R.string.reader_retry))
            }
        }
    }
}

@Composable
internal fun readerBackgroundColors(uiState: ReaderUiState): Pair<Color, Color> =
    when {
        uiState.isStreamedComic -> Color.Black to Color.White
        uiState.format == ReaderFormat.EPUB ->
            when (uiState.preferences.theme) {
                ReaderTheme.SYSTEM ->
                    if (isSystemInDarkTheme()) {
                        SenjyaDarkBg to SenjyaDarkText
                    } else {
                        SenjyaLightBg to SenjyaLightText
                    }
                ReaderTheme.LIGHT -> SenjyaLightBg to SenjyaLightText
                ReaderTheme.DARK -> SenjyaDarkBg to SenjyaDarkText
            }
        else -> MaterialTheme.colorScheme.background to MaterialTheme.colorScheme.onBackground
    }

@Composable
fun ReaderStatusBar(
    chapterTitle: String?,
    pageLabel: String?,
    percentage: Double,
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.background,
    contentColor: Color = MaterialTheme.colorScheme.onBackground,
    clockTime: String? = null,
) {
    val context = LocalContext.current
    val timeText = clockTime ?: rememberClockText(context)
    Surface(
        color = containerColor,
        contentColor = contentColor,
        tonalElevation = 0.dp,
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(
                        WindowInsets.safeDrawing.only(
                            WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom,
                        ),
                    ),
        ) {
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 16.dp, top = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = timeText,
                    style = MaterialTheme.typography.labelMedium,
                    maxLines = 1,
                )
                Text(
                    text = chapterTitle.orEmpty(),
                    style = MaterialTheme.typography.bodySmall,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = pageLabel.orEmpty(),
                    style = MaterialTheme.typography.labelMedium,
                    maxLines = 1,
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            LinearProgressIndicator(
                progress = { (percentage / 100.0).toFloat().coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth().height(4.dp),
                gapSize = 0.dp,
                drawStopIndicator = {},
            )
        }
    }
}

/**
 * Wall-clock time for the status bar, refreshed on each minute boundary.
 *
 * Uses the system time format so it follows the user's 12/24-hour setting and locale.
 */
@Composable
internal fun rememberClockText(context: Context): String {
    val formatter = remember(context) { DateFormat.getTimeFormat(context) }
    val timeText by
        produceState(initialValue = formatter.format(Date()), formatter) {
            while (true) {
                value = formatter.format(Date())
                delay(60_000L - System.currentTimeMillis() % 60_000L)
            }
        }
    return timeText
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReaderControlsOverlay(
    visible: Boolean,
    title: String,
    chapterTitle: String?,
    percentage: Double,
    onBackClick: () -> Unit,
    onTocClick: () -> Unit,
    onSettingsClick: () -> Unit,
    modifier: Modifier = Modifier,
    pageLabel: String? = null,
    showStatusBar: Boolean = true,
    clockTime: String? = null,
    bottomControls: (@Composable () -> Unit)? = null,
) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = modifier.fillMaxSize(),
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            TopAppBar(
                title = {
                    Text(
                        text = title,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBackClick) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.reader_back),
                        )
                    }
                },
                actions = {
                    IconButton(onClick = onTocClick) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.List,
                            contentDescription = stringResource(R.string.reader_toc),
                        )
                    }
                    IconButton(onClick = onSettingsClick) {
                        Icon(
                            imageVector = Icons.Filled.Tune,
                            contentDescription = stringResource(R.string.reader_settings),
                        )
                    }
                },
                colors =
                    TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                    ),
                // safeDrawing (not the system-bars default) keeps the title
                // and actions clear of a punch-hole cutout while immersive,
                // when the system-bars inset collapses to zero.
                windowInsets =
                    WindowInsets.safeDrawing.only(
                        WindowInsetsSides.Horizontal + WindowInsetsSides.Top,
                    ),
                modifier = Modifier.align(Alignment.TopCenter),
            )

            if (showStatusBar || bottomControls != null) {
                Column(modifier = Modifier.align(Alignment.BottomCenter)) {
                    bottomControls?.invoke()
                    if (showStatusBar) {
                        ReaderStatusBar(
                            chapterTitle = chapterTitle,
                            pageLabel = pageLabel,
                            percentage = percentage,
                            clockTime = clockTime,
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReaderTocSheet(
    toc: List<BookTocEntry>,
    onDismiss: () -> Unit,
    onSelectEntry: (BookTocEntry) -> Unit,
) {
    val flattened = remember(toc) { flattenToc(toc) }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        contentWindowInsets = { WindowInsets.safeDrawing },
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(bottom = 24.dp)) {
            Text(
                text = stringResource(R.string.reader_toc),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
            )
            HorizontalDivider()
            if (flattened.isEmpty()) {
                Text(
                    text = stringResource(R.string.reader_toc_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(20.dp),
                )
            } else {
                LazyColumn {
                    itemsIndexed(flattened, key = { index, (entry, _) -> "${entry.href}#$index" }) { _, (entry, depth) ->
                        Text(
                            text = entry.title,
                            style = MaterialTheme.typography.bodyLarge,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .clickable { onSelectEntry(entry) }
                                    .padding(
                                        start = (20 + depth * 16).dp,
                                        end = 20.dp,
                                        top = 12.dp,
                                        bottom = 12.dp,
                                    ),
                        )
                    }
                }
            }
        }
    }
}

internal fun flattenToc(
    entries: List<BookTocEntry>,
    depth: Int = 0,
): List<Pair<BookTocEntry, Int>> =
    entries.flatMap { entry ->
        listOf(entry to depth) + flattenToc(entry.children, depth + 1)
    }

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ReaderSettingsSheet(
    preferences: ReaderPreferences,
    onDismiss: () -> Unit,
    onThemeSelected: (ReaderTheme) -> Unit,
    onPageTurnModeSelected: (ReaderPageTurnMode) -> Unit,
    showComicReadingDirection: Boolean = false,
    selectedComicReadingDirection: ComicReadingDirection = preferences.comicReadingDirection,
    onComicReadingDirectionSelected: (ComicReadingDirection) -> Unit = {},
    showFontFamily: Boolean = false,
    onFontFamilySelected: (ReaderFontFamily) -> Unit = {},
    onFontSizePercentSelected: (Int) -> Unit = {},
    onReaderOrientationSelected: (ReaderOrientation) -> Unit = {},
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        contentWindowInsets = { WindowInsets.safeDrawing },
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(
                text = stringResource(R.string.reader_settings),
                style = MaterialTheme.typography.titleMedium,
            )

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.reader_theme),
                    style = MaterialTheme.typography.labelLarge,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ReaderTheme.entries.forEach { theme ->
                        val label =
                            when (theme) {
                                ReaderTheme.SYSTEM -> stringResource(R.string.reader_theme_system)
                                ReaderTheme.LIGHT -> stringResource(R.string.reader_theme_light)
                                ReaderTheme.DARK -> stringResource(R.string.reader_theme_dark)
                            }
                        FilterChip(
                            selected = preferences.theme == theme,
                            onClick = { onThemeSelected(theme) },
                            label = { Text(label) },
                            leadingIcon =
                                if (preferences.theme == theme) {
                                    {
                                        Icon(
                                            imageVector = Icons.Filled.Check,
                                            contentDescription = null,
                                            modifier = Modifier.size(FilterChipDefaults.IconSize),
                                        )
                                    }
                                } else {
                                    null
                                },
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.reader_font_size),
                        style = MaterialTheme.typography.labelLarge,
                    )
                    Text(
                        text = "${preferences.fontSizePercent}%",
                        style = MaterialTheme.typography.bodyLarge,
                    )
                }
                Slider(
                    value = preferences.fontSizePercent.toFloat(),
                    onValueChange = { onFontSizePercentSelected((it / 5f).roundToInt() * 5) },
                    valueRange = 60f..250f,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            if (showFontFamily) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = stringResource(R.string.reader_font_family),
                        style = MaterialTheme.typography.labelLarge,
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        ReaderFontFamily.entries.forEach { family ->
                            val label =
                                when (family) {
                                    ReaderFontFamily.DEFAULT -> stringResource(R.string.reader_font_default)
                                    ReaderFontFamily.SANS_SERIF -> stringResource(R.string.reader_font_sans)
                                    ReaderFontFamily.SERIF -> stringResource(R.string.reader_font_serif)
                                    ReaderFontFamily.OPEN_DYSLEXIC -> stringResource(R.string.reader_font_opendyslexic)
                                }
                            FilterChip(
                                selected = preferences.fontFamily == family,
                                onClick = { onFontFamilySelected(family) },
                                label = { Text(label) },
                                leadingIcon =
                                    if (preferences.fontFamily == family) {
                                        {
                                            Icon(
                                                imageVector = Icons.Filled.Check,
                                                contentDescription = null,
                                                modifier = Modifier.size(FilterChipDefaults.IconSize),
                                            )
                                        }
                                    } else {
                                        null
                                    },
                            )
                        }
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.reader_page_turn),
                    style = MaterialTheme.typography.labelLarge,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = preferences.pageTurnMode == ReaderPageTurnMode.PAGINATED,
                        onClick = { onPageTurnModeSelected(ReaderPageTurnMode.PAGINATED) },
                        label = { Text(stringResource(R.string.reader_page_turn_paginated)) },
                        leadingIcon =
                            if (preferences.pageTurnMode == ReaderPageTurnMode.PAGINATED) {
                                {
                                    Icon(
                                        imageVector = Icons.Filled.Check,
                                        contentDescription = null,
                                        modifier = Modifier.size(FilterChipDefaults.IconSize),
                                    )
                                }
                            } else {
                                null
                            },
                    )
                    FilterChip(
                        selected = preferences.pageTurnMode == ReaderPageTurnMode.SCROLL,
                        onClick = { onPageTurnModeSelected(ReaderPageTurnMode.SCROLL) },
                        label = { Text(stringResource(R.string.reader_page_turn_scroll)) },
                        leadingIcon =
                            if (preferences.pageTurnMode == ReaderPageTurnMode.SCROLL) {
                                {
                                    Icon(
                                        imageVector = Icons.Filled.Check,
                                        contentDescription = null,
                                        modifier = Modifier.size(FilterChipDefaults.IconSize),
                                    )
                                }
                            } else {
                                null
                            },
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.reader_orientation),
                    style = MaterialTheme.typography.labelLarge,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ReaderOrientation.entries.forEach { orientation ->
                        val label =
                            when (orientation) {
                                ReaderOrientation.SENSOR -> stringResource(R.string.reader_orientation_sensor)
                                ReaderOrientation.PORTRAIT -> stringResource(R.string.reader_orientation_portrait)
                                ReaderOrientation.LANDSCAPE -> stringResource(R.string.reader_orientation_landscape)
                            }
                        FilterChip(
                            selected = preferences.readerOrientation == orientation,
                            onClick = { onReaderOrientationSelected(orientation) },
                            label = { Text(label) },
                            leadingIcon =
                                if (preferences.readerOrientation == orientation) {
                                    {
                                        Icon(
                                            imageVector = Icons.Filled.Check,
                                            contentDescription = null,
                                            modifier = Modifier.size(FilterChipDefaults.IconSize),
                                        )
                                    }
                                } else {
                                    null
                                },
                        )
                    }
                }
            }

            if (showComicReadingDirection) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = stringResource(R.string.reader_reading_direction),
                        style = MaterialTheme.typography.labelLarge,
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        ComicReadingDirection.entries.forEach { direction ->
                            val label =
                                when (direction) {
                                    ComicReadingDirection.LEFT_TO_RIGHT ->
                                        stringResource(R.string.reader_reading_direction_ltr)
                                    ComicReadingDirection.RIGHT_TO_LEFT ->
                                        stringResource(R.string.reader_reading_direction_rtl)
                                    ComicReadingDirection.VERTICAL ->
                                        stringResource(R.string.reader_reading_direction_vertical)
                                }
                            FilterChip(
                                selected = selectedComicReadingDirection == direction,
                                onClick = { onComicReadingDirectionSelected(direction) },
                                label = { Text(label) },
                                leadingIcon =
                                    if (selectedComicReadingDirection == direction) {
                                        {
                                            Icon(
                                                imageVector = Icons.Filled.Check,
                                                contentDescription = null,
                                                modifier = Modifier.size(FilterChipDefaults.IconSize),
                                            )
                                        }
                                    } else {
                                        null
                                    },
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Preview(showBackground = true)
@Composable
internal fun ReaderControlsOverlayPreview() {
    SenjyaTheme {
        ReaderControlsOverlay(
            visible = true,
            title = "Adachi and Shimamura Vol. 1",
            chapterTitle = "Chapter 2: Cherry Blossoms",
            percentage = 42.5,
            pageLabel = "120/320",
            clockTime = "9:41",
            onBackClick = {},
            onTocClick = {},
            onSettingsClick = {},
        )
    }
}

internal const val READIUM_FRAGMENT_TAG = "senjya_readium_navigator"
