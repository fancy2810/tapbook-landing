package com.tapbook.app.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.tapbook.app.data.local.entity.CachedSponsorEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface SponsorDao {

    @Query("SELECT * FROM cached_sponsors WHERE isActive = 1 ORDER BY sortOrder ASC")
    fun observeActive(): Flow<List<CachedSponsorEntity>>

    @Query("SELECT COUNT(*) FROM cached_sponsors")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(rows: List<CachedSponsorEntity>)

    @Query("DELETE FROM cached_sponsors WHERE builtIn = 0")
    suspend fun deleteRemote()

    /** Mark paid/remote banners inactive once their booked window ends (unless renewed remotely). */
    @Query(
        """
        UPDATE cached_sponsors
        SET isActive = 0
        WHERE builtIn = 0 AND endsAtMs > 0 AND endsAtMs <= :now
        """
    )
    suspend fun deactivateExpired(now: Long): Int
}
