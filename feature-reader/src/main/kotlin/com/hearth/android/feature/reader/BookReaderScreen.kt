package com.hearth.android.feature.reader

import android.app.Activity
import android.content.Intent
import android.content.pm.ActivityInfo
import android.net.Uri
import android.view.View
import android.view.WindowManager
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.SnapSpec
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.List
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
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.fragment.app.Fragment
import androidx.fragment.app.FragmentActivity
import androidx.fragment.app.FragmentContainerView
import androidx.fragment.app.commitNow
import coil.ImageLoader
import coil.request.ImageRequest
import com.hearth.android.core.model.BookTocEntry
import com.hearth.android.core.model.ComicReadingDirection
import com.hearth.android.core.model.ReaderFontFamily
import com.hearth.android.core.model.ReaderFormat
import com.hearth.android.core.model.ReaderImageFilterQuality
import com.hearth.android.core.model.ReaderOrientation
import com.hearth.android.core.model.ReaderPageTurnMode
import com.hearth.android.core.model.ReaderPreferences
import com.hearth.android.core.model.ReaderTheme
import com.hearth.android.core.ui.theme.HearthTheme
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import me.saket.telephoto.zoomable.DoubleClickToZoomListener
import me.saket.telephoto.zoomable.ZoomSpec
import me.saket.telephoto.zoomable.coil.ZoomableAsyncImage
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
    onAdjustFontSize: (Int) -> Unit,
    onPageTurnModeSelected: (ReaderPageTurnMode) -> Unit,
    onLocationChanged: (locatorJson: String, percentage: Double, chapterTitle: String?) -> Unit,
    onImageFilterQualitySelected: (ReaderImageFilterQuality) -> Unit = {},
    onComicReadingDirectionSelected: (ComicReadingDirection) -> Unit = {},
    onFontFamilySelected: (ReaderFontFamily) -> Unit = {},
    onComicPageChanged: (Int) -> Unit = {},
    onComicJumpToPage: (Int) -> Unit = {},
    onFontSizePercentSelected: (Int) -> Unit = {},
    onReaderOrientationSelected: (ReaderOrientation) -> Unit = {},
    comicPageUrlProvider: (bookId: String, pageNumber: Int) -> String? = { _, _ -> null },
    okHttpClientProvider: () -> OkHttpClient = { OkHttpClient() },
    modifier: Modifier = Modifier,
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
    val statusChapterTitle =
        if (uiState.isStreamedComic) {
            stringResource(R.string.reader_page_of, uiState.currentPage, uiState.totalPages)
        } else {
            uiState.currentChapterTitle
        }
    val hasActiveContent =
        !uiState.isLoading &&
            uiState.errorMessage == null &&
            (uiState.isStreamedComic || uiState.publication != null)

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
                    Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                        if (uiState.isStreamedComic) {
                            ComicPageReader(
                                bookId = uiState.bookId,
                                totalPages = uiState.totalPages,
                                initialPage = uiState.currentPage,
                                readingDirection = uiState.preferences.comicReadingDirection,
                                cbzArchivePath = uiState.cbzArchivePath,
                                cbzEntries = uiState.cbzEntries,
                                comicPageUrlProvider = comicPageUrlProvider,
                                okHttpClientProvider = okHttpClientProvider,
                                onPageChanged = onComicPageChanged,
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
                                    )
                                },
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                    }

                    ReaderStatusBar(
                        chapterTitle = statusChapterTitle,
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
            chapterTitle = statusChapterTitle,
            percentage = uiState.currentPercentage,
            showStatusBar = false,
            onBackClick = onBackClick,
            onTocClick = { onShowTocChange(true) },
            onSettingsClick = { onShowSettingsChange(true) },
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
                showFontFamily = !uiState.isStreamedComic && uiState.format != ReaderFormat.PDF,
                onDismiss = { onShowSettingsChange(false) },
                onThemeSelected = onThemeSelected,
                onAdjustFontSize = onAdjustFontSize,
                onPageTurnModeSelected = onPageTurnModeSelected,
                onImageFilterQualitySelected = onImageFilterQualitySelected,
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
    val twoPageSpread = LocalConfiguration.current.screenWidthDp >= 600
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
                            initialPreferences = preferences.toReadiumEpubPreferences(twoPageSpread),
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
        onNavigatorReady(fragment as? Navigator)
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
        val nav = navigatorFragment as? Navigator ?: return@LaunchedEffect
        nav.currentLocator.collect { locator ->
            onLocatorChanged(locator)
        }
    }

    LaunchedEffect(navigatorFragment, preferences, twoPageSpread) {
        when (val fragment = navigatorFragment) {
            is EpubNavigatorFragment ->
                fragment.submitPreferences(preferences.toReadiumEpubPreferences(twoPageSpread))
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
    scrollTargetPage: Int = 0,
    scrollRequestId: Int = 0,
) {
    val context = LocalContext.current
    val imageLoader =
        remember(context) {
            ImageLoader
                .Builder(context)
                .okHttpClient { okHttpClientProvider() }
                .components {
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

    if (readingDirection == ComicReadingDirection.VERTICAL) {
        var scale by remember { mutableFloatStateOf(1f) }
        var offset by remember { mutableStateOf(Offset.Zero) }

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

        Box(
            modifier =
                modifier
                    .clipToBounds()
                    .background(Color.Black)
                    .pointerInput(totalPages) {
                        detectTapGestures(
                            onTap = { tapOffset ->
                                if (scale <= 1.01f && size.width > 0 && totalPages > 0) {
                                    when {
                                        tapOffset.x < size.width * 0.25f -> {
                                            coroutineScope.launch {
                                                listState.animateScrollToItem(
                                                    (listState.firstVisibleItemIndex - 1).coerceAtLeast(0),
                                                )
                                            }
                                        }
                                        tapOffset.x > size.width * 0.75f -> {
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
                            onDoubleTap = {
                                if (scale > 1.05f) {
                                    scale = 1f
                                    offset = Offset.Zero
                                } else {
                                    scale = 2.5f
                                }
                            },
                        )
                    }.pointerInput(Unit) {
                        detectComicZoomAndPan(
                            currentScale = { scale },
                            onTransform = { zoom, pan ->
                                val nextScale = (scale * zoom).coerceIn(1f, 5f)
                                scale = nextScale
                                if (nextScale <= 1.01f) {
                                    scale = 1f
                                    offset = Offset.Zero
                                } else {
                                    val maxX = (size.width * (nextScale - 1f)) / 2f
                                    val maxY = (size.height * (nextScale - 1f)) / 2f
                                    offset =
                                        Offset(
                                            x = (offset.x + pan.x).coerceIn(-maxX, maxX),
                                            y = (offset.y + pan.y).coerceIn(-maxY, maxY),
                                        )
                                }
                            },
                        )
                    },
        ) {
            LazyColumn(
                state = listState,
                userScrollEnabled = scale <= 1.01f,
                modifier =
                    Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            scaleX = scale
                            scaleY = scale
                            translationX = offset.x
                            translationY = offset.y
                        },
            ) {
                items(totalPages) { index ->
                    val pageNumber = index + 1
                    val modelData: Any? =
                        if (cbzArchivePath != null && index in cbzEntries.indices) {
                            CbzPageData(cbzArchivePath, cbzEntries[index])
                        } else {
                            comicPageUrlProvider(bookId, pageNumber)
                        }
                    ZoomableAsyncImage(
                        model =
                            ImageRequest
                                .Builder(context)
                                .data(modelData)
                                .crossfade(true)
                                .build(),
                        state = rememberZoomableImageState(),
                        imageLoader = imageLoader,
                        contentDescription = stringResource(R.string.reader_page_of, pageNumber, totalPages),
                        contentScale = ContentScale.FillWidth,
                        gesturesEnabled = false,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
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
                        .crossfade(true)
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

private suspend fun PointerInputScope.detectComicZoomAndPan(
    currentScale: () -> Float,
    onTransform: (zoom: Float, pan: Offset) -> Unit,
) {
    awaitEachGesture {
        awaitFirstDown(requireUnconsumed = false)
        var transforming = false
        do {
            val event = awaitPointerEvent()
            val pressedCount = event.changes.count { it.pressed }
            val zoomedIn = currentScale() > 1.01f
            if (pressedCount >= 2 || (zoomedIn && pressedCount >= 1)) {
                val zoomChange = if (pressedCount >= 2) event.calculateZoom() else 1f
                val panChange = event.calculatePan()
                if (transforming || kotlin.math.abs(1f - zoomChange) > 0.01f || (zoomedIn && panChange != Offset.Zero)) {
                    transforming = true
                    onTransform(zoomChange, panChange)
                    event.changes.forEach { it.consume() }
                }
            }
        } while (event.changes.any { it.pressed })
    }
}

internal fun ReaderPreferences.toReadiumEpubPreferences(twoPageSpread: Boolean = false): EpubPreferences {
    val isPaginated = pageTurnMode == ReaderPageTurnMode.PAGINATED
    return EpubPreferences(
        theme =
            when (theme) {
                ReaderTheme.LIGHT -> Theme.LIGHT
                ReaderTheme.DARK -> Theme.DARK
                ReaderTheme.SEPIA -> Theme.SEPIA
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
        Intent(Intent.ACTION_VIEW, Uri.parse(urlString)).apply {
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
                ReaderTheme.LIGHT -> Color.White to Color(0xFF1E1B18)
                ReaderTheme.DARK -> Color(0xFF121212) to Color(0xFFE6E1E5)
                ReaderTheme.SEPIA -> Color(0xFFFAF4E8) to Color(0xFF3E3022)
            }
        else -> MaterialTheme.colorScheme.background to MaterialTheme.colorScheme.onBackground
    }

@Composable
fun ReaderStatusBar(
    chapterTitle: String?,
    percentage: Double,
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.background,
    contentColor: Color = MaterialTheme.colorScheme.onBackground,
) {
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
                modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 12.dp),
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
    showStatusBar: Boolean = true,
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

            if (showStatusBar) {
                ReaderStatusBar(
                    chapterTitle = chapterTitle,
                    percentage = percentage,
                    modifier = Modifier.align(Alignment.BottomCenter),
                )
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

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ReaderSettingsSheet(
    preferences: ReaderPreferences,
    onDismiss: () -> Unit,
    onThemeSelected: (ReaderTheme) -> Unit,
    onAdjustFontSize: (Int) -> Unit,
    onPageTurnModeSelected: (ReaderPageTurnMode) -> Unit,
    onImageFilterQualitySelected: (ReaderImageFilterQuality) -> Unit = {},
    showComicReadingDirection: Boolean = false,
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
                    onValueChange = { onFontSizePercentSelected(it.roundToInt()) },
                    valueRange = 60f..250f,
                    steps = 37,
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
                    )
                    FilterChip(
                        selected = preferences.pageTurnMode == ReaderPageTurnMode.SCROLL,
                        onClick = { onPageTurnModeSelected(ReaderPageTurnMode.SCROLL) },
                        label = { Text(stringResource(R.string.reader_page_turn_scroll)) },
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
                                selected = preferences.comicReadingDirection == direction,
                                onClick = { onComicReadingDirectionSelected(direction) },
                                label = { Text(label) },
                            )
                        }
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.reader_image_scaling),
                    style = MaterialTheme.typography.labelLarge,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    ReaderImageFilterQuality.entries.forEach { quality ->
                        val label =
                            when (quality) {
                                ReaderImageFilterQuality.LOW -> stringResource(R.string.reader_filter_low)
                                ReaderImageFilterQuality.MEDIUM -> stringResource(R.string.reader_filter_medium)
                                ReaderImageFilterQuality.HIGH -> stringResource(R.string.reader_filter_high)
                                ReaderImageFilterQuality.NONE -> stringResource(R.string.reader_filter_none)
                            }
                        FilterChip(
                            selected = preferences.imageFilterQuality == quality,
                            onClick = { onImageFilterQualitySelected(quality) },
                            label = { Text(label) },
                        )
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

private const val READIUM_FRAGMENT_TAG = "hearth_readium_navigator"
