package com.hearth.android.core.api

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase

@Entity(tableName = "cache_entries")
data class CacheEntryEntity(
    @PrimaryKey
    val cacheKey: String,
    val serverUrl: String,
    val payloadJson: String,
    val updatedAtMs: Long,
)

@Dao
interface CatalogCacheDao {
    @Query("SELECT * FROM cache_entries WHERE cacheKey = :cacheKey AND serverUrl = :serverUrl LIMIT 1")
    suspend fun get(
        cacheKey: String,
        serverUrl: String,
    ): CacheEntryEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: CacheEntryEntity)

    @Query("DELETE FROM cache_entries")
    suspend fun clearAll()
}

@Database(
    entities = [CacheEntryEntity::class],
    version = 1,
    exportSchema = false,
)
abstract class CatalogCacheDatabase : RoomDatabase() {
    abstract fun catalogCacheDao(): CatalogCacheDao
}
