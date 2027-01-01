package com.senjya.android.core.player

import com.senjya.android.core.api.IoDispatcher
import com.senjya.android.core.api.PlaybackRepository
import com.senjya.android.core.model.PlaybackProgressState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

data class FinalPlaybackPosition(
    val itemId: String,
    val positionMs: Long,
    val durationMs: Long?,
    val state: PlaybackProgressState = PlaybackProgressState.STOPPED,
    val eventTimeMs: Long = System.currentTimeMillis(),
)

/**
 * Application-owned coalescing queue for final playback positions.
 * Submissions never block the UI thread; updates for the same item collapse
 * to the latest snapshot, and failed/cancelled writes are re-queued up to
 * [maxRetries] times instead of being dropped silently.
 */
@Singleton
class FinalPlaybackPositionWriter(
    scope: CoroutineScope,
    private val write: suspend (FinalPlaybackPosition) -> Boolean,
    private val retryDelayMs: Long = DEFAULT_RETRY_DELAY_MS,
    private val maxRetries: Int = DEFAULT_MAX_RETRIES,
) {
    @Inject
    constructor(
        playbackRepository: PlaybackRepository,
        @IoDispatcher ioDispatcher: CoroutineDispatcher,
    ) : this(
        scope = CoroutineScope(SupervisorJob() + ioDispatcher),
        write = { snapshot ->
            playbackRepository
                .reportProgress(
                    itemId = snapshot.itemId,
                    positionMs = snapshot.positionMs,
                    durationMs = snapshot.durationMs,
                    state = snapshot.state,
                ).isSuccess
        },
    )

    private val lock = Any()
    private val pending = linkedMapOf<String, PendingEntry>()
    private val wakeUp = Channel<Unit>(Channel.CONFLATED)

    private data class PendingEntry(
        val position: FinalPlaybackPosition,
        val attempts: Int = 0,
    )

    init {
        scope.launch {
            for (ignored in wakeUp) {
                while (true) {
                    val batch =
                        synchronized(lock) {
                            if (pending.isEmpty()) {
                                emptyList()
                            } else {
                                pending.values.toList().also { pending.clear() }
                            }
                        }
                    if (batch.isEmpty()) break
                    var shouldRetry = false
                    for (entry in batch) {
                        val succeeded =
                            try {
                                write(entry.position)
                            } catch (ce: CancellationException) {
                                requeue(entry)
                                throw ce
                            } catch (_: Throwable) {
                                false
                            }
                        if (!succeeded && entry.attempts < maxRetries) {
                            requeue(entry.copy(attempts = entry.attempts + 1))
                            shouldRetry = true
                        }
                    }
                    if (shouldRetry && retryDelayMs > 0L) {
                        delay(retryDelayMs)
                    }
                }
            }
        }
    }

    fun submit(position: FinalPlaybackPosition) {
        synchronized(lock) {
            val existing = pending[position.itemId]
            if (existing == null || position.eventTimeMs >= existing.position.eventTimeMs) {
                pending[position.itemId] = PendingEntry(position = position, attempts = 0)
            }
        }
        wakeUp.trySend(Unit)
    }

    private fun requeue(entry: PendingEntry) {
        synchronized(lock) {
            val existing = pending[entry.position.itemId]
            if (existing == null || entry.position.eventTimeMs > existing.position.eventTimeMs) {
                pending[entry.position.itemId] = entry
            }
        }
    }

    companion object {
        const val DEFAULT_RETRY_DELAY_MS = 2_000L
        const val DEFAULT_MAX_RETRIES = 3
    }
}
