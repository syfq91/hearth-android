package com.hearth.android.tv

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import androidx.tv.material3.darkColorScheme
import com.hearth.android.core.model.ServerConnectionResult
import com.hearth.android.feature.library.LibraryListViewModel
import com.hearth.android.feature.settings.AppEntryState
import com.hearth.android.feature.settings.AppSessionViewModel
import com.hearth.android.feature.settings.LoginViewModel
import com.hearth.android.feature.settings.ServerConnectionViewModel
import com.hearth.android.feature.settings.SettingsViewModel
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class TvMainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                Surface(modifier = Modifier.fillMaxSize()) {
                    val sessionViewModel: AppSessionViewModel = hiltViewModel()
                    val entryState by sessionViewModel.entryState.collectAsStateWithLifecycle()

                    when (entryState) {
                        AppEntryState.Loading -> {
                            Box(
                                modifier = Modifier.fillMaxSize(),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(text = getString(R.string.app_name))
                            }
                        }

                        AppEntryState.NeedsServer -> {
                            val serverVm: ServerConnectionViewModel = hiltViewModel()
                            val uiState by serverVm.uiState.collectAsStateWithLifecycle()
                            LaunchedEffect(uiState.result) {
                                if (uiState.result is ServerConnectionResult.Success) {
                                    sessionViewModel.onServerConnected()
                                }
                            }
                            TvServerConnectionScreen(
                                uiState = uiState,
                                onUrlChanged = serverVm::onUrlChanged,
                                onAllowCleartextChanged = serverVm::onAllowCleartextChanged,
                                onConnectClicked = serverVm::onConnectClicked,
                            )
                        }

                        AppEntryState.NeedsAuth -> {
                            val loginVm: LoginViewModel = hiltViewModel()
                            val uiState by loginVm.uiState.collectAsStateWithLifecycle()
                            TvLoginScreen(
                                uiState = uiState,
                                onUsernameChanged = loginVm::onUsernameChanged,
                                onPasswordChanged = loginVm::onPasswordChanged,
                                onSignInClicked = loginVm::onSignInClicked,
                                onChangeServerClicked = sessionViewModel::onChangeServerRequested,
                            )
                        }

                        is AppEntryState.Ready -> {
                            val settingsVm: SettingsViewModel = hiltViewModel()
                            val settingsState by settingsVm.uiState.collectAsStateWithLifecycle()
                            val libraryVm: LibraryListViewModel = hiltViewModel()
                            val libraryState by libraryVm.uiState.collectAsStateWithLifecycle()
                            TvAppShell(
                                settingsUiState = settingsState,
                                onSignOutClicked = settingsVm::onSignOutClicked,
                                onChangeServerClicked = settingsVm::onChangeServerClicked,
                                libraryListUiState = libraryState,
                                onRetryLibrariesClick = libraryVm::refresh,
                            )
                        }
                    }
                }
            }
        }
    }
}
