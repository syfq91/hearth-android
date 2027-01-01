package com.senjya.android.core.player

import android.view.View
import androidx.annotation.OptIn
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.RenderersFactory
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.extractor.ExtractorsFactory
import androidx.media3.extractor.mkv.MatroskaExtractor
import androidx.media3.extractor.text.SubtitleParser
import androidx.media3.ui.SubtitleView
import com.senjya.android.core.api.IoDispatcher
import com.senjya.android.core.api.SenjyaServiceFactory
import com.senjya.android.core.model.FontAttachment
import com.senjya.android.core.model.readBytesBounded
import io.github.peerless2012.ass.media.AssHandler
import io.github.peerless2012.ass.media.extractor.AssMatroskaExtractor
import io.github.peerless2012.ass.media.kt.withAssSupport
import io.github.peerless2012.ass.media.parser.AssSubtitleParserFactory
import io.github.peerless2012.ass.media.type.AssRenderType
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import okhttp3.Request
import java.lang.ref.WeakReference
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

    /**
     * Immediately hides/clears or shows/redraws the attached subtitle overlay.
     * Works around `ass-media` keeping the last rendered frame when disabled
     * and skipping redraws when playback time has not advanced (e.g. paused).
     */
    fun setSubtitlesEnabled(enabled: Boolean) = Unit

    /**
     * Triggers an immediate redraw of the currently active ASS frame if the
     * overlay is visible and not bypassed.
     */
    fun requestRedraw() = Unit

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
@OptIn(UnstableApi::class)
class AssMediaSubtitleController
    @Inject
    constructor(
        private val serviceFactory: SenjyaServiceFactory,
        @IoDispatcher private val ioDispatcher: CoroutineDispatcher,
    ) : AssSubtitleController {
        private var handler: AssHandler? = null
        private var fontSession: AssFontSession? = null

        private var attachedSubtitleView: WeakReference<SubtitleView>? = null
        private var bypassed: Boolean = false
        private var subtitlesEnabled: Boolean = true
        private val loadedFontUrls = mutableSetOf<String>()

        private fun getOrCreateHandler(): AssHandler =
            handler ?: AssHandler(renderType = AssRenderType.OVERLAY_CANVAS).also { assHandler ->
                handler = assHandler
                fontSession =
                    AssFontSession(
                        object : AssFontSession.NativeSink {
                            override fun addFont(
                                name: String,
                                data: ByteArray,
                            ) {
                                assHandler.addFont(name, data)
                            }

                            override fun release() {
                                assHandler.release()
                            }
                        },
                    )
            }

        private fun getOrCreateFontSession(): AssFontSession {
            getOrCreateHandler()
            return checkNotNull(fontSession)
        }

        @OptIn(UnstableApi::class)
        override fun wrapRenderersFactory(base: RenderersFactory): RenderersFactory = base.withAssSupport(getOrCreateHandler())

        @OptIn(UnstableApi::class)
        override fun wrapExtractorsFactory(base: ExtractorsFactory): ExtractorsFactory {
            val assHandler = getOrCreateHandler()
            val session = getOrCreateFontSession()
            val parserFactory = AssSubtitleParserFactory(assHandler)
            val generation = session.currentMediaGeneration()
            return ExtractorsFactory {
                val extractors = base.createExtractors()
                if (!session.isRetired()) {
                    for (index in extractors.indices) {
                        val extractor = extractors[index]
                        if (extractor is MatroskaExtractor && extractor !is AssMatroskaExtractor) {
                            extractors[index] = SafeAssMatroskaExtractor(parserFactory, assHandler, session, generation, 0)
                        }
                    }
                }
                extractors
            }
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
            attachedSubtitleView = WeakReference(subtitleView)
            subtitleView.visibility = if (subtitlesEnabled && !bypassed) View.VISIBLE else View.INVISIBLE
            if (bypassed) return
            subtitleView.withAssSupport(getOrCreateHandler())
        }

        override fun setBypassed(bypassed: Boolean) {
            this.bypassed = bypassed
            attachedSubtitleView?.get()?.let { view ->
                if (bypassed) {
                    view.setCues(emptyList())
                    view.visibility = View.INVISIBLE
                } else {
                    view.visibility = if (subtitlesEnabled) View.VISIBLE else View.INVISIBLE
                }
            }
        }

        override fun setSubtitlesEnabled(enabled: Boolean) {
            subtitlesEnabled = enabled
            val view = attachedSubtitleView?.get()
            if (!enabled) {
                view?.setCues(emptyList())
                view?.visibility = View.INVISIBLE
            } else if (!bypassed) {
                view?.visibility = View.VISIBLE
                requestRedraw()
            }
        }

        override fun requestRedraw() {
            if (!subtitlesEnabled || bypassed) return
            val assHandler = handler ?: return
            assHandler.videoTimeCallback?.invoke(assHandler.videoTime)
            attachedSubtitleView?.get()?.postInvalidate()
        }

        override suspend fun loadFonts(attachments: List<FontAttachment>) {
            if (bypassed || attachments.isEmpty()) return
            val session = getOrCreateFontSession()
            val generation = session.currentMediaGeneration()
            val client = serviceFactory.createAuthenticatedOkHttpClient()
            withContext(ioDispatcher) {
                attachments.forEach { attachment ->
                    if (attachment.url in loadedFontUrls) return@forEach
                    try {
                        val request = Request.Builder().url(attachment.url).build()
                        client.newCall(request).execute().use { response ->
                            if (!response.isSuccessful) return@forEach
                            val bytes = response.body?.byteStream()?.use { it.readBytesBounded(MAX_FONT_BYTES) }
                            if (bytes != null && bytes.isNotEmpty()) {
                                session.addFontIfCurrent(generation, attachment.filename, bytes)
                                loadedFontUrls.add(attachment.url)
                            }
                        }
                    } catch (ce: CancellationException) {
                        throw ce
                    } catch (_: Exception) {
                        // Font loading is best effort; failed or oversized fonts are skipped.
                    }
                }
            }
        }

        private companion object {
            const val MAX_FONT_BYTES = 16L * 1024L * 1024L
        }

        override fun release() {
            val session = fontSession
            if (session != null) {
                session.retire()
            } else {
                handler?.release()
            }
            fontSession = null
            handler = null
            attachedSubtitleView = null
            loadedFontUrls.clear()
            bypassed = false
            subtitlesEnabled = true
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
