package com.hearth.android.core.player

import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Before
import org.junit.Test
import java.lang.reflect.Proxy

@OptIn(ExperimentalCoroutinesApi::class)
class HearthPlayerHolderTest {
    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `repeated open and release creates and releases players cleanly`() {
        var createCount = 0
        var releaseCount = 0
        val holder =
            HearthPlayerHolder(
                playerFactory =
                    object : HearthPlayerFactory {
                        override fun create(): Player {
                            createCount++
                            return fakePlayer(onRelease = { releaseCount++ })
                        }
                    },
                mainDispatcher = testDispatcher,
                mediaItemFactory = { MediaItem.EMPTY },
            )

        val first = holder.acquirePlayer()
        assertSame(first, holder.acquirePlayer())

        holder.playUrl("item-1", "Movie 1", "http://example.com/stream.mp4")
        assertEquals("item-1", holder.state.value.itemId)
        holder.seekTo(12_000L)
        assertEquals(12_000L, holder.state.value.positionMs)

        holder.release()
        assertNull(holder.currentPlayerOrNull())
        assertEquals(1, releaseCount)
        assertNull(holder.state.value.itemId)

        val second = holder.acquirePlayer()
        assertNotSame(first, second)
        assertEquals(2, createCount)

        holder.release()
        assertEquals(2, releaseCount)
    }

    private fun fakePlayer(onRelease: () -> Unit): Player =
        Proxy.newProxyInstance(
            Player::class.java.classLoader,
            arrayOf(Player::class.java),
        ) { _, method, _ ->
            when (method.name) {
                "release" -> {
                    onRelease()
                    Unit
                }
                "isPlaying" -> false
                "getDuration" -> 60_000L
                "getCurrentPosition" -> 0L
                "getPlaybackState" -> Player.STATE_READY
                "getPlayWhenReady" -> false
                "hashCode" -> 0
                "equals" -> false
                "toString" -> "FakePlayer"
                else -> Unit
            }
        } as Player
}
