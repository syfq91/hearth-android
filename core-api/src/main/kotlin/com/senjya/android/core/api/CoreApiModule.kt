package com.senjya.android.core.api

import android.content.Context
import androidx.room.Room
import com.senjya.android.core.model.DownloadScheduler
import dagger.Binds
import dagger.BindsOptionalOf
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import okhttp3.OkHttpClient
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class CoreApiModule {
    @Binds
    @Singleton
    abstract fun bindServerConfigStore(impl: EncryptedServerConfigStore): ServerConfigStore

    @Binds
    @Singleton
    abstract fun bindServerConnectionRepository(impl: SenjyaServerConnectionRepository): ServerConnectionRepository

    @Binds
    @Singleton
    abstract fun bindTokenStore(impl: EncryptedTokenStore): TokenStore

    @Binds
    @Singleton
    abstract fun bindAuthRepository(impl: SenjyaAuthRepository): AuthRepository

    @Binds
    @Singleton
    abstract fun bindLibraryRepository(impl: SenjyaLibraryRepository): LibraryRepository

    @Binds
    @Singleton
    abstract fun bindLibraryItemsRepository(impl: SenjyaLibraryItemsRepository): LibraryItemsRepository

    @Binds
    @Singleton
    abstract fun bindDetailRepository(impl: SenjyaDetailRepository): DetailRepository

    @Binds
    @Singleton
    abstract fun bindHomeRepository(impl: SenjyaHomeRepository): HomeRepository

    @Binds
    @Singleton
    abstract fun bindSearchRepository(impl: SenjyaSearchRepository): SearchRepository

    @Binds
    @Singleton
    abstract fun bindPlaybackRepository(impl: SenjyaPlaybackRepository): PlaybackRepository

    @Binds
    @Singleton
    abstract fun bindMusicRepository(impl: SenjyaMusicRepository): MusicRepository

    @Binds
    @Singleton
    abstract fun bindPlaylistRepository(impl: SenjyaPlaylistRepository): PlaylistRepository

    @Binds
    @Singleton
    abstract fun bindBookRepository(impl: SenjyaBookRepository): BookRepository

    @Binds
    @Singleton
    abstract fun bindDeviceIdentityStore(impl: SharedPrefsDeviceIdentityStore): DeviceIdentityStore

    @Binds
    @Singleton
    abstract fun bindUiStrings(impl: AndroidUiStrings): UiStrings

    @Binds
    @Singleton
    abstract fun bindPlaybackPreferencesStore(impl: SharedPrefsPlaybackPreferencesStore): PlaybackPreferencesStore

    @Binds
    @Singleton
    abstract fun bindUserPreferencesRepository(impl: SenjyaUserPreferencesRepository): UserPreferencesRepository

    @Binds
    @Singleton
    abstract fun bindReaderPreferencesStore(impl: SharedPrefsReaderPreferencesStore): ReaderPreferencesStore

    @Binds
    @Singleton
    abstract fun bindLocalReadingProgressStore(impl: SharedPrefsLocalReadingProgressStore): LocalReadingProgressStore

    @Binds
    @Singleton
    abstract fun bindDownloadPreferencesStore(impl: SharedPrefsDownloadPreferencesStore): DownloadPreferencesStore

    @Binds
    @Singleton
    abstract fun bindUpdatePreferencesStore(impl: SharedPrefsUpdatePreferencesStore): UpdatePreferencesStore

    @Binds
    @Singleton
    abstract fun bindThemePreferencesStore(impl: SharedPrefsThemePreferencesStore): ThemePreferencesStore

    @Binds
    @Singleton
    abstract fun bindAppUpdateRepository(impl: GitHubAppUpdateRepository): AppUpdateRepository

    @Binds
    @Singleton
    abstract fun bindDownloadRepository(impl: SenjyaDownloadRepository): DownloadRepository

    @Binds
    @Singleton
    abstract fun bindDownloadNetworkPolicy(impl: SenjyaDownloadNetworkPolicy): DownloadNetworkPolicy

    @Binds
    @Singleton
    abstract fun bindSmartDownloadsPolicy(impl: SenjyaSmartDownloadsPolicy): SmartDownloadsPolicy

    @Binds
    @Singleton
    abstract fun bindCatalogCache(impl: RoomCatalogCache): CatalogCache

    @Binds
    @Singleton
    abstract fun bindServerReconnectCoordinator(impl: AndroidServerReconnectCoordinator): ServerReconnectCoordinator

    @BindsOptionalOf
    abstract fun bindOptionalDownloadScheduler(): DownloadScheduler

    companion object {
        @Provides
        @Singleton
        @IoDispatcher
        fun provideIoDispatcher(): CoroutineDispatcher = Dispatchers.IO

        @Provides
        @Singleton
        fun provideDeviceInfoProvider(): DeviceInfoProvider = AndroidDeviceInfoProvider

        @Provides
        @Singleton
        fun provideBaseOkHttpClient(): OkHttpClient = OkHttpClient.Builder().build()

        @Provides
        @Singleton
        fun provideServerEndpointSelector(
            @ApplicationContext context: Context,
            serverConfigStore: ServerConfigStore,
            baseOkHttpClient: OkHttpClient,
        ): ServerEndpointSelector =
            ServerEndpointSelector(
                serverConfigStore = serverConfigStore,
                probeLocal = { config -> probeLocalEndpoint(baseOkHttpClient, config) },
                canProbeLocal = { isOnLocalCapableNetwork(context) },
            )

        @Provides
        @Singleton
        fun provideDownloadDatabase(
            @ApplicationContext context: Context,
        ): DownloadDatabase =
            Room
                .databaseBuilder(
                    context,
                    DownloadDatabase::class.java,
                    "senjya_downloads.db",
                ).addMigrations(
                    DownloadDatabase.MIGRATION_1_2,
                    DownloadDatabase.MIGRATION_2_3,
                    DownloadDatabase.MIGRATION_3_4,
                ).build()

        @Provides
        @Singleton
        fun provideDownloadDao(db: DownloadDatabase): DownloadDao = db.downloadDao()

        @Provides
        @Singleton
        fun provideCatalogCacheDatabase(
            @ApplicationContext context: Context,
        ): CatalogCacheDatabase =
            Room
                .databaseBuilder(
                    context,
                    CatalogCacheDatabase::class.java,
                    "senjya_cache.db",
                ).fallbackToDestructiveMigration(dropAllTables = true)
                .build()

        @Provides
        @Singleton
        fun provideCatalogCacheDao(db: CatalogCacheDatabase): CatalogCacheDao = db.catalogCacheDao()

        @Provides
        @Singleton
        fun provideDevicePlaybackCapabilitiesProvider(
            @ApplicationContext context: Context,
        ): DevicePlaybackCapabilitiesProvider = DevicePlaybackCapabilitiesProvider(context.applicationContext)
    }
}
