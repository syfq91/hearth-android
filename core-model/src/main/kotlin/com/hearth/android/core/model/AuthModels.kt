package com.hearth.android.core.model

import kotlinx.serialization.Serializable

/**
 * OAuth-style bearer and rotating refresh tokens stored in encrypted storage.
 */
data class AuthTokens(
    val accessToken: String,
    val refreshToken: String,
    val expiresAtEpochMs: Long,
    // False keeps tokens in memory only for the current session; true persists
    // them across app restarts so the session can be restored.
    val persistent: Boolean = true,
)

/**
 * Authenticated Hearth user profile summary.
 */
@Serializable
data class UserSession(
    val userId: String,
    val username: String,
    val role: String,
)

/**
 * Current authentication state of the application.
 */
sealed interface AuthState {
    data object Loading : AuthState

    data object Unauthenticated : AuthState

    data class Authenticated(
        val user: UserSession,
    ) : AuthState
}

/**
 * Outcome of a username/password sign-in attempt.
 */
sealed interface LoginResult {
    data class Success(
        val user: UserSession,
    ) : LoginResult

    data object InvalidCredentials : LoginResult

    data class ValidationError(
        val message: String,
    ) : LoginResult

    data class NetworkError(
        val message: String,
    ) : LoginResult

    data class ServerError(
        val statusCode: Int,
        val message: String,
    ) : LoginResult
}
