package com.hearth.android.feature.settings

import com.hearth.android.core.api.AuthRepository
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
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class LoginViewModelTest {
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
    fun `successful login clears password and sets Success`() =
        runTest {
            val session = UserSession("1", "testuser", "user")
            val vm =
                LoginViewModel(
                    authRepository = FakeAuthRepo { _, _ -> LoginResult.Success(session) },
                    serverConfigStore = InMemoryServerConfigStore(ServerConfig("http://192.168.0.100:8009", true)),
                )
            vm.onUsernameChanged("testuser")
            vm.onPasswordChanged("pass1234")
            vm.onSignInClicked()
            advanceUntilIdle()

            assertFalse(vm.uiState.value.isSigningIn)
            assertEquals("", vm.uiState.value.password)
            assertEquals(LoginResult.Success(session), vm.uiState.value.result)
        }

    @Test
    fun `invalid credentials retains username and sets InvalidCredentials`() =
        runTest {
            val vm =
                LoginViewModel(
                    authRepository = FakeAuthRepo { _, _ -> LoginResult.InvalidCredentials },
                    serverConfigStore = InMemoryServerConfigStore(ServerConfig("http://192.168.0.100:8009", true)),
                )
            vm.onUsernameChanged("testuser")
            vm.onPasswordChanged("badpass")
            vm.onSignInClicked()
            advanceUntilIdle()

            assertEquals("testuser", vm.uiState.value.username)
            assertEquals(LoginResult.InvalidCredentials, vm.uiState.value.result)
        }

    private class FakeAuthRepo(
        private val onLogin: suspend (String, String) -> LoginResult,
    ) : AuthRepository {
        override val authState: StateFlow<AuthState> = MutableStateFlow(AuthState.Unauthenticated)

        override suspend fun restoreSession() = Unit

        override suspend fun login(
            username: String,
            password: String,
        ): LoginResult = onLogin(username, password)

        override suspend fun logout() = Unit
    }
}
