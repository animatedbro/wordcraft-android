package com.artcraft.wordcraft.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface RecentDocDao {
    @Query("SELECT * FROM recent_documents ORDER BY isPinned DESC, lastModifiedMs DESC")
    fun observeAll(): Flow<List<RecentDocEntity>>

    @Query("SELECT * FROM recent_documents WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): RecentDocEntity?

    @Query("SELECT * FROM recent_documents WHERE uriString = :uri LIMIT 1")
    suspend fun getByUri(uri: String): RecentDocEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: RecentDocEntity)

    @Query("UPDATE recent_documents SET isPinned = :pinned WHERE id = :id")
    suspend fun setPinned(id: String, pinned: Boolean)

    @Query("UPDATE recent_documents SET title = :title WHERE id = :id")
    suspend fun rename(id: String, title: String)

    @Query("DELETE FROM recent_documents WHERE id = :id")
    suspend fun deleteById(id: String)
}
