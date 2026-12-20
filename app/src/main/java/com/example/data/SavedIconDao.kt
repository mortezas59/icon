package com.example.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface SavedIconDao {
    @Query("SELECT * FROM saved_icons ORDER BY createdAt DESC")
    fun getAllIcons(): Flow<List<SavedIconEntity>>

    @Query("SELECT COUNT(*) FROM saved_icons")
    suspend fun countIcons(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertIcon(icon: SavedIconEntity): Long

    @Query("DELETE FROM saved_icons WHERE id = :id")
    suspend fun deleteIconById(id: Long)

    @Query("UPDATE saved_icons SET isInPreview = :inPreview WHERE id = :id")
    suspend fun updatePreviewFlag(id: Long, inPreview: Boolean)
}
