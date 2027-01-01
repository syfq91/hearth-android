package com.senjya.android.core.api

import com.senjya.android.core.model.DownloadScheduler
import com.senjya.android.core.model.DownloadStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.util.Optional

class DownloadNetworkPolicyTest {
    @Test
    fun `enabling wifi only pauses downloading items and reschedules active work`() =
        runTest {
            val dao =
                FakeDownloadDao(
                    listOf(
                        entity("queued", DownloadStatus.QUEUED.name, bytes = 10L, total = 100L),
                        entity("downloading", DownloadStatus.DOWNLOADING.name, bytes = 40L, total = 100L),
                        entity("completed", DownloadStatus.COMPLETED.name),
                        entity("failed", DownloadStatus.FAILED.name),
                    ),
                )
            val scheduler = RecordingScheduler()
            val policy =
                SenjyaDownloadNetworkPolicy(
                    dao = dao,
                    preferencesStore = InMemoryDownloadPreferencesStore(DownloadPreferences(wifiOnly = true)),
                    schedulerOptional = Optional.of(scheduler),
                    stateLock = DownloadStateLock(),
                    ioDispatcher = Dispatchers.IO,
                )

            policy.reapplyWifiOnlyPolicy()

            assertEquals(
                listOf(
                    RescheduleCall("queued", true),
                    RescheduleCall("downloading", true),
                ),
                scheduler.calls,
            )
            val downloading = dao.getById("downloading")
            assertEquals(DownloadStatus.QUEUED.name, downloading?.status)
            assertEquals(40L, downloading?.bytesDownloaded)
            assertEquals(100L, downloading?.totalBytes)
            assertNull(downloading?.errorMessage)
            assertEquals(DownloadStatus.COMPLETED.name, dao.getById("completed")?.status)
            assertEquals(DownloadStatus.FAILED.name, dao.getById("failed")?.status)
        }

    @Test
    fun `disabling wifi only reschedules queued items with connected network`() =
        runTest {
            val dao = FakeDownloadDao(listOf(entity("queued", DownloadStatus.QUEUED.name)))
            val scheduler = RecordingScheduler()
            val policy =
                SenjyaDownloadNetworkPolicy(
                    dao = dao,
                    preferencesStore = InMemoryDownloadPreferencesStore(DownloadPreferences(wifiOnly = false)),
                    schedulerOptional = Optional.of(scheduler),
                    stateLock = DownloadStateLock(),
                    ioDispatcher = Dispatchers.IO,
                )

            policy.reapplyWifiOnlyPolicy()

            assertEquals(listOf(RescheduleCall("queued", false)), scheduler.calls)
            assertEquals(DownloadStatus.QUEUED.name, dao.getById("queued")?.status)
        }

    @Test
    fun `policy without scheduler leaves downloads unchanged`() =
        runTest {
            val dao = FakeDownloadDao(listOf(entity("downloading", DownloadStatus.DOWNLOADING.name)))
            val policy =
                SenjyaDownloadNetworkPolicy(
                    dao = dao,
                    preferencesStore = InMemoryDownloadPreferencesStore(DownloadPreferences(wifiOnly = true)),
                    schedulerOptional = Optional.empty(),
                    stateLock = DownloadStateLock(),
                    ioDispatcher = Dispatchers.IO,
                )

            policy.reapplyWifiOnlyPolicy()

            assertEquals(DownloadStatus.DOWNLOADING.name, dao.getById("downloading")?.status)
        }

    private data class RescheduleCall(
        val itemId: String,
        val wifiOnly: Boolean,
    )

    private class RecordingScheduler : DownloadScheduler {
        val calls = mutableListOf<RescheduleCall>()

        override fun scheduleDownload(
            itemId: String,
            wifiOnly: Boolean,
        ) = Unit

        override fun rescheduleDownload(
            itemId: String,
            wifiOnly: Boolean,
        ) {
            calls += RescheduleCall(itemId, wifiOnly)
        }

        override fun cancelDownload(itemId: String) = Unit

        override fun schedulePendingProgressSync() = Unit
    }

    private class FakeDownloadDao(
        private val items: List<DownloadedItemEntity>,
    ) : DownloadDao {
        private val state = items.associateBy { it.itemId }.toMutableMap()

        override fun observeAll(): Flow<List<DownloadedItemEntity>> = flowOf(state.values.toList())

        override fun observeById(itemId: String): Flow<DownloadedItemEntity?> = flowOf(state[itemId])

        override suspend fun getById(itemId: String): DownloadedItemEntity? = state[itemId]

        override fun observeByParentId(parentId: String): Flow<List<DownloadedItemEntity>> =
            flowOf(state.values.filter { it.parentId == parentId })

        override suspend fun getAllOnce(): List<DownloadedItemEntity> = state.values.toList()

        override suspend fun upsert(entity: DownloadedItemEntity) {
            state[entity.itemId] = entity
        }

        override suspend fun updateProgress(
            itemId: String,
            status: String,
            bytesDownloaded: Long,
            totalBytes: Long,
            errorMessage: String?,
        ) {
            val existing = state[itemId] ?: return
            state[itemId] =
                existing.copy(
                    status = status,
                    bytesDownloaded = bytesDownloaded,
                    totalBytes = totalBytes,
                    errorMessage = errorMessage,
                )
        }

        override suspend fun markCompleted(
            itemId: String,
            status: String,
            localArtworkPath: String?,
            subtitlesJson: String,
            bytesDownloaded: Long,
            totalBytes: Long,
        ) {
            val existing = state[itemId] ?: return
            state[itemId] =
                existing.copy(
                    status = status,
                    localArtworkPath = localArtworkPath,
                    subtitlesJson = subtitlesJson,
                    bytesDownloaded = bytesDownloaded,
                    totalBytes = totalBytes,
                    errorMessage = null,
                )
        }

        override suspend fun deleteById(itemId: String) {
            state.remove(itemId)
        }

        override suspend fun deleteAll() {
            state.clear()
        }

        override suspend fun upsertPendingProgress(entity: PendingProgressEntity) = Unit

        override suspend fun getAllPendingProgress(): List<PendingProgressEntity> = emptyList()

        override suspend fun deletePendingProgress(itemId: String) = Unit
    }

    private companion object {
        fun entity(
            itemId: String,
            status: String,
            bytes: Long = 0L,
            total: Long = 0L,
        ): DownloadedItemEntity =
            DownloadedItemEntity(
                itemId = itemId,
                mediaType = "VIDEO",
                title = itemId,
                subtitle = null,
                seriesTitle = null,
                seasonNumber = null,
                episodeNumber = null,
                parentId = null,
                fileId = null,
                remoteUrl = "http://example.test/$itemId",
                remoteArtworkUrl = null,
                localFilePath = "/tmp/$itemId",
                localArtworkPath = null,
                subtitlesJson = "[]",
                chaptersJson = "[]",
                format = null,
                durationMs = 0L,
                bytesDownloaded = bytes,
                totalBytes = total,
                status = status,
                errorMessage = null,
                createdAtMs = 0L,
            )
    }
}
