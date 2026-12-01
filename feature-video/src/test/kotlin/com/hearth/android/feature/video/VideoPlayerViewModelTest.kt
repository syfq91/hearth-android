package com.hearth.android.feature.video

import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import com.hearth.android.core.api.DirectPlayStream
import com.hearth.android.core.api.PlaybackRepository
import com.hearth.android.core.player.HearthPlayerFactory
import com.hearth.android.core.player.HearthPlayerHolder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import java.lang.reflect.Proxy

@OptIn(ExperimentalCoroutinesApi::class)
class VideoPlayerViewModelTest {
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
    fun `openItem resolves stream and releasePlayer clears holder`() =
        runTest {
            val holder =
                HearthPlayerHolder(
                    playerFactory =
                        object : HearthPlayerFactory {
                            override fun create(): Player = fakePlayer()
                        },
                    mainDispatcher = testDispatcher,
                    mediaItemFactory = { MediaItem.EMPTY },
                )
            val repo =
                object : PlaybackRepository {
                    override suspend fun getDirectPlayStream(itemId: String): Result<DirectPlayStream> =
                        Result.success(DirectPlayStream("http://192.168.0.100:8009/api/v1/stream/file-1"))
                }
            val vm = VideoPlayerViewModel(holder, repo)
            vm.openItem("item-1", "Spirited Away")
            advanceUntilIdle()

            assertEquals("item-1", holder.state.value.itemId)
            assertEquals("Spirited Away", holder.state.value.title)

            vm.releasePlayer()
            assertNull(holder.currentPlayerOrNull())
        }

    private fun fakePlayer(): Player =
        Proxy.newProxyInstance(
            Player::class.java.classLoader,
            arrayOf(Player::class.java),
        ) { _, method, _ ->
            when (method.name) {
                "isPlaying" -> false
                "getDuration" -> 0L
                "getCurrentPosition" -> 0L
                "getPlaybackState" -> Player.STATE_IDLE
                "getPlayWhenReady" -> false
                "hashCode" -> 0
                "equals" -> false
                "toString" -> "FakePlayer"
                else -> Unit
            }
        } as Player
}
