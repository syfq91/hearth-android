package com.hearth.android.core.api

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.hearth.android.core.model.ChapterInfo
import com.hearth.android.core.model.DownloadMediaType
import com.hearth.android.core.model.DownloadStatus
import com.hearth.android.core.model.DownloadedItem
import com.hearth.android.core.model.DownloadedSubtitle
import com.hearth.android.core.model.PendingProgressSync
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.json.Json

@Entity(tableName = "downloads")
data class DownloadedItemEntity(
    @PrimaryKey
    val itemId: String,
    val mediaType: String,
    val title: String,
    val subtitle: String?,
    val seriesTitle: String?,
    val seasonNumber: Int?,
    val episodeNumber: Int?,
    val parentId: String?,
    val fileId: String?,
    val remoteUrl: String,
    val remoteArtworkUrl: String?,
    val localFilePath: String,
    val localArtworkPath: String?,
    val subtitlesJson: String,
    val chaptersJson: String,
    val format: String?,
    val durationMs: Long,
    val bytesDownloaded: Long,
    val totalBytes: Long,
    val status: String,
    val errorMessage: String?,
    val createdAtMs: Long,
    val lyrics: String? = null,
    val libraryId: String? = null,
    val libraryName: String? = null,
    val isSmartDownload: Boolean = false,
)

@Entity(tableName = "pending_progress")
data class PendingProgressEntity(
    @PrimaryKey
    val itemId: String,
    val mediaType: String,
    val positionMs: Long,
    val locator: String?,
    val percentage: Double,
    val completed: Boolean,
    val updatedAtMs: Long,
)

@Dao
interface DownloadDao {
    @Query("SELECT * FROM downloads ORDER BY createdAtMs DESC")
    fun observeAll(): Flow<List<DownloadedItemEntity>>

    @Query("SELECT * FROM downloads WHERE itemId = :itemId LIMIT 1")
    fun observeById(itemId: String): Flow<DownloadedItemEntity?>

    @Query("SELECT * FROM downloads WHERE itemId = :itemId LIMIT 1")
    suspend fun getById(itemId: String): DownloadedItemEntity?

    @Query("SELECT * FROM downloads WHERE parentId = :parentId ORDER BY createdAtMs ASC")
    fun observeByParentId(parentId: String): Flow<List<DownloadedItemEntity>>

    @Query("SELECT * FROM downloads")
    suspend fun getAllOnce(): List<DownloadedItemEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: DownloadedItemEntity)

    @Query(
        "UPDATE downloads SET status = :status, bytesDownloaded = :bytesDownloaded, totalBytes = :totalBytes, errorMessage = :errorMessage WHERE itemId = :itemId",
    )
    suspend fun updateProgress(
        itemId: String,
        status: String,
        bytesDownloaded: Long,
        totalBytes: Long,
        errorMessage: String?,
    )

    @Query(
        "UPDATE downloads SET status = :status, localArtworkPath = :localArtworkPath, subtitlesJson = :subtitlesJson, bytesDownloaded = :bytesDownloaded, totalBytes = :totalBytes, errorMessage = NULL WHERE itemId = :itemId",
    )
    suspend fun markCompleted(
        itemId: String,
        status: String,
        localArtworkPath: String?,
        subtitlesJson: String,
        bytesDownloaded: Long,
        totalBytes: Long,
    )

    @Query("DELETE FROM downloads WHERE itemId = :itemId")
    suspend fun deleteById(itemId: String)

    @Query("DELETE FROM downloads")
    suspend fun deleteAll()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPendingProgress(entity: PendingProgressEntity)

    @Query("SELECT * FROM pending_progress ORDER BY updatedAtMs ASC")
    suspend fun getAllPendingProgress(): List<PendingProgressEntity>

    @Query("DELETE FROM pending_progress WHERE itemId = :itemId")
    suspend fun deletePendingProgress(itemId: String)
}

@Database(
    entities = [DownloadedItemEntity::class, PendingProgressEntity::class],
    version = 4,
    exportSchema = false,
)
abstract class DownloadDatabase : RoomDatabase() {
    abstract fun downloadDao(): DownloadDao

