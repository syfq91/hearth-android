package com.senjya.android.feature.settings

import app.cash.turbine.test
import com.senjya.android.core.api.AuthRepository
import com.senjya.android.core.api.InMemoryServerConfigStore
import com.senjya.android.core.api.NoOpServerReconnectCoordinator
import com.senjya.android.core.model.AuthState
import com.senjya.android.core.model.LoginResult
import com.senjya.android.core.model.ServerConfig
import com.senjya.android.core.model.UserSession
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
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class AppSessionViewModelTest {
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
    fun `missing server emits NeedsServer`() =
        runTest {
            val vm =
                AppSessionViewModel(
                    serverConfigStore = InMemoryServerConfigStore(null),
                    authRepository = FakeAuthRepo(AuthState.Unauthenticated),
                    reconnectCoordinator = NoOpServerReconnectCoordinator,
                )
            vm.entryState.test {
                advanceUntilIdle()
                assertEquals(AppEntryState.NeedsServer, expectMostRecentItem())
            }
        }

    @Test
    fun `server configured and authenticated emits Ready`() =
        runTest {
            val user = UserSession("testuser", "user")
            val vm =
                AppSessionViewModel(
                    serverConfigStore = InMemoryServerConfigStore(ServerConfig("http://192.168.0.100:8009", true)),
                    authRepository = FakeAuthRepo(AuthState.Authenticated(user)),
                    reconnectCoordinator = NoOpServerReconnectCoordinator,
                )
            vm.entryState.test {
                advanceUntilIdle()
                assertEquals(AppEntryState.Ready(user), expectMostRecentItem())
            }
        }

    @Test
    fun `session expiry after Ready emits NeedsAuth`() =
        runTest {
            val user = UserSession("testuser", "user")
            val authRepository = FakeAuthRepo(AuthState.Authenticated(user))
            val vm =
                AppSessionViewModel(
                    serverConfigStore = InMemoryServerConfigStore(ServerConfig("http://192.168.0.100:8009", true)),
                    authRepository = authRepository,
                    reconnectCoordinator = NoOpServerReconnectCoordinator,
                )
            vm.entryState.test {
                advanceUntilIdle()
                assertEquals(AppEntryState.Ready(user), expectMostRecentItem())
                authRepository.expireSession()
                advanceUntilIdle()
                assertEquals(AppEntryState.NeedsAuth, expectMostRecentItem())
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

        fun expireSession() {
            state.value = AuthState.Unauthenticated
        }
    }
}
