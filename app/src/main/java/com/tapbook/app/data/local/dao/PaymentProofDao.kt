package com.tapbook.app.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.tapbook.app.data.local.entity.PaymentProofEntity

@Dao
interface PaymentProofDao {
    @Query("SELECT COUNT(*) FROM payment_proofs WHERE proofKey = :key")
    suspend fun countByKey(key: String): Int

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(entity: PaymentProofEntity): Long
}
