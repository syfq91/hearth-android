@file:OptIn(org.readium.r2.shared.ExperimentalReadiumApi::class)

package com.senjya.android.feature.reader

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.text.format.DateFormat
import android.view.View
import android.view.WindowManager
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.SnapSpec
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.net.toUri
import androidx.fragment.app.Fragment
import androidx.fragment.app.FragmentActivity
import androidx.fragment.app.FragmentContainerView
import androidx.fragment.app.commitNow
import coil3.ImageLoader
import coil3.network.okhttp.OkHttpNetworkFetcherFactory
import coil3.request.ImageRequest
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
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import me.saket.telephoto.zoomable.DoubleClickToZoomListener
import me.saket.telephoto.zoomable.ZoomSpec
import me.saket.telephoto.zoomable.coil3.ZoomableAsyncImage
import me.saket.telephoto.zoomable.rememberZoomableImageState
import me.saket.telephoto.zoomable.rememberZoomableState
import okhttp3.OkHttpClient
import org.readium.adapter.pdfium.navigator.PdfiumEngineProvider
import org.readium.adapter.pdfium.navigator.PdfiumPreferences
import org.readium.r2.navigator.Navigator
import org.readium.r2.navigator.OverflowableNavigator
import org.readium.r2.navigator.epub.EpubNavigatorFactory
import org.readium.r2.navigator.epub.EpubNavigatorFragment
import org.readium.r2.navigator.epub.EpubPreferences
import org.readium.r2.navigator.image.ImageNavigatorFragment
import org.readium.r2.navigator.input.InputListener
import org.readium.r2.navigator.input.TapEvent
import org.readium.r2.navigator.pdf.PdfNavigatorFactory
import org.readium.r2.navigator.pdf.PdfNavigatorFragment
import org.readium.r2.navigator.preferences.Axis
import org.readium.r2.navigator.preferences.ColumnCount
import org.readium.r2.navigator.preferences.Spread
import org.readium.r2.navigator.preferences.Theme
import org.readium.r2.shared.publication.Link
import org.readium.r2.shared.publication.Locator
import org.readium.r2.shared.publication.Publication
import org.readium.r2.shared.util.AbsoluteUrl
import org.readium.r2.shared.util.Url
import java.util.Date
import kotlin.math.roundToInt
import org.readium.r2.navigator.preferences.FontFamily as ReadiumFontFamily

