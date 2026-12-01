package com.hearth.android.feature.settings

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.hearth.android.core.model.LoginResult

@Composable
fun LoginResult.toDisplayMessage(): String? =
    when (this) {
        is LoginResult.Success -> null
        LoginResult.InvalidCredentials -> stringResource(R.string.login_error_invalid_credentials)
        is LoginResult.ValidationError -> stringResource(R.string.login_error_validation)
        is LoginResult.NetworkError -> stringResource(R.string.login_error_network_format, message)
        is LoginResult.ServerError -> stringResource(R.string.login_error_http_format, statusCode, message)
    }
