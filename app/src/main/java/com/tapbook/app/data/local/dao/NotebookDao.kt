package com.tapbook.app.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import com.tapbook.app.data.local.entity.NotebookEntryEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface NotebookDao {

    @Query("SELECT * FROM notebook_entries ORDER BY createdAt DESC, id DESC")
    fun observeAll(): Flow<List<NotebookEntryEntity>>

    @Insert
    suspend fun insert(entity: NotebookEntryEntity): Long

    @Query("DELETE FROM notebook_entries WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM notebook_entries")
    suspend fun clearAll()
}