@Composable
fun BookReaderScreen(
    uiState: ReaderUiState,
    onBackClick: () -> Unit,
    onRetryClick: () -> Unit,
    onToggleControls: () -> Unit,
    onShowTocChange: (Boolean) -> Unit,
    onShowSettingsChange: (Boolean) -> Unit,
    onThemeSelected: (ReaderTheme) -> Unit,
    onPageTurnModeSelected: (ReaderPageTurnMode) -> Unit,
    onLocationChanged: (
        locatorJson: String,
        percentage: Double,
        chapterTitle: String?,
        position: Int?,
        href: String?,
        progression: Double?,
    ) -> Unit,
    okHttpClientProvider: () -> OkHttpClient,
    modifier: Modifier = Modifier,
    onComicReadingDirectionSelected: (ComicReadingDirection) -> Unit = {},
    onFontFamilySelected: (ReaderFontFamily) -> Unit = {},
    onComicPageChanged: (Int) -> Unit = {},
    onComicJumpToPage: (Int) -> Unit = {},
    onFontSizePercentSelected: (Int) -> Unit = {},
    onReaderOrientationSelected: (ReaderOrientation) -> Unit = {},
    comicPageUrlProvider: (bookId: String, pageNumber: Int) -> String? = { _, _ -> null },
    bottomControls: (@Composable () -> Unit)? = null,
) {
    val readerContext = LocalContext.current
    DisposableEffect(Unit) {
        val window = (readerContext as? Activity)?.window
        window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose { window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) }
    }

    DisposableEffect(uiState.preferences.readerOrientation) {
        val activity = readerContext as? Activity
        activity?.requestedOrientation =
            when (uiState.preferences.readerOrientation) {
                ReaderOrientation.SENSOR -> ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                ReaderOrientation.PORTRAIT -> ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                ReaderOrientation.LANDSCAPE -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            }
        onDispose { activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED }
    }

    var activeNavigator by remember { mutableStateOf<Navigator?>(null) }
    var comicTurnPage by remember { mutableStateOf<((Int) -> Boolean)?>(null) }
    val readerFocusRequester = remember { FocusRequester() }
    val statusPageLabel =
        when {
            uiState.format == ReaderFormat.EPUB && uiState.totalPagesInChapter > 0 ->
                stringResource(
                    R.string.reader_page_indicator,
                    uiState.currentPageInChapter.coerceAtLeast(1),
                    uiState.totalPagesInChapter,
                )
            uiState.totalPages > 0 ->
                stringResource(R.string.reader_page_indicator, uiState.currentPage, uiState.totalPages)
            else -> null
        }
    val hasActiveContent =
        !uiState.isLoading &&
            uiState.errorMessage == null &&
            (uiState.isStreamedComic || uiState.publication != null)

    LaunchedEffect(hasActiveContent, uiState.showControls, uiState.showToc, uiState.showSettings) {
        if (hasActiveContent && !uiState.showControls && !uiState.showToc && !uiState.showSettings) {
            runCatching { readerFocusRequester.requestFocus() }
        }
    }

    fun handleHorizontalDirection(isLeft: Boolean): Boolean {
        if (uiState.isStreamedComic) {
            val isRtl = uiState.effectiveComicReadingDirection == ComicReadingDirection.RIGHT_TO_LEFT
            val delta =
                when {
                    isLeft -> if (isRtl) 1 else -1
                    else -> if (isRtl) -1 else 1
                }
            return comicTurnPage?.invoke(delta) ?: false
        }
        val overflowNav = activeNavigator as? OverflowableNavigator ?: return false
        if (isLeft) {
            overflowNav.goBackward(animated = true)
        } else {
            overflowNav.goForward(animated = true)
        }
        return true
    }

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

            hasActiveContent -> {
                val (statusBgColor, statusContentColor) = readerBackgroundColors(uiState)
                // Keep page content clear of system bars and any display cutout
                // (e.g. a punch-hole camera); the background still fills the
                // inset strips so the page colour extends edge to edge. The
                // reader runs immersive, where the system-bars inset is zero,
                // so safeDrawing is what keeps text off the cutout.
                Column(
                    modifier =
                        Modifier
                            .fillMaxSize()
                            .background(statusBgColor)
                            .windowInsetsPadding(WindowInsets.safeDrawing),
                ) {
                    Box(
                        modifier =
                            Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .focusRequester(readerFocusRequester)
                                .focusable()
                                .onPreviewKeyEvent { keyEvent ->
                                    if (keyEvent.type != KeyEventType.KeyDown ||
                                        uiState.showControls ||
                                        uiState.showToc ||
                                        uiState.showSettings
                                    ) {
                                        return@onPreviewKeyEvent false
                                    }
                                    when (keyEvent.key) {
                                        Key.DirectionLeft -> handleHorizontalDirection(isLeft = true)
                                        Key.DirectionRight -> handleHorizontalDirection(isLeft = false)
                                        else -> false
                                    }
                                },
                    ) {
                        if (uiState.isStreamedComic) {
                            ComicPageReader(
                                bookId = uiState.bookId,
                                totalPages = uiState.totalPages,
                                initialPage = uiState.currentPage,
                                readingDirection = uiState.effectiveComicReadingDirection,
                                cbzArchivePath = uiState.cbzArchivePath,
                                cbzEntries = uiState.cbzEntries,
                                comicPageUrlProvider = comicPageUrlProvider,
                                okHttpClientProvider = okHttpClientProvider,
                                onPageChanged = onComicPageChanged,
                                onTurnPageHandlerChanged = { comicTurnPage = it },
                                scrollTargetPage = uiState.comicScrollTargetPage,
                                scrollRequestId = uiState.comicScrollRequestId,
                                onTap = onToggleControls,
                                modifier = Modifier.fillMaxSize(),
                            )
                        } else if (uiState.publication != null) {
                            ReadiumNavigatorHost(
                                format = uiState.format,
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
                                        locator.locations.position,
                                        locator.href.toString(),
                                        locator.locations.progression,
                                    )
                                },
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                    }

                    ReaderStatusBar(
                        chapterTitle = uiState.currentChapterTitle,
                        pageLabel = statusPageLabel,
                        percentage = uiState.currentPercentage,
                        containerColor = statusBgColor,
                        contentColor = statusContentColor,
                    )
                }
            }
        }

        ReaderControlsOverlay(
            visible = uiState.showControls && !uiState.isLoading && uiState.errorMessage == null,
            title = uiState.title,
            chapterTitle = uiState.currentChapterTitle,
            percentage = uiState.currentPercentage,
            pageLabel = statusPageLabel,
            showStatusBar = false,
            onBackClick = onBackClick,
            onTocClick = { onShowTocChange(true) },
            onSettingsClick = { onShowSettingsChange(true) },
            bottomControls = bottomControls,
        )

        if (uiState.showToc) {
            val sheetToc: List<BookTocEntry> =
                if (uiState.isStreamedComic && uiState.totalPages > 0) {
                    val pages = mutableListOf<BookTocEntry>()
                    for (page in 1..uiState.totalPages) {
                        pages +=
                            BookTocEntry(
                                title = stringResource(R.string.reader_page_of, page, uiState.totalPages),
                                href = "page:$page",
                            )
                    }
                    pages
                } else {
                    uiState.toc
                }
            ReaderTocSheet(
                toc = sheetToc,
                onDismiss = { onShowTocChange(false) },
                onSelectEntry = { entry ->
                    onShowTocChange(false)
                    val comicPage =
                        entry.href
                            .removePrefix("page:")
                            .toIntOrNull()
                            ?.takeIf { entry.href.startsWith("page:") }
                    if (uiState.isStreamedComic && comicPage != null) {
                        onComicJumpToPage(comicPage)
                    } else {
                        val url = Url(entry.href)
                        if (url != null) {
                            activeNavigator?.go(Link(href = url), animated = true)
                        }
                    }
                },
            )
        }

        if (uiState.showSettings) {
            ReaderSettingsSheet(
                preferences = uiState.preferences,
                showComicReadingDirection = uiState.isStreamedComic,
                selectedComicReadingDirection = uiState.effectiveComicReadingDirection,
                showFontFamily = !uiState.isStreamedComic && uiState.format != ReaderFormat.PDF,
                onDismiss = { onShowSettingsChange(false) },
                onThemeSelected = onThemeSelected,
                onPageTurnModeSelected = onPageTurnModeSelected,
                onComicReadingDirectionSelected = onComicReadingDirectionSelected,
                onFontFamilySelected = onFontFamilySelected,
                onFontSizePercentSelected = onFontSizePercentSelected,
                onReaderOrientationSelected = onReaderOrientationSelected,
            )
        }
    }
}

