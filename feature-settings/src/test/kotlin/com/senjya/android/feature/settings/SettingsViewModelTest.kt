package com.senjya.android.feature.settings

import app.cash.turbine.test
import com.senjya.android.core.api.AppThemeMode
import com.senjya.android.core.api.AppUpdateInfo
import com.senjya.android.core.api.AppUpdateRepository
import com.senjya.android.core.api.AppUpdateStatus
import com.senjya.android.core.api.AppUpdateVariant
import com.senjya.android.core.api.AuthRepository
import com.senjya.android.core.api.DownloadNetworkPolicy
import com.senjya.android.core.api.DownloadPreferences
import com.senjya.android.core.api.DownloadPreferencesStore
import com.senjya.android.core.api.InMemoryDownloadPreferencesStore
import com.senjya.android.core.api.InMemoryPlaybackPreferencesStore
import com.senjya.android.core.api.InMemoryServerConfigStore
import com.senjya.android.core.api.InMemoryThemePreferencesStore
import com.senjya.android.core.api.InMemoryUpdatePreferencesStore
import com.senjya.android.core.api.NoOpAppUpdateRepository
import com.senjya.android.core.api.NoOpServerConnectionRepository
import com.senjya.android.core.api.NoOpSmartDownloadsPolicy
import com.senjya.android.core.api.NoOpUserPreferencesRepository
import com.senjya.android.core.api.PlaybackPreferencesStore
import com.senjya.android.core.api.ServerConfigStore
import com.senjya.android.core.api.ServerConnectionRepository
import com.senjya.android.core.api.SmartDownloadsPolicy
import com.senjya.android.core.api.TestUiStrings
import com.senjya.android.core.api.ThemePreferencesStore
import com.senjya.android.core.api.UpdatePreferences
import com.senjya.android.core.api.UpdatePreferencesStore
import com.senjya.android.core.api.UserPreferencesRepository
import com.senjya.android.core.model.AuthState
import com.senjya.android.core.model.LoginResult
import com.senjya.android.core.model.ServerConfig
import com.senjya.android.core.model.ServerConnectionResult
import com.senjya.android.core.model.ServerInfo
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
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File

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
                    ServerConfig(
                        "http://192.168.0.100:8009",
                        allowCleartext = true,
                        localBaseUrl = "http://192.168.0.101:8009",
                        serverVersion = "1.0.0",
                    ),
                )
            val authRepo = FakeAuthRepo(AuthState.Authenticated(UserSession("testuser", "user")))
            val vm =
                settingsViewModel(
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
                assertEquals("http://192.168.0.101:8009", latest.localServerUrl)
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
            val authRepo = FakeAuthRepo(AuthState.Authenticated(UserSession("testuser", "user")))
            val vm =
                settingsViewModel(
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
            val authRepo = FakeAuthRepo(AuthState.Authenticated(UserSession("testuser", "user")))
            val vm =
                settingsViewModel(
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
            val authRepo = FakeAuthRepo(AuthState.Authenticated(UserSession("testuser", "user")))
            val downloadPrefs = InMemoryDownloadPreferencesStore(DownloadPreferences(wifiOnly = true))
            val policy = FakeDownloadNetworkPolicy()
            val vm =
                settingsViewModel(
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

    @Test
    fun `smart downloads toggle persists preference and reapplies smart policy`() =
        runTest {
            val serverStore = InMemoryServerConfigStore()
            val authRepo = FakeAuthRepo(AuthState.Authenticated(UserSession("testuser", "user")))
            val downloadPrefs = InMemoryDownloadPreferencesStore(DownloadPreferences(smartDownloadsEnabled = false))
            val smartPolicy = FakeSmartDownloadsPolicy()
            val vm =
                settingsViewModel(
                    authRepo,
                    serverStore,
                    downloadPreferencesStore = downloadPrefs,
                    downloadNetworkPolicy = FakeDownloadNetworkPolicy(),
                    smartDownloadsPolicy = smartPolicy,
                )

            vm.onSmartDownloadsEnabledChanged(true)
            advanceUntilIdle()

            assertTrue(downloadPrefs.get().smartDownloadsEnabled)
            assertEquals(1, smartPolicy.reapplyCount)
        }

    @Test
    fun `smart download limits update via store and reapply policy`() =
        runTest {
            val serverStore = InMemoryServerConfigStore()
            val authRepo = FakeAuthRepo(AuthState.Authenticated(UserSession("testuser", "user")))
            val downloadPrefs = InMemoryDownloadPreferencesStore(DownloadPreferences(smartDownloadsEnabled = true))
            val smartPolicy = FakeSmartDownloadsPolicy()
            val vm =
                settingsViewModel(
                    authRepo,
                    serverStore,
                    downloadPreferencesStore = downloadPrefs,
                    smartDownloadsPolicy = smartPolicy,
                )

            vm.onSmartDownloadEpisodesPerShowChanged(4)
            vm.onSmartDownloadMaxShowsChanged(6)
            vm.onSmartDownloadMaxMoviesChanged(3)
            advanceUntilIdle()

            val saved = downloadPrefs.get()
            assertEquals(4, saved.smartDownloadEpisodesPerShow)
            assertEquals(6, saved.smartDownloadMaxShows)
            assertEquals(3, saved.smartDownloadMaxMovies)
            assertEquals(3, smartPolicy.reapplyCount)
        }

    @Test
    fun `daily update toggle and manual check download flow update state`() =
        runTest {
            val updatePrefs = InMemoryUpdatePreferencesStore()
            val updateInfo =
                AppUpdateInfo(
                    versionName = "0.2.0",
                    releaseNotes = "Fixes",
                    assetName = "senjya-mobile-0.2.0-universal.apk",
                    downloadUrl = "https://github.com/syfq91/senjya-android/releases/download/v0.2.0/senjya-mobile-0.2.0-universal.apk",
                    sizeBytes = 1024L,
                    checksumUrl = null,
                    htmlUrl = null,
                )
            val fakeUpdateRepo =
                object : AppUpdateRepository {
                    override suspend fun checkForUpdate(
                        currentVersion: String,
                        variant: AppUpdateVariant,
                        supportedAbis: List<String>,
                    ): Result<AppUpdateInfo?> = Result.success(updateInfo)

                    override suspend fun downloadUpdate(
                        info: AppUpdateInfo,
                        targetDir: File,
                        onProgress: (Float?) -> Unit,
                    ): Result<File> {
                        onProgress(0.5f)
                        return Result.success(File(targetDir, info.assetName))
                    }
                }
            val vm =
                settingsViewModel(
                    FakeAuthRepo(AuthState.Authenticated(UserSession("testuser", "user"))),
                    InMemoryServerConfigStore(),
                    downloadNetworkPolicy = FakeDownloadNetworkPolicy(),
                    updatePreferencesStore = updatePrefs,
                    appUpdateRepository = fakeUpdateRepo,
                )

            vm.uiState.test {
                advanceUntilIdle()
                assertFalse(expectMostRecentItem().autoCheckUpdatesDaily)

                vm.onAutoCheckUpdatesDailyChanged(true)
                advanceUntilIdle()
                assertTrue(expectMostRecentItem().autoCheckUpdatesDaily)

                vm.onCheckForUpdateClicked("0.1.0", AppUpdateVariant.MOBILE, listOf("arm64-v8a"))
                advanceUntilIdle()
                val available = expectMostRecentItem().updateStatus
                assertTrue(available is AppUpdateStatus.Available)
                assertEquals("0.2.0", updatePrefs.get().latestAvailableVersion)

                vm.onDownloadUpdateClicked(File("/tmp/senjya-updates-test"))
                advanceUntilIdle()
                val ready = expectMostRecentItem().updateStatus
                assertTrue(ready is AppUpdateStatus.ReadyToInstall)
            }
        }

    @Test
    fun `auto check on app start opens update dialog and dismiss hides it`() =
        runTest {
            val updateInfo =
                AppUpdateInfo(
                    versionName = "0.2.0",
                    releaseNotes = "Fixes",
                    assetName = "senjya-mobile-0.2.0-universal.apk",
                    downloadUrl = "https://github.com/syfq91/senjya-android/releases/download/v0.2.0/senjya-mobile-0.2.0-universal.apk",
                    sizeBytes = 1024L,
                    checksumUrl = null,
                    htmlUrl = null,
                )
            val updatePrefs = InMemoryUpdatePreferencesStore(UpdatePreferences(autoCheckDaily = true))
            val fakeUpdateRepo =
                object : AppUpdateRepository {
                    override suspend fun checkForUpdate(
                        currentVersion: String,
                        variant: AppUpdateVariant,
                        supportedAbis: List<String>,
                    ): Result<AppUpdateInfo?> = Result.success(updateInfo)

                    override suspend fun downloadUpdate(
                        info: AppUpdateInfo,
                        targetDir: File,
                        onProgress: (Float?) -> Unit,
                    ): Result<File> = Result.success(File(targetDir, info.assetName))
                }
            val vm =
                settingsViewModel(
                    FakeAuthRepo(AuthState.Authenticated(UserSession("testuser", "user"))),
                    InMemoryServerConfigStore(),
                    downloadNetworkPolicy = FakeDownloadNetworkPolicy(),
                    updatePreferencesStore = updatePrefs,
                    appUpdateRepository = fakeUpdateRepo,
                )

            vm.uiState.test {
                advanceUntilIdle()
                vm.onAppStartedCheckForUpdate("0.1.0", AppUpdateVariant.MOBILE, listOf("arm64-v8a"))
                advanceUntilIdle()
                assertTrue(expectMostRecentItem().showUpdateDialog)

                vm.onDismissUpdateDialog()
                advanceUntilIdle()
                assertFalse(expectMostRecentItem().showUpdateDialog)
            }
        }

    @Test
    fun `auto check opens dialog when cached latest version is newer even if recently checked`() =
        runTest {
            val updateInfo =
                AppUpdateInfo(
                    versionName = "0.2.0",
                    releaseNotes = "Fixes",
                    assetName = "senjya-mobile-0.2.0-universal.apk",
                    downloadUrl = "https://github.com/syfq91/senjya-android/releases/download/v0.2.0/senjya-mobile-0.2.0-universal.apk",
                    sizeBytes = 1024L,
                    checksumUrl = null,
                    htmlUrl = null,
                )
            val nowMs = 1_000_000L
            val updatePrefs =
                InMemoryUpdatePreferencesStore(
                    UpdatePreferences(
                        autoCheckDaily = true,
                        lastCheckedAtMs = nowMs - 60_000L,
                        latestAvailableVersion = "0.2.0",
                    ),
                )
            val fakeUpdateRepo =
                object : AppUpdateRepository {
                    override suspend fun checkForUpdate(
                        currentVersion: String,
                        variant: AppUpdateVariant,
                        supportedAbis: List<String>,
                    ): Result<AppUpdateInfo?> = Result.success(updateInfo)

                    override suspend fun downloadUpdate(
                        info: AppUpdateInfo,
                        targetDir: File,
                        onProgress: (Float?) -> Unit,
                    ): Result<File> = Result.success(File(targetDir, info.assetName))
                }
            val vm =
                settingsViewModel(
                    FakeAuthRepo(AuthState.Authenticated(UserSession("testuser", "user"))),
                    InMemoryServerConfigStore(),
                    downloadNetworkPolicy = FakeDownloadNetworkPolicy(),
                    updatePreferencesStore = updatePrefs,
                    appUpdateRepository = fakeUpdateRepo,
                )

            vm.uiState.test {
                advanceUntilIdle()
                vm.onAppStartedCheckForUpdate("0.1.0", AppUpdateVariant.MOBILE, listOf("arm64-v8a"), nowMs = nowMs)
                advanceUntilIdle()
                assertTrue(expectMostRecentItem().showUpdateDialog)
            }
        }

    @Test
    fun `background worker saving newer version opens update dialog while app is running`() =
        runTest {
            val updateInfo =
                AppUpdateInfo(
                    versionName = "0.2.0",
                    releaseNotes = "Fixes",
                    assetName = "senjya-mobile-0.2.0-universal.apk",
                    downloadUrl = "https://github.com/syfq91/senjya-android/releases/download/v0.2.0/senjya-mobile-0.2.0-universal.apk",
                    sizeBytes = 1024L,
                    checksumUrl = null,
                    htmlUrl = null,
                )
            val nowMs = 1_000_000L
            val updatePrefs =
                InMemoryUpdatePreferencesStore(
                    UpdatePreferences(
                        autoCheckDaily = true,
                        lastCheckedAtMs = nowMs,
                        latestAvailableVersion = null,
                    ),
                )
            val fakeUpdateRepo =
                object : AppUpdateRepository {
                    override suspend fun checkForUpdate(
                        currentVersion: String,
                        variant: AppUpdateVariant,
                        supportedAbis: List<String>,
                    ): Result<AppUpdateInfo?> = Result.success(updateInfo)

                    override suspend fun downloadUpdate(
                        info: AppUpdateInfo,
                        targetDir: File,
                        onProgress: (Float?) -> Unit,
                    ): Result<File> = Result.success(File(targetDir, info.assetName))
                }
            val vm =
                settingsViewModel(
                    FakeAuthRepo(AuthState.Authenticated(UserSession("testuser", "user"))),
                    InMemoryServerConfigStore(),
                    downloadNetworkPolicy = FakeDownloadNetworkPolicy(),
                    updatePreferencesStore = updatePrefs,
                    appUpdateRepository = fakeUpdateRepo,
                )

            vm.uiState.test {
                advanceUntilIdle()
                vm.onAppStartedCheckForUpdate("0.1.0", AppUpdateVariant.MOBILE, listOf("arm64-v8a"), nowMs = nowMs)
                advanceUntilIdle()
                assertFalse(expectMostRecentItem().showUpdateDialog)

                updatePrefs.setLastCheckResult(checkedAtMs = nowMs + 1_000L, latestAvailableVersion = "0.2.0")
                advanceUntilIdle()
                assertTrue(expectMostRecentItem().showUpdateDialog)
            }
        }

    @Test
    fun `edit server updates config without signing out and reports errors`() =
        runTest {
            val serverStore =
                InMemoryServerConfigStore(
                    ServerConfig("https://senjya.example.com", allowCleartext = false),
                )
            val authState = AuthState.Authenticated(UserSession("testuser", "user"))
            val authRepo = FakeAuthRepo(authState)
            var nextResult: ServerConnectionResult =
                ServerConnectionResult.Unreachable("timeout")
            val fakeConnRepo =
                object : ServerConnectionRepository {
                    override suspend fun connect(
                        rawUrl: String,
                        allowCleartext: Boolean,
                        localRawUrl: String?,
                    ): ServerConnectionResult {
                        if (nextResult is ServerConnectionResult.Success) {
                            serverStore.save(
                                ServerConfig(
                                    baseUrl = rawUrl,
                                    allowCleartext = allowCleartext,
                                    localBaseUrl = localRawUrl,
                                    serverVersion = "1.0.0",
                                ),
                            )
                        }
                        return nextResult
                    }
                }
            val vm =
                settingsViewModel(
                    authRepo,
                    serverStore,
                    downloadNetworkPolicy = FakeDownloadNetworkPolicy(),
                    serverConnectionRepository = fakeConnRepo,
                )

            vm.uiState.test {
                advanceUntilIdle()
                vm.onEditServerClicked()
                advanceUntilIdle()
                val editing = expectMostRecentItem().serverEdit
                assertTrue(editing.isEditing)
                assertEquals("https://senjya.example.com", editing.serverUrlInput)

                vm.onEditLocalUrlChanged("http://192.168.0.100:8009")
                vm.onEditAllowCleartextChanged(true)
                vm.onSaveServerClicked()
                advanceUntilIdle()
                val failed = expectMostRecentItem().serverEdit
                assertTrue(failed.isEditing)
                assertTrue(failed.error is ServerConnectionResult.Unreachable)

                nextResult =
                    ServerConnectionResult.Success(
                        ServerInfo("https://senjya.example.com", "1.0.0", "1"),
                    )
                vm.onSaveServerClicked()
                advanceUntilIdle()
                val saved = expectMostRecentItem()
                assertFalse(saved.serverEdit.isEditing)
                assertEquals("http://192.168.0.100:8009", saved.localServerUrl)
                assertEquals(authState, authRepo.authState.value)
            }
        }

    @Test
    fun `themeMode defaults to SYSTEM and updates via store`() =
        runTest {
            val themeStore = InMemoryThemePreferencesStore()
            val vm =
                settingsViewModel(
                    FakeAuthRepo(AuthState.Authenticated(UserSession("testuser", "user"))),
                    InMemoryServerConfigStore(ServerConfig("https://senjya.example.com", allowCleartext = false)),
                    downloadNetworkPolicy = FakeDownloadNetworkPolicy(),
                    themePreferencesStore = themeStore,
                )

            vm.uiState.test {
                advanceUntilIdle()
                assertEquals(AppThemeMode.SYSTEM, expectMostRecentItem().themeMode)

                vm.onThemeModeChanged(AppThemeMode.DARK)
                advanceUntilIdle()
                assertEquals(AppThemeMode.DARK, expectMostRecentItem().themeMode)
                assertEquals(AppThemeMode.DARK, themeStore.get())

                vm.onThemeModeChanged(AppThemeMode.LIGHT)
                advanceUntilIdle()
                assertEquals(AppThemeMode.LIGHT, expectMostRecentItem().themeMode)
                assertEquals(AppThemeMode.LIGHT, themeStore.get())
            }
        }

    private fun settingsViewModel(
        authRepository: AuthRepository,
        serverConfigStore: ServerConfigStore,
        downloadPreferencesStore: DownloadPreferencesStore = InMemoryDownloadPreferencesStore(),
        playbackPreferencesStore: PlaybackPreferencesStore = InMemoryPlaybackPreferencesStore(),
        downloadNetworkPolicy: DownloadNetworkPolicy = FakeDownloadNetworkPolicy(),
        smartDownloadsPolicy: SmartDownloadsPolicy = NoOpSmartDownloadsPolicy,
        updatePreferencesStore: UpdatePreferencesStore = InMemoryUpdatePreferencesStore(),
        appUpdateRepository: AppUpdateRepository = NoOpAppUpdateRepository(),
        serverConnectionRepository: ServerConnectionRepository = NoOpServerConnectionRepository(),
        userPreferencesRepository: UserPreferencesRepository = NoOpUserPreferencesRepository(),
        themePreferencesStore: ThemePreferencesStore = InMemoryThemePreferencesStore(),
    ): SettingsViewModel =
        SettingsViewModel(
            authRepository = authRepository,
            serverConfigStore = serverConfigStore,
            downloadPreferencesStore = downloadPreferencesStore,
            playbackPreferencesStore = playbackPreferencesStore,
            downloadNetworkPolicy = downloadNetworkPolicy,
            smartDownloadsPolicy = smartDownloadsPolicy,
            updatePreferencesStore = updatePreferencesStore,
            appUpdateRepository = appUpdateRepository,
            serverConnectionRepository = serverConnectionRepository,
            userPreferencesRepository = userPreferencesRepository,
            themePreferencesStore = themePreferencesStore,
            uiStrings = TestUiStrings,
        )

    private class FakeDownloadNetworkPolicy : DownloadNetworkPolicy {
        var reapplyCount = 0

        override suspend fun reapplyWifiOnlyPolicy() {
            reapplyCount++
        }
    }

    private class FakeSmartDownloadsPolicy : SmartDownloadsPolicy {
        var reapplyCount = 0

        override fun reapplySmartDownloadsPolicy() {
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
