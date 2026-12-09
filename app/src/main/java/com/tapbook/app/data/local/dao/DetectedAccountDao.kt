package com.tapbook.app.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.tapbook.app.data.local.entity.DetectedAccountEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface DetectedAccountDao {
    @Query("SELECT * FROM detected_accounts ORDER BY lastSeenAt DESC")
    fun observeAll(): Flow<List<DetectedAccountEntity>>

    @Query("SELECT * FROM detected_accounts ORDER BY channelId, suffix")
    suspend fun listAll(): List<DetectedAccountEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(entity: DetectedAccountEntity): Long

    @Query("UPDATE detected_accounts SET lastSeenAt = :at, label = :label WHERE channelId = :channelId AND suffix = :suffix")
    suspend fun touch(channelId: String, suffix: String, label: String, at: Long)

    @Query("UPDATE detected_accounts SET lastSeenAt = :at, label = :label, manual = 1 WHERE channelId = :channelId AND suffix = :suffix")
    suspend fun markManual(channelId: String, suffix: String, label: String, at: Long)

    @Query("DELETE FROM detected_accounts WHERE id = :id")
    suspend fun deleteById(id: Long)
}
