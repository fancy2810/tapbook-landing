package com.tapbook.app.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.tapbook.app.data.local.entity.TransactionEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface TransactionDao {

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(entity: TransactionEntity): Long

    @Query("SELECT * FROM transactions ORDER BY timestamp DESC")
    fun observeAll(): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM transactions WHERE timestamp BETWEEN :from AND :to ORDER BY timestamp DESC")
    fun observeBetween(from: Long, to: Long): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM transactions WHERE timestamp BETWEEN :from AND :to ORDER BY timestamp DESC")
    suspend fun listBetween(from: Long, to: Long): List<TransactionEntity>

    @Query("SELECT * FROM transactions WHERE tripId = :tripId ORDER BY timestamp DESC")
    suspend fun listForTrip(tripId: Long): List<TransactionEntity>

    @Query("SELECT * FROM transactions WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): TransactionEntity?

    @Query("SELECT COUNT(*) FROM transactions WHERE smsHash = :hash")
    suspend fun countByHash(hash: String): Int

    /** Owner local captures in a window (Personal plan quotas). */
    @Query(
        """
        SELECT COUNT(*) FROM transactions
        WHERE source = 'local' AND timestamp BETWEEN :fromInclusive AND :toInclusive
        """
    )
    suspend fun countLocalBetween(fromInclusive: Long, toInclusive: Long): Int

    @Query("SELECT * FROM transactions WHERE smsHash = :hash LIMIT 1")
    suspend fun getByHash(hash: String): TransactionEntity?

    @Query("SELECT COUNT(*) FROM transactions WHERE reference = :ref AND ABS(amount - :amount) < 0.001")
    suspend fun countByReference(ref: String, amount: Double): Int

    @Query(
        """
        SELECT * FROM transactions
        WHERE reference = :ref AND ABS(amount - :amount) < 0.001
        ORDER BY id ASC
        """
    )
    suspend fun listByReference(ref: String, amount: Double): List<TransactionEntity>

    @Query("SELECT * FROM transactions WHERE source = 'remote'")
    suspend fun listRemote(): List<TransactionEntity>

    @Query("DELETE FROM transactions WHERE source = 'remote' AND smsHash NOT IN (:keepHashes)")
    suspend fun deleteRemoteNotIn(keepHashes: List<String>)

    @Query(
        """
        UPDATE transactions SET
          timestamp = :timestamp,
          amount = :amount,
          currency = :currency,
          payerName = :payerName,
          payerPhone = :payerPhone,
          senderId = :senderId,
          channelId = :channelId,
          reason = :reason,
          reference = :reference,
          remoteId = :remoteId,
          direction = :direction,
          accountSuffix = :accountSuffix,
          mode = :mode
        WHERE smsHash = :smsHash AND source = 'remote'
        """
    )
    suspend fun updateRemoteByHash(
        smsHash: String,
        timestamp: Long,
        amount: Double,
        currency: String,
        payerName: String?,
        payerPhone: String?,
        senderId: String,
        channelId: String,
        reason: String?,
        reference: String?,
        remoteId: String?,
        direction: String,
        accountSuffix: String,
        mode: String
    ): Int

    @Query(
        """
        SELECT COUNT(*) FROM transactions
        WHERE ABS(amount - :amount) < 0.001 AND channelId = :channel AND direction = :direction
          AND timestamp BETWEEN :fromInclusive AND :toInclusive
        """
    )
    suspend fun countNear(
        amount: Double,
        channel: String,
        direction: String,
        fromInclusive: Long,
        toInclusive: Long
    ): Int

    @Query("SELECT * FROM transactions WHERE syncedAt IS NULL AND source = 'local' ORDER BY timestamp ASC")
    suspend fun unsyncedLocal(): List<TransactionEntity>

    @Query("UPDATE transactions SET syncedAt = :at, remoteId = :remoteId WHERE id = :id")
    suspend fun markSynced(id: Long, remoteId: String?, at: Long)

    @Query("UPDATE transactions SET syncedAt = NULL WHERE id = :id AND source = 'local'")
    suspend fun markNeedsSync(id: Long)

    @Query("UPDATE transactions SET syncedAt = NULL WHERE id = :id")
    suspend fun markNeedsSyncAny(id: Long)

    @Query("UPDATE transactions SET syncedAt = NULL WHERE source = 'local'")
    suspend fun markAllLocalNeedsSync()

    /** Reason/category is the only field that may change after insert. */
    @Query(
        """
        SELECT * FROM transactions
        WHERE ABS(amount - :amount) < 0.001
          AND timestamp BETWEEN :fromInclusive AND :toInclusive
          AND source = :source
        ORDER BY ABS(timestamp - :center) ASC
        """
    )
    suspend fun listNearAmount(
        amount: Double,
        fromInclusive: Long,
        toInclusive: Long,
        center: Long,
        source: String
    ): List<TransactionEntity>

    @Query(
        """
        UPDATE transactions
        SET transferGroupId = :groupId, txKind = :txKind, transferPeer = :peer
        WHERE id = :id
        """
    )
    suspend fun updateTransferLink(id: Long, groupId: String, txKind: String, peer: String)

    @Query("UPDATE transactions SET reason = :reason WHERE id = :id")
    suspend fun updateReason(id: Long, reason: String?)

    @Query("UPDATE transactions SET rawSms = :rawSms, reason = :reason WHERE id = :id")
    suspend fun updateRawAndReason(id: Long, rawSms: String, reason: String?)

    @Query("DELETE FROM transactions WHERE source = 'remote'")
    suspend fun deleteRemote()

    @Query("SELECT * FROM transactions")
    suspend fun listAll(): List<TransactionEntity>

    @Query("SELECT * FROM transactions WHERE source = 'local'")
    suspend fun listLocal(): List<TransactionEntity>

    @Query("DELETE FROM transactions WHERE id = :id")
    suspend fun deleteById(id: Long)
}
