@file:OptIn(org.readium.r2.shared.ExperimentalReadiumApi::class)

package com.senjya.android.feature.reader

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.view.View
import android.view.WindowManager
import androidx.compose.animation.core.SnapSpec
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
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
