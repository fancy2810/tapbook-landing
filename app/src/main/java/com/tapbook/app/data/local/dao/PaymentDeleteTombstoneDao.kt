package com.tapbook.app.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.tapbook.app.data.local.entity.PaymentDeleteTombstoneEntity

@Dao
interface PaymentDeleteTombstoneDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: PaymentDeleteTombstoneEntity)

    @Query("SELECT COUNT(*) FROM payment_delete_tombstones WHERE key = :key")
    suspend fun countByKey(key: String): Int

    @Query("SELECT COUNT(*) FROM payment_delete_tombstones WHERE smsHash = :hash AND length(smsHash) > 0")
    suspend fun countByHash(hash: String): Int

    @Query(
        """
        SELECT COUNT(*) FROM payment_delete_tombstones
        WHERE referenceKey = :referenceKey AND length(referenceKey) > 0
        """
    )
    suspend fun countByReferenceKey(referenceKey: String): Int

    @Query(
        """
        SELECT * FROM payment_delete_tombstones
        WHERE length(smsHash) > 0
        ORDER BY deletedAt DESC
        LIMIT :limit
        """
    )
    suspend fun listWithHash(limit: Int = 200): List<PaymentDeleteTombstoneEntity>
}