@Composable
private fun ReadiumNavigatorHost(
    format: ReaderFormat,
    publication: Publication,
    initialLocator: Locator?,
    preferences: ReaderPreferences,
    onNavigatorReady: (Navigator?) -> Unit,
    onTap: () -> Unit,
    onLocatorChanged: (Locator) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val windowWidthDp =
        with(LocalDensity.current) {
            LocalWindowInfo.current.containerSize.width
                .toDp()
        }
    val twoPageSpread = windowWidthDp >= 600.dp
    val fragmentActivity = context as? FragmentActivity
    val containerId by remember { mutableIntStateOf(View.generateViewId()) }
    var navigatorFragment by remember { mutableStateOf<Fragment?>(null) }

    AndroidView(
        factory = { ctx ->
            FragmentContainerView(ctx).apply {
                id = containerId
            }
        },
        modifier = modifier,
    )

    val systemDark = isSystemInDarkTheme()

    LaunchedEffect(publication, format, fragmentActivity) {
        val activity = fragmentActivity ?: return@LaunchedEffect
        val fm = activity.supportFragmentManager
        val fragment: Fragment =
            when (format) {
                ReaderFormat.PDF -> {
                    val factory =
                        PdfNavigatorFactory(
                            publication = publication,
                            pdfEngineProvider = PdfiumEngineProvider(),
                        ).createFragmentFactory(
                            initialLocator = initialLocator,
                            initialPreferences = preferences.toReadiumPdfPreferences(),
                        )
                    factory.instantiate(
                        activity.classLoader,
                        PdfNavigatorFragment::class.java.name,
                    )
                }

                else -> {
                    val factory =
                        EpubNavigatorFactory(publication).createFragmentFactory(
                            initialLocator = initialLocator,
                            initialPreferences = preferences.toReadiumEpubPreferences(twoPageSpread, systemDark),
                            listener =
                                object : EpubNavigatorFragment.Listener {
                                    override fun onExternalLinkActivated(url: AbsoluteUrl) {
                                        openExternalLink(activity, url)
                                    }
                                },
                        )
                    factory.instantiate(
                        activity.classLoader,
                        EpubNavigatorFragment::class.java.name,
                    )
                }
            }
        fm.commitNow(allowStateLoss = true) {
            replace(containerId, fragment, READIUM_FRAGMENT_TAG)
        }
        navigatorFragment = fragment
    }

    // Announce the navigator and remove the fragment only when the fragment
    // itself changes. Keying this on the page-turn mode disposed the previous
    // effect right after the navigator became available, calling
    // onNavigatorReady(null) so table-of-contents jumps had no target, and
    // removed the attached fragment on a page-turn-mode change.
    DisposableEffect(navigatorFragment) {
        val fragment = navigatorFragment
        onNavigatorReady(fragment as? Navigator)
        onDispose {
            onNavigatorReady(null)
            val fm = fragmentActivity?.supportFragmentManager
            if (fragment != null && fm != null && !fm.isStateSaved && fragment.isAdded) {
                fm.commitNow(allowStateLoss = true) {
                    remove(fragment)
                }
            }
        }
    }

    DisposableEffect(navigatorFragment, preferences.pageTurnMode) {
        val fragment = navigatorFragment
        val listener =
            object : InputListener {
                override fun onTap(event: TapEvent): Boolean {
                    val overflowNav = fragment as? OverflowableNavigator
                    val width = fragment?.view?.width ?: 0
                    if (preferences.pageTurnMode == ReaderPageTurnMode.PAGINATED &&
                        overflowNav != null &&
                        width > 0
                    ) {
                        when {
                            event.point.x < width * 0.25f -> {
                                overflowNav.goBackward(animated = true)
                                return true
                            }
                            event.point.x > width * 0.75f -> {
                                overflowNav.goForward(animated = true)
                                return true
                            }
                        }
                    }
                    onTap()
                    return true
                }
            }
        when (fragment) {
            is EpubNavigatorFragment -> fragment.addInputListener(listener)
            is ImageNavigatorFragment -> fragment.addInputListener(listener)
            is PdfNavigatorFragment<*, *> -> fragment.addInputListener(listener)
        }
        onDispose {
            when (fragment) {
                is EpubNavigatorFragment -> fragment.removeInputListener(listener)
                is ImageNavigatorFragment -> fragment.removeInputListener(listener)
                is PdfNavigatorFragment<*, *> -> fragment.removeInputListener(listener)
            }
        }
    }

    LaunchedEffect(navigatorFragment) {
        val nav = navigatorFragment as? Navigator ?: return@LaunchedEffect
        nav.currentLocator.collect { locator ->
            onLocatorChanged(locator)
        }
    }

    LaunchedEffect(navigatorFragment, preferences, twoPageSpread, systemDark) {
        when (val fragment = navigatorFragment) {
            is EpubNavigatorFragment ->
                fragment.submitPreferences(preferences.toReadiumEpubPreferences(twoPageSpread, systemDark))
            is PdfNavigatorFragment<*, *> -> {
                @Suppress("UNCHECKED_CAST")
                (fragment as? PdfNavigatorFragment<*, PdfiumPreferences>)
                    ?.submitPreferences(preferences.toReadiumPdfPreferences())
            }
        }
    }
}

