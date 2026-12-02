package com.hearth.android.feature.reader

import android.view.View
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.fragment.app.FragmentActivity
import androidx.fragment.app.FragmentContainerView
import androidx.fragment.app.commitNow
import com.hearth.android.core.model.BookTocEntry
import com.hearth.android.core.model.ReaderPageTurnMode
import com.hearth.android.core.model.ReaderPreferences
import com.hearth.android.core.model.ReaderTheme
import com.hearth.android.core.ui.theme.HearthTheme
import org.readium.r2.navigator.epub.EpubNavigatorFactory
import org.readium.r2.navigator.epub.EpubNavigatorFragment
import org.readium.r2.navigator.epub.EpubPreferences
import org.readium.r2.navigator.input.InputListener
import org.readium.r2.navigator.input.TapEvent
import org.readium.r2.navigator.preferences.Theme
import org.readium.r2.shared.publication.Link
import org.readium.r2.shared.publication.Locator
import org.readium.r2.shared.publication.Publication
import org.readium.r2.shared.util.Url

@Composable
fun BookReaderScreen(
    uiState: ReaderUiState,
    onBackClick: () -> Unit,
    onRetryClick: () -> Unit,
    onToggleControls: () -> Unit,
    onShowTocChange: (Boolean) -> Unit,
    onShowSettingsChange: (Boolean) -> Unit,
    onThemeSelected: (ReaderTheme) -> Unit,
    onAdjustFontSize: (Int) -> Unit,
    onPageTurnModeSelected: (ReaderPageTurnMode) -> Unit,
    onLocationChanged: (locatorJson: String, percentage: Double, chapterTitle: String?) -> Unit,
    modifier: Modifier = Modifier,
) {
    var activeNavigator by remember { mutableStateOf<EpubNavigatorFragment?>(null) }

    Box(modifier = modifier.fillMaxSize()) {
        when {
            uiState.isLoading -> {
                ReaderLoadingState(title = uiState.title)
            }

            uiState.errorMessage != null -> {
                ReaderErrorState(
                    message = uiState.errorMessage,
                    onBackClick = onBackClick,
                    onRetryClick = onRetryClick,
                )
            }

            uiState.publication != null -> {
                EpubNavigatorHost(
                    publication = uiState.publication,
                    initialLocator = uiState.initialLocator,
                    preferences = uiState.preferences,
                    onNavigatorReady = { activeNavigator = it },
                    onTap = onToggleControls,
                    onLocatorChanged = { locator ->
                        val pct = (locator.locations.totalProgression ?: 0.0) * 100.0
                        onLocationChanged(
                            locator.toJSON().toString(),
                            pct,
                            locator.title,
                        )
                    },
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }

        ReaderControlsOverlay(
            visible = uiState.showControls && !uiState.isLoading && uiState.errorMessage == null,
            title = uiState.title,
            chapterTitle = uiState.currentChapterTitle,
            percentage = uiState.currentPercentage,
            onBackClick = onBackClick,
            onTocClick = { onShowTocChange(true) },
            onSettingsClick = { onShowSettingsChange(true) },
        )

        if (uiState.showToc) {
            ReaderTocSheet(
                toc = uiState.toc,
                onDismiss = { onShowTocChange(false) },
                onSelectEntry = { entry ->
                    onShowTocChange(false)
                    val url = Url(entry.href)
                    if (url != null) {
                        activeNavigator?.go(Link(href = url), animated = true)
                    }
                },
            )
        }

        if (uiState.showSettings) {
            ReaderSettingsSheet(
                preferences = uiState.preferences,
                onDismiss = { onShowSettingsChange(false) },
                onThemeSelected = onThemeSelected,
                onAdjustFontSize = onAdjustFontSize,
                onPageTurnModeSelected = onPageTurnModeSelected,
            )
        }
    }
}

@Composable
private fun EpubNavigatorHost(
    publication: Publication,
    initialLocator: Locator?,
    preferences: ReaderPreferences,
    onNavigatorReady: (EpubNavigatorFragment?) -> Unit,
    onTap: () -> Unit,
    onLocatorChanged: (Locator) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val fragmentActivity = context as? FragmentActivity
    val containerId by remember { mutableIntStateOf(View.generateViewId()) }
    var navigatorFragment by remember { mutableStateOf<EpubNavigatorFragment?>(null) }

    AndroidView(
        factory = { ctx ->
            FragmentContainerView(ctx).apply {
                id = containerId
            }
        },
        modifier = modifier,
    )

    LaunchedEffect(publication, fragmentActivity) {
        val activity = fragmentActivity ?: return@LaunchedEffect
        val fm = activity.supportFragmentManager
        val factory =
            EpubNavigatorFactory(publication).createFragmentFactory(
                initialLocator = initialLocator,
                initialPreferences = preferences.toReadiumEpubPreferences(),
            )
        val fragment =
            factory.instantiate(
                activity.classLoader,
                EpubNavigatorFragment::class.java.name,
            ) as EpubNavigatorFragment
        fm.commitNow(allowStateLoss = true) {
            replace(containerId, fragment, EPUB_FRAGMENT_TAG)
        }
        navigatorFragment = fragment
        onNavigatorReady(fragment)
    }

    DisposableEffect(navigatorFragment) {
        val fragment = navigatorFragment
        val listener =
            object : InputListener {
                override fun onTap(event: TapEvent): Boolean {
                    onTap()
                    return true
                }
            }
        fragment?.addInputListener(listener)
        onDispose {
            fragment?.removeInputListener(listener)
            onNavigatorReady(null)
            val fm = fragmentActivity?.supportFragmentManager
            if (fragment != null && fm != null && !fm.isStateSaved && fragment.isAdded) {
                fm.commitNow(allowStateLoss = true) {
                    remove(fragment)
                }
            }
        }
    }

    LaunchedEffect(navigatorFragment) {
        val fragment = navigatorFragment ?: return@LaunchedEffect
        fragment.currentLocator.collect { locator ->
            onLocatorChanged(locator)
        }
    }

    LaunchedEffect(navigatorFragment, preferences) {
        navigatorFragment?.submitPreferences(preferences.toReadiumEpubPreferences())
    }
}

internal fun ReaderPreferences.toReadiumEpubPreferences(): EpubPreferences =
    EpubPreferences(
        theme =
            when (theme) {
                ReaderTheme.LIGHT -> Theme.LIGHT
                ReaderTheme.DARK -> Theme.DARK
                ReaderTheme.SEPIA -> Theme.SEPIA
            },
        fontSize = fontSizePercent / 100.0,
        scroll = pageTurnMode == ReaderPageTurnMode.SCROLL,
    )

@Composable
private fun ReaderLoadingState(title: String) {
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
private fun ReaderErrorState(
    message: String,
    onBackClick: () -> Unit,
    onRetryClick: () -> Unit,
) {
    Scaffold(
        topBar = {
            TopAppBar(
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
                modifier = Modifier.align(Alignment.TopCenter),
            )

            Surface(
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                tonalElevation = 3.dp,
                modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = chapterTitle.orEmpty(),
                            style = MaterialTheme.typography.bodyMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = stringResource(R.string.reader_percentage_format, percentage),
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    LinearProgressIndicator(
                        progress = { (percentage / 100.0).toFloat().coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxWidth(),
                    )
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
    ModalBottomSheet(onDismissRequest = onDismiss) {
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
                    items(flattened) { (entry, depth) ->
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

private fun flattenToc(
    entries: List<BookTocEntry>,
    depth: Int = 0,
): List<Pair<BookTocEntry, Int>> =
    entries.flatMap { entry ->
        listOf(entry to depth) + flattenToc(entry.children, depth + 1)
    }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReaderSettingsSheet(
    preferences: ReaderPreferences,
    onDismiss: () -> Unit,
    onThemeSelected: (ReaderTheme) -> Unit,
    onAdjustFontSize: (Int) -> Unit,
    onPageTurnModeSelected: (ReaderPageTurnMode) -> Unit,
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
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
                                ReaderTheme.LIGHT -> stringResource(R.string.reader_theme_light)
                                ReaderTheme.SEPIA -> stringResource(R.string.reader_theme_sepia)
                                ReaderTheme.DARK -> stringResource(R.string.reader_theme_dark)
                            }
                        FilterChip(
                            selected = preferences.theme == theme,
                            onClick = { onThemeSelected(theme) },
                            label = { Text(label) },
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.reader_font_size),
                    style = MaterialTheme.typography.labelLarge,
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = { onAdjustFontSize(-10) },
                        enabled = preferences.fontSizePercent > 75,
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Remove,
                            contentDescription = stringResource(R.string.reader_font_size_decrease),
                        )
                    }
                    Text(
                        text = "${preferences.fontSizePercent}%",
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.padding(horizontal = 8.dp),
                    )
                    IconButton(
                        onClick = { onAdjustFontSize(10) },
                        enabled = preferences.fontSizePercent < 200,
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Add,
                            contentDescription = stringResource(R.string.reader_font_size_increase),
                        )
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
                    )
                    FilterChip(
                        selected = preferences.pageTurnMode == ReaderPageTurnMode.SCROLL,
                        onClick = { onPageTurnModeSelected(ReaderPageTurnMode.SCROLL) },
                        label = { Text(stringResource(R.string.reader_page_turn_scroll)) },
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun ReaderControlsOverlayPreview() {
    HearthTheme {
        ReaderControlsOverlay(
            visible = true,
            title = "Adachi and Shimamura Vol. 1",
            chapterTitle = "Chapter 2: Cherry Blossoms",
            percentage = 42.5,
            onBackClick = {},
            onTocClick = {},
            onSettingsClick = {},
        )
    }
}

private const val EPUB_FRAGMENT_TAG = "hearth_epub_navigator"
