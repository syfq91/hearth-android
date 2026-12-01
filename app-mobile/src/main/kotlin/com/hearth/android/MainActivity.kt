package com.hearth.android

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hearth.android.core.ui.theme.HearthTheme
import com.hearth.android.feature.settings.ServerConnectionScreen
import com.hearth.android.feature.settings.ServerConnectionViewModel
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            HearthTheme {
                Surface(modifier = Modifier.fillMaxSize().safeDrawingPadding()) {
                    val viewModel: ServerConnectionViewModel = hiltViewModel()
                    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
                    ServerConnectionScreen(
                        uiState = uiState,
                        onUrlChanged = viewModel::onUrlChanged,
                        onAllowCleartextChanged = viewModel::onAllowCleartextChanged,
                        onConnectClicked = viewModel::onConnectClicked,
                    )
                }
            }
        }
    }
}