    companion object {
        val MIGRATION_1_2 =
            object : Migration(1, 2) {
                override fun migrate(db: SupportSQLiteDatabase) {
                    db.execSQL("ALTER TABLE downloads ADD COLUMN lyrics TEXT")
                }
            }

        val MIGRATION_2_3 =
            object : Migration(2, 3) {
                override fun migrate(db: SupportSQLiteDatabase) {
                    db.execSQL("ALTER TABLE downloads ADD COLUMN libraryId TEXT")
                    db.execSQL("ALTER TABLE downloads ADD COLUMN libraryName TEXT")
                }
            }

        val MIGRATION_3_4 =
            object : Migration(3, 4) {
                override fun migrate(db: SupportSQLiteDatabase) {
                    db.execSQL("ALTER TABLE downloads ADD COLUMN isSmartDownload INTEGER NOT NULL DEFAULT 0")
                }
            }
    }
}

private val downloadJson = Json { ignoreUnknownKeys = true }

internal fun DownloadedItemEntity.toDomain(): DownloadedItem =
    DownloadedItem(
        itemId = itemId,
        mediaType = DownloadMediaType.valueOf(mediaType),
        title = title,
        subtitle = subtitle,
        seriesTitle = seriesTitle,
        seasonNumber = seasonNumber,
        episodeNumber = episodeNumber,
        parentId = parentId,
        fileId = fileId,
        remoteUrl = remoteUrl,
        remoteArtworkUrl = remoteArtworkUrl,
        localFilePath = localFilePath,
        localArtworkPath = localArtworkPath,
        subtitles = runCatching { downloadJson.decodeFromString<List<DownloadedSubtitle>>(subtitlesJson) }.getOrDefault(emptyList()),
        chapters = runCatching { downloadJson.decodeFromString<List<ChapterInfo>>(chaptersJson) }.getOrDefault(emptyList()),
        format = format,
        durationMs = durationMs,
        bytesDownloaded = bytesDownloaded,
        totalBytes = totalBytes,
        status = DownloadStatus.valueOf(status),
        errorMessage = errorMessage,
        createdAtMs = createdAtMs,
        lyrics = lyrics,
        libraryId = libraryId,
        libraryName = libraryName,
        isSmartDownload = isSmartDownload,
    )

internal fun DownloadedItem.toEntity(): DownloadedItemEntity =
    DownloadedItemEntity(
        itemId = itemId,
        mediaType = mediaType.name,
        title = title,
        subtitle = subtitle,
        seriesTitle = seriesTitle,
        seasonNumber = seasonNumber,
        episodeNumber = episodeNumber,
        parentId = parentId,
        fileId = fileId,
        remoteUrl = remoteUrl,
        remoteArtworkUrl = remoteArtworkUrl,
        localFilePath = localFilePath,
        localArtworkPath = localArtworkPath,
        subtitlesJson = downloadJson.encodeToString(subtitles),
        chaptersJson = downloadJson.encodeToString(chapters),
        format = format,
        durationMs = durationMs,
        bytesDownloaded = bytesDownloaded,
        totalBytes = totalBytes,
        status = status.name,
        errorMessage = errorMessage,
        createdAtMs = createdAtMs,
        lyrics = lyrics,
        libraryId = libraryId,
        libraryName = libraryName,
        isSmartDownload = isSmartDownload,
    )

internal fun PendingProgressEntity.toDomain(): PendingProgressSync =
    PendingProgressSync(
        itemId = itemId,
        mediaType = DownloadMediaType.valueOf(mediaType),
        positionMs = positionMs,
        locator = locator,
        percentage = percentage,
        completed = completed,
        updatedAtMs = updatedAtMs,
    )

internal fun PendingProgressSync.toEntity(): PendingProgressEntity =
    PendingProgressEntity(
        itemId = itemId,
        mediaType = mediaType.name,
        positionMs = positionMs,
        locator = locator,
        percentage = percentage,
        completed = completed,
        updatedAtMs = updatedAtMs,
    )
