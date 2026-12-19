package com.hearth.android.feature.settings

import com.hearth.android.core.api.InMemoryServerConfigStore
import com.hearth.android.core.api.ServerConnectionRepository
import com.hearth.android.core.model.ServerConnectionResult
import com.hearth.android.core.model.ServerInfo
import com.hearth.android.core.model.UrlValidationError
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ServerConnectionViewModelTest {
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
    fun `valid connection updates state with Success`() =
        runTest {
            val expected =
                ServerConnectionResult.Success(
                    ServerInfo("http://192.168.0.100:8009", "1.0.0", "1"),
                )
            val vm =
                ServerConnectionViewModel(
                    serverConnectionRepository = FakeRepo { _, _ -> expected },
                    serverConfigStore = InMemoryServerConfigStore(),
                )
            vm.onUrlChanged("http://192.168.0.100:8009")
            vm.onAllowCleartextChanged(true)
            vm.onConnectClicked()
            advanceUntilIdle()

            assertFalse(vm.uiState.value.isConnecting)
            assertEquals(expected, vm.uiState.value.result)
        }

    @Test
    fun `invalid url shows InvalidUrl result`() =
        runTest {
            val expected = ServerConnectionResult.InvalidUrl(UrlValidationError.EMPTY)
            val vm =
                ServerConnectionViewModel(
                    serverConnectionRepository = FakeRepo { _, _ -> expected },
                    serverConfigStore = InMemoryServerConfigStore(),
                )
            vm.onConnectClicked()
            advanceUntilIdle()

            assertEquals(expected, vm.uiState.value.result)
        }

    @Test
    fun `unreachable url shows Unreachable result`() =
        runTest {
            val expected = ServerConnectionResult.Unreachable("Connection refused")
            val vm =
                ServerConnectionViewModel(
                    serverConnectionRepository = FakeRepo { _, _ -> expected },
                    serverConfigStore = InMemoryServerConfigStore(),
                )
            vm.onUrlChanged("https://unreachable.local")
            vm.onConnectClicked()
            advanceUntilIdle()

            assertEquals(expected, vm.uiState.value.result)
        }

    @Test
    fun `local ip auto-toggles allowCleartext unless manually overridden or explicit https`() =
        runTest {
            val vm =
                ServerConnectionViewModel(
                    serverConnectionRepository = FakeRepo { _, _ -> ServerConnectionResult.CleartextNotAllowed },
                    serverConfigStore = InMemoryServerConfigStore(),
                )

            vm.onUrlChanged("192.168.0.100:8009")
            assertTrue(vm.uiState.value.allowCleartext)

            vm.onUrlChanged("hearth.example.com")
            assertFalse(vm.uiState.value.allowCleartext)

            vm.onUrlChanged("http://10.0.0.5:8000")
            assertTrue(vm.uiState.value.allowCleartext)

            vm.onUrlChanged("https://192.168.0.100:8443")
            assertFalse(vm.uiState.value.allowCleartext)

            vm.onUrlChanged("192.168.0.100:8009")
            assertTrue(vm.uiState.value.allowCleartext)

            vm.onAllowCleartextChanged(false)
            vm.onUrlChanged("192.168.0.101:8009")
            assertFalse(vm.uiState.value.allowCleartext)
        }

    private class FakeRepo(
        private val block: suspend (String, Boolean) -> ServerConnectionResult,
    ) : ServerConnectionRepository {
        override suspend fun connect(
            rawUrl: String,
            allowCleartext: Boolean,
        ): ServerConnectionResult = block(rawUrl, allowCleartext)
    }
}
