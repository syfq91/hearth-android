package com.hearth.android.feature.settings

import app.cash.turbine.test
import com.hearth.android.core.api.AuthRepository
import com.hearth.android.core.api.DownloadNetworkPolicy
import com.hearth.android.core.api.DownloadPreferences
import com.hearth.android.core.api.InMemoryDownloadPreferencesStore
import com.hearth.android.core.api.InMemoryServerConfigStore
import com.hearth.android.core.model.AuthState
import com.hearth.android.core.model.LoginResult
import com.hearth.android.core.model.ServerConfig
import com.hearth.android.core.model.UserSession
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SettingsViewModelTest {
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
    fun `uiState reflects server config and authenticated user`() =
        runTest {
            val serverStore =
                InMemoryServerConfigStore(
                    ServerConfig("http://192.168.0.100:8009", allowCleartext = true, serverVersion = "1.0.0"),
                )
            val authRepo = FakeAuthRepo(AuthState.Authenticated(UserSession("1", "testuser", "user")))
            val vm =
                SettingsViewModel(
                    authRepo,
                    serverStore,
                    downloadNetworkPolicy = FakeDownloadNetworkPolicy(),
                )

            vm.uiState.test {
                // Skip initial empty emission if any, or advance
                advanceUntilIdle()
                val latest = expectMostRecentItem()
                assertEquals("testuser", latest.username)
                assertEquals("user", latest.role)
                assertEquals("http://192.168.0.100:8009", latest.serverUrl)
                assertEquals("1.0.0", latest.serverVersion)
            }
        }

    @Test
    fun `change server logs out and clears server config`() =
        runTest {
            val serverStore =
                InMemoryServerConfigStore(
                    ServerConfig("http://192.168.0.100:8009", allowCleartext = true),
                )
            val authRepo = FakeAuthRepo(AuthState.Authenticated(UserSession("1", "testuser", "user")))
            val vm =
                SettingsViewModel(
                    authRepo,
                    serverStore,
                    downloadNetworkPolicy = FakeDownloadNetworkPolicy(),
                )

            vm.onChangeServerClicked()
            advanceUntilIdle()

            assertEquals(AuthState.Unauthenticated, authRepo.authState.value)
            assertNull(serverStore.get())
        }

    @Test
    fun `autoLandscapeVideo defaults to true and updates on toggle`() =
        runTest {
            val serverStore = InMemoryServerConfigStore()
            val authRepo = FakeAuthRepo(AuthState.Authenticated(UserSession("1", "testuser", "user")))
            val vm =
                SettingsViewModel(
                    authRepo,
                    serverStore,
                    downloadNetworkPolicy = FakeDownloadNetworkPolicy(),
                )

            vm.uiState.test {
                advanceUntilIdle()
                assertTrue(expectMostRecentItem().autoLandscapeVideo)

                vm.onAutoLandscapeVideoChanged(false)
                advanceUntilIdle()
                assertFalse(expectMostRecentItem().autoLandscapeVideo)
            }
        }

    @Test
    fun `wifi only toggle persists preference and reapplies download policy`() =
        runTest {
            val serverStore = InMemoryServerConfigStore()
            val authRepo = FakeAuthRepo(AuthState.Authenticated(UserSession("1", "testuser", "user")))
            val downloadPrefs = InMemoryDownloadPreferencesStore(DownloadPreferences(wifiOnly = true))
            val policy = FakeDownloadNetworkPolicy()
            val vm =
                SettingsViewModel(
                    authRepo,
                    serverStore,
                    downloadPreferencesStore = downloadPrefs,
                    downloadNetworkPolicy = policy,
                )

            vm.onWifiOnlyDownloadsChanged(false)
            advanceUntilIdle()

            assertFalse(downloadPrefs.get().wifiOnly)
            assertEquals(1, policy.reapplyCount)
        }

    private class FakeDownloadNetworkPolicy : DownloadNetworkPolicy {
        var reapplyCount = 0

        override suspend fun reapplyWifiOnlyPolicy() {
            reapplyCount++
        }
    }

    private class FakeAuthRepo(
        initial: AuthState,
    ) : AuthRepository {
        private val state = MutableStateFlow(initial)
        override val authState: StateFlow<AuthState> = state

        override suspend fun restoreSession() = Unit

        override suspend fun login(
            username: String,
            password: String,
            rememberMe: Boolean,
        ): LoginResult = LoginResult.InvalidCredentials

        override suspend fun logout() {
            state.value = AuthState.Unauthenticated
        }
    }
}
