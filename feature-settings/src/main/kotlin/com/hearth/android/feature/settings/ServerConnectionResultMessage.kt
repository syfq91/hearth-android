package com.hearth.android.feature.settings

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.hearth.android.core.model.ServerConnectionResult
import com.hearth.android.core.model.UrlValidationError

@Composable
fun ServerConnectionResult.toDisplayMessage(): String =
    when (this) {
        is ServerConnectionResult.Success -> {
            val base =
                stringResource(
                    R.string.server_connected_format,
                    info.baseUrl,
                    info.version,
                )
            if (info.warning != null) "$base\n${info.warning}" else base
        }

        is ServerConnectionResult.InvalidUrl ->
            stringResource(reason.messageResource())

        is ServerConnectionResult.InvalidLocalUrl ->
            stringResource(
                R.string.server_error_local_format,
                stringResource(reason.messageResource()),
            )

        ServerConnectionResult.CleartextNotAllowed ->
            stringResource(R.string.server_error_cleartext_not_allowed)

        is ServerConnectionResult.Unreachable ->
            stringResource(R.string.server_error_unreachable_format, message)

        is ServerConnectionResult.ServerError ->
            stringResource(R.string.server_error_http_format, statusCode, message)
    }

private fun UrlValidationError.messageResource(): Int =
    when (this) {
        UrlValidationError.EMPTY -> R.string.server_error_empty
        UrlValidationError.UNSUPPORTED_SCHEME -> R.string.server_error_unsupported_scheme
        UrlValidationError.INVALID_FORMAT -> R.string.server_error_invalid_format
        UrlValidationError.MISSING_HOST -> R.string.server_error_missing_host
    }
