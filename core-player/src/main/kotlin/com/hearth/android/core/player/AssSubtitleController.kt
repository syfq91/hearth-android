package com.hearth.android.core.player

import androidx.annotation.OptIn
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.RenderersFactory
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.extractor.ExtractorsFactory
import androidx.media3.extractor.text.SubtitleParser
import androidx.media3.ui.SubtitleView
import com.hearth.android.core.api.HearthServiceFactory
import com.hearth.android.core.model.FontAttachment
import io.github.peerless2012.ass.media.AssHandler
import io.github.peerless2012.ass.media.kt.withAssMkvSupport
import io.github.peerless2012.ass.media.kt.withAssSupport
import io.github.peerless2012.ass.media.parser.AssSubtitleParserFactory
import io.github.peerless2012.ass.media.type.AssRenderType
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Request
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Abstraction over ASS/SSA subtitle rendering so the underlying library (`ass-media`)
 * can be swapped or bypassed (e.g. during server-side burn-in or unit tests).
 */
interface AssSubtitleController {
    @OptIn(UnstableApi::class)
    fun wrapRenderersFactory(base: RenderersFactory): RenderersFactory

    @OptIn(UnstableApi::class)
    fun wrapExtractorsFactory(base: ExtractorsFactory): ExtractorsFactory

    /** Parser factory for external `text/x-ssa` subtitle configurations, if any. */
    @OptIn(UnstableApi::class)
    fun subtitleParserFactory(): SubtitleParser.Factory?

    fun attachToPlayer(player: Player)

    @OptIn(UnstableApi::class)
    fun attachToSubtitleView(subtitleView: SubtitleView)

    fun setBypassed(bypassed: Boolean)

    suspend fun loadFonts(attachments: List<FontAttachment>)

    fun release()
}

class NoOpAssSubtitleController : AssSubtitleController {
    @OptIn(UnstableApi::class)
    override fun wrapRenderersFactory(base: RenderersFactory): RenderersFactory = base

    @OptIn(UnstableApi::class)
    override fun wrapExtractorsFactory(base: ExtractorsFactory): ExtractorsFactory = base

    @OptIn(UnstableApi::class)
    override fun subtitleParserFactory(): SubtitleParser.Factory? = null

    override fun attachToPlayer(player: Player) = Unit

    @OptIn(UnstableApi::class)
    override fun attachToSubtitleView(subtitleView: SubtitleView) = Unit

    override fun setBypassed(bypassed: Boolean) = Unit

    override suspend fun loadFonts(attachments: List<FontAttachment>) = Unit

    override fun release() = Unit
}

@Singleton
class AssMediaSubtitleController(
    private val serviceFactory: HearthServiceFactory,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) : AssSubtitleController {
    @Inject
    constructor(
        serviceFactory: HearthServiceFactory,
    ) : this(
        serviceFactory = serviceFactory,
        ioDispatcher = Dispatchers.IO,
    )

    private var handler: AssHandler? = null
    private var bypassed: Boolean = false
    private val loadedFontUrls = mutableSetOf<String>()

    private fun getOrCreateHandler(): AssHandler {
        return handler ?: AssHandler(renderType = AssRenderType.OVERLAY_CANVAS).also { handler = it }
    }

    @OptIn(UnstableApi::class)
    override fun wrapRenderersFactory(base: RenderersFactory): RenderersFactory {
        return base.withAssSupport(getOrCreateHandler())
    }

    @OptIn(UnstableApi::class)
    override fun wrapExtractorsFactory(base: ExtractorsFactory): ExtractorsFactory {
        val assHandler = getOrCreateHandler()
        return base.withAssMkvSupport(AssSubtitleParserFactory(assHandler), assHandler)
    }

    @OptIn(UnstableApi::class)
    override fun subtitleParserFactory(): SubtitleParser.Factory = AssSubtitleParserFactory(getOrCreateHandler())

    override fun attachToPlayer(player: Player) {
        if (player is ExoPlayer) {
            getOrCreateHandler().init(player)
        }
    }

    @OptIn(UnstableApi::class)
    override fun attachToSubtitleView(subtitleView: SubtitleView) {
        if (bypassed) return
        subtitleView.withAssSupport(getOrCreateHandler())
    }

    override fun setBypassed(bypassed: Boolean) {
        this.bypassed = bypassed
    }

    override suspend fun loadFonts(attachments: List<FontAttachment>) {
        if (bypassed || attachments.isEmpty()) return
        val assHandler = getOrCreateHandler()
        val client = serviceFactory.createAuthenticatedOkHttpClient()
        withContext(ioDispatcher) {
            attachments.forEach { attachment ->
                if (!loadedFontUrls.add(attachment.url)) return@forEach
                runCatching {
                    val request = Request.Builder().url(attachment.url).build()
                    client.newCall(request).execute().use { response ->
                        if (response.isSuccessful) {
                            val bytes = response.body?.bytes()
                            if (bytes != null && bytes.isNotEmpty()) {
                                assHandler.addFont(attachment.filename, bytes)
                            }
                        }
                    }
                }
            }
        }
    }

    override fun release() {
        handler?.release()
        handler = null
        loadedFontUrls.clear()
        bypassed = false
    }
}

@OptIn(UnstableApi::class)
internal fun buildMediaSourceFactoryWithAss(
    dataSourceFactory: androidx.media3.datasource.DataSource.Factory,
    extractorsFactory: ExtractorsFactory,
    assSubtitleController: AssSubtitleController,
): DefaultMediaSourceFactory {
    val extractors = assSubtitleController.wrapExtractorsFactory(extractorsFactory)
    val parserFactory = assSubtitleController.subtitleParserFactory()
    // External TEXT_SSA subtitle configurations are only routed to the ASS
    // parser when the media source factory is given the parser factory;
    // without it they fall back to the default (unstyled) SSA parser.
    return if (parserFactory != null) {
        DefaultMediaSourceFactory(dataSourceFactory, extractors, parserFactory)
    } else {
        DefaultMediaSourceFactory(dataSourceFactory, extractors)
    }
}
