package com.gozcuyol.app.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface DriveSessionDao {

    @Query("SELECT * FROM drive_sessions ORDER BY startedAtEpochMs DESC")
    fun observeAllSessions(): Flow<List<DriveSessionEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSession(session: DriveSessionEntity): Long

    @Query("DELETE FROM drive_sessions")
    suspend fun deleteAll()
}
