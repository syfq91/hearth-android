package com.senjya.android.core.api

import com.senjya.android.core.model.ServerConnectionResult
import kotlinx.serialization.KSerializer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.io.File

class InMemoryDeviceIdentityStore(
    initial: DeviceIdentity =
        DeviceIdentity(
            clientName = "Senjya Android",
            deviceId = "test-device",
            deviceName = "Test Device",
        ),
) : DeviceIdentityStore {
    @Volatile
    private var identity: DeviceIdentity = initial

    override fun get(): DeviceIdentity = identity
}

class NoOpAppUpdateRepository : AppUpdateRepository {
    override suspend fun checkForUpdate(
        currentVersion: String,
        variant: AppUpdateVariant,
        supportedAbis: List<String>,
    ): Result<AppUpdateInfo?> = Result.success(null)

    override suspend fun downloadUpdate(
        info: AppUpdateInfo,
        targetDir: File,
        onProgress: (Float?) -> Unit,
    ): Result<File> = Result.failure(IllegalStateException("Update downloads are not configured."))
}

class NoOpServerConnectionRepository : ServerConnectionRepository {
    override suspend fun connect(
        rawUrl: String,
        allowCleartext: Boolean,
        localRawUrl: String?,
    ): ServerConnectionResult = ServerConnectionResult.Unreachable("Server connection not configured")
}

class NoOpUserPreferencesRepository : UserPreferencesRepository {
    override suspend fun syncServerDefaults(): Result<Unit> = Result.success(Unit)
}

object NoOpSmartDownloadsPolicy : SmartDownloadsPolicy {
    override fun reapplySmartDownloadsPolicy() = Unit
}

object NoOpServerReconnectCoordinator : ServerReconnectCoordinator {
    override val isReconnecting: StateFlow<Boolean> = MutableStateFlow(false)

    override fun startMonitoring() = Unit

    override fun onBackgrounded() = Unit

    override fun onForegroundResume(): Boolean = false
}

object NoOpCatalogCache : CatalogCache {
    override suspend fun <T> get(
        key: String,
        serverUrl: String,
        serializer: KSerializer<T>,
    ): T? = null

    override suspend fun <T> put(
        key: String,
        serverUrl: String,
        serializer: KSerializer<T>,
        value: T,
    ) = Unit

    override suspend fun clearAll() = Unit
}