@Composable
private fun ComicPageReader(
    bookId: String,
    totalPages: Int,
    initialPage: Int,
    readingDirection: ComicReadingDirection,
    cbzArchivePath: String?,
    cbzEntries: List<String>,
    comicPageUrlProvider: (bookId: String, pageNumber: Int) -> String?,
    okHttpClientProvider: () -> OkHttpClient,
    onPageChanged: (Int) -> Unit,
    onTap: () -> Unit,
    modifier: Modifier = Modifier,
    onTurnPageHandlerChanged: (((Int) -> Boolean)?) -> Unit = {},
    scrollTargetPage: Int = 0,
    scrollRequestId: Int = 0,
) {
    val context = LocalContext.current
    val imageLoader =
        remember(context) {
            ImageLoader
                .Builder(context)
                .components {
                    add(OkHttpNetworkFetcherFactory(okHttpClientProvider()))
                    add(CbzPageKeyer())
                    add(CbzPageFetcherFactory())
                }.build()
        }
    DisposableEffect(imageLoader) {
        onDispose { imageLoader.shutdown() }
    }
    val initialIndex = (initialPage - 1).coerceIn(0, (totalPages - 1).coerceAtLeast(0))
    val coroutineScope = rememberCoroutineScope()
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = initialIndex)
    val pagerState =
        rememberPagerState(
            initialPage = initialIndex,
            pageCount = { totalPages },
        )

    DisposableEffect(readingDirection, totalPages, listState, pagerState) {
        if (totalPages <= 0) {
            onTurnPageHandlerChanged(null)
        } else {
            onTurnPageHandlerChanged { delta ->
                if (delta == 0) {
                    false
                } else {
                    if (readingDirection == ComicReadingDirection.VERTICAL) {
                        val target = (listState.firstVisibleItemIndex + delta).coerceIn(0, totalPages - 1)
                        coroutineScope.launch { listState.animateScrollToItem(target) }
                    } else {
                        val target = (pagerState.currentPage + delta).coerceIn(0, totalPages - 1)
                        coroutineScope.launch { pagerState.animateScrollToPage(target) }
                    }
                    true
                }
            }
        }
        onDispose { onTurnPageHandlerChanged(null) }
    }

    if (readingDirection == ComicReadingDirection.VERTICAL) {
        LaunchedEffect(listState, readingDirection, scrollRequestId) {
            val requestedPage = if (scrollRequestId > 0) scrollTargetPage else initialPage
            val targetIndex = (requestedPage - 1).coerceIn(0, (totalPages - 1).coerceAtLeast(0))
            if (listState.firstVisibleItemIndex != targetIndex) {
                listState.scrollToItem(targetIndex)
            }
            snapshotFlow { listState.firstVisibleItemIndex + 1 }
                .distinctUntilChanged()
                .collect { page -> onPageChanged(page) }
        }

        LazyColumn(
            state = listState,
            modifier = modifier.background(Color.Black),
        ) {
            items(totalPages, key = { it }) { index ->
                val pageNumber = index + 1
                val modelData: Any? =
                    if (cbzArchivePath != null && index in cbzEntries.indices) {
                        CbzPageData(cbzArchivePath, cbzEntries[index])
                    } else {
                        comicPageUrlProvider(bookId, pageNumber)
                    }
                val zoomableState =
                    rememberZoomableImageState(
                        rememberZoomableState(zoomSpec = ZoomSpec(maxZoomFactor = 5f)),
                    )
                var pageWidthPx by remember(index) { mutableIntStateOf(0) }

                ZoomableAsyncImage(
                    model =
                        ImageRequest
                            .Builder(context)
                            .data(modelData)
                            .build(),
                    state = zoomableState,
                    imageLoader = imageLoader,
                    contentDescription = stringResource(R.string.reader_page_of, pageNumber, totalPages),
                    contentScale = ContentScale.FillWidth,
                    onDoubleClick = DoubleClickToZoomListener.cycle(maxZoomFactor = 2.5f),
                    onClick = { tapOffset: Offset ->
                        val isUnzoomed = (zoomableState.zoomableState.zoomFraction ?: 0f) <= 0.01f
                        if (isUnzoomed && pageWidthPx > 0 && totalPages > 0) {
                            when {
                                tapOffset.x < pageWidthPx * 0.25f -> {
                                    coroutineScope.launch {
                                        listState.animateScrollToItem(
                                            (listState.firstVisibleItemIndex - 1).coerceAtLeast(0),
                                        )
                                    }
                                }

                                tapOffset.x > pageWidthPx * 0.75f -> {
                                    coroutineScope.launch {
                                        listState.animateScrollToItem(
                                            (listState.firstVisibleItemIndex + 1)
                                                .coerceAtMost(totalPages - 1),
                                        )
                                    }
                                }

                                else -> onTap()
                            }
                        } else {
                            onTap()
                        }
                    },
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .onSizeChanged { pageWidthPx = it.width },
                )
            }
        }
    } else {
        var pagerWidthPx by remember { mutableIntStateOf(0) }
        val isRtl = readingDirection == ComicReadingDirection.RIGHT_TO_LEFT

        LaunchedEffect(pagerState, readingDirection, scrollRequestId) {
            val requestedPage = if (scrollRequestId > 0) scrollTargetPage else initialPage
            val targetIndex = (requestedPage - 1).coerceIn(0, (totalPages - 1).coerceAtLeast(0))
            if (pagerState.currentPage != targetIndex) {
                pagerState.scrollToPage(targetIndex)
            }
            snapshotFlow { pagerState.currentPage + 1 }
                .distinctUntilChanged()
                .collect { page -> onPageChanged(page) }
        }

        HorizontalPager(
            state = pagerState,
            reverseLayout = isRtl,
            modifier =
                modifier
                    .clipToBounds()
                    .background(Color.Black)
                    .onSizeChanged { pagerWidthPx = it.width },
        ) { index ->
            val pageNumber = index + 1
            val modelData: Any? =
                if (cbzArchivePath != null && index in cbzEntries.indices) {
                    CbzPageData(cbzArchivePath, cbzEntries[index])
                } else {
                    comicPageUrlProvider(bookId, pageNumber)
                }
            val zoomableState =
                rememberZoomableImageState(
                    rememberZoomableState(zoomSpec = ZoomSpec(maxZoomFactor = 5f)),
                )

            LaunchedEffect(pagerState.settledPage) {
                if (pagerState.settledPage != index) {
                    zoomableState.zoomableState.resetZoom(animationSpec = SnapSpec())
                }
            }

            ZoomableAsyncImage(
                model =
                    ImageRequest
                        .Builder(context)
                        .data(modelData)
                        .build(),
                state = zoomableState,
                imageLoader = imageLoader,
                contentDescription = stringResource(R.string.reader_page_of, pageNumber, totalPages),
                contentScale = ContentScale.Fit,
                onDoubleClick = DoubleClickToZoomListener.cycle(maxZoomFactor = 2.5f),
                onClick = { tapOffset: Offset ->
                    val isUnzoomed = (zoomableState.zoomableState.zoomFraction ?: 0f) <= 0.01f
                    if (isUnzoomed && pagerWidthPx > 0 && totalPages > 0) {
                        val delta =
                            when {
                                tapOffset.x < pagerWidthPx * 0.25f -> if (isRtl) 1 else -1
                                tapOffset.x > pagerWidthPx * 0.75f -> if (isRtl) -1 else 1
                                else -> 0
                            }
                        if (delta != 0) {
                            coroutineScope.launch {
                                pagerState.animateScrollToPage(
                                    (pagerState.currentPage + delta).coerceIn(0, totalPages - 1),
                                )
                            }
                        } else {
                            onTap()
                        }
                    } else {
                        onTap()
                    }
                },
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

internal fun ReaderPreferences.toReadiumEpubPreferences(
    twoPageSpread: Boolean = false,
    systemDark: Boolean = false,
): EpubPreferences {
    val isPaginated = pageTurnMode == ReaderPageTurnMode.PAGINATED
    return EpubPreferences(
        theme =
            when (theme) {
                ReaderTheme.SYSTEM -> if (systemDark) Theme.DARK else Theme.LIGHT
                ReaderTheme.LIGHT -> Theme.LIGHT
                ReaderTheme.DARK -> Theme.DARK
            },
        fontFamily =
            when (fontFamily) {
                ReaderFontFamily.DEFAULT -> null
                ReaderFontFamily.SANS_SERIF -> ReadiumFontFamily.SANS_SERIF
                ReaderFontFamily.SERIF -> ReadiumFontFamily.SERIF
                ReaderFontFamily.OPEN_DYSLEXIC -> ReadiumFontFamily.OPEN_DYSLEXIC
            },
        fontSize = fontSizePercent / 100.0,
        scroll = !isPaginated,
        columnCount = if (twoPageSpread && isPaginated) ColumnCount.TWO else ColumnCount.ONE,
        spread = if (twoPageSpread && isPaginated) Spread.ALWAYS else Spread.NEVER,
    )
}

internal fun isOpenableExternalUrl(url: String): Boolean {
    val scheme = url.substringBefore("://", "").lowercase()
    return scheme == "http" || scheme == "https"
}

internal fun openExternalLink(
    context: android.content.Context,
    url: AbsoluteUrl,
) {
    val urlString = url.toString()
    if (!isOpenableExternalUrl(urlString)) return
    val intent =
        Intent(Intent.ACTION_VIEW, urlString.toUri()).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    runCatching { context.startActivity(intent) }
}

internal fun ReaderPreferences.toReadiumPdfPreferences(): PdfiumPreferences =
    PdfiumPreferences(
        scrollAxis =
            if (pageTurnMode == ReaderPageTurnMode.SCROLL) {
                Axis.VERTICAL
            } else {
                Axis.HORIZONTAL
            },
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
private fun readerBackgroundColors(uiState: ReaderUiState): Pair<Color, Color> =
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
private fun rememberClockText(context: Context): String {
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

private fun flattenToc(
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
private fun ReaderControlsOverlayPreview() {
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

private const val READIUM_FRAGMENT_TAG = "senjya_readium_navigator"
